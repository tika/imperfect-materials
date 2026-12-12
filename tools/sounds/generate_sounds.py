#!/usr/bin/env python3
"""
Repeatable workshop sound-effect synthesizer for Imperfect Materials.

Synthesizes clean, pleasant, non-harsh mono 44.1 kHz OGG Vorbis sound effects
using pure Python stdlib DSP and encodes them with ffmpeg (libvorbis).

Usage:
    python3 tools/sounds/generate_sounds.py
    python3 tools/sounds/generate_sounds.py --only gasket_seal pump_leak
    python3 tools/sounds/generate_sounds.py --out-dir tools/sounds/out --keep-wav
"""

from __future__ import annotations

import argparse
import math
import random
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path
from typing import Callable

SAMPLE_RATE = 44100
DEFAULT_OUT_DIR = Path("src/main/resources/assets/impmat/sounds/block")
TARGET_PEAK = 0.78  # ~ -2.2 dBFS: punchy and clear without harshness


# ---------------------------------------------------------------------------
# DSP primitives (pure stdlib, deterministic, zero external Python deps)
# ---------------------------------------------------------------------------


class Biquad:
    """RBJ Audio EQ Cookbook biquad filter (Direct Form II transposed)."""

    def __init__(self, b0: float, b1: float, b2: float, a0: float, a1: float, a2: float):
        self.b0 = b0 / a0
        self.b1 = b1 / a0
        self.b2 = b2 / a0
        self.a1 = a1 / a0
        self.a2 = a2 / a0
        self.z1 = 0.0
        self.z2 = 0.0

    @classmethod
    def lowpass(cls, freq: float, q: float = 0.7071, sr: int = SAMPLE_RATE) -> "Biquad":
        w0 = 2.0 * math.pi * max(10.0, min(freq, sr * 0.48)) / sr
        cw = math.cos(w0)
        alpha = math.sin(w0) / (2.0 * max(0.1, q))
        b0 = (1.0 - cw) * 0.5
        b1 = 1.0 - cw
        b2 = (1.0 - cw) * 0.5
        a0 = 1.0 + alpha
        a1 = -2.0 * cw
        a2 = 1.0 - alpha
        return cls(b0, b1, b2, a0, a1, a2)

    @classmethod
    def highpass(cls, freq: float, q: float = 0.7071, sr: int = SAMPLE_RATE) -> "Biquad":
        w0 = 2.0 * math.pi * max(10.0, min(freq, sr * 0.48)) / sr
        cw = math.cos(w0)
        alpha = math.sin(w0) / (2.0 * max(0.1, q))
        b0 = (1.0 + cw) * 0.5
        b1 = -(1.0 + cw)
        b2 = (1.0 + cw) * 0.5
        a0 = 1.0 + alpha
        a1 = -2.0 * cw
        a2 = 1.0 - alpha
        return cls(b0, b1, b2, a0, a1, a2)

    @classmethod
    def bandpass(cls, freq: float, q: float = 1.0, sr: int = SAMPLE_RATE) -> "Biquad":
        w0 = 2.0 * math.pi * max(10.0, min(freq, sr * 0.48)) / sr
        cw = math.cos(w0)
        alpha = math.sin(w0) / (2.0 * max(0.1, q))
        b0 = alpha
        b1 = 0.0
        b2 = -alpha
        a0 = 1.0 + alpha
        a1 = -2.0 * cw
        a2 = 1.0 - alpha
        return cls(b0, b1, b2, a0, a1, a2)

    def step(self, x: float) -> float:
        y = self.b0 * x + self.z1
        self.z1 = self.b1 * x - self.a1 * y + self.z2
        self.z2 = self.b2 * x - self.a2 * y
        return y

    def process(self, samples: list[float]) -> list[float]:
        return [self.step(x) for x in samples]


def smooth_env(t: float, attack: float, decay_start: float, duration: float) -> float:
    """Smooth cosine-tapered attack and decay envelope in [0, 1]."""
    if t <= 0.0 or t >= duration:
        return 0.0
    if t < attack:
        return 0.5 - 0.5 * math.cos(math.pi * t / attack)
    if t > decay_start:
        rem = (t - decay_start) / max(1e-6, duration - decay_start)
        return 0.5 + 0.5 * math.cos(math.pi * min(1.0, rem))
    return 1.0


