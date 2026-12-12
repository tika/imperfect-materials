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


def synth_crucible_melt() -> list[float]:
    """Low warm molten metal simmer & gentle hearth rumble (~0.90s)."""
    rng = random.Random(50901)
    dur = 0.90
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    # 1. Gentle hearth rumble (layered low-passed warm noise with slow convection breath)
    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    rumble_sub = Biquad.lowpass(115.0, q=0.85).process(noise_a)
    rumble_warm = Biquad.lowpass(240.0, q=0.8).process(noise_a)

    # 2. Viscous molten simmer bands (warm mid-low noise, no watery high fizz)
    simmer_lo = Biquad.bandpass(410.0, q=1.2).process(noise_b)
    simmer_mid = Biquad.bandpass(790.0, q=1.4).process(noise_b)

    # 3. Subtle heated crucible metallic resonance (damped warm modes)
    res_modes = [
        (134.0, 0.14),
        (219.0, 0.09),
        (347.0, 0.05),
    ]
    res_phases = [0.0] * len(res_modes)

    for i in range(n):
        t = i / SAMPLE_RATE
        macro = smooth_env(t, 0.14, 0.60, dur)
        # Slow hearth draft undulation
        breath = 0.80 + 0.20 * math.sin(2.0 * math.pi * 2.4 * t + 0.4 * math.sin(2.0 * math.pi * 1.1 * t))
        # Viscous molten convection simmer flutter
        simmer_mod = 0.68 + 0.22 * math.sin(2.0 * math.pi * 6.8 * t) + 0.10 * math.sin(2.0 * math.pi * 11.3 * t + 1.2)

        hearth = (0.72 * rumble_sub[i] + 0.50 * rumble_warm[i]) * breath
        simmer = (0.34 * simmer_lo[i] + 0.20 * simmer_mid[i]) * simmer_mod

        # Gentle thermal shimmer on the metallic crucible wall resonance
        drift = 1.0 + 0.008 * math.sin(2.0 * math.pi * 3.1 * t)
        metal = 0.0
        for m_idx, (f0, amp) in enumerate(res_modes):
            res_phases[m_idx] += 2.0 * math.pi * (f0 * drift) / SAMPLE_RATE
            metal += amp * math.sin(res_phases[m_idx])
        metal *= 0.85 + 0.15 * math.sin(2.0 * math.pi * 4.7 * t)

        buf[i] = macro * (hearth + simmer + metal)

    # 4. Slow, heavy molten metal bubble swells tucked gently into the simmer
    molten_bubbles = [
        (0.18, 0.095, 145.0, 225.0, 0.11),
        (0.39, 0.110, 128.0, 198.0, 0.13),
        (0.56, 0.088, 165.0, 250.0, 0.09),
        (0.71, 0.080, 138.0, 205.0, 0.07),
    ]
    for start_s, bdur, f0, f1, amp in molten_bubbles:
        add_droplet(buf, start_s, bdur, f0, f1, amp)

    buf = Biquad.lowpass(2200.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=14.0, fade_out_ms=48.0)


def synth_zinc_vaporize() -> list[float]:
    """Sharp, high-pitched pressurized hiss/whoosh of escaping zinc vapor (~0.75s)."""
    rng = random.Random(60751)
    dur = 0.75
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Multi-band white noise for sharp onset + descending pressurized hiss tail
    whoosh_body = Biquad.bandpass(920.0, q=1.1).process(noise_a)
    hiss_mid = Biquad.bandpass(2150.0, q=1.3).process(noise_a)
    hiss_hi = Biquad.bandpass(4200.0, q=1.5).process(noise_b)
    hiss_pierce = Biquad.bandpass(6300.0, q=2.2).process(noise_b)

    # Subtle pressurized nozzle whistle sweeping downward as vapor pressure drops
    whistle_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        u = min(1.0, t / dur)

        # Sharp pressurized burst envelope + smooth descending hiss tail
        burst_env = exp_env(t, 0.004, 0.085)
        tail_env = exp_env(t, 0.006, 0.255)
        flutter = 0.88 + 0.12 * math.sin(2.0 * math.pi * 36.0 * t + 0.5 * math.sin(2.0 * math.pi * 13.0 * t))

        # Spectral descent: bright/sharp high bands dominate early, lower hiss bands carry the tail
        hi_weight = (1.0 - 0.82 * (u ** 0.75))
        mid_weight = 0.42 + 0.58 * (1.0 - u) * (0.4 + 0.6 * u)

        hiss = (
            0.34 * whoosh_body[i] * burst_env
            + 0.44 * hiss_mid[i] * tail_env * mid_weight * flutter
            + 0.56 * hiss_hi[i] * tail_env * (0.25 + 0.75 * hi_weight) * flutter
            + 0.46 * hiss_pierce[i] * exp_env(t, 0.003, 0.165) * hi_weight
        )

        # Descending pressurized vapor whistle (3900 Hz -> 1950 Hz), textured by noise
        f_whistle = 1950.0 + 1950.0 * math.exp(-t / 0.24)
        whistle_phase += 2.0 * math.pi * f_whistle / SAMPLE_RATE
        whistle_env = exp_env(t, 0.005, 0.15)
        whistle = 0.11 * whistle_env * math.sin(whistle_phase) * (0.75 + 0.25 * hiss_hi[i])

        buf[i] = hiss + whistle

    # Clean roll-off above 8.2 kHz: unmistakably sharp & high-pitched without ear fatigue
    buf = Biquad.lowpass(8200.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=2.0, fade_out_ms=34.0)


