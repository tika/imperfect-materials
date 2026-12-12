#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for Imperfect Materials:
Iteration 7 — World Reserves & Workshop Storage.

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
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "iteration7_contact_sheet.png"

TRANSPARENT = (0, 0, 0, 0)


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, 255)


def load_palette() -> dict[str, list[tuple[int, int, int, int]]]:
    data = json.loads(PALETTE_PATH.read_text(encoding="utf-8"))
    ramps = {name: [hex_to_rgba(c) for c in ramp] for name, ramp in data["ramps"].items()}

    # Shared canary-yellow sulfur ramp (exact match to generate_age1_crucible_art.py)
    ramps["sulfur"] = [
        hex_to_rgba("#786314"),  # 0: shadow / outline
        hex_to_rgba("#ad941c"),  # 1: dark
        hex_to_rgba("#dbc428"),  # 2: mid
        hex_to_rgba("#f2e249"),  # 3: light
        hex_to_rgba("#fff799"),  # 4: highlight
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
# 1. BLOCK: oil_shale.png
# Dark layered sedimentary shale rock (cast_iron + rubber dark strata)
# glistening with thick black-brown bitumen seams and subtle oily cyan-amber sheen.
# ---------------------------------------------------------------------------
def make_oil_shale(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    rb = P["rubber"]
    cu = P["copper"]
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    legend = {
        "0": rb[0],  # #171a21 deepest bitumen seam
        "1": rb[1],  # #222730 dark bitumen / recessed shale
        "2": ci[0],  # #262b2e dark shale bed
        "3": ci[1],  # #33383a mid-dark shale layer
        "4": ci[2],  # #3b4142 mid shale strata
        "5": ci[3],  # #4e5556 light shale ridge
        "6": ci[4],  # #687071 top-left shale edge highlight
        "b": cu[0],  # #613a32 warm black-brown bitumen undertone
        "c": fb[2],  # #347eb0 subtle oily cyan sheen
        "C": fb[3],  # #58acd9 bright oily cyan glint
        "a": am[0],  # #6e3c16 dark amber-brown oil sheen
        "A": am[1],  # #a65f1b warm oily amber glint
    }
    grid = [
        "4554322345543234",
        "3443211234432223",
        "1221000112210011",
        "00b00C00b00a0000",
        "2345654322345542",
        "2344433212344332",
        "1233221101233221",
        "01100a0000110c00",
        "0000bA0010000b00",
        "3455543223456543",
        "2344332112344432",
        "1222110001222111",
        "00c00b00000a00b0",
        "1234554322345431",
        "2344433212344322",
        "1122110001122110",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 2. BLOCK: sulfur_vent_side.png
# Cracked dark volcanic basalt (cast_iron dark) crusted with bright canary-yellow
# sulfur mineral deposits around fissures.
# ---------------------------------------------------------------------------
def make_sulfur_vent_side(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    rb = P["rubber"]
    cl = P["clay"]
    sf = P["sulfur"]
    legend = {
        "0": rb[0],  # #171a21 deep volcanic crack
        "1": ci[0],  # #262b2e dark basalt
        "2": ci[1],  # #33383a mid-dark basalt
        "3": ci[2],  # #3b4142 mid basalt face
        "4": ci[3],  # #4e5556 light basalt ridge
        "v": cl[0],  # #704739 warm scorched volcanic edge
        "s": sf[0],  # #786314 sulfur shadow / crust edge
        "S": sf[1],  # #ad941c dark sulfur deposit
        "y": sf[2],  # #dbc428 mid canary sulfur
        "Y": sf[3],  # #f2e249 bright sulfur crystal
        "W": sf[4],  # #fff799 top-left sulfur glint
    }
    grid = [
        "3432sYWy1sYys343",
        "23210SWy0SYyS232",
        "2332s0Sy10Ss1232",
        "1221v00s210v1121",
        "233210sS32012332",
        "3432sS0y210s2432",
        "2321SY0S10sS1321",
        "122sYW0110SyS221",
        "2321Ss0220sY1232",
        "23321003310s1232",
        "12210v1221001121",
        "2332012332102332",
        "3431s124321s2432",
        "2321S013210S1321",
        "1221001221001221",
        "1110111111101111",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 3. BLOCK: sulfur_vent_top.png
# Volcanic fumarole vent opening: dark recessed fissure center ringed by crusty
# bright yellow sulfur crystals and warm volcanic stone.
# ---------------------------------------------------------------------------
def make_sulfur_vent_top(P: dict) -> Image.Image:
    ci = P["cast_iron"]
    rb = P["rubber"]
    cl = P["clay"]
    em = P["ember"]
    sf = P["sulfur"]
    legend = {
        "0": rb[0],  # #171a21 deep fumarole fissure
        "1": rb[1],  # #222730 recessed vent wall
        "2": ci[0],  # #262b2e dark volcanic basalt
        "3": ci[1],  # #33383a mid-dark basalt
        "4": ci[2],  # #3b4142 mid basalt
        "5": ci[3],  # #4e5556 light basalt rim
        "v": cl[0],  # #704739 warm volcanic stone
        "V": cl[1],  # #85523e warm volcanic highlight
        "e": em[0],  # #5c1e16 deep subterranean heat undertone
        "s": sf[0],  # #786314 sulfur shadow
        "S": sf[1],  # #ad941c dark sulfur
        "y": sf[2],  # #dbc428 mid canary sulfur
        "Y": sf[3],  # #f2e249 bright sulfur crystal
        "W": sf[4],  # #fff799 sulfur highlight
    }
    grid = [
        "4543223443223432",
        "5432vV3432v23322",
        "432vsSYySsVv2233",
        "32vSYWYyYWSv2343",
        "2vSYWyySSyYSv232",
        "2sYWys111sYySs22",
        "3SYys10001sYyS32",
        "4YyS100e001SyY32",
        "4yYs10e0001SYy32",
        "3sYy110001sYyS22",
        "2sSYys111sSYs223",
        "2vSSyYSssSYsv233",
        "32vsSYyYySsVv232",
        "4322vVsssVv22322",
        "3432223432223321",
        "2332234322332212",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 4. BLOCK: ceramic_jar_side.png
# Glazed workshop storage vessel wall: clay ramp with cream latex_cream glazed
# shoulder band (v=5..7) and cast_iron reinforcing hoop (v=8..9).
# Aligned to ceramic_jar model UV bands:
#   v=2..5  -> neck rim
#   v=5..14 -> wide belly (shoulder cream band + iron hoop + terracotta body)
#   v=14..16 -> grounded base
# ---------------------------------------------------------------------------
def make_ceramic_jar_side(P: dict) -> Image.Image:
    cl = P["clay"]
    lc = P["latex_cream"]
    ci = P["cast_iron"]
    legend = {
        "0": cl[0],  # #704739 clay shadow
        "1": cl[1],  # #85523e clay dark
        "2": cl[2],  # #ae7354 clay mid
        "3": cl[3],  # #be8161 clay light
        "4": cl[4],  # #d29c7c clay specular glaze
        "a": lc[0],  # #8c7d68 cream shadow
        "b": lc[1],  # #b8a991 cream dark
        "c": lc[2],  # #dbd2be cream mid
        "d": lc[3],  # #eee8d8 cream light
        "e": lc[4],  # #fbf8ef cream glaze specular
        "i": ci[0],  # #262b2e iron shadow
        "j": ci[1],  # #33383a iron dark
        "k": ci[2],  # #3b4142 iron mid
        "l": ci[3],  # #4e5556 iron light
        "m": ci[4],  # #687071 iron rivet / sheen
    }
    grid = [
        "1234433222222110",  # 0: top lip margin
        "1233322222111100",  # 1: rim lip
        "1234433322221110",  # 2: neck top (v=2)
        "0123433222211100",  # 3: neck mid (v=3)
        "0012222111110000",  # 4: neck-shoulder groove (v=4)
        "bcdeeeddccccbbba",  # 5: cream glazed shoulder top (v=5)
        "bcdeedddcccbbbba",  # 6: cream glazed shoulder mid (v=6)
        "abccbbbbbbaaaaaa",  # 7: cream shoulder bottom lip (v=7)
        "jkllmlkkjkkllmlj",  # 8: cast_iron reinforcing hoop top w/ rivets (v=8)
        "iijjjjiiiiijjjii",  # 9: cast_iron reinforcing hoop shadow (v=9)
        "1234433222211100",  # 10: glazed clay belly upper (v=10)
        "1234332222211100",  # 11: glazed clay belly mid (v=11)
        "0123322221111000",  # 12: glazed clay belly lower (v=12)
        "0112222111100000",  # 13: belly taper shadow (v=13)
        "0122221111100000",  # 14: base foot upper (v=14)
        "0011111000000000",  # 15: base foot grounded shadow (v=15)
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 5. BLOCK: ceramic_jar_top.png
# Circular ceramic jar rim (clay ramp) with cream shoulder surround and hollow
# dark interior center (aligned to [2..14] belly shoulder, [4..12] neck rim,
# [5..11] hollow interior).
# ---------------------------------------------------------------------------
def make_ceramic_jar_top(P: dict) -> Image.Image:
    cl = P["clay"]
    lc = P["latex_cream"]
    rb = P["rubber"]
    legend = {
        "0": cl[0],  # #704739 clay shadow
        "1": cl[1],  # #85523e clay dark
        "2": cl[2],  # #ae7354 clay mid
        "3": cl[3],  # #be8161 clay light
        "4": cl[4],  # #d29c7c clay highlight
        "a": lc[0],  # #8c7d68 cream shadow
        "b": lc[1],  # #b8a991 cream dark
        "c": lc[2],  # #dbd2be cream mid
        "d": lc[3],  # #eee8d8 cream light
        "e": lc[4],  # #fbf8ef cream highlight
        "x": rb[0],  # #171a21 deep hollow interior
        "y": rb[1],  # #222730 inner wall shadow
    }
    grid = [
        "bcddddccccccbbba",
        "cdeeccccccccbbba",
        "deeddccccccbbbaa",
        "dedc0122210cbbaa",
        "edc034433210bbaa",
        "ddc1430yy021cbaa",
        "dcc230yxx011cbaa",
        "ccc22yxxxy10cbaa",
        "ccc22yxxxy10bbaa",
        "ccb120yxx010bbaa",
        "cbb1100yy000baaa",
        "bba011110000aaaa",
        "bbaa0000000aaaaa",
        "bbaaaaaaaaaaaaaa",
        "baaaaaaaaaaaaaaa",
        "aaaaaaaaaaaaaaaa",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 6. BLOCK: ceramic_jar_liquid.png
# Glossy dark-amber/cyan fluid surface texture for filled jars.
# Central [5..11] shows a crisp glossy meniscus & specular highlight in the jar!
# ---------------------------------------------------------------------------
def make_ceramic_jar_liquid(P: dict) -> Image.Image:
    fb = P["fluid_blue"]
    am = P["energy_amber"]
    rb = P["rubber"]
    legend = {
        "0": rb[0],  # #171a21 deepest fluid edge
        "1": fb[0],  # #183654 deep teal-blue fluid
        "2": fb[1],  # #235580 dark cyan-blue fluid
        "3": fb[2],  # #347eb0 mid cyan fluid
        "4": fb[3],  # #58acd9 bright cyan sheen
        "5": fb[4],  # #9adcf2 crisp specular highlight
        "a": am[0],  # #6e3c16 deep dark-amber oil swirl
        "b": am[1],  # #a65f1b rich amber-gold depth
        "c": am[2],  # #d98d26 glowing amber surface swirl
        "d": am[3],  # #f2be49 bright amber glint
    }
    grid = [
        "112211a1122211a1",
        "12332a1123321ab1",
        "23432112343211a1",
        "12211a1122211221",
        "11a1123332111232",
        "1ab1234432211221",
        "22113554c21111a1",
        "123245cbba111ab1",
        "122134bbaa112211",
        "11a12cbaa1111232",
        "1ab112aa11211221",
        "22111111122111a1",
        "123211a112321ab1",
        "13432ab123432111",
        "123211a1123211a1",
        "1121111111211111",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 7. ITEM: raw_bitumen.png
# Sticky glossy dark-charcoal Raw Bitumen hydrocarbon clump (rubber ramp with
# crisp oily specular highlights).
# ---------------------------------------------------------------------------
def make_raw_bitumen(P: dict) -> Image.Image:
    rb = P["rubber"]
    cu = P["copper"]
    fb = P["fluid_blue"]
    gl = P["glass"]
    am = P["energy_amber"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # #171a21 deep hue-shifted outline / shadow
        "1": rb[1],  # #222730 dark bitumen body
        "2": rb[2],  # #2f3642 mid bitumen
        "3": rb[3],  # #434c5b light glossy slope
        "4": rb[4],  # #5e697a bright hydrocarbon sheen
        "b": cu[0],  # #613a32 warm dark tar undertone
        "a": am[0],  # #6e3c16 warm amber-oil reflection
        "c": fb[2],  # #347eb0 oily cyan iridescence
        "C": fb[3],  # #58acd9 bright oily cyan glint
        "s": gl[4],  # #e3f0f2 crisp wet specular pinpoint
    }
    grid = [
        "................",
        "................",
        ".....00000......",
        "....0343210.....",
        "...03sC432100...",
        "..034C32211210..",
        "..033221123420..",
        ".0232111124s310.",
        ".022110b1122110.",
        ".01210ba1111100.",
        "..0111bb111100..",
        "..001111100110..",
        "...000110..010..",
        ".....000....0...",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


# ---------------------------------------------------------------------------
# 8. ITEM: tar_pitch.png
# Sleek molded dark Tar Pitch briquette/cake (rubber + warm copper shadow
# undertone, crisp top-left sheen).
# ---------------------------------------------------------------------------
def make_tar_pitch(P: dict) -> Image.Image:
    rb = P["rubber"]
    cu = P["copper"]
    gl = P["glass"]
    fb = P["fluid_blue"]
    legend = {
        ".": TRANSPARENT,
        "0": rb[0],  # #171a21 deep hue-shifted outline
        "1": rb[1],  # #222730 dark molded side
        "2": rb[2],  # #2f3642 mid pitch face
        "3": rb[3],  # #434c5b light beveled top
        "4": rb[4],  # #5e697a bright top-left sheen
        "s": gl[3],  # #bdd2d9 crisp top-left specular
        "S": gl[4],  # #e3f0f2 pinpoint sheen highlight
        "c": fb[2],  # #347eb0 subtle cool oil glint
        "b": cu[0],  # #613a32 warm copper shadow undertone
        "B": cu[1],  # #8c4e36 warm bevel undertone
    }
    grid = [
        "................",
        "................",
        "................",
        ".....000000.....",
        "...004S433200...",
        "..04Ss43322210..",
        ".04s43322221110.",
        ".0333222c2111b0.",
        ".02222222111bB0.",
        ".0112221111bb10.",
        ".01b111111bb100.",
        "..00bb111bb100..",
        "....00bbbb000...",
        "......0000......",
        "................",
        "................",
    ]
    return render_grid(grid, legend)


GENERATORS = [
    ("block/oil_shale.png", make_oil_shale),
    ("block/sulfur_vent_side.png", make_sulfur_vent_side),
    ("block/sulfur_vent_top.png", make_sulfur_vent_top),
    ("block/ceramic_jar_side.png", make_ceramic_jar_side),
    ("block/ceramic_jar_top.png", make_ceramic_jar_top),
    ("block/ceramic_jar_liquid.png", make_ceramic_jar_liquid),
    ("item/raw_bitumen.png", make_raw_bitumen),
    ("item/tar_pitch.png", make_tar_pitch),
]

HERO_REFS = [
    ("REF: workshop_cast_iron", "block/workshop_cast_iron.png"),
    ("REF: furnace_clay", "block/furnace_clay.png"),
    ("REF: sulfur", "item/sulfur.png"),
    ("REF: cured_rubber", "item/cured_rubber.png"),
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
        "Imperfect Materials - Iteration 7 World Reserves & Workshop Storage (4x nearest-neighbor)",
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
        for r, g, b, a in img.getdata():
            if a > 0:
                assert (r, g, b) != (0, 0, 0), f"Pure #000000 pixel in {rel}"
        img.save(out_path, format="PNG")
        print(f"wrote {out_path.relative_to(ROOT)}")
    build_contact_sheet()
    print(f"Done: {len(GENERATORS)} textures + 4x contact sheet.")


if __name__ == "__main__":
    main()