def exp_env(t: float, attack: float, tau: float) -> float:
    """Fast smooth attack followed by natural exponential decay."""
    if t <= 0.0:
        return 0.0
    a = 1.0 if t >= attack else (0.5 - 0.5 * math.cos(math.pi * t / max(1e-6, attack)))
    return a * math.exp(-t / max(1e-6, tau))


def add_droplet(
    buf: list[float],
    start_s: float,
    dur_s: float,
    f_start: float,
    f_end: float,
    amp: float,
) -> None:
    """Adds a natural upward-chirping water droplet plink."""
    start_i = int(start_s * SAMPLE_RATE)
    n = int(dur_s * SAMPLE_RATE)
    phase = 0.0
    for k in range(n):
        idx = start_i + k
        if idx >= len(buf):
            break
        u = k / max(1, n - 1)
        freq = f_start + (f_end - f_start) * (u ** 1.35)
        phase += 2.0 * math.pi * freq / SAMPLE_RATE
        env = math.sin(math.pi * min(1.0, u / 0.14)) if u < 0.14 else math.exp(-(u - 0.14) * 5.2)
        buf[idx] += amp * env * math.sin(phase)


def finalize(samples: list[float], fade_in_ms: float = 3.0, fade_out_ms: float = 16.0) -> list[float]:
    """DC-block, gently soft-limit, normalize to TARGET_PEAK, and taper edges."""
    out = Biquad.highpass(28.0, q=0.7071).process(samples)

    # Gentle soft-clipping headroom before normalization
    peak = max((abs(x) for x in out), default=0.0)
    if peak > 1e-6:
        scale = TARGET_PEAK / peak
        out = [math.tanh(x * scale * 1.08) / math.tanh(1.08) for x in out]

    # Re-normalize exact peak after soft saturation
    peak2 = max((abs(x) for x in out), default=0.0)
    if peak2 > 1e-6:
        s2 = TARGET_PEAK / peak2
        out = [x * s2 for x in out]

    fi = min(len(out), int(SAMPLE_RATE * fade_in_ms / 1000.0))
    for i in range(fi):
        out[i] *= 0.5 - 0.5 * math.cos(math.pi * i / max(1, fi))

    fo = min(len(out), int(SAMPLE_RATE * fade_out_ms / 1000.0))
    for i in range(fo):
        u = i / max(1, fo)
        out[len(out) - 1 - i] *= 0.5 - 0.5 * math.cos(math.pi * u)

    return out


# ---------------------------------------------------------------------------
# Workshop sound recipes
# ---------------------------------------------------------------------------


def synth_waterwheel_turn() -> list[float]:
    """Soft rhythmic wooden creak + water paddle splash (~0.45s)."""
    rng = random.Random(10451)
    dur = 0.45
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    # 1. Warm wooden axle creak (stick-slip modal resonances, soft and organic)
    creak_modes = [
        (168.0, 0.34, 1.00),
        (286.0, 0.22, 1.04),
        (452.0, 0.11, 0.97),
    ]
    phases = [0.0] * len(creak_modes)
    creak_raw = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE
        # Creak peaks around 0.03s..0.24s with gentle stick-slip grain (~22 Hz)
        macro = smooth_env(t - 0.015, 0.055, 0.14, 0.29)
        slip = 0.72 + 0.28 * math.sin(2.0 * math.pi * 21.0 * t + 0.5 * math.sin(2.0 * math.pi * 6.0 * t))
        pitch_bend = 1.0 - 0.07 * (t / dur) + 0.015 * math.sin(2.0 * math.pi * 14.0 * t)
        val = 0.0
        for m_idx, (f0, amp, bend_mul) in enumerate(creak_modes):
            phases[m_idx] += 2.0 * math.pi * (f0 * pitch_bend * bend_mul) / SAMPLE_RATE
            # Soft asymmetric wood resonance
            s = math.sin(phases[m_idx]) + 0.18 * math.sin(2.0 * phases[m_idx])
            val += amp * s
        creak_raw[i] = val * macro * slip
    creak = Biquad.lowpass(850.0, q=0.9).process(creak_raw)

    # 2. Water paddle dip & splash (layered bandpass noise bursts)
    white_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    white_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    splash_low = Biquad.bandpass(520.0, q=1.1).process(white_a)
    splash_mid = Biquad.bandpass(1450.0, q=1.3).process(white_b)
    splash_air = Biquad.lowpass(3200.0, q=0.7).process(
        Biquad.highpass(1800.0, q=0.7).process(white_b)
    )

    for i in range(n):
        t = i / SAMPLE_RATE
        # Primary paddle scoop at t=0.06s, secondary water falloff at t=0.19s
        e1 = exp_env(t - 0.055, 0.030, 0.11)
        e2 = exp_env(t - 0.180, 0.025, 0.095)
        water = (
            splash_low[i] * (0.58 * e1 + 0.35 * e2)
            + splash_mid[i] * (0.48 * e1 + 0.32 * e2)
            + splash_air[i] * (0.16 * e1 + 0.10 * e2)
        )
        # Subtle low wooden paddle thump entering water
        thump = 0.18 * exp_env(t - 0.055, 0.008, 0.045) * math.sin(2.0 * math.pi * 112.0 * t)
        buf[i] = 0.52 * creak[i] + 0.65 * water + thump

    # 3. Delicate water droplets tucked into the tail
    add_droplet(buf, 0.145, 0.042, 460.0, 740.0, 0.09)
    add_droplet(buf, 0.245, 0.038, 590.0, 890.0, 0.07)
    add_droplet(buf, 0.310, 0.035, 510.0, 780.0, 0.05)

    return finalize(buf, fade_in_ms=4.0, fade_out_ms=24.0)