def synth_lining_crack() -> list[float]:
    """Crisp, brittle ceramic/stone fracture snap + dry crackle tail (~0.55s)."""
    rng = random.Random(70551)
    dur = 0.55
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    snap_mid = Biquad.bandpass(1950.0, q=1.6).process(noise_a)
    snap_hi = Biquad.bandpass(4100.0, q=1.8).process(noise_a)
    snap_air = Biquad.bandpass(6200.0, q=2.0).process(noise_b)
    grit_noise = Biquad.highpass(2100.0, q=0.8).process(noise_b)

    # Stiff, inharmonic ceramic/refractory stone modal frequencies
    ceramic_modes = [
        (860.0, 0.24, 0.024),
        (1530.0, 0.22, 0.018),
        (2470.0, 0.18, 0.013),
        (3680.0, 0.12, 0.009),
    ]

    knock_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Primary brittle fracture snap at t = 0.003s
        t1 = t - 0.003
        if t1 > 0.0:
            f_knock = 145.0 + 175.0 * math.exp(-t1 / 0.008)
            knock_phase += 2.0 * math.pi * f_knock / SAMPLE_RATE
            stone_knock = 0.42 * exp_env(t1, 0.0008, 0.016) * math.sin(knock_phase)

            snap_burst = (
                0.68 * exp_env(t1, 0.0006, 0.011) * snap_mid[i]
                + 0.72 * exp_env(t1, 0.0005, 0.009) * snap_hi[i]
                + 0.45 * exp_env(t1, 0.0005, 0.007) * snap_air[i]
            )

            ring = 0.0
            for freq, amp, tau in ceramic_modes:
                ring += amp * exp_env(t1, 0.0006, tau) * math.sin(2.0 * math.pi * freq * t1)
        else:
            stone_knock = 0.0
            snap_burst = 0.0
            ring = 0.0

        # 2. Secondary fracture propagation split at t = 0.056s
        t2 = t - 0.056
        if t2 > 0.0:
            split2 = (
                0.42 * exp_env(t2, 0.0006, 0.008) * snap_hi[i]
                + 0.30 * exp_env(t2, 0.0007, 0.010) * snap_mid[i]
                + 0.16 * exp_env(t2, 0.0006, 0.012) * math.sin(2.0 * math.pi * 2180.0 * t2)
                + 0.11 * exp_env(t2, 0.0006, 0.009) * math.sin(2.0 * math.pi * 3340.0 * t2)
            )
        else:
            split2 = 0.0

        # 3. Subtle dry refractory dust/grit settling under the crackle tail
        t_grit = t - 0.035
        grit = 0.075 * exp_env(t_grit, 0.015, 0.16) * grit_noise[i] if t_grit > 0.0 else 0.0

        buf[i] = stone_knock + snap_burst + ring + split2 + grit

    # 4. Dry ceramic micro-crackle & spall tail (crisp brittle ticks decaying over 0.09..0.46s)
    crackle_events = [
        (0.092, 0.28, 2850.0, 0.0042),
        (0.118, 0.22, 3720.0, 0.0036),
        (0.156, 0.25, 2240.0, 0.0048),
        (0.189, 0.17, 4290.0, 0.0032),
        (0.234, 0.19, 3110.0, 0.0040),
        (0.278, 0.13, 3950.0, 0.0030),
        (0.326, 0.11, 2680.0, 0.0038),
        (0.382, 0.08, 3540.0, 0.0032),
        (0.445, 0.05, 3180.0, 0.0028),
    ]
    for ct, amp_c, freq_c, tau_c in crackle_events:
        start_i = int(ct * SAMPLE_RATE)
        span = int(0.018 * SAMPLE_RATE)
        for k in range(span):
            pos = start_i + k
            if pos >= n:
                break
            kt = k / SAMPLE_RATE
            env = exp_env(kt, 0.0004, tau_c)
            tone = math.sin(2.0 * math.pi * freq_c * kt) + 0.45 * math.sin(2.0 * math.pi * (freq_c * 1.47) * kt)
            buf[pos] += amp_c * env * (0.55 * tone + 0.65 * snap_hi[pos])

    buf = Biquad.lowpass(7600.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.0, fade_out_ms=26.0)


