#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials.
Every pixel comes strictly from the locked 5-step hue-shifted ramps in palette.json.
Zero random RGB noise. Consistent top-left lighting.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "contact_sheet.png"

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


def make_water_pump_casing(P: dict) -> Image.Image:
    """Riveted cast-iron industrial housing matching workshop_cast_iron.png."""
    ci = P["cast_iron"]
    # 0=shadow, 1=dark, 2=mid, 3=light, 4=highlight
    grid = [
        "4333333333333331",
        "3111111111111110",
        "3143222222224310",
        "3130222322223010",
        "3122222222212210",
        "3122322222222210",
        "3122222122222210",
        "3111111111111110",
        "3133333333333310",
        "3122222223222210",
        "3122212222222210",
        "3122222222322210",
        "3143222222224310",
        "3130222122223010",
        "3133333333333310",
        "1000000000000000",
    ]
    return render_grid(grid, {str(i): ci[i] for i in range(5)})


def make_water_pump_seam(P: dict) -> Image.Image:
    """Copper flange seam with crisp leaking water beads & blue wet sheen.
    Repeats on a 4px vertical rhythm so both 2px UV strips [0,0,14,2] and 4x4 [0,0,4,4] read clearly.
    """
    cu = P["copper"]
    bl = P["fluid_blue"]
    legend = {
        "0": cu[0], "1": cu[1], "2": cu[2], "3": cu[3], "4": cu[4],
        "b": bl[1], "c": bl[2], "d": bl[3], "e": bl[4],
    }
    grid = [
        "433c433333c43332",
        "10de10110de10110",
        "22cb22212cb22211",
        "000b000000b00000",
        "433333c433333c42",
        "10110de10110de10",
        "22212cb22221cb21",
        "000000b000000b00",
        "43c433333c433332",
        "0de10110de101100",
        "2cb22212cb222121",
        "00b000000b000000",
        "43333c433333c432",
        "1010de10110de100",
        "2221cb22212cb221",
        "00000b000000b000",
    ]
    return render_grid(grid, legend)


def make_rubber_gasket_seal(P: dict) -> Image.Image:
    """Matte vulcanized dark blue-charcoal rubber band with subtle specular ridge."""
    rb = P["rubber"]
    grid = [
        "3443333443333433",
        "2222122222212222",
        "1121111211111211",
        "0000000000000000",
        "3334433334433333",
        "2122222222222122",
        "1112111112111111",
        "0000000000000000",
        "3433334433334433",
        "2222122222122222",
        "1211112111111211",
        "0000000000000000",
        "3344333344333343",
        "2222212222221222",
        "1112111121111121",
        "0000000000000000",
    ]
    return render_grid(grid, {str(i): rb[i] for i in range(5)})


def make_dynamo_coil(P: dict) -> Image.Image:
    """Cleanly shaded wound copper coils using furnace_copper ramp.
    8px horizontal period x 2px vertical wire turn so [0,0,8,8] and [0,0,10,8] tile seamlessly.
    """
    cu = P["copper"]
    row_top = "2344321023443210"
    row_bot = "1223210012232100"
    grid = []
    for y in range(16):
        if y % 2 == 0:
            grid.append(row_top)
        else:
            grid.append(row_bot)
    return render_grid(grid, {str(i): cu[i] for i in range(5)})


def make_dynamo_coil_active(P: dict) -> Image.Image:
    """Energized bright copper coils with warm amber glow."""
    cu = P["copper"]
    am = P["energy_amber"]
    legend = {
        "0": cu[0], "1": cu[1], "2": cu[2], "3": cu[3], "4": cu[4],
        "a": am[1], "b": am[2], "c": am[3], "d": am[4],
    }
    row_top = "3bcddc313bcddc31"
    row_bot = "2a3cb2a02a3cb2a0"
    grid = [row_top if y % 2 == 0 else row_bot for y in range(16)]
    return render_grid(grid, legend)