def synth_pump_leak() -> list[float]:
    """Crisp pressurized water drip/hiss (~0.35s)."""
    rng = random.Random(20351)
    dur = 0.35
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    # 1. Pressurized micro-jet hiss (focused mid-high spray, rolled off above 5.8 kHz)
    noise = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    hiss_body = Biquad.bandpass(2350.0, q=1.2).process(noise)
    hiss_crisp = Biquad.bandpass(4300.0, q=1.6).process(noise)
    hiss_low = Biquad.bandpass(980.0, q=1.4).process(noise)

    for i in range(n):
        t = i / SAMPLE_RATE
        # Initial pressurized spurt (0..0.18s) with gentle pressure flutter
        flutter = 0.86 + 0.14 * math.sin(2.0 * math.pi * 34.0 * t)
        env = exp_env(t, 0.007, 0.078) * flutter
        # Soft pipe resonance under the spurt
        pipe = 0.09 * exp_env(t, 0.005, 0.040) * math.sin(2.0 * math.pi * 410.0 * t)
        buf[i] = (
            0.52 * hiss_body[i] * env
            + 0.34 * hiss_crisp[i] * env
            + 0.20 * hiss_low[i] * env
            + pipe
        )

    # 2. Crisp pressurized water droplets (primary drip + softer rebound)
    add_droplet(buf, 0.095, 0.048, 760.0, 1460.0, 0.34)
    add_droplet(buf, 0.195, 0.040, 940.0, 1620.0, 0.18)
    add_droplet(buf, 0.255, 0.032, 1080.0, 1740.0, 0.08)

    # Gentle top-end smoothing so the hiss stays crisp, never piercing
    buf = Biquad.lowpass(6200.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=2.5, fade_out_ms=20.0)


def synth_gasket_seal() -> list[float]:
    """Tight rubber-on-iron thump/seal click (~0.25s)."""
    rng = random.Random(30251)
    dur = 0.25
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    rubber_noise = Biquad.bandpass(320.0, q=1.3).process(noise)
    click_noise = Biquad.bandpass(1550.0, q=2.0).process(noise)

    thump_phase = 0.0
    seal_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Damped rubber-on-iron seat thump (195 Hz -> 68 Hz)
        f_thump = 68.0 + 127.0 * math.exp(-t / 0.024)
        thump_phase += 2.0 * math.pi * f_thump / SAMPLE_RATE
        thump = 0.62 * exp_env(t, 0.003, 0.034) * math.sin(thump_phase)

        # 2. Rubber compression friction body
        rub = 0.36 * exp_env(t, 0.004, 0.028) * rubber_noise[i]

        # 3. Subtle iron flange ring (short, damped metallic overtones)
        iron = (
            0.14 * exp_env(t, 0.002, 0.022) * math.sin(2.0 * math.pi * 1140.0 * t)
            + 0.08 * exp_env(t, 0.002, 0.015) * math.sin(2.0 * math.pi * 1960.0 * t)
        )

        # 4. Tight "seal lock" click at t = 0.042s
        t_c = t - 0.042
        if t_c > 0.0:
            f_seal = 340.0 + 310.0 * math.exp(-t_c / 0.010)
            seal_phase += 2.0 * math.pi * f_seal / SAMPLE_RATE
            seal_click = (
                0.34 * exp_env(t_c, 0.0018, 0.014) * math.sin(seal_phase)
                + 0.30 * exp_env(t_c, 0.0015, 0.012) * click_noise[i]
            )
        else:
            seal_click = 0.0

        buf[i] = thump + rub + iron + seal_click

    buf = Biquad.lowpass(5200.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=2.0, fade_out_ms=18.0)