def synth_piezo_chime() -> list[float]:
    """Crisp piezoelectric quartz crystal harmonic ping (~1760/2637/3520 Hz) with electric spark transient."""
    dur = 0.65
    n = int(dur * SAMPLE_RATE)
    rng = random.Random(8842)
    raw = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Subtle piezoelectric spark transient (bandpassed crisp micro-discharge)
    spark_hi = Biquad.bandpass(5200.0, q=2.6).process(raw)
    spark_air = Biquad.highpass(3400.0, q=0.8).process(raw)

    buf = [0.0] * n
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Subtle electric spark transient at strike onset + tiny secondary snap at 7ms
        spark = (
            0.22 * exp_env(t, 0.0004, 0.0065) * spark_hi[i]
            + 0.09 * exp_env(t, 0.0005, 0.011) * spark_air[i]
        )
        t_snap = t - 0.007
        if t_snap > 0.0:
            spark += 0.10 * exp_env(t_snap, 0.0004, 0.0045) * spark_hi[i]

        # 2. Clean quartz crystal harmonic bell stack (1760 / 2637 / 3520 Hz + warm body & air sparkle)
        body = 0.12 * exp_env(t, 0.0018, 0.090) * math.sin(2.0 * math.pi * 880.0 * t)
        f1 = 0.56 * exp_env(t, 0.0012, 0.210) * math.sin(2.0 * math.pi * 1760.0 * t)
        f2 = (
            0.30 * math.sin(2.0 * math.pi * 2637.0 * t)
            + 0.08 * math.sin(2.0 * math.pi * 2638.6 * t)
        ) * exp_env(t, 0.0010, 0.155)
        f3 = (
            0.20 * math.sin(2.0 * math.pi * 3520.0 * t)
            + 0.05 * math.sin(2.0 * math.pi * 3522.2 * t)
        ) * exp_env(t, 0.0008, 0.115)
        f4 = 0.08 * exp_env(t, 0.0006, 0.055) * math.sin(2.0 * math.pi * 5274.0 * t)

        buf[i] = spark + body + f1 + f2 + f3 + f4

    buf = Biquad.lowpass(9200.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.2, fade_out_ms=28.0)


def synth_quench_sizzle() -> list[float]:
    """Hot-metal-into-water quench sizzle: bright steam-hiss burst + warm boiling bubble tail (~0.85s)."""
    rng = random.Random(90851)
    dur = 0.85
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_c = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Multi-band steam hiss (bright flash-boil -> cooling mid-hiss -> warm boiling churn)
    steam_air = Biquad.bandpass(6400.0, q=1.3).process(noise_a)
    steam_hi = Biquad.bandpass(4100.0, q=1.2).process(noise_a)
    steam_mid = Biquad.bandpass(2100.0, q=1.1).process(noise_b)
    boil_warm = Biquad.bandpass(780.0, q=1.1).process(noise_b)
    plunge_splash = Biquad.bandpass(540.0, q=1.0).process(noise_c)

    plunge_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        u = min(1.0, t / dur)

        # 1. Brief immersion plunge anchor (metal entering water at t=0..0.06s)
        f_plunge = 72.0 + 78.0 * math.exp(-t / 0.018)
        plunge_phase += 2.0 * math.pi * f_plunge / SAMPLE_RATE
        plunge = (
            0.22 * exp_env(t, 0.005, 0.028) * math.sin(plunge_phase)
            + 0.28 * exp_env(t, 0.006, 0.042) * plunge_splash[i]
        )

        # 2. Flash-steam sizzle burst with organic turbulence and cooling spectral sweep
        turb = (
            0.84
            + 0.10 * math.sin(2.0 * math.pi * 19.0 * t + 0.6 * math.sin(2.0 * math.pi * 6.5 * t))
            + 0.06 * math.sin(2.0 * math.pi * 33.0 * t + 1.1)
        )
        burst_env = exp_env(t, 0.005, 0.145)
        sizzle_env = exp_env(t, 0.008, 0.300)
        cool = u ** 0.72

        steam = (
            0.46 * steam_air[i] * burst_env * (1.0 - 0.85 * cool)
            + 0.62 * steam_hi[i] * sizzle_env * (1.0 - 0.68 * cool) * turb
            + 0.54 * steam_mid[i] * sizzle_env * (0.35 + 0.65 * (1.0 - 0.45 * cool)) * turb
        )

        # 3. Warm boiling water churn rising slightly as the vapor jacket collapses
        t_boil = t - 0.045
        if t_boil > 0.0:
            boil_mod = 0.72 + 0.18 * math.sin(2.0 * math.pi * 12.5 * t_boil) + 0.10 * math.sin(2.0 * math.pi * 23.0 * t_boil)
            boil_env = smooth_env(t_boil, 0.065, 0.34, dur - 0.045)
            boil = 0.34 * boil_warm[i] * boil_env * boil_mod
        else:
            boil = 0.0

        buf[i] = plunge + steam + boil

    # 4. Warm boiling bubble tail (vigorous nucleate bubbles settling into gentler pops)
    bubbles = [
        (0.085, 0.042, 340.0, 690.0, 0.14),
        (0.132, 0.036, 460.0, 860.0, 0.13),
        (0.185, 0.048, 290.0, 610.0, 0.16),
        (0.242, 0.040, 410.0, 780.0, 0.15),
        (0.298, 0.046, 320.0, 640.0, 0.14),
        (0.356, 0.052, 265.0, 540.0, 0.15),
        (0.418, 0.044, 385.0, 710.0, 0.13),
        (0.482, 0.056, 250.0, 495.0, 0.13),
        (0.550, 0.048, 330.0, 615.0, 0.11),
        (0.618, 0.058, 235.0, 460.0, 0.10),
        (0.692, 0.054, 295.0, 540.0, 0.075),
        (0.758, 0.050, 220.0, 410.0, 0.050),
    ]
    for start_s, bdur, f0, f1, amp in bubbles:
        add_droplet(buf, start_s, bdur, f0, f1, amp)

    buf = Biquad.lowpass(8400.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=2.0, fade_out_ms=36.0)