def make_cable_warm(P: dict) -> Image.Image:
    """Rubber cable jacket with subtle warm copper-brown heat bands (4px rhythm for 4x4/6x6 UVs)."""
    rb = P["rubber"]
    cu = P["copper"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4],
        "a": cu[0], "b": cu[1], "c": cu[2],
    }
    grid = [
        "3221322132213221",
        "2110211021102110",
        "bccaabccabccaabc",
        "0110011001100110",
        "3221322132213221",
        "2110211021102110",
        "cbbaacbbaacbbaac",
        "0110011001100110",
        "3221322132213221",
        "2110211021102110",
        "bccaabccabccaabc",
        "0110011001100110",
        "3221322132213221",
        "2110211021102110",
        "cbbaacbbaacbbaac",
        "0110011001100110",
    ]
    return render_grid(grid, legend)


def make_cable_hot(P: dict) -> Image.Image:
    """Overloaded glowing orange-red ember bands through dark rubber."""
    rb = P["rubber"]
    em = P["ember"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2],
        "a": em[0], "b": em[1], "c": em[2], "d": em[3], "e": em[4],
    }
    grid = [
        "2110211021102110",
        "abcbabcbabcbabcb",
        "cdedcdedcdedcded",
        "a00aa00aa00aa00a",
        "2110211021102110",
        "bcbaabcbabcbabcb",
        "dedcdedcdedcdedc",
        "a00aa00aa00aa00a",
        "2110211021102110",
        "abcbabcbabcbabcb",
        "cdedcdedcdedcded",
        "a00aa00aa00aa00a",
        "2110211021102110",
        "bcbaabcbabcbabcb",
        "dedcdedcdedcdedc",
        "a00aa00aa00aa00a",
    ]
    return render_grid(grid, legend)


def make_cable_burned(P: dict) -> Image.Image:
    """Charred sooty jacket with cracked exposed dull copper core."""
    rb = P["rubber"]
    ci = P["cast_iron"]
    cu = P["copper"]
    legend = {
        "0": rb[0], "1": rb[1], "s": ci[1],
        "a": cu[0], "b": cu[1], "c": cu[2],
    }
    grid = [
        "10s0100010s01001",
        "000a0010000ab000",
        "01ab100s01abc100",
        "100c0010100a00s0",
        "0s0b010000100100",
        "001a000s00ab0010",
        "100010ab100c1000",
        "00s001bc001a0s01",
        "1001000a01001000",
        "0100s010000ab010",
        "00ab000101abc000",
        "10bc10s0100a00s0",
        "000a01000s001001",
        "0s10000100ab0100",
        "100010ab100c0000",
        "001001ba00100s01",
    ]
    return render_grid(grid, legend)


def make_lamp_glass_off(P: dict) -> Image.Image:
    """Frosted cool glass pane with 1px iron frame & crisp diagonal glass highlights."""
    ci = P["cast_iron"]
    gl = P["glass"]
    legend = {
        "I": ci[0], "i": ci[1], "H": ci[3], "K": ci[4],
        "0": gl[0], "1": gl[1], "2": gl[2], "3": gl[3], "4": gl[4],
    }
    grid = [
        "KHHHHHHHHHHHHHHi",
        "H00000000000000I",
        "H02343222222111I",
        "H03432223221111I",
        "H04322234321111I",
        "H03222343221111I",
        "H02223432221111I",
        "H02222322221111I",
        "H02222222221111I",
        "H02222211221111I",
        "H02222122121111I",
        "H02211111111111I",
        "H01111111111110I",
        "H01111111111100I",
        "H01111111111000I",
        "iIIIIIIIIIIIIIII",
    ]
    return render_grid(grid, legend)