def synth_cable_burnout() -> list[float]:
    """Sharp electrical pop + short thermal fizzle (~0.55s)."""
    rng = random.Random(40551)
    dur = 0.55
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    snap_noise = Biquad.bandpass(2700.0, q=1.5).process(noise_a)
    sizzle_hi = Biquad.bandpass(3600.0, q=1.1).process(noise_b)
    sizzle_mid = Biquad.bandpass(1650.0, q=1.1).process(noise_b)

    pop_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Sharp electrical pop (0..0.045s)
        f_pop = 62.0 + 210.0 * math.exp(-t / 0.009)
        pop_phase += 2.0 * math.pi * f_pop / SAMPLE_RATE
        pop_body = 0.68 * exp_env(t, 0.0015, 0.016) * math.sin(pop_phase)
        pop_snap = 0.62 * exp_env(t, 0.0010, 0.011) * snap_noise[i]

        # Brief electrical arc buzz (120/240/360 Hz harmonics, decays quickly)
        arc_env = exp_env(t, 0.002, 0.032)
        arc = arc_env * (
            0.16 * math.sin(2.0 * math.pi * 120.0 * t)
            + 0.14 * math.sin(2.0 * math.pi * 240.0 * t)
            + 0.09 * math.sin(2.0 * math.pi * 360.0 * t)
        )

        # 2. Thermal fizzle (cools from brighter hiss to warmer hiss over 0.03..0.52s)
        t_f = t - 0.025
        if t_f > 0.0:
            cool = min(1.0, t_f / 0.45)
            f_env = exp_env(t_f, 0.012, 0.175)
            fizz = f_env * ((1.0 - 0.65 * cool) * 0.42 * sizzle_hi[i] + (0.28 + 0.30 * cool) * sizzle_mid[i])
        else:
            fizz = 0.0

        buf[i] = pop_body + pop_snap + arc + fizz

    # 3. Subtle thermal micro-crackles during the fizzle tail
    crackle_times = [0.072, 0.128, 0.195, 0.268, 0.355]
    for idx_c, ct in enumerate(crackle_times):
        start_i = int(ct * SAMPLE_RATE)
        amp_c = 0.22 * (0.76 ** idx_c)
        freq_c = 1900.0 + 450.0 * ((idx_c * 37) % 5) / 4.0
        for k in range(int(0.014 * SAMPLE_RATE)):
            pos = start_i + k
            if pos >= n:
                break
            kt = k / SAMPLE_RATE
            buf[pos] += amp_c * exp_env(kt, 0.0008, 0.0032) * math.sin(2.0 * math.pi * freq_c * kt)

    buf = Biquad.lowpass(6400.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.5, fade_out_ms=28.0)


SOUNDS: dict[str, Callable[[], list[float]]] = {
    "waterwheel_turn": synth_waterwheel_turn,
    "pump_leak": synth_pump_leak,
    "gasket_seal": synth_gasket_seal,
    "cable_burnout": synth_cable_burnout,
}


# ---------------------------------------------------------------------------
# Encoding & verification
# ---------------------------------------------------------------------------