def synth_dilatant_absorb() -> list[float]:
    """Deep, damped elastomeric thump + brief crisp shear-thickening lock-up click (~0.40s)."""
    rng = random.Random(91401)
    dur = 0.40
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Filtered noise layers: crisp shear-lock impulse, rubber body, and viscoelastic relaxation
    lock_hi = Biquad.bandpass(2550.0, q=1.9).process(noise_a)
    lock_mid = Biquad.bandpass(1380.0, q=1.7).process(noise_a)
    rubber_lo = Biquad.bandpass(230.0, q=1.1).process(noise_b)
    relax_mid = Biquad.bandpass(420.0, q=1.3).process(noise_b)

    thump_phase = 0.0
    body2_phase = 0.0
    lock_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Brief crisp shear-thickening lock-up click at impact onset (t=0..0.025s)
        f_lock = 390.0 + 560.0 * math.exp(-t / 0.0065)
        lock_phase += 2.0 * math.pi * f_lock / SAMPLE_RATE
        lock_click = (
            0.34 * exp_env(t, 0.0006, 0.0075) * math.sin(lock_phase)
            + 0.48 * exp_env(t, 0.0005, 0.0060) * lock_hi[i]
            + 0.38 * exp_env(t, 0.0007, 0.0085) * lock_mid[i]
        )
        # Tiny secondary shear-jam tick at t=0.011s
        t_jam = t - 0.011
        if t_jam > 0.0:
            lock_click += (
                0.20 * exp_env(t_jam, 0.0005, 0.0055) * lock_hi[i]
                + 0.14 * exp_env(t_jam, 0.0006, 0.0070) * math.sin(2.0 * math.pi * 1680.0 * t_jam)
            )

        # 2. Deep, heavily damped elastomeric thump (138 Hz -> 46 Hz)
        t_thump = t - 0.002
        if t_thump > 0.0:
            f_thump = 46.0 + 92.0 * math.exp(-t_thump / 0.028)
            thump_phase += 2.0 * math.pi * f_thump / SAMPLE_RATE
            thump = 0.82 * exp_env(t_thump, 0.0035, 0.068) * math.sin(thump_phase)

            # Warm damped elastomer overtone (215 Hz -> 86 Hz)
            f_body2 = 86.0 + 129.0 * math.exp(-t_thump / 0.022)
            body2_phase += 2.0 * math.pi * f_body2 / SAMPLE_RATE
            body2 = 0.28 * exp_env(t_thump, 0.003, 0.036) * math.sin(body2_phase)

            # Dense rubber compression friction under load
            comp = 0.40 * exp_env(t_thump, 0.004, 0.044) * rubber_lo[i]
        else:
            thump = 0.0
            body2 = 0.0
            comp = 0.0

        # 3. Subtle viscoelastic relaxation / damped rebound settle (0.05..0.36s)
        t_rel = t - 0.050
        if t_rel > 0.0:
            rel_env = smooth_env(t_rel, 0.045, 0.120, dur - 0.050)
            relax = rel_env * (
                0.095 * relax_mid[i]
                + 0.085 * rubber_lo[i]
                + 0.055 * math.sin(2.0 * math.pi * 58.0 * t_rel)
            )
        else:
            relax = 0.0

        buf[i] = lock_click + thump + body2 + comp + relax

    buf = Biquad.lowpass(5600.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.5, fade_out_ms=26.0)


