#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Ores (Tin/Cassiterite, Zinc/Sphalerite), Raw Minerals, and Furnace/Roasting-Oven textures.

Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted ramps.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "ores_furnace_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    ramps = {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}

    # Dedicated hue-shifted mineral, stone, mortar, and weathered patina ramps
    # (no #000000, harmonized with palette.json)
    ramps["stone"] = [
        hex_to_rgba("#585c61"),  # 0: deep strata / pocket shadow
        hex_to_rgba("#6b6f74"),  # 1: dark stone layer
        hex_to_rgba("#7c8085"),  # 2: mid stone layer
        hex_to_rgba("#8f9396"),  # 3: light stone ridge
    ]
    ramps["cassiterite"] = [
        hex_to_rgba("#2c2524"),  # 0: warm dark charcoal-brown outline / shadow
        hex_to_rgba("#473d3a"),  # 1: dark cassiterite charcoal-brown
        hex_to_rgba("#6a625e"),  # 2: warm pewter midtone
        hex_to_rgba("#9c9994"),  # 3: silvery-pewter crystal plane
        hex_to_rgba("#d4d3cc"),  # 4: sharp top-left specular pewter glint
        hex_to_rgba("#f0efe8"),  # 5: pinpoint crystal highlight
    ]
    ramps["tin_matrix"] = [
        hex_to_rgba("#3d2f2b"),  # 0: dark warm host-rock shadow
        hex_to_rgba("#5c463d"),  # 1: mid earthy host-rock
        hex_to_rgba("#7a5e50"),  # 2: light warm host-rock
    ]
    ramps["sphalerite"] = [
        hex_to_rgba("#202938"),  # 0: cool deep slate outline / shadow
        hex_to_rgba("#34445c"),  # 1: dark gunmetal blue-slate
        hex_to_rgba("#536b87"),  # 2: cool steel-blue midtone
        hex_to_rgba("#8aa6bf"),  # 3: bright blue-silver shard face
        hex_to_rgba("#c2dae8"),  # 4: ice-silver highlight
        hex_to_rgba("#e6f3fa"),  # 5: pinpoint crystal glint
    ]
    ramps["zinc_matrix"] = [
        hex_to_rgba("#2a2f3a"),  # 0: dark cool slate host-rock
        hex_to_rgba("#3f4654"),  # 1: mid slate host-rock
        hex_to_rgba("#5a6270"),  # 2: light slate host-rock
    ]
    ramps["patina"] = [
        hex_to_rgba("#2b4744"),  # 0: deep oxidized teal shadow
        hex_to_rgba("#3c635e"),  # 1: dark verdigris
        hex_to_rgba("#527f77"),  # 2: mid weathered patina
        hex_to_rgba("#6f9c91"),  # 3: light dusty verdigris
        hex_to_rgba("#94b8ad"),  # 4: chalky oxidized highlight
    ]
    ramps["mortar"] = [
        hex_to_rgba("#4a332b"),  # 0: deep mortar shadow
        hex_to_rgba("#5c4136"),  # 1: refractory mortar joint
    ]
    return ramps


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
# 1. ITEM: raw_tin.png (Cassiterite crystal cluster)
# ---------------------------------------------------------------------------
def make_raw_tin(P: dict) -> Image.Image:
    """Crisp crystalline Cassiterite cluster: heavy dark charcoal-brown & silvery-pewter
    crystal facets with sharp top-left specular glints and warm dark outline.
    """
    t = P["cassiterite"]
    m = P["tin_matrix"]
    legend = {
        ".": TRANSPARENT,
        "0": t[0], "1": t[1], "2": t[2], "3": t[3], "4": t[4], "5": t[5],
        "a": m[0], "b": m[1], "c": m[2],
    }
    grid = [
        "................",
        "......0000......",
        ".....045430.....",
        "...000332210....",
        "..04530221100...",
        "..033210104430..",
        ".00221100432210.",
        ".04431045321110.",
        ".033210332110b0.",
        ".0211032210ccb0.",
        "..01002110ccba..",
        "..0ba0110bbba...",
        "...0ab00bbba0...",
        "....0aabbaa0....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2. ITEM: raw_zinc.png (Sphalerite mineral cluster)
# ---------------------------------------------------------------------------
def make_raw_zinc(P: dict) -> Image.Image:
    """Crisp Sphalerite mineral cluster: cool blue-silver & gunmetal angular crystal
    shards with bright ice-silver highlights and cool slate outline.
    """
    z = P["sphalerite"]
    r = P["zinc_matrix"]
    legend = {
        ".": TRANSPARENT,
        "0": z[0], "1": z[1], "2": z[2], "3": z[3], "4": z[4], "5": z[5],
        "a": r[0], "b": r[1], "c": r[2],
    }
    grid = [
        "................",
        "........00......",
        ".......0450.....",
        "...00.04320..00.",
        "..045043210.0430",
        "..04303221004320",
        ".043203210453210",
        ".03210210433210.",
        ".0211010332210..",
        "..01045332110c0.",
        "..0a04322110cb0.",
        "...0a32210ccba..",
        "...0ab110bbba0..",
        "....0aabbaa00...",
        ".....00000......",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# Shared clean Minecraft-style layered stone base (#585c61..#8f9396)
# ---------------------------------------------------------------------------
STONE_BASE = [
    "2233322112223322",
    "1222211011222211",
    "2221122223332221",
    "3322233222221122",
    "2111222111222221",
    "1222233322211222",
    "2233222212222332",
    "2112211112332211",
    "1222332222221222",
    "2211221122112233",
    "3222222233222221",
    "2112233222111222",
    "1223322112222321",
    "2222112222332222",
    "3322222332221122",
    "2111222211122211",
]


def overlay_ore(base: list[str], overlay: list[str], legend: dict[str, tuple[int, int, int, int]]) -> Image.Image:
    merged = []
    for by, oy in zip(base, overlay):
        row = []
        for bc, oc in zip(by, oy):
            row.append(bc if oc == "." else oc)
        merged.append("".join(row))
    return render_grid(merged, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: tin_ore.png
# ---------------------------------------------------------------------------
def make_tin_ore(P: dict) -> Image.Image:
    """Clean layered stone embedded with distinct dark pewter/silvery Cassiterite pockets."""
    s = P["stone"]
    t = P["cassiterite"]
    legend = {
        "0": s[0], "1": s[1], "2": s[2], "3": s[3],
        "a": t[0], "b": t[1], "c": t[2], "d": t[3], "e": t[4], "f": t[5],
    }
    overlay = [
        "................",
        "..bc............",
        ".fedb.....bcd...",
        ".cbba....fedcb..",
        "..ba....ccbbba..",
        ".........bbaa...",
        ".....bcd........",
        "....fedcb.......",
        "....ccbbba..bc..",
        ".....bbaa..fedb.",
        "...........cbba.",
        "..bcd.......ba..",
        ".afedcb.........",
        "..cbbba..bcd....",
        "...baa..fedcb...",
        ".........bbba...",
    ]
    return overlay_ore(STONE_BASE, overlay, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: rich_tin_ore.png
# ---------------------------------------------------------------------------
def make_rich_tin_ore(P: dict) -> Image.Image:
    """Clean layered stone with a bold, broad diagonal Cassiterite mineral seam."""
    s = P["stone"]
    t = P["cassiterite"]
    legend = {
        "0": s[0], "1": s[1], "2": s[2], "3": s[3],
        "a": t[0], "b": t[1], "c": t[2], "d": t[3], "e": t[4], "f": t[5],
    }
    overlay = [
        "..........bc....",
        ".........fedb...",
        ".........cbba.cd",
        "..bc....dcbdcfed",
        ".fedb..fedccbbba",
        ".cbba.edccbbaaa.",
        "..aa.cdccbbaa...",
        "....fedccbba....",
        "..bdedccbbabbc..",
        ".fedccbba..fedb.",
        "edccbbbaa..cbba.",
        "dcbbbaa.....ba..",
        "cbbba...........",
        "bbaa....bc......",
        "aa.....fedb.....",
        ".......cbba.....",
    ]
    return overlay_ore(STONE_BASE, overlay, legend)


# ---------------------------------------------------------------------------
# 5. BLOCK: zinc_ore.png
# ---------------------------------------------------------------------------
def make_zinc_ore(P: dict) -> Image.Image:
    """Clean layered stone embedded with distinct cool blue-silver Sphalerite pockets."""
    s = P["stone"]
    z = P["sphalerite"]
    legend = {
        "0": s[0], "1": s[1], "2": s[2], "3": s[3],
        "a": z[0], "b": z[1], "c": z[2], "d": z[3], "e": z[4], "f": z[5],
    }
    overlay = [
        "................",
        "......bcd.......",
        ".....fedcb......",
        ".bc..ccbba..bc..",
        "fedb..baa..fedb.",
        "cbba.......cbba.",
        ".ba.........ba..",
        ".......bcd......",
        "..bcd.fedcb.....",
        ".fedcbccbba.....",
        ".ccbba.baa..bc..",
        "..baa......fedb.",
        "...........cbba.",
        "....bcd.....ba..",
        "...fedcb........",
        "...cbbba........",
    ]
    return overlay_ore(STONE_BASE, overlay, legend)


# ---------------------------------------------------------------------------
# 6. BLOCK: rich_zinc_ore.png
# ---------------------------------------------------------------------------
def make_rich_zinc_ore(P: dict) -> Image.Image:
    """Clean layered stone with a bold broad Sphalerite blue-silver mineral seam."""
    s = P["stone"]
    z = P["sphalerite"]
    legend = {
        "0": s[0], "1": s[1], "2": s[2], "3": s[3],
        "a": z[0], "b": z[1], "c": z[2], "d": z[3], "e": z[4], "f": z[5],
    }
    overlay = [
        "....bc..........",
        "...fedb.........",
        "cd.cbba.........",
        "fedcbba.....bc..",
        "abccdefb...fedb.",
        ".aabccdea..cbba.",
        "...abccdea..aa..",
        "....abbcdefb....",
        "..bc.abbccdea...",
        ".fedb.abccdebc..",
        ".cbba..abbcdefa.",
        "..ba....abbccdea",
        "........aabccdef",
        ".....bc..aaabccb",
        "....fedb....bbaa",
        "....cbba........",
    ]
    return overlay_ore(STONE_BASE, overlay, legend)


# ---------------------------------------------------------------------------
# 7. BLOCK: furnace_brick.png
# ---------------------------------------------------------------------------
def make_furnace_brick(P: dict) -> Image.Image:
    """Crisp, warm refractory firebrick masonry matching palette.json clay ramp
    with clean 1px mortar lines & top-left brick bevels.
    """
    cl = P["clay"]
    mo = P["mortar"]
    legend = {
        "0": cl[0], "1": cl[1], "2": cl[2], "3": cl[3], "4": cl[4],
        "m": mo[0], "n": mo[1],
    }
    grid = [
        "4333333m4333333m",
        "3222321m3221221m",
        "2112110m2211110m",
        "mnnnnnnmnnnnnnnm",
        "333m4333333m4333",
        "221m3232221m3212",
        "110m2121110m2111",
        "nnnmnnnnnnnmnnnn",
        "4333333m4333333m",
        "3212221m3222321m",
        "2111110m2112110m",
        "mnnnnnnmnnnnnnnm",
        "333m4333333m4333",
        "211m3221221m3222",
        "110m2211110m2110",
        "nnnmnnnnnnnmnnnn",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 8. BLOCK: furnace_iron.png
# ---------------------------------------------------------------------------
def make_furnace_iron(P: dict) -> Image.Image:
    """Clean riveted dark cast-iron plate matching workshop_cast_iron ramp.
    Includes a horizontal riveted band across rows 7-8 for roasting oven trim UVs.
    """
    ci = P["cast_iron"]
    legend = {str(i): ci[i] for i in range(5)}
    grid = [
        "4333333333333331",
        "3222222222222210",
        "3243222222224310",
        "3230222322223010",
        "3222222222212210",
        "3111111111111110",
        "3333333333333331",
        "3243222432224310",
        "3230222302223010",
        "3111111111111110",
        "3333333333333331",
        "3222322222222210",
        "3243222222224310",
        "3230222122223010",
        "3222222222222210",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 9. BLOCK: furnace_patina.png
# ---------------------------------------------------------------------------
def make_furnace_patina(P: dict) -> Image.Image:
    """Tasteful weathered oxidized-copper verdigris band matching copper + muted
    teal-patina ramp (no garish neon green).
    """
    cu = P["copper"]
    pt = P["patina"]
    legend = {
        "0": cu[0], "1": cu[1], "2": cu[2], "3": cu[3], "4": cu[4],
        "a": pt[0], "b": pt[1], "c": pt[2], "d": pt[3], "e": pt[4],
    }
    grid = [
        "edddcc43333ccddb",
        "dccbb2223222bcba",
        "cb221112211221ba",
        "a00000a0000a000a",
        "433ccddcc433ccdb",
        "222bccbb22222cba",
        "000a000a0000a00a",
        "edddccedddccddcb",
        "dccbbccbbccbbcca",
        "a0000a0000a0000a",
        "ddcc433333ccddcb",
        "cbb22212222bccba",
        "b21111221111b2ba",
        "a00000a00000a00a",
        "33ccdd4333ccdddb",
        "00abbb0000abbbba",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 10. BLOCK: furnace_soot.png
# ---------------------------------------------------------------------------
def make_furnace_soot(P: dict) -> Image.Image:
    """Clean dark heat-stained refractory stone/soot using cool charcoal-slate ramp
    with subtle vertical soot gradient (darker smoke stain at top).
    """
    rb = P["rubber"]
    ci = P["cast_iron"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3],
    }
    grid = [
        "1000010000010000",
        "0010000100000100",
        "0100001000100001",
        "0000100001000010",
        "1101110111101100",
        "1121111121111110",
        "0111011111011100",
        "0000000000000000",
        "2221222221222210",
        "1a22112a22112210",
        "111111a111111a10",
        "0000000000000000",
        "2b222b22222b2210",
        "bcbc2bbcb2bbcb10",
        "aaba1aaba1aaba00",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 11. BLOCK: furnace_cold.png
# ---------------------------------------------------------------------------
def make_furnace_cold(P: dict) -> Image.Image:
    """Dark recessed fire-grate vent slats (clean horizontal iron louvers).
    Row 0 is a dark recessed vent slit so roasting_oven [0,0,4,1] reads cleanly.
    """
    rb = P["rubber"]
    ci = P["cast_iron"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3], "e": ci[4],
    }
    grid = [
        "0000000000000000",
        "0111111111111110",
        "cddddddddddddddc",
        "abbbbbbbbbbbbbba",
        "0000000000000000",
        "0111111111111110",
        "ceddddddddddddec",
        "abbbbbbbbbbbbbba",
        "0000000000000000",
        "0111111111111110",
        "cddddddddddddddc",
        "abbbbbbbbbbbbbba",
        "0000000000000000",
        "0111111111111110",
        "ceddddddddddddec",
        "aaaaaaaaaaaaaaaa",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 12. BLOCK: furnace_embers.png
# ---------------------------------------------------------------------------
def make_furnace_embers(P: dict) -> Image.Image:
    """Glowing recessed fire-grate vent with warm ember ramp coals visible behind
    horizontal iron slats. Row 0 exposes glowing coals for roasting_oven_lit [0,0,4,1].
    """
    em = P["ember"]
    ci = P["cast_iron"]
    legend = {
        "0": em[0], "1": em[1], "2": em[2], "3": em[3], "4": em[4],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3],
    }
    grid = [
        "2343212343212331",
        "1232101233212210",
        "bccccccccccccccb",
        "0aaaaaaaaaaaaaa0",
        "1233212344321221",
        "0122101233210110",
        "bccccccccccccccb",
        "0aaaaaaaaaaaaaa0",
        "2344322344322331",
        "1233211233211220",
        "bccccccccccccccb",
        "0aaaaaaaaaaaaaa0",
        "2344323444322342",
        "1233212343211231",
        "bccccccccccccccb",
        "aaaaaaaaaaaaaaaa",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("item/raw_tin.png", make_raw_tin),
    ("item/raw_zinc.png", make_raw_zinc),
    ("block/tin_ore.png", make_tin_ore),
    ("block/rich_tin_ore.png", make_rich_tin_ore),
    ("block/zinc_ore.png", make_zinc_ore),
    ("block/rich_zinc_ore.png", make_rich_zinc_ore),
    ("block/furnace_brick.png", make_furnace_brick),
    ("block/furnace_iron.png", make_furnace_iron),
    ("block/furnace_patina.png", make_furnace_patina),
    ("block/furnace_soot.png", make_furnace_soot),
    ("block/furnace_cold.png", make_furnace_cold),
    ("block/furnace_embers.png", make_furnace_embers),
]

HERO_REFS = [
    ("REF: raw_malachite", "item/raw_malachite.png"),
    ("REF: raw_chalcopyrite", "item/raw_chalcopyrite.png"),
    ("REF: furnace_clay", "block/furnace_clay.png"),
    ("REF: cast_iron", "block/workshop_cast_iron.png"),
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
    cell_w = 148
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
        "Imperfect Materials - Ores & Furnace Redraw Contact Sheet (4x nearest-neighbor)",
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
        im = Image.open(path).convert("RGBA").resize((tile, tile), Image.Resampling.NEAREST)
        cb.alpha_composite(im)
        sheet.paste(cb, (tx, ty))

        text_col = (242, 190, 73, 255) if is_hero else (200, 205, 212, 255)
        draw.text((x0 + 6, ty + tile + 6), label[:22], fill=text_col)

    CONTACT_SHEET_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONTACT_SHEET_PATH, "PNG")


def verify_textures(P: dict) -> None:
    allowed = {TRANSPARENT}
    for ramp in P.values():
        allowed.update(ramp)
    for rel, _ in GENERATORS:
        im = Image.open(TEX_DIR / rel).convert("RGBA")
        assert im.size == (16, 16), f"{rel} has size {im.size}"
        for px in im.getdata():
            if px == (0, 0, 0, 255):
                raise AssertionError(f"Pure black #000000 found in {rel}")
            if px not in allowed:
                raise AssertionError(f"Non-palette color {px} in {rel}")


def main() -> None:
    P = load_palette()
    for rel, fn in GENERATORS:
        out = TEX_DIR / rel
        out.parent.mkdir(parents=True, exist_ok=True)
        img = fn(P)
        img.save(out, "PNG")
    verify_textures(P)
    build_contact_sheet()
    print(f"Generated {len(GENERATORS)} textures and contact sheet at {CONTACT_SHEET_PATH}")


if __name__ == "__main__":
    main()
