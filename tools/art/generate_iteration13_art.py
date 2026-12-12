#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 13 — Investment Casting, Aerogel, CVD Chamber & Exotic Metamaterials.

Locked to tools/art/palette.json style (plus Bismuth iridescent ramp for
exotic metamaterials & CVD plasma).
Zero random RGB noise. Zero #000000. Consistent top-left lighting & hue-shifted outlines.
"""

from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTE_PATH = Path(__file__).resolve().parent / "palette.json"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration13_contact_sheet.png"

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
    ramps = {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}
    # Bismuth iridescent & plasma extension ramps (hue-shifted, zero #000000)
    ramps["bismuth_violet"] = [
        hex_to_rgba("#241938"),  # 0: deep indigo-violet outline / shadow
        hex_to_rgba("#462c6e"),  # 1: dark amethyst shadow
        hex_to_rgba("#7648ad"),  # 2: mid bismuth violet
        hex_to_rgba("#a86be0"),  # 3: bright plasma violet
        hex_to_rgba("#dba8ff"),  # 4: luminous lavender-violet highlight
    ]
    ramps["bismuth_teal"] = [
        hex_to_rgba("#123b45"),  # 0: deep ocean-teal shadow
        hex_to_rgba("#1b6973"),  # 1: dark iridescent teal
        hex_to_rgba("#2ba3a3"),  # 2: mid bismuth teal
        hex_to_rgba("#52dbd0"),  # 3: bright electric teal
        hex_to_rgba("#a6fff5"),  # 4: hot cyan-teal specular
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
# 1. BLOCK: aerogel_block.png
# Ghostly translucent pale sky-cyan "Frozen Smoke" silica aerogel
# (glass + fluid_blue soft translucent alpha ~165, faint wispy internal pores,
# delicate pale rim).
# ---------------------------------------------------------------------------
def make_aerogel_block(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    legend = {
        "r": with_alpha(gl[4], 205),  # crisp pale top-left rim
        "e": with_alpha(gl[3], 195),  # soft light rim
        "d": with_alpha(gl[2], 185),  # shaded bottom-right rim
        "w": with_alpha(gl[4], 178),  # wispy bright frozen-smoke filament
        "c": with_alpha(fb[4], 170),  # pale sky-cyan aerogel wisp
        "b": with_alpha(gl[3], 162),  # translucent silica body
        "m": with_alpha(fb[3], 155),  # subtle cyan internal pore depth
        "p": with_alpha(gl[2], 148),  # faint airy pore pocket
    }
    grid = [
        "rrrrrrrrrrrrrrre",
        "rwwccbbbbbbccbbe",
        "rwcbbbbwwcbbbbmd",
        "rcbbbpbbwwcbppmd",
        "rbbbppbbbccbbmmd",
        "rbbwwcbbbbbbpbbd",
        "rcbwwccbbppbbbmd",
        "rbbccbbbpbbwwcbd",
        "rbbbbmbbbbbwwccd",
        "rbbppbbwwcbbbcbd",
        "rcbbbbbwwccbbpmd",
        "rbbbmmbbccbbppmd",
        "rbbpbbbbbbwwcbbd",
        "rbbccbbbbwwccbbd",
        "rbbbbmmbbbbbbmmd",
        "eddddddddddddddd",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2 & 3. BLOCK: cvd_chamber_side.png & cvd_chamber_plasma.png
# Riveted cast_iron + porcelain frame with clear glass vacuum window (idle)
# or vibrant cyan-violet CVD plasma discharge inside (active).
# ---------------------------------------------------------------------------
CVD_SIDE_IDLE_GRID = [
    "0122222222222210",
    "13r3333333333r20",
    "1211111111111110",
    "1p0gggggggggg0q0",
    "1p0gwGggggggg0q0",
    "1p0gGggvvvvgg0q0",
    "1p0ggvvvVVvvg0q0",
    "1p0ggvvvvvvvg0q0",
    "1p0ggvvvvvvgg0q0",
    "1p0ggvv232vvg0q0",
    "1p0ggv12221vg0q0",
    "1p0gg1111111g0q0",
    "1p000000000000q0",
    "1222222222222210",
    "13r2222222222r10",
    "0000000000000000",
]

CVD_SIDE_PLASMA_GRID = [
    "0122222222222210",
    "13r3333333333r20",
    "1211111111111110",
    "1p0tTtvvvvTtt0q0",
    "1p0TvvVVVVvvT0q0",
    "1p0tvVCCCcVvt0q0",
    "1p0vVCWWWWCVv0q0",
    "1p0vVCWWWCcVv0q0",
    "1p0tvVCCCcVvt0q0",
    "1p0TvvVVVVvvT0q0",
    "1p0tTv2332vTt0q0",
    "1p0tt122221tt0q0",
    "1p000000000000q0",
    "1222222222222210",
    "13r2222222222r10",
    "0000000000000000",
]


def make_cvd_chamber_side(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    lc = P["latex_cream"]
    gl = P["glass"]
    rb = P["rubber"]
    fb = P["fluid_blue"]
    legend = {
        "0": ci[0],  # #262b2e deep cast_iron shadow / bevel
        "1": ci[1],  # #33383a dark cast_iron
        "2": ci[2],  # #3b4142 mid cast_iron
        "3": ci[3],  # #4e5556 light cast_iron
        "r": ci[4],  # #687071 rivet highlight
        "p": lc[3],  # #eee8d8 sunlit porcelain pilaster (left)
        "q": lc[1],  # #b8a991 shaded porcelain pilaster (right)
        "g": gl[1],  # #738996 recessed vacuum glass edge
        "G": gl[3],  # #bdd2d9 diagonal glass reflection
        "w": gl[4],  # #e3f0f2 crisp top-left glass glare
        "v": rb[1],  # #222730 dark vacuum interior
        "V": fb[1],  # #235580 faint cool vacuum sheen
    }
    return render_grid(CVD_SIDE_IDLE_GRID, legend)


def make_cvd_chamber_plasma(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    lc = P["latex_cream"]
    gl = P["glass"]
    fb = P["fluid_blue"]
    bv = P["bismuth_violet"]
    bt = P["bismuth_teal"]
    legend = {
        "0": ci[0],  # #262b2e deep cast_iron shadow
        "1": ci[1],  # #33383a dark cast_iron
        "2": ci[2],  # #3b4142 mid cast_iron
        "3": ci[3],  # #4e5556 light cast_iron
        "r": ci[4],  # #687071 rivet highlight
        "p": lc[4],  # #fbf8ef glowing porcelain pilaster (left)
        "q": lc[2],  # #dbd2be lit porcelain pilaster (right)
        "t": bv[1],  # #462c6e deep violet chamber edge
        "T": bv[2],  # #7648ad violet plasma glow
        "v": bv[3],  # #a86be0 bright violet plasma arc
        "V": bv[4],  # #dba8ff intense lavender plasma halo
        "c": fb[3],  # #58acd9 electric cyan discharge
        "C": bt[3],  # #52dbd0 bright cyan-teal plasma
        "W": gl[4],  # #e3f0f2 hot white-cyan plasma core
    }
    return render_grid(CVD_SIDE_PLASMA_GRID, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: cvd_chamber_top.png
# Cast_iron vacuum flange with bronze_brass gas inlet ports (H2 & Naphtha).
# ---------------------------------------------------------------------------
def make_cvd_chamber_top(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    br = P["bronze_brass"]
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    legend = {
        "0": ci[0],  # #262b2e deep iron outline / groove
        "1": ci[1],  # #33383a dark cast_iron flange
        "2": ci[2],  # #3b4142 mid cast_iron
        "3": ci[3],  # #4e5556 light cast_iron bevel
        "4": ci[4],  # #687071 bolt highlight
        "a": br[0],  # #5a3428 bronze shadow outline
        "b": br[1],  # #806134 dark bronze port
        "c": br[2],  # #ac6f4e mid bronze pipe
        "d": br[3],  # #cf885e bright bronze port
        "e": br[4],  # #e3bd6e brass highlight
        "h": fb[3],  # #58acd9 H2 gas port indicator
        "H": fb[4],  # #9adcf2 H2 highlight
        "n": am[2],  # #d98d26 Naphtha gas port indicator
        "N": am[3],  # #f2be49 Naphtha highlight
    }
    grid = [
        "0133333333333320",
        "1342222222222420",
        "3220000000000220",
        "3202222222222010",
        "3202aaa22aaa2010",
        "320aeda22aeda010",
        "320adHbaadNba010",
        "320abhceechba010",
        "320aabccccbaa010",
        "3202aa0000aa2010",
        "3202203443022010",
        "3202204223022010",
        "3202220000222010",
        "3220000000000110",
        "2421111111111410",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. BLOCK: flux_levitator_top.png
# Dark cast_iron coil ring with glowing electric-teal & gold concentric
# superconductor windings (fluid_blue + energy_amber + glass center).
# Centered so both pedestal [1..15] and floating core [4..12] read cleanly!
# ---------------------------------------------------------------------------
def make_flux_levitator_top(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    gl = P["glass"]
    bt = P["bismuth_teal"]
    legend = {
        "0": ci[0],  # #262b2e deep cast_iron shadow
        "1": ci[1],  # #33383a dark cast_iron
        "2": ci[2],  # #3b4142 mid cast_iron
        "3": ci[3],  # #4e5556 light cast_iron
        "4": ci[4],  # #687071 bolt / corner highlight
        "g": am[1],  # #a65f1b dark gold winding
        "G": am[3],  # #f2be49 bright gold winding
        "Y": am[4],  # #fff099 gold specular
        "b": fb[1],  # #235580 deep teal-blue superconductor
        "c": fb[3],  # #58acd9 glowing cyan superconductor
        "t": bt[3],  # #52dbd0 electric-teal coil ring
        "T": bt[4],  # #a6fff5 bright electric-teal glint
        "w": gl[3],  # #bdd2d9 pale glass center
        "W": gl[4],  # #e3f0f2 hot white-cyan core
    }
    grid = [
        "0122222222222210",
        "1432111111112320",
        "2310gGYGGYGg0120",
        "220gG000000Gg010",
        "21gY0bctTcb0Gg10",
        "21G0bTWWWWtb0G10",
        "21G0cWWwwWWc0G10",
        "21Y0tWwwwwWt0g10",
        "21G0tWwwwwWt0g10",
        "21G0cWWwwWWc0g10",
        "21G0btWWWWtb0g10",
        "21gG0bcttcb0gg10",
        "220gg000000gg010",
        "2210gggggggg0110",
        "1321111111111410",
        "0000000000000000",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6. BLOCK: flux_levitator_side.png
# Sleek dark-indigo/iron superconductor housing with glowing cyan Meissner
# flux band. Aligned for pedestal UV [1,11,15,16] and core UV [4,3,12,9].
# ---------------------------------------------------------------------------
def make_flux_levitator_side(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    rb = P["rubber"]
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    bt = P["bismuth_teal"]
    bv = P["bismuth_violet"]
    legend = {
        "0": rb[0],  # #171a21 deep dark-indigo housing shadow
        "1": bv[0],  # #241938 dark indigo-iron recess
        "2": ci[1],  # #33383a dark iron plate
        "3": ci[2],  # #3b4142 mid iron plate
        "4": ci[3],  # #4e5556 light iron bevel
        "5": ci[4],  # #687071 top-left metallic glint
        "g": am[2],  # #d98d26 gold trim
        "G": am[3],  # #f2be49 bright gold trim
        "b": fb[2],  # #347eb0 cyan flux halo
        "c": bt[3],  # #52dbd0 glowing cyan Meissner band
        "C": bt[4],  # #a6fff5 hot cyan flux core
    }
    grid = [
        "0234444444444320",  # 0
        "0211111111111120",  # 1
        "0312333333332120",  # 2
        "0312444444432120",  # 3: core top edge (v=3)
        "0312gGGGGGGg2120",  # 4: core gold trim (v=4)
        "0312bCCCCCCb2120",  # 5: core Meissner flux band (v=5)
        "0312bccCCccb2120",  # 6: core Meissner flux lower (v=6)
        "0312gggggggg2120",  # 7: core lower gold trim (v=7)
        "0312222222222120",  # 8: core bottom bevel (v=8)
        "0211111111111120",  # 9
        "0000000000000000",  # 10
        "0454444444444430",  # 11: pedestal top lip (v=11)
        "032bCCCCCCCCb220",  # 12: pedestal Meissner flux band (v=12)
        "032bbccccccbb220",  # 13: pedestal flux glow (v=13)
        "0342112332112320",  # 14: pedestal riveted base (v=14)
        "0000000000000000",  # 15: pedestal base shadow (v=15)
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 7. ITEM: wax_pattern.png
# Warm beeswax-gold sculpted 3D impeller/coil wax pattern (energy_amber ramp).
# ---------------------------------------------------------------------------
WAX_SILHOUETTE_GRID = [
    "................",
    "......0000......",
    "......0430......",
    ".....003200.....",
    "...0044332200...",
    "..044322221110..",
    ".04320343201110.",
    ".04304322110110.",
    ".03203243210110.",
    ".03202232110110.",
    ".02110221101100.",
    "..021111111100..",
    "...0011111100...",
    ".....000000.....",
    "................",
    "................",
]


def make_wax_pattern(P: dict) -> Image.Image:
    am = P["energy_amber"]
    legend = {
        ".": TRANSPARENT,
        "0": am[0],  # #6e3c16 warm dark beeswax outline
        "1": am[1],  # #a65f1b deep amber wax shadow
        "2": am[2],  # #d98d26 rich beeswax midtone
        "3": am[3],  # #f2be49 sunlit beeswax gold
        "4": am[4],  # #fff099 waxy specular highlight
    }
    return render_grid(WAX_SILHOUETTE_GRID, legend)


# ---------------------------------------------------------------------------
# 8. ITEM: ceramic_shell.png
# Pale white-cream kaolin slurry-coated investment shell (latex_cream ramp).
# ---------------------------------------------------------------------------
def make_ceramic_shell(P: dict) -> Image.Image:
    lc = P["latex_cream"]
    hb = P["hevea_bark"]
    legend = {
        ".": TRANSPARENT,
        "0": hb[1],  # #786d5f warm ceramic-clay outline
        "1": lc[0],  # #8c7d68 shaded kaolin slurry
        "2": lc[1],  # #b8a991 mid-shadow cream shell
        "3": lc[2],  # #dbd2be kaolin slurry body
        "4": lc[3],  # #eee8d8 bright pale cream coat
        "5": lc[4],  # #fbf8ef sunlit porcelain-white top-left highlight
    }
    grid = [
        "................",
        ".....000000.....",
        ".....054430.....",
        "....00443200....",
        "..005544332200..",
        ".05544333322110.",
        ".05443344322110.",
        ".04433454322110.",
        ".04333443322110.",
        ".04333333221110.",
        ".03322222211110.",
        "..032222211110..",
        "...0022111100...",
        ".....000000.....",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 9. ITEM: fired_investment_mold.png
# Bisque-fired hollow terracotta-cream ceramic investment shell with dark
# pour gate at the top.
# ---------------------------------------------------------------------------
def make_fired_investment_mold(P: dict) -> Image.Image:
    cl = P["clay"]
    lc = P["latex_cream"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": cl[0],  # #704739 terracotta bisque outline
        "1": cl[1],  # #85523e shaded bisque terracotta
        "2": cl[2],  # #ae7354 warm fired ceramic midtone
        "3": cl[4],  # #d29c7c sunlit bisque highlight
        "4": lc[2],  # #dbd2be pale cream kaolin highlight
        "5": lc[3],  # #eee8d8 crisp top-left ceramic rim
        "h": ci[0],  # #262b2e dark hollow pour gate
        "d": ci[1],  # #33383a inner gate throat
    }
    grid = [
        "................",
        "....00000000....",
        "...054hdh4320...",
        "...043hhh3210...",
        "..004322221100..",
        ".05433222211110.",
        ".04332233221110.",
        ".04322343221110.",
        ".03322332211110.",
        ".03222222111110.",
        ".02221111111100.",
        "..021111111100..",
        "...0011111100...",
        ".....000000.....",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 10. ITEM: precision_coil.png
# Intricate cast mirror-white Silver + Brass helical flux coil!
# ---------------------------------------------------------------------------
def make_precision_coil(P: dict) -> Image.Image:
    gl = P["glass"]
    lc = P["latex_cream"]
    br = P["bronze_brass"]
    am = P["energy_amber"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": ci[0],  # #262b2e crisp dark metallic outline
        "a": br[0],  # #5a3428 brass shadow
        "b": br[2],  # #ac6f4e brass mid
        "c": br[4],  # #e3bd6e bright brass flange
        "d": am[4],  # #fff099 brass specular
        "1": gl[0],  # #526470 silver shadow
        "2": gl[1],  # #738996 dark silver winding
        "3": gl[2],  # #96aeb8 mid silver winding
        "4": gl[3],  # #bdd2d9 bright silver winding
        "5": gl[4],  # #e3f0f2 mirror-white silver
        "w": lc[4],  # #fbf8ef pure specular glint
    }
    grid = [
        "................",
        "......0000......",
        ".....0dcba0.....",
        "...000dcba000...",
        "..0w543210cba0..",
        "..01100w543210..",
        "..0w5432100110..",
        "..01100w543210..",
        "..0w5432100110..",
        "..01100w543210..",
        "..043210001110..",
        "...000dcba000...",
        ".....0dcba0.....",
        "......0aa0......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 11. ITEM: turbine_impeller.png
# Precision 6-blade cast Bronze turbine impeller wheel!
# ---------------------------------------------------------------------------
def make_turbine_impeller(P: dict) -> Image.Image:
    br = P["bronze_brass"]
    cu = P["copper"]
    am = P["energy_amber"]
    ci = P["cast_iron"]
    legend = {
        ".": TRANSPARENT,
        "0": br[0],  # #5a3428 deep bronze outline
        "1": cu[1],  # #8c4e36 shaded bronze blade
        "2": br[2],  # #ac6f4e mid bronze rotor
        "3": br[3],  # #cf885e bright bronze blade
        "4": br[4],  # #e3bd6e sunlit bronze bevel
        "s": am[4],  # #fff099 crisp specular glint
        "h": ci[0],  # #262b2e central shaft bore
    }
    grid = [
        "................",
        ".....0000.......",
        "....0s4320..00..",
        "..0004320..0430.",
        ".0s430210.04320.",
        ".0432200003210..",
        "..00234432100...",
        "...043hh210.....",
        "....03hh2100....",
        "..002332211100..",
        ".0432000011210..",
        ".0320.0210210...",
        "..00..021000....",
        ".......0110.....",
        "........00......",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 12. ITEM: graphene_sheet.png
# Sleek iridescent dark-graphite hexagonal carbon lattice sheet
# (rubber + fluid_blue specular edge).
# ---------------------------------------------------------------------------
def make_graphene_sheet(P: dict) -> Image.Image:
    rb = P["rubber"]
    fb = P["fluid_blue"]
    bt = P["bismuth_teal"]
    gl = P["glass"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # #171a21 deep carbon outline & hex centers
        "1": rb[1],  # #222730 dark graphite bond
        "2": rb[2],  # #2f3642 mid graphite carbon lattice
        "3": rb[3],  # #434c5b light graphite bond
        "4": rb[4],  # #5e697a specular graphite node
        "c": fb[2],  # #347eb0 subtle cyan iridescence
        "C": fb[3],  # #58acd9 bright cyan sheen
        "t": bt[3],  # #52dbd0 iridescent teal edge
        "w": gl[4],  # #e3f0f2 crisp top-left glint
    }
    grid = [
        "................",
        ".......00.......",
        ".....00wt00.....",
        "...00wC433200...",
        "..0tC403030210..",
        ".0C433403022110.",
        ".0c303043202010.",
        ".03340302212110.",
        ".02030320201010.",
        ".02232022121100.",
        ".010202010100...",
        "..011211100.....",
        "....00100.......",
        "......00........",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 13. ITEM: silica_aerogel.png
# Tiny translucent pale-cyan wispy "frozen smoke" aerogel wafer!
# ---------------------------------------------------------------------------
def make_silica_aerogel(P: dict) -> Image.Image:
    gl = P["glass"]
    fb = P["fluid_blue"]
    legend = {
        ".": TRANSPARENT,
        "0": with_alpha(gl[1], 215),  # delicate cool slate-glass outline
        "1": with_alpha(gl[2], 180),  # shaded translucent edge
        "2": with_alpha(gl[3], 175),  # translucent silica body
        "3": with_alpha(gl[4], 200),  # bright frozen-smoke rim
        "c": with_alpha(fb[3], 165),  # airy cyan pore
        "C": with_alpha(fb[4], 190),  # luminous sky-cyan wisp
        "w": with_alpha(gl[4], 230),  # crisp specular highlight
    }
    grid = [
        "................",
        "................",
        ".....000000.....",
        "...00w3333200...",
        "..0w33C2232110..",
        ".0w3C223C22c110.",
        ".033223wC22c110.",
        ".032c22C2221110.",
        ".022c2223C21110.",
        ".022223C2221100.",
        "..021222211100..",
        "...001111100....",
        ".....00000......",
        "................",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 14. ITEM: split_octahedron.png
# Bismuth-palette (Teal/Gold/Violet/White-core) fractured octahedron
# metamaterial (#06 style).
# ---------------------------------------------------------------------------
def make_split_octahedron(P: dict) -> Image.Image:
    bt = P["bismuth_teal"]
    bv = P["bismuth_violet"]
    am = P["energy_amber"]
    gl = P["glass"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": bv[0],  # #241938 deep indigo-violet outline
        "t": bt[1],  # #1b6973 dark teal facet
        "T": bt[2],  # #2ba3a3 mid bismuth teal
        "c": bt[3],  # #52dbd0 bright electric teal
        "C": bt[4],  # #a6fff5 hot teal edge
        "g": am[2],  # #d98d26 warm bismuth gold
        "G": am[3],  # #f2be49 bright gold facet
        "Y": am[4],  # #fff099 gold specular
        "v": bv[1],  # #462c6e dark violet shadow
        "V": bv[2],  # #7648ad mid bismuth violet
        "p": bv[3],  # #a86be0 bright violet facet
        "P": bv[4],  # #dba8ff lavender edge
        "w": gl[4],  # #e3f0f2 glowing ice-white core
        "W": lc[4],  # #fbf8ef radiant white singularity core
    }
    grid = [
        "................",
        ".......00.......",
        "......0CT0......",
        ".....0CcYG0.....",
        "....0CcTYGg0....",
        "...0CcTTGGVp0...",
        "..00tTGGgVVp00..",
        "...0000ww0000...",
        "..00wWWWWWWw00..",
        "...0000ww0000...",
        "..00vVGGgTTt00..",
        "...0vVVpGTTt0...",
        "....0vVpPTt0....",
        ".....0vVPT0.....",
        "......0vv0......",
        ".......00.......",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 15. ITEM: quasicrystal_core.png
# Bismuth-palette glowing quasicrystal ring with floating white core (#11 style).
# ---------------------------------------------------------------------------
def make_quasicrystal_core(P: dict) -> Image.Image:
    bt = P["bismuth_teal"]
    bv = P["bismuth_violet"]
    am = P["energy_amber"]
    gl = P["glass"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": bv[0],  # #241938 deep indigo-violet outline
        "t": bt[1],  # #1b6973 dark teal
        "T": bt[2],  # #2ba3a3 mid teal
        "c": bt[3],  # #52dbd0 bright teal
        "C": bt[4],  # #a6fff5 hot teal
        "g": am[2],  # #d98d26 warm gold
        "G": am[3],  # #f2be49 bright gold
        "Y": am[4],  # #fff099 gold highlight
        "v": bv[1],  # #462c6e dark violet
        "V": bv[2],  # #7648ad mid violet
        "p": bv[3],  # #a86be0 bright violet
        "P": bv[4],  # #dba8ff lavender highlight
        "w": gl[4],  # #e3f0f2 pale cyan-white halo
        "W": lc[4],  # #fbf8ef floating pure white core
    }
    grid = [
        "................",
        ".....000000.....",
        "...00CcTYGG00...",
        "..0CcT0000GGg0..",
        ".0Cc00....00Gp0.",
        ".0cT0..00..0pV0.",
        ".0T0..0wW0..0V0.",
        ".0T0.0wWWw0.0V0.",
        ".0g0.0wWWw0.0v0.",
        ".0g0..0wW0..0v0.",
        ".0Gg0..00..0Vv0.",
        ".0GG00....00Vv0.",
        "..0gGY0000pVv0..",
        "...00YPPpVv00...",
        ".....000000.....",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 16. ITEM: mobius_resonator.png
# Bismuth-palette impossible glowing Mobius topological loop (#16 style).
# ---------------------------------------------------------------------------
def make_mobius_resonator(P: dict) -> Image.Image:
    bt = P["bismuth_teal"]
    bv = P["bismuth_violet"]
    am = P["energy_amber"]
    gl = P["glass"]
    lc = P["latex_cream"]
    legend = {
        ".": TRANSPARENT,
        "0": bv[0],  # #241938 deep indigo-violet outline
        "t": bt[1],  # #1b6973 dark teal
        "T": bt[2],  # #2ba3a3 mid teal
        "c": bt[3],  # #52dbd0 bright teal
        "C": bt[4],  # #a6fff5 hot teal
        "g": am[2],  # #d98d26 warm gold
        "G": am[3],  # #f2be49 bright gold
        "Y": am[4],  # #fff099 gold glint
        "v": bv[1],  # #462c6e dark violet
        "V": bv[2],  # #7648ad mid violet
        "p": bv[3],  # #a86be0 bright violet
        "P": bv[4],  # #dba8ff lavender glint
        "w": gl[4],  # #e3f0f2 resonance halo
        "W": lc[4],  # #fbf8ef glowing twist nexus
    }
    grid = [
        "................",
        "................",
        "................",
        "..0000....0000..",
        ".0CcTY0..0pPGG0.",
        "0Cc00YG00pP00Gg0",
        "0cT0.0wWWw0.0gV0",
        "0Tt0.0wWWw0.0Vv0",
        "0tV00VP00CT00vv0",
        ".0VPpp0..0TCct0.",
        "..0000....0000..",
        "................",
        "................",
        "................",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/aerogel_block.png", make_aerogel_block),
    ("block/cvd_chamber_side.png", make_cvd_chamber_side),
    ("block/cvd_chamber_plasma.png", make_cvd_chamber_plasma),
    ("block/cvd_chamber_top.png", make_cvd_chamber_top),
    ("block/flux_levitator_top.png", make_flux_levitator_top),
    ("block/flux_levitator_side.png", make_flux_levitator_side),
    ("item/wax_pattern.png", make_wax_pattern),
    ("item/ceramic_shell.png", make_ceramic_shell),
    ("item/fired_investment_mold.png", make_fired_investment_mold),
    ("item/precision_coil.png", make_precision_coil),
    ("item/turbine_impeller.png", make_turbine_impeller),
    ("item/graphene_sheet.png", make_graphene_sheet),
    ("item/silica_aerogel.png", make_silica_aerogel),
    ("item/split_octahedron.png", make_split_octahedron),
    ("item/quasicrystal_core.png", make_quasicrystal_core),
    ("item/mobius_resonator.png", make_mobius_resonator),
]

HERO_REFS = [
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: lab_glass", "item/lab_glass.png"),
    ("REF: bronze_ingot", "item/bronze_ingot.png"),
    ("REF: silver_wire", "item/silver_wire.png"),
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
    cell_w = 200
    cell_h = 100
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
        "Imperfect Materials - Iteration 13 Art Contact Sheet (4x nearest-neighbor)",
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
        draw.text((x0 + 8, ty + tile + 8), label[:26], fill=text_col)

    CONTACT_SHEET_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(CONTACT_SHEET_PATH, "PNG")


def verify_textures(P: dict) -> None:
    allowed_rgb = {(0, 0, 0)}
    for ramp in P.values():
        for rgba in ramp:
            allowed_rgb.add(rgba[:3])

    for rel, _ in GENERATORS:
        im = Image.open(TEX_DIR / rel).convert("RGBA")
        assert im.size == (16, 16), f"{rel} has size {im.size}"
        for r, g, b, a in im.getdata():
            if a == 0:
                continue
            if (r, g, b) == (0, 0, 0):
                raise AssertionError(f"Pure black #000000 found in {rel}")
            if (r, g, b) not in allowed_rgb:
                raise AssertionError(f"Non-palette RGB {(r, g, b)} in {rel}")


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