def synth_gas_capture() -> list[float]:
    """Crisp glass-bottle rubber-stopper pop + brief pressurized SO2 gas fill hiss (~0.50s)."""
    rng = random.Random(92501)
    dur = 0.50
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Rubber-stopper friction/pop transient & pressurized gas fill bands
    stopper_click = Biquad.bandpass(1350.0, q=1.8).process(noise_a)
    gas_cavity = Biquad.bandpass(980.0, q=2.2).process(noise_a)
    gas_mid = Biquad.bandpass(2550.0, q=1.3).process(noise_b)
    gas_hi = Biquad.bandpass(4750.0, q=1.5).process(noise_b)

    # Glass bottle wall modes (short, delicate clink/ring under the stopper pop)
    glass_modes = [
        (1620.0, 0.14, 0.026),
        (2780.0, 0.11, 0.020),
        (3960.0, 0.07, 0.014),
    ]

    pop_phase = 0.0
    cavity_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Crisp rubber-stopper Helmholtz bottle-neck pop (t=0.002..0.065s)
        t_pop = t - 0.002
        if t_pop > 0.0:
            # Upward-chirping hollow bottle-neck pop (285 Hz -> 560 Hz)
            f_pop = 285.0 + 275.0 * (1.0 - math.exp(-t_pop / 0.014))
            pop_phase += 2.0 * math.pi * f_pop / SAMPLE_RATE
            pop_body = 0.72 * exp_env(t_pop, 0.0018, 0.020) * math.sin(pop_phase)
            pop_sub = 0.24 * exp_env(t_pop, 0.0015, 0.012) * math.sin(2.0 * math.pi * 165.0 * t_pop)
            pop_rub = 0.42 * exp_env(t_pop, 0.0012, 0.010) * stopper_click[i]

            glass = 0.0
            for freq, amp, tau in glass_modes:
                glass += amp * exp_env(t_pop, 0.0010, tau) * math.sin(2.0 * math.pi * freq * t_pop)
        else:
            pop_body = 0.0
            pop_sub = 0.0
            pop_rub = 0.0
            glass = 0.0

        # 2. Brief pressurized SO2 gas hiss filling the glass bottle (t=0.032..0.48s)
        t_gas = t - 0.032
        if t_gas > 0.0:
            u = min(1.0, t_gas / (dur - 0.032))
            gas_env = smooth_env(t_gas, 0.022, 0.140, dur - 0.032) * (0.35 + 0.65 * math.exp(-t_gas / 0.22))
            flutter = 0.88 + 0.12 * math.sin(2.0 * math.pi * 29.0 * t_gas + 0.4 * math.sin(2.0 * math.pi * 9.0 * t_gas))

            # Subtle rising bottle-fill resonance as chamber pressurizes (540 Hz -> 820 Hz)
            f_cav = 540.0 + 280.0 * (u ** 0.75)
            cavity_phase += 2.0 * math.pi * f_cav / SAMPLE_RATE
            cav_tone = 0.065 * gas_env * math.sin(cavity_phase) * (0.7 + 0.3 * gas_cavity[i])

            # Spectral shift: airy high hiss early, slightly warmer pressurized hiss as bottle fills
            hi_w = 1.0 - 0.55 * u
            hiss = gas_env * flutter * (
                0.28 * gas_cavity[i] * (0.6 + 0.4 * u)
                + 0.48 * gas_mid[i]
                + 0.40 * gas_hi[i] * hi_w
            )
            gas = hiss + cav_tone
        else:
            gas = 0.0

        buf[i] = pop_body + pop_sub + pop_rub + glass + gas

    buf = Biquad.lowpass(7400.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.5, fade_out_ms=24.0)


def synth_acid_bubble() -> list[float]:
    """Vigorous chemical effervescence / acid bubbling into water (~0.70s)."""
    rng = random.Random(93701)
    dur = 0.70
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_c = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Warm liquid churn + sparkling chemical effervescence fizz bed
    churn_lo = Biquad.bandpass(620.0, q=1.1).process(noise_a)
    fizz_mid = Biquad.bandpass(1680.0, q=1.2).process(noise_a)
    fizz_hi = Biquad.bandpass(3650.0, q=1.3).process(noise_b)
    fizz_sparkle = Biquad.bandpass(5900.0, q=1.6).process(noise_c)

    for i in range(n):
        t = i / SAMPLE_RATE
        macro = smooth_env(t, 0.032, 0.40, dur)
        # Lively organic effervescence shimmer
        shimmer = (
            0.78
            + 0.13 * math.sin(2.0 * math.pi * 17.5 * t + 0.5 * math.sin(2.0 * math.pi * 5.2 * t))
            + 0.09 * math.sin(2.0 * math.pi * 31.0 * t + 1.4)
        )
        churn_mod = 0.76 + 0.24 * math.sin(2.0 * math.pi * 11.0 * t + 0.7)

        bed = macro * (
            0.30 * churn_lo[i] * churn_mod
            + 0.36 * fizz_mid[i] * shimmer
            + 0.34 * fizz_hi[i] * shimmer
            + 0.22 * fizz_sparkle[i] * (0.85 + 0.15 * math.sin(2.0 * math.pi * 43.0 * t))
        )
        buf[i] = bed

    # Rapid multi-frequency bubble pops (vigorous cluster of medium + fine acid bubbles)
    bubbles = [
        (0.018, 0.034, 480.0, 920.0, 0.20),
        (0.042, 0.028, 780.0, 1460.0, 0.18),
        (0.068, 0.042, 310.0, 660.0, 0.24),
        (0.095, 0.026, 940.0, 1720.0, 0.16),
        (0.118, 0.036, 420.0, 840.0, 0.22),
        (0.145, 0.030, 680.0, 1310.0, 0.19),
        (0.172, 0.044, 275.0, 590.0, 0.25),
        (0.198, 0.024, 1080.0, 1920.0, 0.15),
        (0.222, 0.034, 520.0, 990.0, 0.22),
        (0.250, 0.028, 840.0, 1540.0, 0.18),
        (0.278, 0.040, 340.0, 710.0, 0.23),
        (0.306, 0.025, 990.0, 1780.0, 0.15),
        (0.332, 0.036, 460.0, 890.0, 0.20),
        (0.364, 0.030, 720.0, 1360.0, 0.17),
        (0.394, 0.042, 295.0, 620.0, 0.20),
        (0.425, 0.026, 910.0, 1650.0, 0.14),
        (0.458, 0.034, 495.0, 940.0, 0.17),
        (0.492, 0.028, 760.0, 1410.0, 0.14),
        (0.528, 0.038, 350.0, 700.0, 0.14),
        (0.566, 0.028, 670.0, 1240.0, 0.11),
        (0.605, 0.034, 410.0, 780.0, 0.085),
    ]
    for start_s, bdur, f0, f1, amp in bubbles:
        add_droplet(buf, start_s, bdur, f0, f1, amp)

    # Crisp micro-burst surface fizz ticks synchronized with vigorous effervescence
    tick_times = [0.055, 0.132, 0.210, 0.292, 0.378, 0.472, 0.550]
    for idx_t, tt in enumerate(tick_times):
        start_i = int(tt * SAMPLE_RATE)
        amp_t = 0.16 * (0.88 ** idx_t)
        span = int(0.012 * SAMPLE_RATE)
        for k in range(span):
            pos = start_i + k
            if pos >= n:
                break
            kt = k / SAMPLE_RATE
            buf[pos] += amp_t * exp_env(kt, 0.0005, 0.0028) * fizz_sparkle[pos]

    buf = Biquad.lowpass(7800.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=3.0, fade_out_ms=30.0)


