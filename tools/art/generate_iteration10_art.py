#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 10 — Greenfield Materials Science (Bimetallic Switch, Roman Concrete,
Crystallizing Dish, Wire Drawing, Coal Coke & Annealed Lab Glass).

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
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration10_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str, alpha: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, alpha)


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
# 1. BLOCK: bimetallic_strip.png
# Dual-metal bonded Copper (rows 0..7) + Iron (rows 8..15) strip texture.
# Mapping v=[7,9] onto the 2px-tall strip side reveals the bonded copper/iron
# seam; mapping v=[2,6] onto top shows brushed riveted copper; v=[10,14] onto
# bottom shows cool brushed iron.
# ---------------------------------------------------------------------------
def make_bimetallic_strip(P: dict) -> Image.Image:
    cu = P["copper"]
    ci = P["cast_iron"]
    gl = P["glass"]
    br = P["bronze_brass"]
    legend = {
        # Copper upper lamina
        "a": cu[0],  # #613a32 copper shadow
        "b": cu[1],  # #8c4e36 copper dark
        "c": cu[2],  # #aa6240 copper mid
        "d": cu[3],  # #c17759 copper light
        "e": cu[4],  # #dfa483 copper highlight
        "r": br[4],  # #e3bd6e rivet glint
        # Iron lower lamina
        "0": ci[0],  # #262b2e iron shadow
        "1": ci[1],  # #33383a iron dark
        "2": ci[2],  # #3b4142 iron mid
        "3": ci[3],  # #4e5556 iron light
        "4": ci[4],  # #687071 iron highlight
        "s": gl[2],  # #96aeb8 brushed steel sheen
    }
    grid = [
        "eeeeeeeeeeeeeedc",  # 0: copper top edge highlight
        "edddddddddddddcb",  # 1: copper upper brushed band
        "edrccccdddddcccb",  # 2: copper top face (u=3..13, v=2..6) w/ rivet
        "edccceeeeddddccb",  # 3: copper specular ridge
        "edccccccddccccbb",  # 4: copper mid body
        "edrbbbbccccccbbb",  # 5: copper lower rivet
        "dcbbbbbbbbbbbbba",  # 6: copper lower bevel
        "edddccccddddccba",  # 7: side upper lamina (COPPER) -> v=7
        "s443334433332210",  # 8: side lower lamina (IRON)   -> v=8
        "3333333333322210",  # 9: iron bevel
        "3422223332222110",  # 10: iron bottom face (u=3..13, v=10..14)
        "3223443322221110",  # 11: iron brushed highlight
        "3222222222111110",  # 12: iron mid body
        "2211112211111100",  # 13: iron lower dark
        "2111111111111000",  # 14: iron edge shadow
        "1000000000000000",  # 15: bottom shadow
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2 & 3. BLOCK: roman_concrete.png & roman_concrete_cracked.png
# Warm pale pozzolanic limestone-mortar masonry speckled with bright white
# lime clasts (hevea_bark + latex_cream). Cracked variant adds crisp dark
# fracture seams with top-left catch-light edges.
# ---------------------------------------------------------------------------
ROMAN_CONCRETE_BASE = [
    "3433233433223322",
    "2223332234532233",
    "2112221223421221",
    "3443233322223432",
    "3542234332234542",
    "2322123221123321",
    "1111111211111111",
    "3432334432333233",
    "2322235422234322",
    "2212123212122212",
    "3332332234432332",
    "2453222335422343",
    "2332121223211221",
    "1111111111121111",
    "3343233323432332",
    "2232122212321221",
]

ROMAN_CONCRETE_CRACKED = [
    "3433233433223322",
    "2223k32234532233",
    "2112x51223421221",
    "3443kx3322223432",
    "35422x5332234542",
    "23221kx221123321",
    "111111xxk1111111",
    "34323345xxk33233",
    "2322235425xx4322",
    "2212123k1215x212",
    "333233kx3443x532",
    "24532kx53542kx43",
    "2332kx2223211x51",
    "111kx111111211k1",
    "3343233323432332",
    "2232122212321221",
]


def _make_roman_concrete(P: dict, cracked: bool) -> Image.Image:
    hb = P["hevea_bark"]
    lc = P["latex_cream"]
    ci = P["cast_iron"]
    legend = {
        "1": hb[1],  # #786d5f mortar seam / deep pozzolana
        "2": hb[2],  # #9a8e7c warm limestone-ash midtone
        "3": hb[3],  # #b9ae9a pale pozzolanic concrete body
        "4": lc[2],  # #dbd2be sunlit mortar highlight
        "5": lc[4],  # #fbf8ef bright white lime clast inclusion
        "k": hb[0],  # #5c5247 fracture shoulder shadow
        "x": ci[0],  # #262b2e crisp dark fracture seam
    }
    return render_grid(ROMAN_CONCRETE_CRACKED if cracked else ROMAN_CONCRETE_BASE, legend)


def make_roman_concrete(P: dict) -> Image.Image:
    return _make_roman_concrete(P, cracked=False)


def make_roman_concrete_cracked(P: dict) -> Image.Image:
    return _make_roman_concrete(P, cracked=True)


# ---------------------------------------------------------------------------
# 4. BLOCK: crystallizing_dish_glass.png
# Annealed borosilicate glass rim walls for crystallizing_dish (mapped y=1..5
# onto v=11..15, and top rim onto v=2..3 / 13..14).
# ---------------------------------------------------------------------------
def make_crystallizing_dish_glass(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    lc = P["latex_cream"]
    legend = {
        "0": gl[0],  # #526470 slate-glass edge shadow
        "1": gl[1],  # #738996 shaded glass
        "2": gl[2],  # #96aeb8 annealed glass body
        "3": gl[3],  # #bdd2d9 bright borosilicate bevel
        "4": gl[4],  # #e3f0f2 crisp top-left glass highlight
        "c": fb[4],  # #9adcf2 cyan refraction glint
        "w": lc[4],  # #fbf8ef specular catch-light
    }
    grid = [
        "0000000000000000",  # 0
        "0444444444444430",  # 1
        "04w4444444444320",  # 2: rim top highlight (north rim u=2..14, v=2..3)
        "043333c333333210",  # 3
        "04322c2222222210",  # 4
        "0432c22222222210",  # 5
        "04322222222c2210",  # 6
        "0432222222c22210",  # 7
        "032222222c222210",  # 8
        "0322222222222110",  # 9
        "0211111111111100",  # 10: separator
        "44w4444444444432",  # 11: dish wall top lip (y=5)
        "43c32223c3222321",  # 12: dish wall upper glass (y=4) w/ diagonal gleam
        "322c223c22222210",  # 13: dish wall mid glass (y=3) & south rim top
        "212222c222221110",  # 14: dish wall lower glass (y=2)
        "1001111111111000",  # 15: dish wall base refraction (y=1)
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. BLOCK: lab_glass_block.png
# Clean beveled annealed borosilicate glass plate/base used for the dish base
# and particle consistency.
# ---------------------------------------------------------------------------
def make_lab_glass_block(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    lc = P["latex_cream"]
    legend = {
        "0": gl[0],  # #526470 slate-glass frame shadow
        "1": gl[1],  # #738996 shaded glass
        "2": gl[2],  # #96aeb8 annealed glass body
        "3": gl[3],  # #bdd2d9 bright glass bevel
        "4": gl[4],  # #e3f0f2 crisp top-left glass highlight
        "c": fb[4],  # #9adcf2 cyan refraction glint
        "b": fb[3],  # #58acd9 deeper cyan edge refraction
        "w": lc[4],  # #fbf8ef specular streak
    }
    grid = [
        "3444444444444431",
        "4w33333333333320",
        "43c3333333333210",
        "4332222222222210",
        "43222w4222222210",
        "4322w4c222222210",
        "43224c2222222210",
        "43222222224c2210",
        "4322222224c22210",
        "432222224c222210",
        "4322222222222210",
        "4322222222222210",
        "4322222222222110",
        "322222222222b110",
        "2111111111111100",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6. BLOCK: crystallizing_dish_solution.png
# Amber-cyan sulfuric acid mineral solution evaporating inside the dish
# (mapped u=3..13, v=3..13).
# ---------------------------------------------------------------------------
def make_crystallizing_dish_solution(P: dict) -> Image.Image:
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    gl = P["glass"]
    legend = {
        "0": fb[0],  # #183654 deep acid-cyan meniscus shadow
        "1": fb[1],  # #235580 dark cyan solution
        "2": fb[2],  # #347eb0 mid cyan solution
        "3": fb[3],  # #58acd9 bright cyan sheen
        "4": fb[4],  # #9adcf2 luminous cyan ripple
        "a": am[2],  # #d98d26 warm amber sulfuric swirl
        "b": am[3],  # #f2be49 bright amber solute glow
        "c": am[4],  # #fff099 golden-white specular glint
        "g": gl[4],  # #e3f0f2 crisp surface reflection
    }
    grid = [
        "0000000000000000",
        "0111111111111110",
        "0122222222222210",
        "0123443332221210",
        "0124g33223322210",
        "012432ab32343210",
        "01232abcba233210",
        "01232bc4cba22210",
        "01222ab43ba22210",
        "012232abba232210",
        "0122343222343210",
        "0122233222232110",
        "0121122221111110",
        "0111111111111100",
        "0011111111111000",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 7. BLOCK: crystallizing_dish_crystals.png
# Gleaming grown crystal cluster (mapped onto dish bed + 3D crystal spires).
# ---------------------------------------------------------------------------
def make_crystallizing_dish_crystals(P: dict) -> Image.Image:
    fb = P["fluid_blue"]
    gl = P["glass"]
    lc = P["latex_cream"]
    am = P["energy_amber"]
    legend = {
        "0": fb[0],  # #183654 deep crystal facet shadow
        "1": fb[1],  # #235580 dark teal-blue facet
        "2": fb[2],  # #347eb0 mid crystal facet
        "3": fb[3],  # #58acd9 bright cyan facet
        "4": fb[4],  # #9adcf2 gleaming crystal edge
        "g": gl[4],  # #e3f0f2 pale ice-white facet
        "w": lc[4],  # #fbf8ef mirror-white crystal glint
        "a": am[3],  # #f2be49 subtle golden mineral inclusion
    }
    grid = [
        "0112233210112321",
        "1234gg4321234g32",
        "134wgg321234wg42",
        "234gg3210134gg31",
        "1233210122343210",
        "0122102344321012",
        "12321234ww432123",
        "234g234wgg432234",
        "34wg334gg321234g",
        "234g2233210134wg",
        "12321122101234g3",
        "01101234a4322321",
        "1221234gwg431210",
        "234334gg32101221",
        "1232233210012332",
        "0110111000001110",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 8. ITEM: bronze_drawplate.png
# Hardened bronze die plate with 4 graduated wire-drawing holes (left->right).
# ---------------------------------------------------------------------------
def make_bronze_drawplate(P: dict) -> Image.Image:
    br = P["bronze_brass"]
    cu = P["copper"]
    ci = P["cast_iron"]
    am = P["energy_amber"]
    legend = {
        ".": TRANSPARENT,
        "0": br[0],  # #5a3428 deep bronze outline
        "1": cu[1],  # #8c4e36 dark bronze shadow bevel
        "2": br[2],  # #ac6f4e warm mid bronze
        "3": br[3],  # #cf885e sunlit bronze body
        "4": br[4],  # #e3bd6e bright bronze top-left highlight
        "s": am[4],  # #fff099 crisp specular glint
        "h": ci[0],  # #262b2e dark drawn-wire die bore hole
        "d": ci[1],  # #33383a inner bore wall
    }
    grid = [
        "................",
        "................",
        "................",
        ".00000000000000.",
        "0s44444444444430",
        "0433333333333320",
        "043dh33333333320",
        "043hh43hh43h4320",
        "0434433d43343h20",
        "0433333433333420",
        "0322222222222210",
        "0211111111111110",
        ".00000000000000.",
        "................",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 9. ITEM: copper_wire.png
# Neat circular coil of bright drawn copper wire with tie-off and tail.
# ---------------------------------------------------------------------------
WIRE_COIL_GRID = [
    "................",
    "....00000000....",
    "..00443332200...",
    ".0443200002210..",
    ".0430044320010..",
    "043044322210010.",
    "042042000011010.",
    "032030....01010.",
    "032030....01010.",
    "021021000011010.",
    "021002211110010.",
    ".0110011110010..",
    ".001100000010...",
    "..0011122110430.",
    "....00000000040.",
    "..............0.",
]


def make_copper_wire(P: dict) -> Image.Image:
    cu = P["copper"]
    am = P["energy_amber"]
    legend = {
        ".": TRANSPARENT,
        "0": cu[0],  # #613a32 deep copper outline
        "1": cu[1],  # #8c4e36 dark shaded copper strand
        "2": cu[2],  # #aa6240 mid copper wire
        "3": cu[3],  # #c17759 bright copper wire
        "4": cu[4],  # #dfa483 gleaming drawn copper highlight
    }
    img = render_grid(WIRE_COIL_GRID, legend)
    # Add two crisp specular glints at top-left curve
    px = img.load()
    px[4, 2] = am[4]
    px[5, 4] = am[4]
    return img


# ---------------------------------------------------------------------------
# 10. ITEM: silver_wire.png
# Neat circular coil of luminous mirror-white silver wire.
# ---------------------------------------------------------------------------
def make_silver_wire(P: dict) -> Image.Image:
    gl = P["glass"]
    lc = P["latex_cream"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": gl[0],  # #526470 cool slate-silver outline
        "1": gl[1],  # #738996 shaded silver strand
        "2": gl[2],  # #96aeb8 mid silver wire
        "3": gl[3],  # #bdd2d9 bright silver wire
        "4": gl[4],  # #e3f0f2 luminous silver highlight
    }
    img = render_grid(WIRE_COIL_GRID, legend)
    px = img.load()
    # Mirror-white specular glints on top-left loops + cool deep shadow anchor
    px[4, 2] = lc[4]
    px[5, 2] = lc[4]
    px[5, 4] = lc[4]
    px[10, 11] = ci[0]
    return img


# ---------------------------------------------------------------------------
# 11. ITEM: coal_coke.png
# Porous metallic-sheen dark grey metallurgical coke lump (rubber + cast_iron
# + glass metallic highlights, distinct pitted vesicles).
# ---------------------------------------------------------------------------
def make_coal_coke(P: dict) -> Image.Image:
    rb = P["rubber"]
    ci = P["cast_iron"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # #171a21 deep outline & dark vesicular pores
        "1": rb[1],  # #222730 dark coke shadow
        "2": ci[1],  # #33383a dark grey coke body
        "3": ci[2],  # #3b4142 mid metallic coke
        "4": ci[3],  # #4e5556 light metallic facet
        "5": ci[4],  # #687071 silvery-grey coke sheen
        "6": gl[2],  # #96aeb8 bright metallic luster highlight
    }
    grid = [
        "................",
        "......00000.....",
        "....005665400...",
        "...05654404320..",
        "..055404543210..",
        ".0454334430210..",
        ".0440345322110..",
        ".0333233202110..",
        ".0322023221100..",
        "..02222021110...",
        "..02112210110...",
        "...011011110....",
        "....0011100.....",
        "......000.......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 12. ITEM: lab_glass.png
# Crisp beveled clear-cyan annealed borosilicate glass pane/plate.
# ---------------------------------------------------------------------------
def make_lab_glass(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": gl[0],  # #526470 crisp slate-cyan outline
        "1": gl[1],  # #738996 lower edge thickness
        "2": gl[2],  # #96aeb8 annealed glass body
        "3": gl[3],  # #bdd2d9 bright glass interior
        "4": gl[4],  # #e3f0f2 crisp top-left bevel
        "c": fb[4],  # #9adcf2 clear-cyan refraction glint
        "b": fb[3],  # #58acd9 cyan beveled edge tint
        "w": lc[4],  # #fbf8ef mirror specular streak
    }
    grid = [
        "................",
        "..000000000000..",
        ".0w444444444430.",
        ".04c33333333320.",
        ".0433w433333320.",
        ".043w4c22222320.",
        ".0434c222222320.",
        ".043c2222w42320.",
        ".0432222w4c2320.",
        ".04322224c22320.",
        ".0432222222b320.",
        ".033222222bb210.",
        ".02211111111110.",
        "..000000000000..",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/bimetallic_strip.png", make_bimetallic_strip),
    ("block/roman_concrete.png", make_roman_concrete),
    ("block/roman_concrete_cracked.png", make_roman_concrete_cracked),
    ("block/crystallizing_dish_glass.png", make_crystallizing_dish_glass),
    ("block/lab_glass_block.png", make_lab_glass_block),
    ("block/crystallizing_dish_solution.png", make_crystallizing_dish_solution),
    ("block/crystallizing_dish_crystals.png", make_crystallizing_dish_crystals),
    ("item/bronze_drawplate.png", make_bronze_drawplate),
    ("item/copper_wire.png", make_copper_wire),
    ("item/silver_wire.png", make_silver_wire),
    ("item/coal_coke.png", make_coal_coke),
    ("item/lab_glass.png", make_lab_glass),
]

HERO_REFS = [
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: furnace_copper", "block/furnace_copper.png"),
    ("REF: bronze_ingot", "item/bronze_ingot.png"),
    ("REF: limestone", "block/limestone.png"),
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
    cell_w = 196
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
        "Imperfect Materials - Iteration 10 Greenfield Materials Science (4x nearest-neighbor)",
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
