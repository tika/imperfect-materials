#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Age 1 Materials Science & Alloy Crucible expansion.

Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted ramps.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "age1_crucible_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    ramps = {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}

    # Age 1 expansion ramps (strictly hue-shifted, zero #000000)
    ramps["sulfur"] = [
        hex_to_rgba("#786314"),  # 0: shadow / outline
        hex_to_rgba("#ad941c"),  # 1: dark
        hex_to_rgba("#dbc428"),  # 2: mid
        hex_to_rgba("#f2e249"),  # 3: light
        hex_to_rgba("#fff799"),  # 4: highlight
    ]
    ramps["firebrick"] = [
        hex_to_rgba("#785c3a"),  # 0: shadow / mortar / outline
        hex_to_rgba("#9e7c4e"),  # 1: dark
        hex_to_rgba("#c29e68"),  # 2: mid
        hex_to_rgba("#dec08a"),  # 3: light
        hex_to_rgba("#f2dcb0"),  # 4: highlight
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
# 1. ITEM: sulfur.png (Volcanic lemon-canary sulfur crystal cluster)
# ---------------------------------------------------------------------------
def make_item_sulfur(P: dict) -> Image.Image:
    """Bright lemon-canary volcanic sulfur crystal cluster with angular facets."""
    s = P["sulfur"]
    legend = {".": TRANSPARENT, "0": s[0], "1": s[1], "2": s[2], "3": s[3], "4": s[4]}
    grid = [
        "................",
        ".......00.......",
        "......0440......",
        ".....043320..00.",
        "..00.043220.0430",
        ".044003321004320",
        ".043203221043210",
        ".032102210432110",
        "..0210110332110.",
        "..010443322110..",
        "..02043322110...",
        "...0233221100...",
        "...012211100....",
        "....0111100.....",
        ".....00000......",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2. ITEM: bone_ash.png (Calcined off-white bone-ash powder mound)
# ---------------------------------------------------------------------------
def make_item_bone_ash(P: dict) -> Image.Image:
    """Soft chalky off-white calcined bone-ash powder mound with subtle dust specks."""
    lc = P["latex_cream"]
    legend = {".": TRANSPARENT, "0": lc[0], "1": lc[1], "2": lc[2], "3": lc[3], "4": lc[4]}
    grid = [
        "................",
        "................",
        "................",
        "......0000......",
        ".....044320.....",
        "....04433210....",
        "...0443332210...",
        "..04333322210...",
        "..033332221110..",
        ".0333222211110..",
        ".0222221111100..",
        ".011111111100...",
        "..0000000000..1.",
        "....1....0..1...",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 3. ITEM: unfired_crucible.png (Raw damp grey-tan clay vessel cup)
# ---------------------------------------------------------------------------
def make_item_unfired_crucible(P: dict) -> Image.Image:
    """Raw damp grey-tan clay crucible cup with thick rim and hollow interior."""
    hb = P["hevea_bark"]
    legend = {".": TRANSPARENT, "0": hb[0], "1": hb[1], "2": hb[2], "3": hb[3], "4": hb[4]}
    grid = [
        "................",
        "................",
        "....00000000....",
        "..004433322100..",
        ".04431000012210.",
        ".03210000001210.",
        ".04322111122110.",
        "..033222221110..",
        "..033222211110..",
        "..03222221110...",
        "...0222211110...",
        "...022211110....",
        "...011111100....",
        "....0111100.....",
        ".....00000......",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 4. ITEM: clay_crucible.png (Fired terracotta refractory crucible pot)
# ---------------------------------------------------------------------------
def make_item_clay_crucible(P: dict) -> Image.Image:
    """Fired terracotta refractory crucible pot with thick rim and hollow top."""
    cl = P["clay"]
    rb = P["rubber"]
    legend = {
        ".": TRANSPARENT,
        "0": cl[0], "1": cl[1], "2": cl[2], "3": cl[3], "4": cl[4],
        "k": rb[1],
    }
    grid = [
        "................",
        "................",
        "....00000000....",
        "..004443322100..",
        ".04431kkkk12210.",
        ".03210kkkk01210.",
        ".04432222222110.",
        "..043322221110..",
        "..033222211110..",
        "..03322221110...",
        "...0322211110...",
        "...022211110....",
        "...011111100....",
        "....0111100.....",
        ".....00000......",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. ITEM: firebrick.png (Dense cream-ochre refractory firebrick)
# ---------------------------------------------------------------------------
def make_item_firebrick(P: dict) -> Image.Image:
    """Dense cream-ochre refractory firebrick with crisp beveled top & side planes."""
    fb = P["firebrick"]
    legend = {".": TRANSPARENT, "0": fb[0], "1": fb[1], "2": fb[2], "3": fb[3], "4": fb[4]}
    grid = [
        "................",
        "................",
        "................",
        "........0000....",
        "......0044330...",
        "....0044433320..",
        "..004433332210..",
        ".0443333222110..",
        ".0322222211100..",
        ".0222221111010..",
        ".0221111100110..",
        "..00111001110...",
        "....00011100....",
        "......0000......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6. ITEM: bronze_pickaxe.png (Hardened Bronze pickaxe)
# ---------------------------------------------------------------------------
def make_item_bronze_pickaxe(P: dict) -> Image.Image:
    """Hardened Bronze pickaxe: bronze_brass head + hevea_bark handle + cast_iron collar."""
    br = P["bronze_brass"]
    hb = P["hevea_bark"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": br[0], "1": br[1], "2": br[2], "3": br[3], "4": br[4],
        "a": hb[0], "b": hb[1], "c": hb[2], "d": hb[3],
        "i": ci[0], "j": ci[2], "k": ci[4],
    }
    grid = [
        "................",
        ".....00000......",
        "....04443200....",
        ".....00343210...",
        "........0i4320..",
        "........ikj210..",
        ".......adj0210..",
        "......adca.0210.",
        ".....adca...010.",
        "....adca.....00.",
        "...adca.........",
        "..adca..........",
        ".adba...........",
        ".aba............",
        "..a.............",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 7. ITEM: pyrometer.png (Brass analog workshop pyrometer probe)
# ---------------------------------------------------------------------------
def make_item_pyrometer(P: dict) -> Image.Image:
    """Brass circular dial housing + glass face + ember needle + cast_iron probe rod."""
    br = P["bronze_brass"]
    gl = P["glass"]
    em = P["ember"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": br[0], "1": br[1], "2": br[2], "3": br[3], "4": br[4],
        "g": gl[1], "h": gl[3], "w": gl[4],
        "r": em[2], "e": em[4],
        "i": ci[0], "j": ci[2], "k": ci[3], "l": ci[4],
    }
    grid = [
        "................",
        "........0000....",
        "......00443200..",
        ".....043wwhh210.",
        ".....04whhreh10.",
        ".....03whrghg10.",
        ".....02ghhgg110.",
        "......02111100..",
        ".....il00000....",
        "....ilk0........",
        "...ilji.........",
        "..ilji..........",
        ".ilji...........",
        ".iji............",
        ".ii.............",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 8. BLOCK: crucible_clay_wall.png (Fired terracotta crucible furnace wall)
# ---------------------------------------------------------------------------
def make_crucible_clay_wall(P: dict) -> Image.Image:
    """Thick fired terracotta crucible wall with riveted cast-iron reinforcement bands.
    Designed to read cleanly full 16x16 AND cropped to [3,3,13,12].
    """
    cl = P["clay"]
    ci = P["cast_iron"]
    legend = {
        "0": cl[0], "1": cl[1], "2": cl[2], "3": cl[3], "4": cl[4],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3], "e": ci[4],
    }
    grid = [
        "4443333333333221",
        "3222232222322210",
        "3232222232222110",
        "edddedddedddeddb",
        "accbaccbaccbacc0",
        "3332222322222110",
        "3222322222322210",
        "2221222212222110",
        "3222223222222210",
        "2232222223221110",
        "edddedddedddeddb",
        "accbaccbaccbacc0",
        "2222322222322110",
        "2212222122221100",
        "1111211112111000",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 9. BLOCK: crucible_brick_wall.png (Dense ochre firebrick crucible wall)
# ---------------------------------------------------------------------------
def make_crucible_brick_wall(P: dict) -> Image.Image:
    """Upgraded dense ochre refractory firebrick furnace body with cast-iron bands."""
    fb = P["firebrick"]
    ci = P["cast_iron"]
    legend = {
        "0": fb[0], "1": fb[1], "2": fb[2], "3": fb[3], "4": fb[4],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3], "e": ci[4],
    }
    grid = [
        "4333210443321043",
        "3222110332211032",
        "0000000000000000",
        "edddedddedddeddb",
        "accbaccbaccbacc0",
        "3210443322104432",
        "2110332221103321",
        "0000000000000000",
        "4433210443321043",
        "3222110332211032",
        "edddedddedddeddb",
        "accbaccbaccbacc0",
        "3210443322104432",
        "2110322211103221",
        "1110211111002111",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 10. BLOCK: crucible_cracked.png (Thermal-shock cracked terracotta wall)
# ---------------------------------------------------------------------------
def make_crucible_cracked(P: dict) -> Image.Image:
    """Terracotta crucible wall with unmistakable dark jagged thermal-shock cracks & ember glow."""
    cl = P["clay"]
    ci = P["cast_iron"]
    rb = P["rubber"]
    em = P["ember"]
    legend = {
        "0": cl[0], "1": cl[1], "2": cl[2], "3": cl[3], "4": cl[4],
        "a": ci[0], "b": ci[1], "c": ci[2], "d": ci[3], "e": ci[4],
        "k": rb[0],
        "p": em[1], "q": em[2], "r": em[3], "s": em[4],
    }
    grid = [
        "4443333333333221",
        "3222232222322210",
        "323222k232222110",
        "edddedkdedddeddb",
        "accbakqkbaccacc0",
        "33322kqrk2222110",
        "3222kqrskk222210",
        "22212kqrqrk22110",
        "322222kpsqrk2210",
        "22322kqk2kpk1110",
        "edddkqpdedkdeddb",
        "accbakkbbckbacc0",
        "222232k2222k2110",
        "2212222122221100",
        "1111211112111000",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 11. BLOCK: crucible_molten.png (Glowing molten metal pool)
# ---------------------------------------------------------------------------
def make_crucible_molten(P: dict) -> Image.Image:
    """Glowing molten metal pool using ember ramp swirls.
    Reads cleanly both full 16x16 and cropped to [4,4,12,12].
    """
    em = P["ember"]
    legend = {"0": em[0], "1": em[1], "2": em[2], "3": em[3], "4": em[4]}
    grid = [
        "0112221112221100",
        "1223322122332210",
        "1233432223433211",
        "2234433233443221",
        "2334332234433221",
        "2344321234432211",
        "1233222344322321",
        "1222233443323432",
        "2232344432234432",
        "2343443221234321",
        "1234432212333221",
        "1233322223432210",
        "1223322334322110",
        "0122233433221100",
        "0112223322211000",
        "0011122221110000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 12. BLOCK: crucible_lid.png (Heavy riveted cast-iron sealing lid)
# ---------------------------------------------------------------------------
def make_crucible_lid(P: dict) -> Image.Image:
    """Heavy riveted cast-iron sealing lid with bronze_brass center handle flange.
    Reads cleanly both full 16x16 and cropped to [3,3,13,13].
    """
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    legend = {
        "0": ci[0], "1": ci[1], "2": ci[2], "3": ci[3], "4": ci[4],
        "a": br[0], "b": br[1], "c": br[2], "d": br[3], "e": br[4],
    }
    grid = [
        "4333333333333331",
        "3222222222222220",
        "3211111111111120",
        "3214333333333120",
        "3213412222412120",
        "3213102222102120",
        "321322eeda222120",
        "321322edca222120",
        "321322dcba222120",
        "321322abaa222120",
        "3213412222412120",
        "3213102222102120",
        "3212222222222120",
        "3211111111111120",
        "3222222222222220",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("item/sulfur.png", make_item_sulfur),
    ("item/bone_ash.png", make_item_bone_ash),
    ("item/unfired_crucible.png", make_item_unfired_crucible),
    ("item/clay_crucible.png", make_item_clay_crucible),
    ("item/firebrick.png", make_item_firebrick),
    ("item/bronze_pickaxe.png", make_item_bronze_pickaxe),
    ("item/pyrometer.png", make_item_pyrometer),
    ("block/crucible_clay_wall.png", make_crucible_clay_wall),
    ("block/crucible_brick_wall.png", make_crucible_brick_wall),
    ("block/crucible_cracked.png", make_crucible_cracked),
    ("block/crucible_molten.png", make_crucible_molten),
    ("block/crucible_lid.png", make_crucible_lid),
]

HERO_REFS = [
    ("HERO: furnace_clay", "block/furnace_clay.png"),
    ("HERO: cast_iron", "block/workshop_cast_iron.png"),
    ("HERO: raw_malachite", "item/raw_malachite.png"),
    ("HERO: bronze_ingot", "item/bronze_ingot.png"),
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
    cell_w = 152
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
        "Imperfect Materials - Age 1 Alloy Crucible Art Contact Sheet (4x nearest-neighbor)",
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
        draw.text((x0 + 6, ty + tile + 6), label[:22], fill=text_col)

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