def synth_hydrogen_pop() -> list[float]:
    """Classic chemistry-lab hydrogen bark/pop-whoosh ignition transient (~0.45s)."""
    rng = random.Random(94451)
    dur = 0.45
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Ignition snap + bright brief flame whoosh bands
    snap_hi = Biquad.bandpass(2800.0, q=1.4).process(noise_a)
    flame_lo = Biquad.bandpass(540.0, q=1.1).process(noise_a)
    flame_mid = Biquad.bandpass(1580.0, q=1.2).process(noise_b)
    flame_hi = Biquad.bandpass(3600.0, q=1.3).process(noise_b)
    flame_air = Biquad.bandpass(5600.0, q=1.6).process(noise_b)

    bark_phase = 0.0
    bark2_phase = 0.0
    thump_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE

        # 1. Tight sharp low-mid hydrogen "bark" / pop ignition transient (0..0.085s)
        # Characteristic rapid downward tube-combustion pitch drop (280 Hz -> 98 Hz)
        f_bark = 98.0 + 182.0 * math.exp(-t / 0.022)
        bark_phase += 2.0 * math.pi * f_bark / SAMPLE_RATE
        f_bark2 = 210.0 + 360.0 * math.exp(-t / 0.016)
        bark2_phase += 2.0 * math.pi * f_bark2 / SAMPLE_RATE

        # Slightly asymmetric resonant bark waveform for hollow lab-ignition punch
        bark_env = exp_env(t, 0.0012, 0.028)
        bark = bark_env * (
            0.78 * math.sin(bark_phase)
            + 0.34 * math.sin(bark2_phase)
            + 0.16 * math.sin(3.0 * bark_phase)
        )

        # Tight chest-thump anchor (88 Hz -> 48 Hz)
        f_thump = 48.0 + 40.0 * math.exp(-t / 0.026)
        thump_phase += 2.0 * math.pi * f_thump / SAMPLE_RATE
        thump = 0.38 * exp_env(t, 0.0018, 0.036) * math.sin(thump_phase)

        # Crisp ignition front crack/snap
        snap = 0.56 * exp_env(t, 0.0007, 0.010) * snap_hi[i]

        # 2. Bright brief flame whoosh (flares right behind the bark, cools cleanly)
        t_w = t - 0.009
        if t_w > 0.0:
            u = min(1.0, t_w / (dur - 0.009))
            cool = u ** 0.65
            whoosh_env = exp_env(t_w, 0.009, 0.105)
            flare_env = exp_env(t_w, 0.006, 0.068)
            turb = 0.86 + 0.14 * math.sin(2.0 * math.pi * 24.0 * t_w + 0.5 * math.sin(2.0 * math.pi * 8.0 * t_w))

            whoosh = turb * (
                0.42 * flame_lo[i] * whoosh_env * (0.65 + 0.35 * cool)
                + 0.52 * flame_mid[i] * whoosh_env * (1.0 - 0.40 * cool)
                + 0.46 * flame_hi[i] * flare_env * (1.0 - 0.72 * cool)
                + 0.28 * flame_air[i] * flare_env * (1.0 - 0.85 * cool)
            )
        else:
            whoosh = 0.0

        buf[i] = bark + thump + snap + whoosh

    buf = Biquad.lowpass(7800.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=1.0, fade_out_ms=26.0)