def make_lamp_glass_on(P: dict) -> Image.Image:
    """Bright warm incandescent filament glow with soft golden bloom."""
    ci = P["cast_iron"]
    am = P["energy_amber"]
    legend = {
        "I": ci[0], "i": ci[1], "H": ci[3],
        "0": am[0], "1": am[1], "2": am[2], "3": am[3], "4": am[4],
    }
    grid = [
        "HHHHHHHHHHHHHHHi",
        "H01122222222110I",
        "H12233333333221I",
        "H12333444433321I",
        "H23344444444332I",
        "H23344444444332I",
        "H23444444444432I",
        "H23444444444432I",
        "H23444444444432I",
        "H23444444444432I",
        "H23344444444332I",
        "H23344444444332I",
        "H12333444433321I",
        "H12233333333221I",
        "H01122222222110I",
        "iIIIIIIIIIIIIIII",
    ]
    return render_grid(grid, legend)


def make_port_fluid(P: dict) -> Image.Image:
    """Industrial BLUE fluid port: cast-iron outer bevel, bright cobalt/cyan flange ring,
    dark recessed pipe bore with top-left lip highlight.
    Designed to read cleanly both full 16x16 AND cropped to [4,4,12,12].
    """
    ci = P["cast_iron"]
    bl = P["fluid_blue"]
    rb = P["rubber"]
    legend = {
        "0": ci[0], "1": ci[1], "2": ci[2], "3": ci[3], "4": ci[4],
        "a": bl[0], "b": bl[1], "c": bl[2], "d": bl[3], "e": bl[4],
        "k": rb[0],
    }
    grid = [
        "4333333333333331",
        "3222222222222220",
        "3241222222224120",
        "32102bccddb21020",
        "3222bcedddcb2220",
        "322bcedaaedcb220",
        "322cddakkadcb220",
        "322cdakkkkdcb220",
        "322cdakkkkdcb220",
        "322cbakkkadbb220",
        "322bcbdaadbbb220",
        "3222bcbbbbbb2220",
        "32412abbbba24120",
        "3210222222221020",
        "3222222222222220",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


def make_port_energy(P: dict) -> Image.Image:
    """Industrial AMBER/GOLD electrical terminal port: dark rubber bezel,
    bright amber/copper contact ring, recessed socket with industrial busbar slot.
    Reads cleanly full 16x16 AND cropped to [4,4,12,12] / [3,3,13,13].
    """
    rb = P["rubber"]
    am = P["energy_amber"]
    cu = P["copper"]
    legend = {
        "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4],
        "a": am[0], "b": am[1], "c": am[2], "d": am[3], "e": am[4],
        "u": cu[2],
    }
    grid = [
        "4333333333333330",
        "3222222222222210",
        "3231222222223110",
        "32102bceddb21010",
        "3222bcedddcb2210",
        "322bcedaaedcb210",
        "322cdd0000dcb210",
        "322cd00ed00cb210",
        "322cd00dc00cb210",
        "322cb000000bb210",
        "322bcbdaadbbb210",
        "3222bcbuubbb2210",
        "32312abbbba23110",
        "3210222222221010",
        "3111111111111110",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


def make_port_axle(P: dict) -> Image.Image:
    """Cast-iron shaft bearing collar with bronze bushing ring & keyed center bore.
    Keyed center bore + bronze bushing ring fit cleanly inside [6,6,10,10] AND full 16x16.
    """
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    rb = P["rubber"]
    legend = {
        "0": ci[0], "1": ci[1], "2": ci[2], "3": ci[3], "4": ci[4],
        "a": br[0], "b": br[1], "c": br[2], "d": br[3], "e": br[4],
        "k": rb[0],
    }
    grid = [
        "4333333333333331",
        "3222222222222220",
        "3241223333224120",
        "3210232222321020",
        "322322eddc223220",
        "32232edccdb23220",
        "3232edekacdb2320",
        "3232edckkcdb2320",
        "3232ecckkcab2320",
        "3232eccaabab2320",
        "32232bbaaba23220",
        "322322aaaa223220",
        "3241202222024120",
        "3210220000221020",
        "3222222222222220",
        "1000000000000000",
    ]
    return render_grid(grid, legend)


def make_rubber_log_grid() -> list[str]:
    """Pale Hevea brasiliensis bark with clean vertical furrows & lenticels (seamless tile)."""
    return [
        "2342123221234212",
        "2332023220233212",
        "1232122321233202",
        "2221123421222112",
        "2332023320233212",
        "2342122211234211",
        "1232120021233202",
        "2221023220222112",
        "2332123321233212",
        "2342123421234202",
        "2332023320100212",
        "1221122211233212",
        "2332123321234211",
        "2342023420233202",
        "2002123321222112",
        "1232122221233212",
    ]


def make_rubber_log(P: dict) -> Image.Image:
    hb = P["hevea_bark"]
    return render_grid(make_rubber_log_grid(), {str(i): hb[i] for i in range(5)})


def make_rubber_log_top(P: dict) -> Image.Image:
    """Pale cream concentric growth rings + thin grey-tan bark rim."""
    hb = P["hevea_bark"]
    lc = P["latex_cream"]
    legend = {
        "b": hb[0], "B": hb[1], "h": hb[2], "H": hb[3],
        "0": lc[0], "1": lc[1], "2": lc[2], "3": lc[3], "4": lc[4],
    }
    grid = [
        "bBHhHBhbBHhHBhBb",
        "B33322222222221b",
        "H34321111111221B",
        "h33212333332121h",
        "H22123433322121H",
        "B21233211232212B",
        "h21232123123212h",
        "b21231210213212b",
        "b21231201213212b",
        "B21232122123212B",
        "H21223211232212H",
        "h22122333322122h",
        "H22212222221221B",
        "B22221111112211b",
        "b11112222221111b",
        "bBbhHBbBBbhHBhbb",
    ]
    return render_grid(grid, legend)


def make_rubber_log_tapped(P: dict) -> Image.Image:
    """Pale Hevea bark with clean diagonal V-cut tapping groove & creamy white latex trickle."""
    hb = P["hevea_bark"]
    lc = P["latex_cream"]
    legend = {
        "0": hb[0], "1": hb[1], "2": hb[2], "3": hb[3], "4": hb[4],
        "w": lc[1], "x": lc[2], "y": lc[3], "z": lc[4],
    }
    grid = [list(r) for r in make_rubber_log_grid()]
    # Diagonal V-cut tapping groove sloping to center (7..8, 9)
    left_cut = [(2, 4), (3, 5), (4, 6), (5, 7), (6, 8)]
    right_cut = [(13, 4), (12, 5), (11, 6), (10, 7), (9, 8)]
    for x, y in left_cut:
        grid[y][x] = "0"
        grid[y - 1][x] = "w"  # exposed pale inner bark upper edge
        grid[y + 1][x] = "1"
    for x, y in right_cut:
        grid[y][x] = "0"
        grid[y - 1][x] = "w"
        grid[y + 1][x] = "1"
    # V apex & creamy white latex trickle down center channel
    grid[8][7] = "y"
    grid[8][8] = "z"
    grid[9][7] = "z"
    grid[9][8] = "y"
    grid[9][6] = "0"
    grid[9][9] = "0"
    trickle = [
        (7, 10, "z"), (8, 10, "y"),
        (7, 11, "y"), (8, 11, "x"),
        (7, 12, "z"), (8, 12, "y"),
        (7, 13, "y"), (8, 13, "x"),
        (7, 14, "z"), (8, 14, "y"),
        (7, 15, "y"), (8, 15, "x"),
    ]
    for x, y, ch in trickle:
        grid[y][x] = ch
        if grid[y][x - 1] not in ("y", "z"):
            grid[y][x - 1] = "1"
    return render_grid(["".join(r) for r in grid], legend)


def make_rubber_leaves(P: dict) -> Image.Image:
    """Airy Hevea foliage clusters with crisp organic leaf shapes & transparent gaps."""
    fg = P["foliage"]
    legend = {".": TRANSPARENT, "0": fg[0], "1": fg[1], "2": fg[2], "3": fg[3], "4": fg[4]}
    grid = [
        ".342...232..342.",
        "34321.23432.2321",
        "23210.12321..110",
        "0110...0110.2342",
        "..2342..343.2321",
        ".234321.33210110",
        ".123210.2210....",
        "..0110.34321.232",
        "342...3432102343",
        "3321..23210.1232",
        "2210.23421...010",
        "010.234321.342..",
        "....123210.3321.",
        ".342.0110..2210.",
        "34321....34310..",
        "12210..234321...",
    ]
    return render_grid(grid, legend)


def make_rubber_sapling(P: dict) -> Image.Image:
    """Slender pale trunk + airy light-green canopy silhouette."""
    hb = P["hevea_bark"]
    fg = P["foliage"]
    legend = {
        ".": TRANSPARENT,
        "a": hb[0], "b": hb[1], "c": hb[2], "d": hb[3],
        "0": fg[0], "1": fg[1], "2": fg[2], "3": fg[3], "4": fg[4],
    }
    grid = [
        "................",
        "......343.......",
        "....344321......",
        "...343212342....",
        "..34321.23432...",
        "..23210123210...",
        "...110234210....",
        "....0123210.....",
        ".....01100......",
        ".......dc.......",
        ".......dc.......",
        ".......dc.......",
        ".......cb.......",
        ".......dc.......",
        "......dcba......",
        "......b..a......",
    ]
    return render_grid(grid, legend)


def make_latex_cup(P: dict) -> Image.Image:
    """Terracotta clay cup matching furnace_clay ramp with rim shading.
    Row 0 = rim highlight, Row 1 = under-rim shadow, Rows 2..15 = thrown clay body.
    """
    cl = P["clay"]
    grid = [
        "4443444434444344",
        "1112111121111211",
        "2322223222232222",
        "2222322222222322",
        "2212222212222221",
        "2222232222322222",
        "3222222222222232",
        "2221222221222222",
        "2222223222223222",
        "1222222212222221",
        "2232222222232222",
        "2222122222222122",
        "1122221112222211",
        "1111211111211111",
        "0111110111110111",
        "0001000001000000",
    ]
    return render_grid(grid, {str(i): cl[i] for i in range(5)})


def make_latex_liquid(P: dict) -> Image.Image:
    """Creamy off-white raw latex surface with soft highlight."""
    lc = P["latex_cream"]
    grid = [
        "3333223333322333",
        "3443323334432333",
        "3433332334333323",
        "2333222223332222",
        "2222333322223332",
        "3323344333233433",
        "3333343333333333",
        "2233222322332222",
        "3332233333322333",
        "3433233334432333",
        "3333322334333223",
        "2223332222333222",
        "2333343223333432",
        "3343333333433333",
        "3333223333332233",
        "2222333222223332",
    ]
    return render_grid(grid, {str(i): lc[i] for i in range(5)})


def make_item_latex_tap(P: dict) -> Image.Image:
    """Item: copper spout + hanging terracotta clay cup with hue-shifted outline."""
    cu = P["copper"]
    cl = P["clay"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": cu[0], "1": cu[1], "2": cu[2], "3": cu[3], "4": cu[4],
        "a": cl[0], "b": cl[1], "c": cl[2], "d": cl[3], "e": cl[4],
        "w": lc[2], "x": lc[3], "y": lc[4],
    }
    grid = [
        "................",
        "..000...........",
        ".043200.........",
        ".03212300.......",
        "..001234300.....",
        "....0012320.....",
        ".....000110.....",
        ".....0...y......",
        "....0.aaaaaa....",
        "....0aewyywba...",
        ".....aeddccba...",
        ".....aedccba....",
        "......adccba....",
        "......abbbba....",
        ".......aaaa.....",
        "................",
    ]
    return render_grid(grid, legend)


def make_item_raw_latex(P: dict) -> Image.Image:
    """Item: creamy white latex glob/teardrop with warm shading & soft tan outline."""
    lc = P["latex_cream"]
    legend = {".": TRANSPARENT, "0": lc[0], "1": lc[1], "2": lc[2], "3": lc[3], "4": lc[4]}
    grid = [
        "................",
        "................",
        ".......00.......",
        "......0320......",
        "......0430......",
        ".....044320.....",
        "....04433210....",
        "....04333210....",
        "...0433332110...",
        "...0333322110...",
        "...0333221110...",
        "....02221110....",
        ".....011110.....",
        "......0000......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


def make_item_cured_rubber(P: dict) -> Image.Image:
    """Item: angled dark vulcanized rubber sheet/bar with clean top-left sheen & dark slate outline."""
    rb = P["rubber"]
    legend = {".": TRANSPARENT, "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4]}
    grid = [
        "................",
        "................",
        "................",
        ".........0000...",
        ".......0043320..",
        ".....0043322210.",
        "...004332222110.",
        "..043322221110..",
        "..032222111000..",
        "..011111100110..",
        "..01111001100...",
        "...00001100.....",
        ".....0000.......",
        "................",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


def make_item_rubber_gasket(P: dict) -> Image.Image:
    """Item: crisp vulcanized rubber O-ring gasket with inner bevel & specular highlight."""
    rb = P["rubber"]
    legend = {".": TRANSPARENT, "0": rb[0], "1": rb[1], "2": rb[2], "3": rb[3], "4": rb[4]}
    grid = [
        "................",
        "................",
        ".....000000.....",
        "...0034433200...",
        "..034432222110..",
        "..043200002110..",
        ".03320....02110.",
        ".03220....02110.",
        ".03220....03210.",
        ".02210....03210.",
        "..021100003210..",
        "..011222332100..",
        "...0011221100...",
        ".....000000.....",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/water_pump_casing.png", make_water_pump_casing),
    ("block/water_pump_seam.png", make_water_pump_seam),
    ("block/rubber_gasket_seal.png", make_rubber_gasket_seal),
    ("block/dynamo_coil.png", make_dynamo_coil),
    ("block/dynamo_coil_active.png", make_dynamo_coil_active),
    ("block/cable_warm.png", make_cable_warm),
    ("block/cable_hot.png", make_cable_hot),
    ("block/cable_burned.png", make_cable_burned),
    ("block/lamp_glass_off.png", make_lamp_glass_off),
    ("block/lamp_glass_on.png", make_lamp_glass_on),
    ("block/port_fluid.png", make_port_fluid),
    ("block/port_energy.png", make_port_energy),
    ("block/port_axle.png", make_port_axle),
    ("block/rubber_log.png", make_rubber_log),
    ("block/rubber_log_top.png", make_rubber_log_top),
    ("block/rubber_log_tapped.png", make_rubber_log_tapped),
    ("block/rubber_leaves.png", make_rubber_leaves),
    ("block/rubber_sapling.png", make_rubber_sapling),
    ("block/latex_cup.png", make_latex_cup),
    ("block/latex_liquid.png", make_latex_liquid),
    ("item/latex_tap.png", make_item_latex_tap),
    ("item/raw_latex.png", make_item_raw_latex),
    ("item/cured_rubber.png", make_item_cured_rubber),
    ("item/rubber_gasket.png", make_item_rubber_gasket),
]

HERO_REFS = [
    ("HERO: furnace_clay", "block/furnace_clay.png"),
    ("HERO: cast_iron", "block/workshop_cast_iron.png"),
    ("HERO: furnace_copper", "block/furnace_copper.png"),
    ("HERO: copper_ingot_b", "item/copper_ingot_b.png"),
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
    cols = 7
    cell_w = 132
    cell_h = 96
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
    draw.text((pad, pad), "Imperfect Materials - Unified Art Direction Contact Sheet (4x nearest-neighbor)", fill=(230, 232, 236, 255))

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
        draw.text((x0 + 4, ty + tile + 6), label[:21], fill=text_col)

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
