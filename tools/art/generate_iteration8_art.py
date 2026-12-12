#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 8 — Industrial Tanks & Fluid Logistics.

Locked strictly to tools/art/palette.json.
Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted outlines.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration8_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str, alpha: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, alpha)


def with_alpha(col: tuple[int, int, int, int], alpha: int) -> tuple[int, int, int, int]:
    return (col[0], col[1], col[2], alpha)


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
# 1. BLOCK: fluid_tank_frame.png
# Riveted cast_iron outer 2px corner-frame (x/y in 0..1, 14..15) with clear
# glass viewing window (x/y in 2..13) featuring crisp top-left specular glints.
# ---------------------------------------------------------------------------
def make_fluid_tank_frame(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,               # crystal-clear interior glass
        "0": ci[0],                     # #262b2e iron shadow / outline
        "1": ci[1],                     # #33383a iron dark
        "2": ci[2],                     # #3b4142 iron mid
        "3": ci[3],                     # #4e5556 iron light bevel
        "4": ci[4],                     # #687071 iron highlight / rivet cap
        "a": with_alpha(gl[0], 175),    # #526470 dark glass edge bevel
        "b": with_alpha(gl[1], 165),    # #738996 mid-dark glass bevel
        "c": with_alpha(gl[2], 150),    # #96aeb8 mid glass rim
        "d": with_alpha(gl[3], 175),    # #bdd2d9 light glass sheen
        "e": with_alpha(gl[4], 220),    # #e3f0f2 crisp top-left glass glint
    }
    grid = [
        "3333333333333321",  # 0: top iron cap highlight bevel
        "3422242222422240",  # 1: top iron cap w/ rivets
        "32ddccbbbbbbba10",  # 2: glass top bevel
        "32de........ba10",  # 3: glass interior + upper-left glint
        "32c.e.......ba10",  # 4: glass interior + glint
        "42c..d......ba40",  # 5: side strut mid rivet
        "32b.........ba10",  # 6: clear glass
        "32b.........ba10",  # 7: clear glass
        "32b.........ba10",  # 8: clear glass
        "32b.........ba10",  # 9: clear glass
        "42b.......d.ba40",  # 10: side strut lower rivet + subtle glint
        "32b........eba10",  # 11: subtle lower-right reflection
        "32a........bba10",  # 12: glass interior
        "32aaaaaaaaaaaa10",  # 13: glass bottom recessed shadow bevel
        "2411141111411140",  # 14: bottom iron base w/ rivets
        "1000000000000000",  # 15: bottom iron base grounded shadow
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2. BLOCK: fluid_tank_water.png
# Vibrant translucent fluid_blue water column texture with clean vertical
# cylindrical highlights and a crisp bright meniscus rim along the top.
# ---------------------------------------------------------------------------
def make_fluid_tank_water(P: dict) -> Image.Image:
    fb = P["fluid_blue"]
    legend = {
        "0": with_alpha(fb[0], 235),  # #183654 deep water shadow
        "1": with_alpha(fb[1], 228),  # #235580 dark water body
        "2": with_alpha(fb[2], 220),  # #347eb0 vibrant mid water
        "3": with_alpha(fb[3], 225),  # #58acd9 bright vertical highlight
        "4": with_alpha(fb[4], 240),  # #9adcf2 crisp meniscus / specular streak
    }
    grid = [
        "3444333333322221",
        "2344332222332211",
        "2343322222232110",
        "2343222222222110",
        "2343322222232110",
        "2344332222332210",
        "2343322222232110",
        "2343222222222110",
        "2343322222232110",
        "2344332222332210",
        "1233222222222110",
        "1233222222221100",
        "1233222111221100",
        "1232211111111000",
        "0122111111110000",
        "0011110000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: fluid_pipe_brass.png
# Smooth continuous cylindrical-shaded bronze_brass pipe texture.
# Exact 4-row repeating cross-section sheen matching copper_cable grammar —
# zero vertical ribs, seamless along any arm length.
# ---------------------------------------------------------------------------
def make_fluid_pipe_brass(P: dict) -> Image.Image:
    br = P["bronze_brass"]
    legend = {
        "0": br[0],  # #5a3428 deep cylindrical underside shadow
        "1": br[1],  # #806134 dark brass lower curve
        "2": br[2],  # #ac6f4e mid brass body
        "3": br[3],  # #cf885e bright sunlit brass upper curve
        "4": br[4],  # #e3bd6e crisp top cylindrical specular sheen
    }
    band = [
        "4444444444444444",  # row 0: top specular highlight
        "3333333333333333",  # row 1: sunlit brass upper-mid
        "2222222222222222",  # row 2: rich mid-brass
        "1111111111111111",  # row 3: shaded underside
    ]
    grid = band * 4
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 4-6. BLOCK: gas_tank_body.png, gas_tank_so2.png, gas_tank_h2.png
# Heavy industrial cast_iron steel cylinder wall (UV [3..13, 3..16] on body)
# with horizontal riveted steel bands, analog brass pressure gauge dial,
# and a vertical gas sight-glass indicator strip (empty / SO2 yellow / H2 cyan).
# ---------------------------------------------------------------------------
def _make_gas_tank(P: dict, mode: str) -> Image.Image:
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    lc = P["latex_cream"]
    rb = P["rubber"]
    gl = P["glass"]
    am = P["energy_amber"]
    fb = P["fluid_blue"]
    em = P["ember"]

    legend = {
        "0": ci[0],  # #262b2e iron shadow
        "1": ci[1],  # #33383a iron dark
        "2": ci[2],  # #3b4142 iron mid
        "3": ci[3],  # #4e5556 iron light
        "4": ci[4],  # #687071 iron highlight / rivet
        "b": br[1],  # #806134 brass dark bezel
        "B": br[3],  # #cf885e brass light bezel
        "G": br[4],  # #e3bd6e brass bezel highlight
        "w": lc[2],  # #dbd2be gauge dial shaded face
        "W": lc[4],  # #fbf8ef gauge dial bright face
        "n": rb[0],  # #171a21 gauge needle / empty recess
        "r": em[2],  # #d44d1e pressurized gauge red needle
        "x": rb[1],  # #222730 empty sight-glass dark interior
        "g": gl[1],  # #738996 sight-glass frame edge
    }

    if mode == "empty":
        legend["s"] = rb[1]  # dark empty sight glass
        legend["S"] = gl[0]  # faint glass reflection
        legend["H"] = gl[1]  # faint glass highlight
        needle_row_top = "WW"
        needle_row_bot = "nw"
    elif mode == "so2":
        legend["s"] = am[2]  # #d98d26 rich yellow-amber SO2
        legend["S"] = am[3]  # #f2be49 glowing yellow SO2
        legend["H"] = am[4]  # #fff099 bright SO2 highlight
        needle_row_top = "Wr"
        needle_row_bot = "Ww"
    elif mode == "h2":
        legend["s"] = fb[2]  # #347eb0 rich cyan H2
        legend["S"] = fb[3]  # #58acd9 glowing cyan H2
        legend["H"] = fb[4]  # #9adcf2 bright H2 highlight
        needle_row_top = "Wr"
        needle_row_bot = "Ww"
    else:
        raise ValueError(f"Unknown gas tank mode: {mode}")

    # Body UV maps x in 3..12 (width 10), y in 3..15 (height 13).
    # Rows 0..2 provide clean cast_iron margin for top/collar transitions.
    grid = [
        "1234433222221110",  # 0: margin
        "1234332222111100",  # 1: margin
        "0122221111110000",  # 2: margin shadow
        "1234433222211100",  # 3: cylinder top shoulder (v=3)
        "2343433224221400",  # 4: upper riveted steel band (v=4)
        "0122221111110000",  # 5: band underside shadow (v=5)
        "123443GBBb211100",  # 6: analog brass pressure gauge top bezel (v=6)
        f"123443B{needle_row_top}b211100",  # 7: gauge dial upper w/ needle (v=7)
        f"123433B{needle_row_bot}b211100",  # 8: gauge dial lower w/ needle (v=8)
        "123433bbbb211100",  # 9: gauge bottom bezel (v=9)
        "123433gHSg211100",  # 10: sight-glass indicator top (v=10)
        "123433gHSg211100",  # 11: sight-glass indicator mid (v=11)
        "123332gSsg211100",  # 12: sight-glass indicator bottom (v=12)
        "2343433224221400",  # 13: lower riveted steel band (v=13)
        "0122221111110000",  # 14: lower band shadow (v=14)
        "0011110000000000",  # 15: grounded base shadow (v=15)
    ]
    return render_grid(grid, legend)


def make_gas_tank_body(P: dict) -> Image.Image:
    return _make_gas_tank(P, "empty")


def make_gas_tank_so2(P: dict) -> Image.Image:
    return _make_gas_tank(P, "so2")


def make_gas_tank_h2(P: dict) -> Image.Image:
    return _make_gas_tank(P, "h2")


GENERATORS = [
    ("block/fluid_tank_frame.png", make_fluid_tank_frame),
    ("block/fluid_tank_water.png", make_fluid_tank_water),
    ("block/fluid_pipe_brass.png", make_fluid_pipe_brass),
    ("block/gas_tank_body.png", make_gas_tank_body),
    ("block/gas_tank_so2.png", make_gas_tank_so2),
    ("block/gas_tank_h2.png", make_gas_tank_h2),
]

HERO_REFS = [
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: port_fluid", "block/port_fluid.png"),
    ("REF: cable_cool", "block/cable_cool.png"),
    ("REF: brass_ingot", "item/brass_ingot.png"),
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
    cell_w = 172
    cell_h = 98
    pad = 16
    header_h = 32

    entries: list[tuple[str, Path, bool]] = []
    for label, rel in HERO_REFS:
        entries.append((label, TEX_DIR / rel, True))
    for rel, _ in GENERATORS:
        entries.append((Path(rel).stem, TEX_DIR / rel, False))

    rows = (len(entries) + cols - 1) // cols
    width = pad * 2 + cols * cell_w
    height = pad * 2 + header_h + rows * cell_h

    sheet = Image.new("RGBA", (width, height), (24, 26, 30, 255))
    draw = ImageDraw.Draw(sheet)
    draw.text(
        (pad, pad),
        "Imperfect Materials - Iteration 8 Industrial Tanks & Fluid Logistics (4x nearest-neighbor)",
        fill=(230, 232, 236, 255),
    )

    for idx, (label, path, is_hero) in enumerate(entries):
        r, c = divmod(idx, cols)
        x0 = pad + c * cell_w
        y0 = pad + header_h + r * cell_h
        tx = x0 + (cell_w - tile) // 2
        ty = y0 + 4

        border_col = (215, 165, 90, 255) if is_hero else (75, 82, 92, 255)
        draw.rectangle([tx - 2, ty - 2, tx + tile + 1, ty + tile + 1], outline=border_col, width=1)

        cb = draw_checkerboard(tile, tile, cell=8)
        if path.exists():
            img = Image.open(path).convert("RGBA")
            up = img.resize((tile, tile), Image.Resampling.NEAREST)
            cb.alpha_composite(up)
        sheet.alpha_composite(cb, (tx, ty))

        text_col = (235, 195, 120, 255) if is_hero else (205, 210, 218, 255)
        draw.text((x0 + 8, ty + tile + 6), label, fill=text_col)

    CONTACT_SHEET_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONTACT_SHEET_PATH, format="PNG")
    print(f"wrote {CONTACT_SHEET_PATH.relative_to(ROOT)}")


def main() -> None:
    palette = load_palette()
    allowed_rgb = {
        (r, g, b)
        for ramp in palette.values()
        for (r, g, b, _a) in ramp
    }
    for rel, fn in GENERATORS:
        out_path = TEX_DIR / rel
        out_path.parent.mkdir(parents=True, exist_ok=True)
        img = fn(palette)
        assert img.size == (16, 16) and img.mode == "RGBA"
        for r, g, b, a in img.getdata():
            if a > 0:
                assert (r, g, b) != (0, 0, 0), f"Pure #000000 pixel in {rel}"
                assert (r, g, b) in allowed_rgb, f"Off-palette pixel {(r, g, b)} in {rel}"
        img.save(out_path, format="PNG")
        print(f"wrote {out_path.relative_to(ROOT)}")
    build_contact_sheet()
    print(f"Done: {len(GENERATORS)} textures + 4x contact sheet.")


if __name__ == "__main__":
    main()