def synth_jar_pour() -> list[float]:
    """Resonant ceramic-vessel glug & liquid pour: rising hollow cavity glugs + soft splash tail (~0.55s)."""
    rng = random.Random(95551)
    dur = 0.55
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Liquid pour stream & soft ceramic-rim splash bands
    pour_lo = Biquad.bandpass(540.0, q=1.2).process(noise_a)
    pour_mid = Biquad.bandpass(1380.0, q=1.3).process(noise_a)
    pour_air = Biquad.bandpass(2950.0, q=1.4).process(noise_b)
    ceramic_air = Biquad.bandpass(920.0, q=2.4).process(noise_b)

    # 1. Continuous liquid pour bed + soft splash bloom in the tail
    cav_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        u = min(1.0, t / dur)

        # Pour envelope swells gently through the glugs, then tapers softly through the splash tail
        pour_env = smooth_env(t, 0.030, 0.34, dur)
        # Rhythmic glug pulsing on the liquid stream (~9.5 Hz early, smoothing out toward splash tail)
        glug_pulse = 0.72 + 0.28 * (1.0 - 0.65 * u) * math.sin(2.0 * math.pi * 9.4 * t - 0.4)

        # Soft splash tail bloom around 0.27..0.52s as the poured liquid lands and settles
        t_sp = t - 0.25
        splash_env = smooth_env(t_sp, 0.055, 0.115, dur - 0.25) if t_sp > 0.0 else 0.0

        stream = pour_env * glug_pulse * (
            0.34 * pour_lo[i]
            + 0.26 * pour_mid[i]
            + 0.12 * pour_air[i]
            + 0.22 * ceramic_air[i]
        )
        splash = splash_env * (
            0.28 * pour_lo[i]
            + 0.32 * pour_mid[i]
            + 0.18 * pour_air[i]
        )

        # Subtle rising hollow ceramic cavity air-column hum (230 Hz -> 430 Hz)
        f_cav = 230.0 + 200.0 * (u ** 1.15)
        cav_phase += 2.0 * math.pi * f_cav / SAMPLE_RATE
        cavity_hum = 0.085 * pour_env * math.sin(cav_phase) * (0.75 + 0.25 * ceramic_air[i])

        buf[i] = stream + splash + cavity_hum

    # 2. Rising hollow ceramic cavity glugs (4 distinct resonant air-bubble gulps + stoneware wall modes)
    glugs = [
        # (start_s, dur_s, f_start, f_end, amp)
        (0.028, 0.105, 195.0, 315.0, 0.56),
        (0.132, 0.102, 238.0, 385.0, 0.60),
        (0.236, 0.098, 288.0, 465.0, 0.54),
        (0.338, 0.090, 342.0, 540.0, 0.40),
    ]
    for start_s, gdur, f0, f1, amp in glugs:
        start_i = int(start_s * SAMPLE_RATE)
        gn = int(gdur * SAMPLE_RATE)
        p1 = 0.0
        p2 = 0.0
        for k in range(gn):
            idx = start_i + k
            if idx >= n:
                break
            u = k / max(1, gn - 1)
            kt = k / SAMPLE_RATE
            # Smooth upward Helmholtz glug chirp with gentle rounded onset and resonant decay
            freq = f0 + (f1 - f0) * (u ** 1.25)
            p1 += 2.0 * math.pi * freq / SAMPLE_RATE
            p2 += 2.0 * math.pi * (freq * 1.84) / SAMPLE_RATE
            env = math.sin(math.pi * min(1.0, u / 0.22)) if u < 0.22 else math.exp(-(u - 0.22) * 3.8)
            hollow = math.sin(p1) + 0.24 * math.sin(p2)
            # Warm stoneware/ceramic vessel wall knock overtones excited softly by each glug
            ceramic_wall = (
                0.14 * exp_env(kt, 0.004, 0.024) * math.sin(2.0 * math.pi * 620.0 * kt)
                + 0.09 * exp_env(kt, 0.003, 0.018) * math.sin(2.0 * math.pi * 1140.0 * kt)
                + 0.04 * exp_env(kt, 0.002, 0.012) * math.sin(2.0 * math.pi * 1860.0 * kt)
            )
            buf[idx] += amp * (env * hollow + ceramic_wall)

    # 3. Soft liquid splash droplets tucked gently into the settling tail
    droplets = [
        (0.285, 0.044, 420.0, 760.0, 0.095),
        (0.355, 0.040, 510.0, 890.0, 0.085),
        (0.415, 0.038, 460.0, 810.0, 0.070),
        (0.468, 0.034, 560.0, 950.0, 0.050),
    ]
    for start_s, ddur, f0, f1, amp in droplets:
        add_droplet(buf, start_s, ddur, f0, f1, amp)

    buf = Biquad.lowpass(5800.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=3.0, fade_out_ms=26.0)


