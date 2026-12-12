#!/usr/bin/env python3
"""
Hand-crafted deterministic pixel-art generator for Imperfect Materials:
Iteration 14 — Ferrofluid Slime Mob & Powder Metallurgy Sintering Press.

Locked to tools/art/palette.json ramps.
Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted outlines.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration14_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str, alpha: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, alpha)


def with_alpha(rgba: tuple[int, int, int, int], alpha: int) -> tuple[int, int, int, int]:
    return (rgba[0], rgba[1], rgba[2], alpha)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    return {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}


def render_grid(grid: list[str], legend: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    h = len(grid)
    w = len(grid[0])
    img = Image.new("RGBA", (w, h), TRANSPARENT)
    px = img.load()
    for y, row in enumerate(grid):
        assert len(row) == w, f"Row {y} has length {len(row)}, expected {w}"
        for x, ch in enumerate(row):
            if ch not in legend:
                raise KeyError(f"Unknown legend char '{ch}' at ({x}, {y})")
            px[x, y] = legend[ch]
    return img


def paste_grid(
    img: Image.Image,
    x0: int,
    y0: int,
    grid: list[str],
    legend: dict[str, tuple[int, int, int, int]],
) -> None:
    px = img.load()
    for dy, row in enumerate(grid):
        for dx, ch in enumerate(row):
            if ch not in legend:
                raise KeyError(f"Unknown legend char '{ch}' at ({x0 + dx}, {y0 + dy})")
            px[x0 + dx, y0 + dy] = legend[ch]


# ---------------------------------------------------------------------------
# 1. ENTITY: ferrofluid_slime.png (64x32 RGBA, vanilla Minecraft Slime UV)
#
# Vanilla SlimeModel UV layout (64x32):
#   Outer cube (8x8x8 at 0,0):
#     Top    (8..16,  0..8)   Bottom (16..24, 0..8)
#     Right  (0..8,   8..16)  Front  (8..16,  8..16)
#     Left   (16..24, 8..16)  Back   (24..32, 8..16)
#   Inner cube (6x6x6 at 0,16):
#     Top    (6..12,  16..22) Bottom (12..18, 16..22)
#     Right  (0..6,   22..28) Front  (6..12,  22..28)
#     Left   (12..18, 22..28) Back   (18..24, 22..28)
#   Right Eye (2x2x2 at 32,0): (32..40, 0..4)
#   Left Eye  (2x2x2 at 32,4): (32..40, 4..8)
#   Mouth     (1x1x1 at 32,8): (32..36, 8..10) [padded safely in 32..36, 8..12]
# ---------------------------------------------------------------------------
def make_ferrofluid_slime(P: dict) -> Image.Image:
    rb = P["rubber"]
    fb = P["fluid_blue"]
    img = Image.new("RGBA", (64, 32), TRANSPARENT)

    # Outer gelatinous liquid-metal layer (alpha ~215, brighter glints ~235)
    outer_legend = {
        "0": with_alpha(rb[0], 220),  # deep jet-black liquid metal edge
        "1": with_alpha(rb[1], 215),  # dark ferrofluid body
        "2": with_alpha(rb[2], 212),  # mid glossy liquid metal
        "3": with_alpha(rb[3], 215),  # bright steel-slate specular
        "4": with_alpha(rb[4], 222),  # crisp liquid-metal ridge
        "b": with_alpha(fb[1], 218),  # deep magnetic blue sheen
        "c": with_alpha(fb[3], 232),  # electric-cyan magnetic glint
        "C": with_alpha(fb[4], 242),  # bright electric-cyan highlight
    }

    outer_top = [
        "13Ccc321",
        "3C4322b1",
        "c4321110",
        "c32112b0",
        "22112310",
        "2b123c10",
        "1111bc00",
        "10000000",
    ]
    outer_bottom = [
        "00000000",
        "01111100",
        "01b22100",
        "01211b00",
        "01111100",
        "001b1000",
        "00000000",
        "00000000",
    ]
    outer_front = [
        "2Ccc3321",
        "c43222b1",
        "32111210",
        "21111110",
        "211211b0",
        "11231110",
        "1b111100",
        "00000000",
    ]
    outer_side_r = [
        "2cC33211",
        "342211b0",
        "22111110",
        "21112110",
        "11123100",
        "11b21100",
        "11111000",
        "00000000",
    ]
    outer_side_l = [
        "1233cC21",
        "1b112242",
        "11111220",
        "11211110",
        "01321110",
        "0112b110",
        "00111110",
        "00000000",
    ]
    outer_back = [
        "123ccC31",
        "1b222342",
        "01211121",
        "01111111",
        "0b112111",
        "01113210",
        "00111b00",
        "00000000",
    ]

    paste_grid(img, 8, 0, outer_top, outer_legend)
    paste_grid(img, 16, 0, outer_bottom, outer_legend)
    paste_grid(img, 0, 8, outer_side_r, outer_legend)
    paste_grid(img, 8, 8, outer_front, outer_legend)
    paste_grid(img, 16, 8, outer_side_l, outer_legend)
    paste_grid(img, 24, 8, outer_back, outer_legend)

    # Inner magnetic core (opaque 6x6x6 at 0,16)
    inner_legend = {
        "0": rb[0],  # deep magnetic core shadow
        "1": rb[1],  # dark core body
        "2": rb[2],  # mid dark slate
        "i": fb[0],  # subtle deep indigo-slate sheen
        "s": fb[1],  # magnetic core blue-slate glint
    }

    inner_top = [
        "12ss21",
        "2s1i10",
        "s1i000",
        "1i00i0",
        "110i10",
        "000000",
    ]
    inner_bottom = [
        "000000",
        "00i000",
        "0i1100",
        "001i00",
        "000000",
        "000000",
    ]
    inner_side = [
        "12si21",
        "2i1110",
        "1100i0",
        "100010",
        "00i100",
        "000000",
    ]

    paste_grid(img, 6, 16, inner_top, inner_legend)
    paste_grid(img, 12, 16, inner_bottom, inner_legend)
    paste_grid(img, 0, 22, inner_side, inner_legend)
    paste_grid(img, 6, 22, inner_side, inner_legend)
    paste_grid(img, 12, 22, inner_side, inner_legend)
    paste_grid(img, 18, 22, inner_side, inner_legend)

    # Glowing electric-cyan Eyes (32..40, 0..8) & Mouth (32..36, 8..12)
    eye_legend = {
        ".": TRANSPARENT,
        "b": fb[2],  # mid cyan side shade
        "c": fb[3],  # bright electric cyan
        "C": fb[4],  # hottest glowing electric cyan
    }
    eye_block = [
        "..CCcc..",
        "..CCcc..",
        "ccCCccbb",
        "ccCCccbb",
    ]
    paste_grid(img, 32, 0, eye_block, eye_legend)  # Right eye
    paste_grid(img, 32, 4, eye_block, eye_legend)  # Left eye

    mouth_block = [
        ".Cc.",
        "cCcb",
        "cCcb",
        ".cc.",
    ]
    paste_grid(img, 32, 8, mouth_block, eye_legend)

    return img


# ---------------------------------------------------------------------------
# 2 & 3. BLOCK: sintering_press_side.png & sintering_press_active.png
# Heavy riveted cast_iron hydraulic press frame with vertical bronze_brass
# guide rods and terracotta (clay) refractory die chamber.
# Active variant adds glowing ember-orange sintering heat band inside die!
# ---------------------------------------------------------------------------
PRESS_SIDE_IDLE_GRID = [
    "0133333333333320",  # top hydraulic crown bevel
    "1342222222222420",  # riveted top beam
    "1210000000000110",  # crown underside groove
    "120ea023320ea010",  # brass rods + upper hydraulic ram collar
    "120da012210da010",  # brass rods + ram piston
    "120ea0tkkt0ea010",  # refractory terracotta die chamber top
    "120da0kddk0da010",  # refractory die upper wall
    "120ea0k00k0ea010",  # dark die chamber recess
    "120da0k00k0da010",  # dark die chamber recess
    "120ea0kTTk0ea010",  # refractory die lower anvil
    "120da0tTTt0da010",  # refractory base
    "120ea012210ea010",  # lower hydraulic bolster
    "1210000000000110",  # base seam
    "1342222222222420",  # riveted heavy base beam
    "1221111111111110",  # lower base bevel
    "0000000000000000",  # ground shadow
]

PRESS_SIDE_ACTIVE_GRID = [
    "0133333333333320",
    "1342222222222420",
    "1210000000000110",
    "120ea023320ea010",
    "120da012210da010",
    "120ea0tkkt0ea010",
    "120fa0hOOh0fa010",  # warm ember glow reflecting on die top + rods
    "120ga0OYYO0ga010",  # bright glowing sintering heat band!
    "120fa0hOOh0fa010",  # glowing lower sintering band!
    "120ea0kTTk0ea010",
    "120da0tTTt0da010",
    "120ea012210ea010",
    "1210000000000110",
    "1342222222222420",
    "1221111111111110",
    "0000000000000000",
]


def make_sintering_press_side(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    cl = P["clay"]
    legend = {
        "0": ci[0],  # #262b2e deep cast_iron shadow / recess
        "1": ci[1],  # #33383a dark cast_iron
        "2": ci[2],  # #3b4142 mid cast_iron
        "3": ci[3],  # #4e5556 light cast_iron
        "4": ci[4],  # #687071 rivet highlight
        "a": br[1],  # #806134 shaded brass guide rod
        "d": br[3],  # #cf885e mid-lit brass guide rod
        "e": br[4],  # #e3bd6e sunlit brass guide rod
        "t": cl[0],  # #704739 dark terracotta refractory shadow
        "T": cl[1],  # #85523e shaded terracotta die
        "k": cl[3],  # #be8161 warm terracotta die wall
    }
    return render_grid(PRESS_SIDE_IDLE_GRID, legend)


def make_sintering_press_active(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    cl = P["clay"]
    em = P["ember"]
    am = P["energy_amber"]
    legend = {
        "0": ci[0],
        "1": ci[1],
        "2": ci[2],
        "3": ci[3],
        "4": ci[4],
        "a": br[1],
        "d": br[3],
        "e": br[4],
        "f": am[3],  # warm heat reflection on brass rods
        "g": am[4],  # bright heat reflection on brass rods
        "t": cl[0],
        "T": cl[1],
        "k": cl[3],
        "h": em[2],  # #d44d1e deep sintering ember edge
        "O": em[3],  # #f28527 glowing sintering orange
        "Y": em[4],  # #ffd257 incandescent sintering core
    }
    return render_grid(PRESS_SIDE_ACTIVE_GRID, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: sintering_press_top.png
# Heavy cast_iron hydraulic ram cap with centered bronze_brass pressure screw.
# ---------------------------------------------------------------------------
def make_sintering_press_top(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    am = P["energy_amber"]
    legend = {
        "0": ci[0],  # deep iron outline / groove
        "1": ci[1],  # dark cast_iron
        "2": ci[2],  # mid cast_iron
        "3": ci[3],  # light cast_iron bevel
        "4": ci[4],  # corner bolt highlight
        "a": br[0],  # dark bronze screw groove
        "b": br[1],  # shaded bronze screw
        "c": br[2],  # mid bronze screw
        "d": br[3],  # bright bronze screw
        "e": br[4],  # brass specular bevel
        "s": am[4],  # crisp top-left brass glint
    }
    grid = [
        "0133333333333320",
        "1342222222222420",
        "3220000000000220",
        "3203333333332010",
        "3203220000221010",
        "320320seec021010",
        "32030seddcb01010",
        "32030e0aa0b01010",
        "32030d0aa0b01010",
        "32030dcbbaa01010",
        "320320cbaa011010",
        "3202210000111010",
        "3202111111111010",
        "3220000000000110",
        "2421111111111410",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. ITEM: ferrofluid_slime_spawn_egg.png
# Glossy jet-black egg with electric-cyan magnetic spike spots!
# ---------------------------------------------------------------------------
def make_ferrofluid_slime_spawn_egg(P: dict) -> Image.Image:
    rb = P["rubber"]
    fb = P["fluid_blue"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # deep jet-black outline
        "1": rb[1],  # dark glossy ferrofluid
        "2": rb[2],  # mid ferrofluid sheen
        "3": rb[3],  # bright liquid-metal highlight
        "4": rb[4],  # crisp rim reflection
        "w": gl[4],  # pinpoint specular glint
        "b": fb[2],  # deep electric-cyan spot edge
        "c": fb[3],  # bright electric-cyan spot
        "C": fb[4],  # hottest cyan magnetic spike spot
    }
    grid = [
        "................",
        "......0000......",
        ".....034320.....",
        "....03w32210....",
        "...0342C21110...",
        "...022cCb1110...",
        "..03211b11c110..",
        "..0211111cCb10..",
        "..021C1111b110..",
        "..01cCb1111110..",
        "..011b111c1100..",
        "...01111cCb00...",
        "...011111b100...",
        "....00111100....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6. ITEM: ferrofluid.png
# Glass vial of spiked glossy jet-black magnetic ferrofluid with electric-cyan
# rim highlight!
# ---------------------------------------------------------------------------
def make_ferrofluid(P: dict) -> Image.Image:
    rb = P["rubber"]
    fb = P["fluid_blue"]
    gl = P["glass"]
    hb = P["hevea_bark"]
    legend = {
        ".": TRANSPARENT,
        "o": gl[0],  # glass bottle outline
        "g": gl[2],  # mid glass wall
        "G": gl[3],  # bright glass highlight
        "w": gl[4],  # crisp glass specular
        "k": hb[0],  # dark stopper shadow
        "K": hb[2],  # cork/rubber stopper
        "0": rb[0],  # deep jet-black ferrofluid
        "1": rb[1],  # dark ferrofluid body
        "2": rb[2],  # mid glossy ferrofluid
        "3": rb[3],  # ferrofluid specular
        "c": fb[3],  # electric-cyan magnetic rim
        "C": fb[4],  # bright cyan magnetic spike tip
    }
    grid = [
        "................",
        "......0KK0......",
        ".....ogKKgo.....",
        ".....owGGgo.....",
        "......oGgo......",
        ".....owGGgo.....",
        "....owG11Ggo....",
        "...owG1C1C1go...",
        "...oG1c2c2c0o...",
        "..owG2321210go..",
        "..oG23211100go..",
        "..oG12110000go..",
        "..oG1c100000go..",
        "...og100000go...",
        "....oooooooo....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 7. ITEM: ceramic_magnet.png
# Crisp horseshoe sintered ferrite ceramic magnet: dark cast_iron body with
# glowing red-ember N pole (left) & electric-cyan S pole (right).
# ---------------------------------------------------------------------------
def make_ceramic_magnet(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    em = P["ember"]
    fb = P["fluid_blue"]
    legend = {
        ".": TRANSPARENT,
        "0": ci[0],  # deep sintered ferrite outline
        "1": ci[1],  # dark ferrite body
        "2": ci[2],  # mid ferrite body
        "3": ci[3],  # light ferrite bevel
        "4": ci[4],  # top-left metallic sheen
        "r": em[1],  # shaded red N-pole
        "R": em[2],  # mid red-ember N-pole
        "o": em[3],  # bright ember N-pole highlight
        "y": em[4],  # hot N-pole specular
        "b": fb[1],  # shaded cyan S-pole
        "B": fb[2],  # mid cyan S-pole
        "c": fb[3],  # bright cyan S-pole highlight
        "C": fb[4],  # hot S-pole specular
    }
    grid = [
        "................",
        "....00000000....",
        "...0443332210...",
        "..043222221110..",
        "..032100001110..",
        "..0320....0210..",
        "..0320....0210..",
        "..0210....0210..",
        "..0210....0110..",
        "..0000....0000..",
        "..0yo0....0Cc0..",
        "..0oR0....0cB0..",
        "..0Rr0....0Bb0..",
        "..0000....0000..",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 8. ITEM: tungsten_carbide.png
# Ultra-dense chamfered dark-gunmetal Tungsten Carbide sintered block/ingot
# with razor-sharp bright specular bevel!
# ---------------------------------------------------------------------------
def make_tungsten_carbide(P: dict) -> Image.Image:
    rb = P["rubber"]
    ci = P["cast_iron"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # ultra-deep gunmetal outline
        "1": rb[1],  # dark sintered gunmetal right/bottom plane
        "2": ci[1],  # dark tungsten-carbide side plane
        "3": ci[2],  # mid tungsten-carbide face
        "4": ci[3],  # sunlit gunmetal top plane
        "5": ci[4],  # bright metallic chamfer
        "s": gl[3],  # razor-sharp cool specular bevel
        "W": gl[4],  # brightest carbide edge glint
    }
    grid = [
        "................",
        "................",
        "................",
        ".......000000...",
        ".....00Wssss50..",
        "...00Ws54444520.",
        "..0Ws5444445210.",
        ".0Ws54444552110.",
        ".03s55555221110.",
        ".03322222111100.",
        ".022211111100...",
        "..001111100.....",
        "....00000.......",
        "................",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("entity/ferrofluid_slime.png", make_ferrofluid_slime, (64, 32)),
    ("block/sintering_press_side.png", make_sintering_press_side, (16, 16)),
    ("block/sintering_press_active.png", make_sintering_press_active, (16, 16)),
    ("block/sintering_press_top.png", make_sintering_press_top, (16, 16)),
    ("item/ferrofluid_slime_spawn_egg.png", make_ferrofluid_slime_spawn_egg, (16, 16)),
    ("item/ferrofluid.png", make_ferrofluid, (16, 16)),
    ("item/ceramic_magnet.png", make_ceramic_magnet, (16, 16)),
    ("item/tungsten_carbide.png", make_tungsten_carbide, (16, 16)),
]

HERO_REFS = [
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: furnace_clay", "block/furnace_clay.png"),
    ("REF: brass_ingot", "item/brass_ingot.png"),
    ("REF: lab_glass", "item/lab_glass.png"),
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
    tile = 16 * scale  # 64px for 16x16 assets
    cols = 4
    cell_w = 210
    cell_h = 104
    pad = 16
    header_h = 34

    # Entity sprite banner row at bottom (64x32 @ 4x = 256x128)
    entity_rel = "entity/ferrofluid_slime.png"
    grid_entries: list[tuple[str, Path, bool]] = []
    for label, rel in HERO_REFS:
        grid_entries.append((label, TEX_DIR / rel, True))
    for rel, _, size in GENERATORS:
        if size == (16, 16):
            grid_entries.append((Path(rel).stem, TEX_DIR / rel, False))

    rows = (len(grid_entries) + cols - 1) // cols
    entity_banner_h = 128 + 38
    width = pad * 2 + cols * cell_w
    height = pad * 2 + header_h + rows * cell_h + entity_banner_h

    sheet = Image.new("RGBA", (width, height), (24, 26, 30, 255))
    draw = ImageDraw.Draw(sheet)
    draw.text(
        (pad, pad),
        "Imperfect Materials - Iteration 14 Art Contact Sheet (4x nearest-neighbor)",
        fill=(230, 232, 236, 255),
    )

    for idx, (label, path, is_hero) in enumerate(grid_entries):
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
        draw.text((x0 + 8, ty + tile + 8), label[:28], fill=text_col)

    # Entity texture (64x32 @ 4x = 256x128)
    ey = pad + header_h + rows * cell_h + 6
    ex = pad + 8
    ew, eh = 64 * scale, 32 * scale
    draw.rectangle([ex - 2, ey - 2, ex + ew + 1, ey + eh + 1], outline=(88, 172, 217, 255), width=1)
    cb = draw_checkerboard(ew, eh, cell=8)
    ent_im = Image.open(TEX_DIR / entity_rel).convert("RGBA").resize((ew, eh), Image.Resampling.NEAREST)
    cb.alpha_composite(ent_im)
    sheet.paste(cb, (ex, ey))
    draw.text((ex, ey + eh + 8), "entity/ferrofluid_slime (64x32 @ 4x)", fill=(200, 224, 236, 255))

    CONTACT_SHEET_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONTACT_SHEET_PATH, "PNG")


def verify_textures(P: dict) -> None:
    allowed_rgb = set()
    for ramp in P.values():
        for rgba in ramp:
            allowed_rgb.add(rgba[:3])

    for rel, _, expected_size in GENERATORS:
        im = Image.open(TEX_DIR / rel).convert("RGBA")
        assert im.size == expected_size, f"{rel} has size {im.size}, expected {expected_size}"
        for r, g, b, a in im.getdata():
            if a == 0:
                continue
            if (r, g, b) == (0, 0, 0):
                raise AssertionError(f"Pure black #000000 found in {rel}")
            if (r, g, b) not in allowed_rgb:
                raise AssertionError(f"Non-palette RGB {(r, g, b)} in {rel}")


def main() -> None:
    P = load_palette()
    for rel, fn, _ in GENERATORS:
        out = TEX_DIR / rel
        out.parent.mkdir(parents=True, exist_ok=True)
        img = fn(P)
        img.save(out, "PNG")
    verify_textures(P)
    build_contact_sheet()
    print(f"Generated {len(GENERATORS)} textures and contact sheet at {CONTACT_SHEET_PATH}")


if __name__ == "__main__":
    main()
