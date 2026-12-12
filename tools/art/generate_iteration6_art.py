#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 6 — Real Materials Expansion (Ores, Metals, Ceramics & Gases).

Locked to tools/art/palette.json style.
Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted outlines.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration6_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, 255)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    ramps = {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}

    # Shared stone strata ramp (exact match to generate_ores_and_furnace.py)
    ramps["stone"] = [
        hex_to_rgba("#585c61"),  # 0: deep strata / pocket shadow
        hex_to_rgba("#6b6f74"),  # 1: dark stone layer
        hex_to_rgba("#7c8085"),  # 2: mid stone layer
        hex_to_rgba("#8f9396"),  # 3: light stone ridge
    ]
    # Layered dark deepslate strata ramp
    ramps["deepslate"] = [
        hex_to_rgba("#2b2e36"),  # 0: deep slate seam shadow
        hex_to_rgba("#3a3e47"),  # 1: dark deepslate layer
        hex_to_rgba("#494e58"),  # 2: mid deepslate layer
        hex_to_rgba("#5b616c"),  # 3: light deepslate ridge
    ]
    # Galena (PbS): dark gunmetal-violet cubic crystal ramp with crisp metallic glints
    ramps["galena"] = [
        hex_to_rgba("#211c2b"),  # 0: deep violet-charcoal outline / shadow
        hex_to_rgba("#352f47"),  # 1: dark gunmetal-violet cube face
        hex_to_rgba("#514a69"),  # 2: mid metallic violet-slate
        hex_to_rgba("#7c7596"),  # 3: bright lavender-gunmetal facet
        hex_to_rgba("#b7b3cc"),  # 4: crisp silvery-violet metallic glint
        hex_to_rgba("#ebe9f7"),  # 5: pinpoint specular highlight
    ]
    ramps["galena_matrix"] = [
        hex_to_rgba("#2a2633"),  # 0: dark host-rock shadow
        hex_to_rgba("#403b4c"),  # 1: mid host-rock
        hex_to_rgba("#5a5468"),  # 2: light host-rock
    ]
    # Solder (Tin-Lead alloy): sleek pewter-silver metallic ramp
    ramps["solder"] = [
        hex_to_rgba("#2d333d"),  # 0: deep pewter outline
        hex_to_rgba("#47505e"),  # 1: dark pewter shadow
        hex_to_rgba("#657082"),  # 2: mid-dark pewter
        hex_to_rgba("#8793a6"),  # 3: mid pewter
        hex_to_rgba("#aeb9cb"),  # 4: light pewter sheen
        hex_to_rgba("#d4deeb"),  # 5: bright bevel highlight
        hex_to_rgba("#f0f5fa"),  # 6: crisp specular glint
    ]
    # Sulfur Dioxide (SO2): acrid pale-yellow gas ramp
    ramps["so2_gas"] = [
        hex_to_rgba("#7d752e"),  # 0: deep acrid olive-yellow shadow
        hex_to_rgba("#a89f3f"),  # 1: dark pale-yellow gas
        hex_to_rgba("#d4cb61"),  # 2: mid acrid sulfur-yellow
        hex_to_rgba("#ede68e"),  # 3: light swirling gas
        hex_to_rgba("#faf7c8"),  # 4: luminous pale-yellow highlight
    ]
    # Hydrogen (H2): luminous pale-cyan gas ramp
    ramps["h2_gas"] = [
        hex_to_rgba("#2c6e8a"),  # 0: deep cyan-teal shadow
        hex_to_rgba("#469ab8"),  # 1: dark cyan gas
        hex_to_rgba("#74cde3"),  # 2: mid luminous pale-cyan
        hex_to_rgba("#b2ecf7"),  # 3: bright pale-cyan wisp
        hex_to_rgba("#e6fcff"),  # 4: ethereal white-cyan highlight
    ]
    # Chalky bright porcelain / quicklime highlight tones
    ramps["porcelain_glaze"] = [
        hex_to_rgba("#6e7c85"),  # 0: cool ceramic shadow outline
        hex_to_rgba("#99a9b3"),  # 1: cool shaded porcelain
        hex_to_rgba("#c8d4db"),  # 2: mid-cool glaze
        hex_to_rgba("#e6edf0"),  # 3: bright glazed white
        hex_to_rgba("#f5f9fa"),  # 4: crisp white highlight
        hex_to_rgba("#ffffff"),  # 5: mirror glaze specular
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


def overlay_ore(
    base: list[str],
    overlay: list[str],
    legend: dict[str, tuple[int, int, int, int]],
) -> Image.Image:
    merged = []
    for by, oy in zip(base, overlay):
        merged.append("".join(bc if oc == "." else oc for bc, oc in zip(by, oy)))
    return render_grid(merged, legend)


# ---------------------------------------------------------------------------
# Shared Stone & Deepslate Bases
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

DEEPSLATE_BASE = [
    "2333221112233322",
    "1122210001122211",
    "0112222112221100",
    "2223332223322211",
    "1112211101112210",
    "0011222222111000",
    "2233222112233221",
    "1122110001122110",
    "2222233222221112",
    "1100112211001121",
    "0111222223322210",
    "2233221112211122",
    "1122100001122211",
    "0112222112233210",
    "2223322221122111",
    "1001111000011000",
]

# Cubic Galena (PbS) pockets: crisp square/blocky crystal cleavage faces
GALENA_OVERLAY = [
    "................",
    "..edc...........",
    ".afdb.....fed...",
    ".dcba.....dcba..",
    "..aaa.....cbba..",
    "...........aaa..",
    "......fedc......",
    "......dcba..edc.",
    "......cbba..fdba",
    "......aaaa..cba.",
    "..fed........aa.",
    "..dcba..........",
    "..cbba...fedc...",
    "..aaaa...dcba...",
    ".........cbba...",
    ".........aaaa...",
]


# ---------------------------------------------------------------------------
# 1. BLOCK: galena_ore.png
# ---------------------------------------------------------------------------
def make_galena_ore(P: dict) -> Image.Image:
    s = P["stone"]
    g = P["galena"]
    legend = {
        "0": s[0], "1": s[1], "2": s[2], "3": s[3],
        "a": g[0], "b": g[1], "c": g[2], "d": g[3], "e": g[4], "f": g[5],
    }
    return overlay_ore(STONE_BASE, GALENA_OVERLAY, legend)


# ---------------------------------------------------------------------------
# 2. BLOCK: deepslate_galena_ore.png
# ---------------------------------------------------------------------------
def make_deepslate_galena_ore(P: dict) -> Image.Image:
    ds = P["deepslate"]
    g = P["galena"]
    legend = {
        "0": ds[0], "1": ds[1], "2": ds[2], "3": ds[3],
        "a": g[0], "b": g[1], "c": g[2], "d": g[3], "e": g[4], "f": g[5],
    }
    return overlay_ore(DEEPSLATE_BASE, GALENA_OVERLAY, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: kaolin_ore.png
# Soft chalky white-cream Kaolin Clay mineral block (latex_cream ramp with
# smooth layered clay pockets).
# ---------------------------------------------------------------------------
def make_kaolin_ore(P: dict) -> Image.Image:
    lc = P["latex_cream"]
    legend = {str(i): lc[i] for i in range(5)}
    grid = [
        "3344432223444332",
        "2344332112343322",
        "2233221001222211",
        "1222112233221122",
        "2344322344322233",
        "3444323444321234",
        "2333212333210123",
        "1222101222111222",
        "2221112222233321",
        "3322223443234432",
        "3432123443223322",
        "2321012332112211",
        "1221122221012222",
        "2333222112223443",
        "2344321123334432",
        "1233221012223221",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: limestone.png
# Warm pale sedimentary Limestone (hevea_bark light + latex_cream strata with
# subtle horizontal bedding/fossil lines).
# ---------------------------------------------------------------------------
def make_limestone(P: dict) -> Image.Image:
    hb = P["hevea_bark"]
    lc = P["latex_cream"]
    legend = {
        "0": hb[1],  # #786d5f deep bedding seam
        "1": hb[2],  # #9a8e7c warm grey-tan strata
        "2": hb[3],  # #b9ae9a pale sedimentary mid
        "3": hb[4],  # #d6cbb6 warm limestone face
        "4": lc[2],  # #dbd2be cream-limestone ridge
        "5": lc[3],  # #eee8d8 bright pale bedding highlight
        "6": lc[1],  # #b8a991 warm fossil/grain fleck
    }
    grid = [
        "4455443344455443",
        "3344332233344332",
        "2233262223332221",
        "1121111211121110",
        "4445544334445543",
        "3334433223334432",
        "2223322222223622",
        "1222221112222211",
        "0111110011111100",
        "4554443344554433",
        "3443332633443322",
        "2332222222332221",
        "1122111112221110",
        "3444554433444543",
        "2333443322333432",
        "1122222111222211",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. ITEM: raw_galena.png
# Heavy dark cubic gunmetal-violet Galena crystal cluster matching raw_tin /
# raw_zinc craft.
# ---------------------------------------------------------------------------
def make_raw_galena(P: dict) -> Image.Image:
    g = P["galena"]
    m = P["galena_matrix"]
    legend = {
        ".": TRANSPARENT,
        "0": g[0], "1": g[1], "2": g[2], "3": g[3], "4": g[4], "5": g[5],
        "a": m[0], "b": m[1], "c": m[2],
    }
    grid = [
        "................",
        ".....00000......",
        "....0544320.....",
        "....0433210000..",
        "..0003321054320.",
        ".05430210043210.",
        ".04320100032210.",
        ".03210054302100.",
        ".021000432010c0.",
        ".01043032100cb0.",
        "..00320210ccba..",
        "..0b21010bbba0..",
        "...0ab00bbba0...",
        "....0aabbaa0....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# Shared Ingot Silhouettes (exact match to tools/art/generate_graded_ingots.py)
# ---------------------------------------------------------------------------
INGOT_GRID_STANDARD = [
    "................",
    "................",
    "..........11....",
    ".......111663...",
    "....1116777653..",
    ".11167777777653.",
    "1877777777778873",
    "1587777788873540",
    "1558778874334540",
    "1555887433335550",
    "145574333355400.",
    ".145743344000...",
    "..14542000......",
    "...1100.........",
    "................",
    "................",
]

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


# ---------------------------------------------------------------------------
# 6. ITEM: lead_ingot.png
# Dark blue-slate heavy Lead ingot (same silhouette as our graded ingots).
# ---------------------------------------------------------------------------
def make_lead_ingot(P: dict) -> Image.Image:
    ramp = {
        ".": TRANSPARENT,
        "0": hex_to_rgba("#1e2330"),
        "1": hex_to_rgba("#30384a"),
        "2": hex_to_rgba("#272e3d"),
        "3": hex_to_rgba("#3b4459"),
        "4": hex_to_rgba("#48536b"),
        "5": hex_to_rgba("#586580"),
        "6": hex_to_rgba("#697794"),
        "7": hex_to_rgba("#7c8ba8"),
        "8": hex_to_rgba("#99a9c4"),
        "9": hex_to_rgba("#b8c6de"),
    }
    return render_grid(INGOT_GRID_STANDARD, ramp)


# ---------------------------------------------------------------------------
# 7. ITEM: silver_ingot.png
# Luminous mirror-white cool Silver ingot with crisp cyan-white ridge highlight!
# ---------------------------------------------------------------------------
def make_silver_ingot(P: dict) -> Image.Image:
    ramp = {
        ".": TRANSPARENT,
        "0": hex_to_rgba("#425063"),
        "1": hex_to_rgba("#667991"),
        "2": hex_to_rgba("#556780"),
        "3": hex_to_rgba("#8296b0"),
        "4": hex_to_rgba("#9fb3cc"),
        "5": hex_to_rgba("#bdd0e6"),
        "6": hex_to_rgba("#d8e6f5"),
        "7": hex_to_rgba("#edf5fc"),
        "8": hex_to_rgba("#f7fcff"),
        "9": hex_to_rgba("#ffffff"),
        "p": hex_to_rgba("#c8f3ff"),
    }
    return render_grid(INGOT_GRID_LUMINOUS, ramp)


# ---------------------------------------------------------------------------
# 8. ITEM: solder_ingot.png
# Sleek coiled/bar pewter-silver Tin-Lead Solder bar with subtle sheen.
# ---------------------------------------------------------------------------
def make_solder_ingot(P: dict) -> Image.Image:
    s = P["solder"]
    legend = {".": TRANSPARENT, **{str(i): s[i] for i in range(7)}}
    # Twin-bar / coiled-rib pewter solder bar with crisp metallic sheen
    grid = [
        "................",
        "................",
        "..........111...",
        "........115640..",
        "......11564320..",
        ".....156432100..",
        "....154321011...",
        "...15432105640..",
        "..154321054320..",
        ".1564320543210..",
        ".143210543210...",
        ".13210043210....",
        "..000132100.....",
        ".....0000.......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 9. ITEM: kaolin_clay.png
# Smooth white-cream Kaolin Clay ball (latex_cream ramp).
# ---------------------------------------------------------------------------
def make_kaolin_clay(P: dict) -> Image.Image:
    lc = P["latex_cream"]
    hb = P["hevea_bark"]
    legend = {
        ".": TRANSPARENT,
        "o": hb[1],  # #786d5f warm outline shadow
        "0": lc[0],  # #8c7d68 deep cream shadow
        "1": lc[1],  # #b8a991 shaded cream
        "2": lc[2],  # #dbd2be mid cream
        "3": lc[3],  # #eee8d8 light cream
        "4": lc[4],  # #fbf8ef bright chalky highlight
    }
    grid = [
        "................",
        "................",
        ".....00000......",
        "....0344320.....",
        "...034443220....",
        "..03444332210...",
        "..04433322110...",
        ".034332222110o..",
        ".033322221110o..",
        ".023222211100o..",
        "..0222211100o...",
        "..012211100oo...",
        "...0111000oo....",
        "....ooooooo.....",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 10. ITEM: unfired_porcelain.png
# Shaped raw pale-white porcelain blank cup/insulator (matte unglazed clay).
# ---------------------------------------------------------------------------
def make_unfired_porcelain(P: dict) -> Image.Image:
    lc = P["latex_cream"]
    hb = P["hevea_bark"]
    legend = {
        ".": TRANSPARENT,
        "o": hb[1],  # #786d5f outline
        "0": lc[0],  # #8c7d68 shadow
        "1": lc[1],  # #b8a991 shaded clay
        "2": lc[2],  # #dbd2be mid matte blank
        "3": lc[3],  # #eee8d8 top-left matte rim
    }
    grid = [
        "................",
        "......0000......",
        ".....033210.....",
        ".....032210.....",
        "....0332210o....",
        "...033222110o...",
        "...02211110oo...",
        "....0332210o....",
        "...033222110o...",
        "..03322221110o..",
        "..0221111110oo..",
        "...033222110o...",
        "..03322221110o..",
        "..02221111100o..",
        "...oooooooooo...",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 11. ITEM: porcelain.png
# Glossy glazed bright white Porcelain insulator (glass + latex_cream bright
# ramp with sharp specular highlights on each ribbed shed!).
# ---------------------------------------------------------------------------
def make_porcelain(P: dict) -> Image.Image:
    pg = P["porcelain_glaze"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "o": gl[0],  # #526470 cool glazed outline
        "0": pg[0],  # #6e7c85 shadow
        "1": pg[1],  # #99a9b3 cool shaded porcelain
        "2": pg[2],  # #c8d4db mid glaze
        "3": pg[3],  # #e6edf0 bright white porcelain
        "4": pg[4],  # #f5f9fa bright bevel
        "5": pg[5],  # #ffffff sharp specular highlight
    }
    grid = [
        "................",
        "......0000......",
        ".....054320.....",
        ".....043210.....",
        "....0543210o....",
        "...054332110o...",
        "...03211110oo...",
        "....0543210o....",
        "...054332210o...",
        "..05433322110o..",
        "..0321111110oo..",
        "...054332210o...",
        "..05433322110o..",
        "..03322111100o..",
        "...oooooooooo...",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 12. ITEM: quicklime.png
# Caustic pale-chalky Quicklime (CaO) powder pile.
# ---------------------------------------------------------------------------
def make_quicklime(P: dict) -> Image.Image:
    lc = P["latex_cream"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "o": gl[1],  # #738996 cool mineral-chalk shadow outline
        "0": lc[0],  # #8c7d68 shadow crease
        "1": gl[3],  # #bdd2d9 cool chalky under-tone
        "2": lc[2],  # #dbd2be warm-pale chalk mid
        "3": lc[3],  # #eee8d8 bright chalk
        "4": lc[4],  # #fbf8ef peak caustic white
        "5": gl[4],  # #e3f0f2 cool mineral glint
    }
    grid = [
        "................",
        "................",
        "................",
        "......oooo......",
        ".....o4543o.....",
        "....o443321o....",
        "...o54333221o...",
        "..o4433232210o..",
        "..o3432222110o..",
        ".o433222121100o.",
        ".o332221111000o.",
        ".o22211110000oo.",
        "..o111000000oo..",
        "..o.oo..oo..o.o.",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 13. ITEM: gas_bottle.png
# Crisp clear Glass Gas Bottle (glass ramp) with matte rubber stopper!
# ---------------------------------------------------------------------------
def make_gas_bottle(P: dict) -> Image.Image:
    gl = P["glass"]
    rb = P["rubber"]
    # Semi-transparent clear glass interior tint for crisp hollow bottle look
    glass_tint = (gl[3][0], gl[3][1], gl[3][2], 95)
    glass_sheen = (gl[4][0], gl[4][1], gl[4][2], 180)
    legend = {
        ".": TRANSPARENT,
        "r": rb[0], "s": rb[2], "t": rb[3], "u": rb[4],  # matte rubber stopper
        "0": gl[0], "1": gl[1], "2": gl[2], "3": gl[3], "4": gl[4],
        "g": glass_tint,
        "h": glass_sheen,
    }
    grid = [
        "................",
        "......rrrr......",
        ".....rutssr.....",
        ".....r0000r.....",
        ".....043210.....",
        ".....03gg10.....",
        "....04hggg10....",
        "...04hggggg10...",
        "...03hggggg10...",
        "...03hggggg10...",
        "...02gggggg10...",
        "...02gggggg10...",
        "...012gggg110...",
        "....01222110....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 14. ITEM: so2_bottle.png
# Same Glass Gas Bottle filled with swirling acrid pale-yellow SO2 gas!
# ---------------------------------------------------------------------------
def make_so2_bottle(P: dict) -> Image.Image:
    gl = P["glass"]
    rb = P["rubber"]
    y = P["so2_gas"]
    legend = {
        ".": TRANSPARENT,
        "r": rb[0], "s": rb[2], "t": rb[3], "u": rb[4],
        "0": gl[0], "1": gl[1], "2": gl[2], "3": gl[3], "4": gl[4],
        "a": y[0], "b": y[1], "c": y[2], "d": y[3], "e": y[4],
    }
    grid = [
        "................",
        "......rrrr......",
        ".....rutssr.....",
        ".....r0000r.....",
        ".....043210.....",
        ".....03bc10.....",
        "....04edcb10....",
        "...04edccba10...",
        "...03deedcb10...",
        "...03ccddba10...",
        "...02bdccab10...",
        "...02abbbba10...",
        "...012aaaa110...",
        "....01222110....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 15. ITEM: hydrogen_bottle.png
# Same Glass Gas Bottle filled with luminous pale-cyan Hydrogen (H2) gas!
# ---------------------------------------------------------------------------
def make_hydrogen_bottle(P: dict) -> Image.Image:
    gl = P["glass"]
    rb = P["rubber"]
    h = P["h2_gas"]
    legend = {
        ".": TRANSPARENT,
        "r": rb[0], "s": rb[2], "t": rb[3], "u": rb[4],
        "0": gl[0], "1": gl[1], "2": gl[2], "3": gl[3], "4": gl[4],
        "a": h[0], "b": h[1], "c": h[2], "d": h[3], "e": h[4],
    }
    grid = [
        "................",
        "......rrrr......",
        ".....rutssr.....",
        ".....r0000r.....",
        ".....043210.....",
        ".....03de10.....",
        "....04eedc10....",
        "...04eeddcb10...",
        "...03dcedba10...",
        "...03ccddcb10...",
        "...02bccbba10...",
        "...02abccaa10...",
        "...012aaaa110...",
        "....01222110....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 16. ITEM: sulfuric_acid.png
# Glass Reagent Bottle filled with amber-gold Sulfuric Acid (H2SO4) liquid
# with crisp meniscus highlight!
# ---------------------------------------------------------------------------
def make_sulfuric_acid(P: dict) -> Image.Image:
    gl = P["glass"]
    rb = P["rubber"]
    am = P["energy_amber"]
    glass_tint = (gl[3][0], gl[3][1], gl[3][2], 105)
    legend = {
        ".": TRANSPARENT,
        "r": rb[0], "s": rb[2], "t": rb[3], "u": rb[4],
        "0": gl[0], "1": gl[1], "2": gl[2], "3": gl[3], "4": gl[4],
        "g": glass_tint,
        "a": am[0], "b": am[1], "c": am[2], "d": am[3], "e": am[4],
    }
    grid = [
        "................",
        "......rrrr......",
        ".....rutssr.....",
        ".....r0000r.....",
        ".....043210.....",
        ".....03gg10.....",
        "....04gggg10....",
        "...044gggg110...",
        "...03eeeddc10...",
        "...03ddcccb10...",
        "...02dcccbb10...",
        "...02ccbbba10...",
        "...012baaa110...",
        "....01222110....",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/galena_ore.png", make_galena_ore),
    ("block/deepslate_galena_ore.png", make_deepslate_galena_ore),
    ("block/kaolin_ore.png", make_kaolin_ore),
    ("block/limestone.png", make_limestone),
    ("item/raw_galena.png", make_raw_galena),
    ("item/lead_ingot.png", make_lead_ingot),
    ("item/silver_ingot.png", make_silver_ingot),
    ("item/solder_ingot.png", make_solder_ingot),
    ("item/kaolin_clay.png", make_kaolin_clay),
    ("item/unfired_porcelain.png", make_unfired_porcelain),
    ("item/porcelain.png", make_porcelain),
    ("item/quicklime.png", make_quicklime),
    ("item/gas_bottle.png", make_gas_bottle),
    ("item/so2_bottle.png", make_so2_bottle),
    ("item/hydrogen_bottle.png", make_hydrogen_bottle),
    ("item/sulfuric_acid.png", make_sulfuric_acid),
]

HERO_REFS = [
    ("REF: tin_ore", "block/tin_ore.png"),
    ("REF: raw_zinc", "item/raw_zinc.png"),
    ("REF: tin_ingot_b", "item/tin_ingot_b.png"),
    ("REF: zinc_ingot_b", "item/zinc_ingot_b.png"),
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
    cell_w = 164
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
        "Imperfect Materials - Iteration 6 Real Materials Contact Sheet (4x nearest-neighbor)",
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
    for rel, fn in GENERATORS:
        out_path = TEX_DIR / rel
        out_path.parent.mkdir(parents=True, exist_ok=True)
        img = fn(palette)
        assert img.size == (16, 16) and img.mode == "RGBA"
        # Verify zero pure #000000 opaque pixels
        for r, g, b, a in img.getdata():
            if a > 0:
                assert (r, g, b) != (0, 0, 0), f"Pure #000000 pixel in {rel}"
        img.save(out_path, format="PNG")
        print(f"wrote {out_path.relative_to(ROOT)}")
    build_contact_sheet()
    print(f"Done: {len(GENERATORS)} textures + 4x contact sheet.")


if __name__ == "__main__":
    main()