def synth_vent_hiss() -> list[float]:
    """Low volcanic steam fumarole puff & sulfur vent hiss: warm subterranean rumble + soft filtered steam rush (~0.70s)."""
    rng = random.Random(96701)
    dur = 0.70
    n = int(dur * SAMPLE_RATE)
    buf = [0.0] * n

    noise_a = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_b = [rng.uniform(-1.0, 1.0) for _ in range(n)]
    noise_c = [rng.uniform(-1.0, 1.0) for _ in range(n)]

    # Subterranean volcanic rumble + warm fumarole puff + soft filtered steam rush
    rumble_sub = Biquad.lowpass(105.0, q=0.85).process(noise_a)
    rumble_lo = Biquad.lowpass(230.0, q=0.80).process(noise_a)
    puff_body = Biquad.bandpass(420.0, q=1.0).process(noise_b)
    puff_mid = Biquad.bandpass(960.0, q=1.1).process(noise_b)
    steam_mid = Biquad.bandpass(1750.0, q=1.1).process(noise_c)
    steam_hi = Biquad.bandpass(3200.0, q=1.3).process(noise_c)

    flue_phase = 0.0
    sub_phase = 0.0
    for i in range(n):
        t = i / SAMPLE_RATE
        u = min(1.0, t / dur)

        # 1. Warm subterranean fumarole rumble (smooth rocky breath underneath the puff)
        rumble_env = smooth_env(t, 0.065, 0.40, dur)
        surge = (
            0.80
            + 0.13 * math.sin(2.0 * math.pi * 3.2 * t + 0.5 * math.sin(2.0 * math.pi * 1.4 * t))
            + 0.07 * math.sin(2.0 * math.pi * 7.8 * t + 0.9)
        )
        # Subtle deep basalt cavity resonance (~64 Hz drifting gently)
        f_sub = 64.0 - 8.0 * u + 2.5 * math.sin(2.0 * math.pi * 2.1 * t)
        sub_phase += 2.0 * math.pi * f_sub / SAMPLE_RATE
        rock_body = 0.11 * rumble_env * math.sin(sub_phase) * surge

        rumble = rumble_env * surge * (0.76 * rumble_sub[i] + 0.54 * rumble_lo[i]) + rock_body

        # 2. Fumarole puff onset & soft filtered sulfur steam rush
        puff_env = smooth_env(t, 0.036, 0.24, dur) * (0.38 + 0.62 * math.exp(-t / 0.30))
        steam_env = smooth_env(t - 0.014, 0.048, 0.32, dur - 0.014) if t > 0.014 else 0.0
        turb = (
            0.84
            + 0.10 * math.sin(2.0 * math.pi * 14.5 * t + 0.6 * math.sin(2.0 * math.pi * 4.8 * t))
            + 0.06 * math.sin(2.0 * math.pi * 26.0 * t + 1.3)
        )

        # Spectral relaxation: soft steam brightness peaks early-mid, settles into warm low-mid vent breath
        hi_decay = 1.0 - 0.62 * (u ** 0.85)
        puff = puff_env * turb * (
            0.46 * puff_body[i]
            + 0.36 * puff_mid[i]
        )
        steam = steam_env * turb * (
            0.44 * steam_mid[i] * (0.45 + 0.55 * hi_decay)
            + 0.30 * steam_hi[i] * hi_decay
        )

        # Subtle descending vent-flue air draft resonance (280 Hz -> 175 Hz), noise-textured
        f_flue = 175.0 + 105.0 * math.exp(-t / 0.26)
        flue_phase += 2.0 * math.pi * f_flue / SAMPLE_RATE
        flue = 0.055 * puff_env * math.sin(flue_phase) * (0.65 + 0.35 * puff_body[i])

        buf[i] = rumble + puff + steam + flue

    # Warm roll-off above 4.8 kHz: soft sulfur steam rush without harsh metallic sizzle
    buf = Biquad.lowpass(4800.0, q=0.7071).process(buf)
    return finalize(buf, fade_in_ms=10.0, fade_out_ms=40.0)


SOUNDS: dict[str, Callable[[], list[float]]] = {
    "waterwheel_turn": synth_waterwheel_turn,
    "pump_leak": synth_pump_leak,
    "gasket_seal": synth_gasket_seal,
    "cable_burnout": synth_cable_burnout,
    "crucible_melt": synth_crucible_melt,
    "zinc_vaporize": synth_zinc_vaporize,
    "lining_crack": synth_lining_crack,
    "piezo_chime": synth_piezo_chime,
    "quench_sizzle": synth_quench_sizzle,
    "dilatant_absorb": synth_dilatant_absorb,
    "gas_capture": synth_gas_capture,
    "acid_bubble": synth_acid_bubble,
    "hydrogen_pop": synth_hydrogen_pop,
    "jar_pour": synth_jar_pour,
    "vent_hiss": synth_vent_hiss,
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
