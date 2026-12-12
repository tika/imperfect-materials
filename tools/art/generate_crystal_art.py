#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Lab-Grown Piezoelectric Quartz Crystal (crystal_seed & piezo_crystal).

Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted ramps
strictly sourced from tools/art/palette.json.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "crystal_contact_sheet.png"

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
# 1. ITEM: crystal_seed.png
# Tiny faceted translucent quartz-white & pale-cyan crystal seed shard
# ---------------------------------------------------------------------------
def make_item_crystal_seed(P: dict) -> Image.Image:
    """Tiny faceted quartz-white & pale-cyan crystal seed shard with cool slate outline."""
    g = P["glass"]
    b = P["fluid_blue"]
    legend = {
        ".": TRANSPARENT,
        "0": g[0],  # #526470 crisp cool slate outline
        "1": g[1],  # #738996 shaded lower-right facet
        "2": g[2],  # #96aeb8 mid quartz facet
        "3": g[3],  # #bdd2d9 light quartz facet
        "4": g[4],  # #e3f0f2 bright top-left specular edge
        "b": b[3],  # #58acd9 pale-cyan core depth
        "c": b[4],  # #9adcf2 pale-cyan translucent core highlight
    }
    grid = [
        "................",
        "................",
        "...........0....",
        ".........0040...",
        "........04430...",
        ".......043c320..",
        "......043cc320..",
        ".....043ccb210..",
        "....043ccb210...",
        "....033cb210....",
        "...032cb210.....",
        "...0222110......",
        "....01100.......",
        ".....00.........",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# Shared 16x16 faceted crystalline quartz geometry for idle & active states.
# Angular hexagonal-prism facets + diagonal cleavage planes + luminous central core.
PIEZO_FACET_GRID = [
    "3444321001234432",
    "4433221012344321",
    "4332211012443321",
    "3322110124433221",
    "32211012443c3210",
    "2211012343cc3210",
    "211012343ccb2110",
    "11012343ccb22101",
    "10123443ccb21101",
    "0123433ccb211012",
    "123433ccb2110122",
    "23433ccb21101232",
    "2333ccb211012321",
    "22322b2110122211",
    "1222111101221110",
    "0111100011110000",
]


# ---------------------------------------------------------------------------
# 2. BLOCK: piezo_crystal_idle.png
# Faceted crystalline quartz cluster (glass ramp + subtle pale-cyan core)
# ---------------------------------------------------------------------------
def make_block_piezo_crystal_idle(P: dict) -> Image.Image:
    """Faceted quartz cluster texture with crisp diagonal facets and subtle pale-cyan core."""
    g = P["glass"]
    b = P["fluid_blue"]
    legend = {
        "0": g[0],  # #526470 crisp facet crease / bevel
        "1": g[1],  # #738996 shadow facet
        "2": g[2],  # #96aeb8 mid quartz facet
        "3": g[3],  # #bdd2d9 light quartz facet
        "4": g[4],  # #e3f0f2 bright top-left specular facet
        "b": b[3],  # #58acd9 subtle pale-cyan core
        "c": b[4],  # #9adcf2 luminous pale-cyan core highlight
    }
    return render_grid(PIEZO_FACET_GRID, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: piezo_crystal_active.png
# Energized glowing electric-cyan quartz crystal (fluid_blue bright + #e3f0f2 core)
# ---------------------------------------------------------------------------
def make_block_piezo_crystal_active(P: dict) -> Image.Image:
    """Energized glowing electric-cyan quartz crystal with #e3f0f2 specular core."""
    g = P["glass"]
    b = P["fluid_blue"]
    legend = {
        "0": b[0],  # #183654 deep electric-blue crease
        "1": b[1],  # #235580 dark electric facet
        "2": b[2],  # #347eb0 mid electric-cyan facet
        "3": b[3],  # #58acd9 bright electric-cyan facet
        "4": b[4],  # #9adcf2 glowing cyan ridge
        "b": b[4],  # #9adcf2 energized inner halo
        "c": g[4],  # #e3f0f2 hot white-cyan specular core
    }
    return render_grid(PIEZO_FACET_GRID, legend)


GENERATORS = [
    ("item/crystal_seed.png", make_item_crystal_seed),
    ("block/piezo_crystal_idle.png", make_block_piezo_crystal_idle),
    ("block/piezo_crystal_active.png", make_block_piezo_crystal_active),
]

HERO_REFS = [
    ("HERO: cast_iron", "block/workshop_cast_iron.png"),
    ("HERO: assay_rim", "block/assay_rim.png"),
    ("HERO: lamp_glass_off", "block/lamp_glass_off.png"),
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
    cols = 3
    cell_w = 172
    cell_h = 104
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
        "Imperfect Materials - Piezoelectric Quartz Crystal Contact Sheet (4x nearest-neighbor)",
        fill=(230, 232, 236, 255),
    )

    for idx, (label, path, is_hero) in enumerate(entries):
        r = idx // cols
        c = idx % cols
        x0 = pad + c * cell_w
        y0 = pad + header_h + r * cell_h
        tx = x0 + (cell_w - tile) // 2
        ty = y0 + 4

        border_col = (215, 165, 90, 255) if is_hero else (88, 172, 217, 255)
        draw.rectangle([tx - 2, ty - 2, tx + tile + 1, ty + tile + 1], outline=border_col, width=1)

        cb = draw_checkerboard(tile, tile, cell=8)
        im = Image.open(path).convert("RGBA").resize((tile, tile), Image.Resampling.NEAREST)
        cb.alpha_composite(im)
        sheet.paste(cb, (tx, ty))

        text_col = (242, 190, 73, 255) if is_hero else (200, 224, 236, 255)
        draw.text((x0 + 8, ty + tile + 8), label[:24], fill=text_col)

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