def write_wav(path: Path, samples: list[float], sr: int = SAMPLE_RATE) -> None:
    pcm = bytearray(len(samples) * 2)
    for i, x in enumerate(samples):
        clamped = max(-1.0, min(1.0, x))
        struct.pack_into("<h", pcm, i * 2, int(round(clamped * 32767.0)))
    with wave.open(str(path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sr)
        wf.writeframes(pcm)


def encode_ogg_vorbis(wav_path: Path, ogg_path: Path, ffmpeg_bin: str) -> None:
    ogg_path.parent.mkdir(parents=True, exist_ok=True)
    cmd = [
        ffmpeg_bin,
        "-y",
        "-v",
        "error",
        "-i",
        str(wav_path),
        "-ac",
        "1",
        "-ar",
        str(SAMPLE_RATE),
        "-c:a",
        "libvorbis",
        "-q:a",
        "4",
        str(ogg_path),
    ]
    subprocess.run(cmd, check=True)


def verify_ogg_header(ogg_path: Path) -> tuple[int, int, int]:
    """Pure-Python Ogg Vorbis identification header check matching OggVorbis.java."""
    data = ogg_path.read_bytes()
    if len(data) < 28 or data[:4] != b"OggS":
        raise ValueError(f"{ogg_path}: missing OggS capture pattern")
    segments = data[26]
    packet = 27 + segments
    if len(data) < packet + 16:
        raise ValueError(f"{ogg_path}: truncated first Ogg page")
    if data[packet] != 0x01 or data[packet + 1 : packet + 7] != b"vorbis":
        raise ValueError(f"{ogg_path}: first packet is not a Vorbis identification header")
    channels = data[packet + 11]
    sample_rate = struct.unpack_from("<I", data, packet + 12)[0]
    samples = 0
    for i in range(len(data) - 27, -1, -1):
        if data[i : i + 4] == b"OggS":
            samples = struct.unpack_from("<Q", data, i + 6)[0]
            break
    if channels != 1:
        raise ValueError(f"{ogg_path}: expected 1 channel (mono), got {channels}")
    if sample_rate != SAMPLE_RATE:
        raise ValueError(f"{ogg_path}: expected {SAMPLE_RATE} Hz, got {sample_rate} Hz")
    if samples <= 0:
        raise ValueError(f"{ogg_path}: invalid granule sample count {samples}")
    return channels, sample_rate, samples


def main() -> int:
    parser = argparse.ArgumentParser(description="Synthesize mono 44.1 kHz OGG Vorbis workshop SFX.")
    parser.add_argument(
        "--out-dir",
        type=Path,
        default=DEFAULT_OUT_DIR,
        help=f"Output directory for .ogg files (default: {DEFAULT_OUT_DIR})",
    )
    parser.add_argument(
        "--only",
        nargs="+",
        choices=sorted(SOUNDS.keys()),
        help="Synthesize only the named sound(s)",
    )
    parser.add_argument(
        "--keep-wav",
        action="store_true",
        help="Also save intermediate .wav files alongside .ogg files for quick inspection",
    )
    parser.add_argument(
        "--list",
        action="store_true",
        help="List available sound recipes and exit",
    )
    args = parser.parse_args()

    if args.list:
        for name, fn in SOUNDS.items():
            doc = (fn.__doc__ or "").strip()
            print(f"{name:20s} {doc}")
        return 0

    ffmpeg_bin = shutil.which("ffmpeg")
    if not ffmpeg_bin:
        print("error: ffmpeg not found in PATH; install ffmpeg to encode OGG Vorbis", file=sys.stderr)
        return 1

    targets = args.only if args.only else list(SOUNDS.keys())
    args.out_dir.mkdir(parents=True, exist_ok=True)

    with tempfile.TemporaryDirectory(prefix="impmat_sfx_") as tmp:
        tmp_dir = Path(tmp)
        for name in targets:
            samples = SOUNDS[name]()
            wav_path = (args.out_dir / f"{name}.wav") if args.keep_wav else (tmp_dir / f"{name}.wav")
            ogg_path = args.out_dir / f"{name}.ogg"
            write_wav(wav_path, samples)
            encode_ogg_vorbis(wav_path, ogg_path, ffmpeg_bin)
            ch, sr, total_samples = verify_ogg_header(ogg_path)
            size_kb = ogg_path.stat().st_size / 1024.0
            print(
                f"ok  {ogg_path}  ({ch}ch, {sr} Hz, {total_samples / sr:.3f}s, {size_kb:.1f} KiB)"
            )

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
