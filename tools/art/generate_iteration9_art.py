#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 9 — Modular Casting & Shape-Memory Nitinol.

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
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration9_contact_sheet.png"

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
# 1. BLOCK: casting_basin_side.png
# Low-profile riveted cast_iron frame holding terracotta clay refractory walls.
# Model maps outer wall height y=0..7 onto v=9..15, u=1..14; rows 0..8 provide
# matching framed terracotta clay for underside & particle consistency.
# ---------------------------------------------------------------------------
def make_casting_basin_side(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    cl = P["clay"]
    legend = {
        "0": ci[0],  # #262b2e iron shadow
        "1": ci[1],  # #33383a iron dark
        "2": ci[2],  # #3b4142 iron mid
        "3": ci[3],  # #4e5556 iron light bevel
        "4": ci[4],  # #687071 iron highlight / rivet
        "a": cl[0],  # #704739 clay deep shadow / mortar
        "b": cl[1],  # #85523e clay dark
        "c": cl[2],  # #ae7354 clay mid
        "d": cl[3],  # #be8161 clay light
        "e": cl[4],  # #d29c7c clay highlight
    }
    grid = [
        "3333333333333321",  # 0: upper margin / underside edge
        "3422222222222240",  # 1: iron band w/ corner rivets
        "32aaabbbbbbbba10",  # 2: recessed clay shadow
        "32edddcccbbbbc10",  # 3: terracotta brick course
        "32dccbbbaedddc10",  # 4: terracotta brick course
        "32ccbbbbbccbbb10",  # 5: terracotta brick course
        "32aaaaaaaaaaaa10",  # 6: recessed bottom seam
        "2411111111111140",  # 7: iron band
        "1000000000000000",  # 8: seam shadow
        "3333333333333321",  # 9:  basin top rim highlight bevel (y=7)
        "3422422222242240",  # 10: basin upper cast-iron rim w/ rivets (y=6)
        "32aaabbbbbbbba10",  # 11: terracotta refractory top shadow (y=5)
        "32edddcbbedddc10",  # 12: terracotta refractory lit bricks (y=4)
        "32dccbbbadccbb10",  # 13: terracotta refractory lower bricks (y=3)
        "2411411111141140",  # 14: bottom riveted cast-iron base rail (y=2)
        "1000000000000000",  # 15: grounded base shadow (y=0..1)
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2-4. BLOCK: casting_basin_top.png, casting_basin_molten.png, casting_basin_cooled.png
# Outer border (x/y in 0..2, 13..15) is the riveted cast_iron basin rim.
# Inner 10x10 bed (x/y in 3..12) is fired terracotta clay with a carved
# pickaxe-head mold cavity: empty / molten ember fill / cooled bronze cast.
# ---------------------------------------------------------------------------
def _make_casting_basin_top(P: dict, mode: str) -> Image.Image:
    ci = P["cast_iron"]
    cl = P["clay"]
    em = P["ember"]
    br = P["bronze_brass"]

    legend = {
        "0": ci[0],  # iron shadow
        "1": ci[1],  # iron dark
        "2": ci[2],  # iron mid
        "3": ci[3],  # iron light bevel
        "4": ci[4],  # iron highlight / rivet
        "a": cl[0],  # clay deep shadow
        "b": cl[1],  # clay dark
        "c": cl[2],  # clay mid
        "d": cl[3],  # clay light
        "e": cl[4],  # clay highlight
    }

    if mode == "empty":
        # Recessed dark carved cavity (top-left interior in shadow, bottom-right catches warm rim)
        legend.update({
            "o": ci[0],  # deep cavity shadow
            "m": cl[0],  # dark recessed clay floor
            "h": cl[1],  # slightly lit recessed clay wall
            "g": cl[2],  # rim catch-light
        })
    elif mode == "molten":
        # Blazing ember-ramp molten alloy pooling in the pickaxe cavity
        legend.update({
            "o": em[1],  # #992d1b hot crimson edge
            "m": em[2],  # #d44d1e blazing orange-red body
            "h": em[3],  # #f28527 bright molten orange
            "g": em[4],  # #ffd257 white-hot golden core
            "a": em[0],  # #5c1e16 heat-darkened inner clay lip
        })
    elif mode == "cooled":
        # Solidified metallic bronze_brass cast pickaxe head resting in the mold
        # (bright golden-bronze ridge contrast against the matte terracotta clay bed)
        am = P["energy_amber"]
        legend.update({
            "o": br[0],  # #5a3428 deep cast outline shadow
            "m": br[1],  # #806134 shaded bronze cast body
            "h": br[4],  # #e3bd6e bright golden-bronze bevel
            "g": am[4],  # #fff099 crisp metallic specular ridge
        })
    else:
        raise ValueError(f"Unknown basin mode: {mode}")

    # Inner bed x=3..12, y=3..12 (10x10).
    # Carved pickaxe-head silhouette arcs across the bed from (4,5) -> (8,4) -> (11,8) -> (10,11).
    grid = [
        "3333333333333321",  # 0: outer bevel
        "3422222222222240",  # 1: top rim w/ rivets
        "3211111111111110",  # 2: inner rim lip
        "321edddddddccc10",  # 3: clay bed top row
        "321dcooooodccc10",  # 4: pickaxe arch top
        "321dooghmooccc10",  # 5: pickaxe left tine + crown
        "321dcooooghooc10",  # 6: pickaxe collar boss
        "321dcccdcoohoc10",  # 7: right arm upper
        "321dccccdcohoc10",  # 8: right arm mid
        "321dccccbcohoc10",  # 9: right arm lower
        "321dcccbbcoocb10",  # 10: right tine tip
        "321cccbbbccbbb10",  # 11: clay bed lower
        "321abbbbbbbbba10",  # 12: clay bed bottom shadow
        "3200000000000000",  # 13: inner rim shadow
        "2411111111111140",  # 14: bottom rim w/ rivets
        "1000000000000000",  # 15: outer shadow
    ]
    return render_grid(grid, legend)


def make_casting_basin_top(P: dict) -> Image.Image:
    return _make_casting_basin_top(P, "empty")


def make_casting_basin_molten(P: dict) -> Image.Image:
    return _make_casting_basin_top(P, "molten")


def make_casting_basin_cooled(P: dict) -> Image.Image:
    return _make_casting_basin_top(P, "cooled")


# ---------------------------------------------------------------------------
# 5. ITEM: pickaxe_mold.png
# Fired terracotta clay tablet with a crisp recessed dark pickaxe-head cavity.
# ---------------------------------------------------------------------------
def make_pickaxe_mold(P: dict) -> Image.Image:
    cl = P["clay"]
    ci = P["cast_iron"]
    em = P["ember"]
    legend = {
        ".": TRANSPARENT,
        "0": cl[0],  # #704739 terracotta outline / shadow
        "1": cl[1],  # #85523e terracotta dark
        "2": cl[2],  # #ae7354 terracotta mid
        "3": cl[3],  # #be8161 terracotta light
        "4": cl[4],  # #d29c7c terracotta top-left highlight bevel
        "d": ci[0],  # #262b2e deepest carved cavity shadow
        "s": em[0],  # #5c1e16 warm dark recessed clay floor
    }
    grid = [
        "................",
        "................",
        "..000000000000..",
        ".04444444444320.",
        ".04333333333210.",
        ".043ddddd333210.",
        ".04dssssdd33210.",
        ".043dddsdd33210.",
        ".043333dsd33210.",
        ".0433333dsd3210.",
        ".0433333dsd3210.",
        ".03222222dd2110.",
        ".02111111111100.",
        "..000000000000..",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6-8. ITEMS: bronze_pickaxe_head.png, brass_pickaxe_head.png, silver_pickaxe_head.png
# Shared iconic curved cast pickaxe-head silhouette with central hafting socket.
# ---------------------------------------------------------------------------
PICKAXE_HEAD_GRID = [
    "................",
    "................",
    "....000000......",
    "...044443200....",
    "..04433443210...",
    "..00002343210...",
    "......01e4320...",
    ".......0e3210...",
    "........02210...",
    "........02210...",
    ".........0210...",
    ".........0210...",
    "..........010...",
    "..........00....",
    "................",
    "................",
]


def make_bronze_pickaxe_head(P: dict) -> Image.Image:
    """Warm hardened bronze cast pickaxe head."""
    br = P["bronze_brass"]
    cu = P["copper"]
    legend = {
        ".": TRANSPARENT,
        "0": br[0],  # #5a3428 deep warm bronze outline
        "1": cu[1],  # #8c4e36 rich dark bronze
        "2": br[2],  # #ac6f4e warm mid bronze
        "3": br[3],  # #cf885e sunlit bronze bevel
        "4": br[4],  # #e3bd6e crisp bronze specular edge
        "e": cu[0],  # #613a32 recessed hafting eye
    }
    return render_grid(PICKAXE_HEAD_GRID, legend)


def make_brass_pickaxe_head(P: dict) -> Image.Image:
    """Bright golden brass cast pickaxe head."""
    am = P["energy_amber"]
    br = P["bronze_brass"]
    legend = {
        ".": TRANSPARENT,
        "0": am[0],  # #6e3c16 warm dark gold outline
        "1": br[1],  # #806134 shaded brass
        "2": am[2],  # #d98d26 rich golden brass
        "3": am[3],  # #f2be49 bright sunlit brass
        "4": am[4],  # #fff099 gleaming golden highlight
        "e": br[0],  # #5a3428 recessed hafting eye
    }
    return render_grid(PICKAXE_HEAD_GRID, legend)


def make_silver_pickaxe_head(P: dict) -> Image.Image:
    """Luminous mirror-white silver cast pickaxe head."""
    gl = P["glass"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": gl[0],  # #526470 cool slate-silver outline
        "1": gl[1],  # #738996 shaded silver
        "2": gl[2],  # #96aeb8 mid silver
        "3": gl[3],  # #bdd2d9 bright silver bevel
        "4": lc[4],  # #fbf8ef mirror-white specular gleam
        "e": P["cast_iron"][0],  # #262b2e recessed hafting eye
    }
    return render_grid(PICKAXE_HEAD_GRID, legend)


# ---------------------------------------------------------------------------
# 9. ITEM: nitinol_ingot.png
# Sleek iridescent silver-teal Nitinol (Ni-Ti) ingot matching our standard
# ingot silhouette (glass + fluid_blue ramps).
# ---------------------------------------------------------------------------
INGOT_GRID_LUMINOUS = [
    "................",
    "................",
    "..........11....",
    ".......111783...",
    "....1117898763..",
    ".11p78998778763.",
    "17p9p98778999873",
    "168p877899985760",
    "1669889986556760",
    "1666998655567770",
    "156696555677600.",
    ".156865566000...",
    "..15664000......",
    "...1100.........",
    "................",
    "................",
]


def make_nitinol_ingot(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    legend = {
        ".": TRANSPARENT,
        "0": fb[0],  # #183654 deep teal-blue bottom outline
        "1": gl[0],  # #526470 cool steel-slate top outline
        "4": fb[1],  # #235580 dark iridescent teal underside
        "5": gl[1],  # #738996 shaded metallic silver-slate
        "6": fb[2],  # #347eb0 iridescent teal midtone
        "7": gl[2],  # #96aeb8 sleek brushed silver-teal
        "8": fb[3],  # #58acd9 bright cyan-teal sheen
        "9": gl[3],  # #bdd2d9 bright silver ridge
        "3": fb[1],  # #235580 right edge bevel
        "p": fb[4],  # #9adcf2 iridescent cyan-white glint
    }
    # Add pure glass[4] specular highlight on the brightest top-left facet
    grid = [
        "................",
        "................",
        "..........11....",
        ".......111793...",
        "....11179s9773..",
        ".11p79ss9879763.",
        "17psps97799s9873",
        "178p97789s985760",
        "1679989987556760",
        "1667998755567770",
        "156797555677600.",
        ".156875566000...",
        "..15664000......",
        "...1100.........",
        "................",
        "................",
    ]
    legend["s"] = gl[4]  # #e3f0f2 crisp top-left mirror-silver highlight
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 10. ITEM: nitinol_pickaxe.png
# Sleek silver-teal Nitinol pickaxe head mounted on a dark vulcanized rubber
# grip handle (minecraft:item/handheld).
# ---------------------------------------------------------------------------
def make_nitinol_pickaxe(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    rb = P["rubber"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        # Nitinol head (silver-teal iridescent sheen)
        "0": fb[0],  # #183654 deep teal-blue outline
        "1": fb[2],  # #347eb0 iridescent teal shadow bevel
        "2": gl[2],  # #96aeb8 metallic silver-teal body
        "3": fb[3],  # #58acd9 bright cyan-teal sheen
        "4": gl[3],  # #bdd2d9 bright silver edge
        "5": gl[4],  # #e3f0f2 crisp specular ridge
        "p": fb[4],  # #9adcf2 cyan glint
        # Cast-iron / steel collar
        "i": ci[0],  # #262b2e collar shadow
        "j": ci[2],  # #3b4142 collar mid
        "k": ci[4],  # #687071 collar highlight
        # Vulcanized dark rubber grip handle
        "a": rb[0],  # #171a21 rubber outline
        "b": rb[1],  # #222730 rubber dark
        "c": rb[2],  # #2f3642 rubber mid
        "d": rb[3],  # #434c5b rubber highlight rib
        "e": rb[4],  # #5e697a rubber pommel gleam
    }
    grid = [
        "................",
        ".....00000......",
        "....05543200....",
        ".....00p54210...",
        "........0i5320..",
        "........ikj310..",
        ".......adj0310..",
        "......adca.0210.",
        ".....adba...010.",
        "....adca.....00.",
        "...adba.........",
        "..adca..........",
        ".aeca...........",
        ".aba............",
        "..a.............",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/casting_basin_side.png", make_casting_basin_side),
    ("block/casting_basin_top.png", make_casting_basin_top),
    ("block/casting_basin_molten.png", make_casting_basin_molten),
    ("block/casting_basin_cooled.png", make_casting_basin_cooled),
    ("item/pickaxe_mold.png", make_pickaxe_mold),
    ("item/bronze_pickaxe_head.png", make_bronze_pickaxe_head),
    ("item/brass_pickaxe_head.png", make_brass_pickaxe_head),
    ("item/silver_pickaxe_head.png", make_silver_pickaxe_head),
    ("item/nitinol_ingot.png", make_nitinol_ingot),
    ("item/nitinol_pickaxe.png", make_nitinol_pickaxe),
]

HERO_REFS = [
    ("REF: furnace_clay", "block/furnace_clay.png"),
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: bronze_pickaxe", "item/bronze_pickaxe.png"),
    ("REF: bronze_ingot", "item/bronze_ingot.png"),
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
    cell_w = 180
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
        "Imperfect Materials - Iteration 9 Modular Casting & Shape-Memory Nitinol (4x nearest-neighbor)",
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
