#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 5 (Age 1 Quench Trough & Dilatant Pad).

Strictly locked to tools/art/palette.json.
Zero random RGB noise. Zero #000000. Top-left lighting & hue-shifted outlines.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration5_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    return {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}


def render_grid(grid: list[str], legend: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    assert len(grid) == 16, f"Expected 16 rows, got {len(grid)}"
    img = Image.new("RGBA", (16, 16), TRANSPARENT)
    px = img.load()
    for y, row in enumerate(grid):
        assert len(row) == 16, f"Row {y} has length {len(row)}, expected 16"
        for x, ch in enumerate(row):
            if ch not in legend:
                raise KeyError(f"Unknown legend char '{ch}' at ({x}, {y})")
            px[x, y] = legend[ch]
    return img


# ---------------------------------------------------------------------------
# 1. BLOCK: quench_trough_side.png
# Heavy timber plank trough wall (hevea_bark) bound with riveted cast_iron
# corner straps. Reads cleanly both full 16x16 and cropped to [1,6,15,16].
# ---------------------------------------------------------------------------
def make_quench_trough_side(P: dict) -> Image.Image:
    hb = P["hevea_bark"]
    ci = P["cast_iron"]
    legend = {
        "0": hb[0], "1": hb[1], "2": hb[2], "3": hb[3], "4": hb[4],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3], "e": ci[4],
    }
    grid = [
        "ded4443333322eda",
        "cdc3322322211dca",
        "ceb2232221211eba",
        "cab1222122110aba",
        "ccb0000000000cba",
        "cdc3333222211dca",
        "ded4443333221eda",
        "ceb3223222210eba",
        "cab2222232110aba",
        "ccb0000000000cba",
        "ded3332222211eda",
        "ceb2232212210eba",
        "cab1222122110aba",
        "ccb0000000000cba",
        "dedddedddedddedb",
        "caccbaccbaccbaca",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2. BLOCK: quench_trough_water.png
# Clean deep workshop quenching water surface (fluid_blue ramp with crisp
# top-left ripple highlights). Reads cleanly full 16x16 and cropped [3,3,13,13].
# ---------------------------------------------------------------------------
def make_quench_trough_water(P: dict) -> Image.Image:
    fb = P["fluid_blue"]
    legend = {
        "0": fb[0], "1": fb[1], "2": fb[2], "3": fb[3], "4": fb[4],
    }
    grid = [
        "0000000000000000",
        "0111111111111110",
        "0112222222221110",
        "0122334322222110",
        "0123432222332210",
        "0123222234322210",
        "0122223343222110",
        "0122234322223210",
        "0122232222343210",
        "0122222233432210",
        "0123322343222210",
        "0122332222222110",
        "0112222222321110",
        "0111222222211110",
        "0111111111111100",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: quench_trough_inside.png
# Dark damp timber & iron inner basin floor (hevea_bark dark + cast_iron shadow).
# ---------------------------------------------------------------------------
def make_quench_trough_inside(P: dict) -> Image.Image:
    hb = P["hevea_bark"]
    ci = P["cast_iron"]
    legend = {
        "0": hb[0], "1": hb[1], "2": hb[2],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3],
    }
    grid = [
        "abbbbbbbbbbbbbba",
        "b01111001111000a",
        "b12110112110100a",
        "b01100111100000a",
        "baaaaaaaaaaaaaab",
        "b01121101110100a",
        "b11111001211000a",
        "b01010001100000a",
        "bcccccccccccccba",
        "b01111011110100a",
        "b12101112101000a",
        "b01000111000000a",
        "baaaaaaaaaaaaaab",
        "b01110011100000a",
        "b00100001000000a",
        "aaaaaaaaaaaaaaaa",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: dilatant_pad_soft.png
# Sleek matte vulcanized rubber floor pad with 2x2 recessed non-Newtonian
# cream-cyan (latex_cream + fluid_blue) cellular gel pockets.
# ---------------------------------------------------------------------------
def make_dilatant_pad_soft(P: dict) -> Image.Image:
    rb = P["rubber"]
    lc = P["latex_cream"]
    fb = P["fluid_blue"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4],
        "a": lc[0], "b": lc[1], "c": lc[2], "d": lc[3], "e": lc[4],
        "u": fb[1], "v": fb[2], "w": fb[3],
    }
    grid = [
        "4333333333333331",
        "3222222222222220",
        "3200000220000020",
        "320edcv220edcv20",
        "320dccv220dccv20",
        "320ccbu220ccbu20",
        "320vvu1220vvu120",
        "3222222322222220",
        "3222222212222220",
        "3200000220000020",
        "320edcv220edcv20",
        "320dccv220dccv20",
        "320ccbu220ccbu20",
        "320vvu1220vvu120",
        "3222222222222210",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. BLOCK: dilatant_pad_hard.png
# Same pad on impact: gel pockets locked bright electric-cyan (fluid_blue
# highlight + glass white) showing instant shear-thickening!
# ---------------------------------------------------------------------------
def make_dilatant_pad_hard(P: dict) -> Image.Image:
    rb = P["rubber"]
    fb = P["fluid_blue"]
    gl = P["glass"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4],
        "p": fb[0], "q": fb[1], "r": fb[2], "s": fb[3], "t": fb[4],
        "g": gl[3], "w": gl[4],
    }
    grid = [
        "4433333333333331",
        "4223332222333220",
        "3200000320000020",
        "320wwts320wwts20",
        "320wtts320wtts20",
        "320tssq320tssq20",
        "320srqp320srqp20",
        "3233332433333320",
        "3222222322222220",
        "3200000320000020",
        "320wwts320wwts20",
        "320wtts320wtts20",
        "320tssq320tssq20",
        "320srqp320srqp20",
        "3222222222222210",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/quench_trough_side.png", make_quench_trough_side),
    ("block/quench_trough_water.png", make_quench_trough_water),
    ("block/quench_trough_inside.png", make_quench_trough_inside),
    ("block/dilatant_pad_soft.png", make_dilatant_pad_soft),
    ("block/dilatant_pad_hard.png", make_dilatant_pad_hard),
]

HERO_REFS = [
    ("HERO: waterwheel_plank", "block/waterwheel_plank.png"),
    ("HERO: cast_iron", "block/workshop_cast_iron.png"),
    ("HERO: rubber_gasket_seal", "block/rubber_gasket_seal.png"),
]


def draw_checkerboard(w: int, h: int, cell: int = 8) -> Image.Image:
    bg = Image.new("RGBA", (w, h), (38, 41, 46, 255))
    draw = ImageDraw.Draw(bg)
    for y in range(0, h, cell):
        for x in range(0, w, cell):
            if ((x // cell) + (y // cell)) % 2 == 1:
                draw.rectangle([x, y, x + cell - 1, y + cell - 1], fill=(50, 54, 60, 255))
    return bg


def build_contact_sheet() -> None:
    scale = 4
    tile = 16 * scale  # 64px
    cols = 4
    cell_w = 168
    cell_h = 98
    pad = 16
    header_h = 34

    entries: list[tuple[str, Path, bool]] = []
    for label, rel in HERO_REFS:
        entries.append((label, TEX_DIR / rel, True))
    for rel, _ in GENERATORS:
        label = Path(rel).stem
        entries.append((label, TEX_DIR / rel, False))

    rows = (len(entries) + cols - 1) // cols
    width = pad * 2 + cols * cell_w
    height = pad * 2 + header_h + rows * cell_h

    sheet = Image.new("RGBA", (width, height), (24, 26, 30, 255))
    draw = ImageDraw.Draw(sheet)
    draw.text(
        (pad, pad),
        "Imperfect Materials - Iteration 5 Art Contact Sheet (4x nearest-neighbor)",
        fill=(230, 232, 236, 255),
    )

    for idx, (label, path, is_hero) in enumerate(entries):
        r = idx // cols
        c = idx % cols
        x0 = pad + c * cell_w
        y0 = pad + header_h + r * cell_h
        tx = x0 + (cell_w - tile) // 2
        ty = y0 + 4

        border_col = (215, 165, 90, 255) if is_hero else (75, 82, 92, 255)
        draw.rectangle([tx - 2, ty - 2, tx + tile + 1, ty + tile + 1], outline=border_col, width=1)

        cb = draw_checkerboard(tile, tile, cell=8)
        im = Image.open(path).convert("RGBA").resize((tile, tile), Image.Resampling.NEAREST)
        cb.alpha_composite(im)
        sheet.paste(cb, (tx, ty))

        text_col = (242, 190, 73, 255) if is_hero else (200, 205, 212, 255)
        draw.text((x0 + 6, ty + tile + 6), label[:24], fill=text_col)

    CONTACT_SHEET_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONTACT_SHEET_PATH, "PNG")


def verify_palette_compliance(P: dict) -> None:
    allowed = {TRANSPARENT}
    for ramp in P.values():
        allowed.update(ramp)
    for rel, _ in GENERATORS:
        im = Image.open(TEX_DIR / rel).convert("RGBA")
        assert im.size == (16, 16), f"{rel} has size {im.size}"
        for px in im.getdata():
            if px not in allowed:
                raise AssertionError(f"Non-palette color {px} in {rel}")
            if px == (0, 0, 0, 255):
                raise AssertionError(f"Pure black #000000 found in {rel}")


def main() -> None:
    P = load_palette()
    for rel, fn in GENERATORS:
        out = TEX_DIR / rel
        out.parent.mkdir(parents=True, exist_ok=True)
        img = fn(P)
        img.save(out, "PNG")
    verify_palette_compliance(P)
    build_contact_sheet()
    print(f"Generated {len(GENERATORS)} textures and contact sheet at {CONTACT_SHEET_PATH}")


if __name__ == "__main__":
    main()
