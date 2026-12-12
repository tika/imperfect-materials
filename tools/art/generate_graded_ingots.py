#!/usr/bin/env python3
"""
Hand-crafted deterministic 16x16 pixel-art generator for graded ingots
(Tin, Zinc, Bronze, Brass, Lead, Silver x 5 quality tiers: d, c, b, a, s).

Every pixel is placed deterministically from hue-shifted metallic ramps.
Zero random RGB noise. Zero #000000. Consistent top-left lighting.
"""

from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TEX_ITEM_DIR = ROOT / "src" / "main" / "resources" / "assets" / "impmat" / "textures" / "item"
CONTACT_SHEET_PATH = ROOT / "build" / "art" / "ingots_contact_sheet.png"
LEAD_SILVER_SHEET_PATH = ROOT / "build" / "art" / "lead_silver_ingots_sheet.png"

TRANSPARENT = (0, 0, 0, 0)

TIERS = ("d", "c", "b", "a", "s")
TIER_LABELS = {
    "d": "D Crude",
    "c": "C Impure",
    "b": "B Standard",
    "a": "A Refined",
    "s": "S Electrolytic",
}


def hex_to_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    r, g, b = int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)
    assert (r, g, b) != (0, 0, 0), "Pure #000000 is forbidden"
    return (r, g, b, 255)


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
# 5 Tier Pixel-Art Templates (exact vanilla ingot silhouette, 16x16)
# Legend keys:
#   . = transparent
#   0 = deep bottom-right outline shadow
#   1 = top-left / outer outline
#   2 = dark slag pit / impurity / deep crevice
#   3 = front-right wall dark
#   4 = front-right wall mid-dark / rough bevel
#   5 = front-left wall mid
#   6 = top face mid / matte plane
#   7 = top face light / brushed plane
#   8 = crisp bevel ridge / polished gleam
#   9 = mirror specular peak / glint core
#   p = subtle pearlescent glint halo (Electrolytic S-tier)
# ---------------------------------------------------------------------------

GRID_D = [  # Crude: darker, duller, pitted slag spots, broken matte bevel
    "................",
    "................",
    "..........11....",
    ".......111543...",
    "....1115626543..",
    ".11152665646543.",
    "1656642665626763",
    "1464556676563430",
    "1426567563234430",
    "1445665332334540",
    "134453323344300.",
    ".134532333000...",
    "..13432000......",
    "...1100.........",
    "................",
    "................",
]

GRID_C = [  # Impure: matte finish, uneven top face, a few dark impurity flecks
    "................",
    "................",
    "..........11....",
    ".......111553...",
    "....1116676653..",
    ".11166276626653.",
    "1766766627677763",
    "1576667776763540",
    "1557667764334540",
    "1555766433235550",
    "145564333355400.",
    ".145643344000...",
    "..14542000......",
    "...1100.........",
    "................",
    "................",
]

GRID_B = [  # Standard: clean, even brushed ingot with crisp top-left bevel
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

GRID_A = [  # Refined: brighter, higher-contrast polished sheen + clean diagonal gleam
    "................",
    "................",
    "..........11....",
    ".......111673...",
    "....1116787653..",
    ".11167898667653.",
    "1878987667898763",
    "1689866789874650",
    "1668778986445650",
    "1666987544456660",
    "156685444566500.",
    ".156854455000...",
    "..15653000......",
    "...1100.........",
    "................",
    "................",
]

GRID_S = [  # Electrolytic: luminous mirror-bright highlight + pearlescent top-left glint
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

TIER_GRIDS = {
    "d": GRID_D,
    "c": GRID_C,
    "b": GRID_B,
    "a": GRID_A,
    "s": GRID_S,
}

# ---------------------------------------------------------------------------
# Hue-shifted metallic ramps per metal x quality tier
# Keys: 0, 1, 2, 3, 4, 5, 6, 7, 8, 9, p
# ---------------------------------------------------------------------------

METALS: dict[str, dict[str, dict[str, str]]] = {
    # TIN: Cool silvery-white with crisp icy-slate blue shadow shift
    "tin": {
        "d": {
            "0": "#2b303a",
            "1": "#454c59",
            "2": "#343944",
            "3": "#4f5664",
            "4": "#5e6675",
            "5": "#717a8a",
            "6": "#8690a0",
            "7": "#9da7b6",
            "8": "#b2bcc9",
            "9": "#c6cfd9",
            "p": "#d5dfe8",
        },
        "c": {
            "0": "#323845",
            "1": "#505868",
            "2": "#3d4452",
            "3": "#5d6677",
            "4": "#6d7688",
            "5": "#848ea0",
            "6": "#a2acb9",
            "7": "#b8c2cf",
            "8": "#cdd7e3",
            "9": "#dfe8f2",
            "p": "#eaf2fa",
        },
        "b": {
            "0": "#3a4152",
            "1": "#5b6476",
            "2": "#4d5566",
            "3": "#6c7587",
            "4": "#7c8698",
            "5": "#9aa4b5",
            "6": "#b9c4d2",
            "7": "#cdd8e5",
            "8": "#e5eef7",
            "9": "#f3f8fc",
            "p": "#eef6ff",
        },
        "a": {
            "0": "#3b4458",
            "1": "#5e6a80",
            "2": "#505b70",
            "3": "#707d94",
            "4": "#8492aa",
            "5": "#a5b3c8",
            "6": "#c6d3e3",
            "7": "#dce6f2",
            "8": "#eff5fc",
            "9": "#fafdff",
            "p": "#e4f4ff",
        },
        "s": {
            "0": "#46526b",
            "1": "#6b7994",
            "2": "#5d6b85",
            "3": "#8291ab",
            "4": "#9aa9c2",
            "5": "#b8c6dc",
            "6": "#d3dfee",
            "7": "#e6f0fa",
            "8": "#f4f9ff",
            "9": "#ffffff",
            "p": "#d2f0ff",
        },
    },
    # ZINC: Cool bluish-grey metallic (distinctly cooler/darker steel-blue than Tin)
    "zinc": {
        "d": {
            "0": "#222533",
            "1": "#393e52",
            "2": "#2a2e3f",
            "3": "#43495e",
            "4": "#4f566e",
            "5": "#5f6780",
            "6": "#707994",
            "7": "#828ca8",
            "8": "#96a1bd",
            "9": "#aab5cf",
            "p": "#bfd0eb",
        },
        "c": {
            "0": "#272c3d",
            "1": "#424961",
            "2": "#31374a",
            "3": "#4e5670",
            "4": "#5c6582",
            "5": "#707a99",
            "6": "#8691b0",
            "7": "#9aa6c4",
            "8": "#b0bcd9",
            "9": "#c6d2eb",
            "p": "#d4e2fa",
        },
        "b": {
            "0": "#2c3347",
            "1": "#48526e",
            "2": "#3c455e",
            "3": "#576280",
            "4": "#687494",
            "5": "#7f8dad",
            "6": "#97a6c4",
            "7": "#aebcd9",
            "8": "#cbd8ef",
            "9": "#e0eaf9",
            "p": "#d4e6ff",
        },
        "a": {
            "0": "#2f3852",
            "1": "#4e5c7d",
            "2": "#414e6b",
            "3": "#5f6e91",
            "4": "#7383a8",
            "5": "#8d9ec2",
            "6": "#a8b9db",
            "7": "#c1d0ed",
            "8": "#dce7fa",
            "9": "#f0f5ff",
            "p": "#cde4ff",
        },
        "s": {
            "0": "#354166",
            "1": "#526391",
            "2": "#44547d",
            "3": "#6578a8",
            "4": "#7a90c2",
            "5": "#93a9db",
            "6": "#aec3ed",
            "7": "#c7d8fa",
            "8": "#e0ebff",
            "9": "#f5f9ff",
            "p": "#9ed4ff",
        },
    },
    # BRONZE: Warm antique olive-bronze (distinct from reddish Copper and yellow Brass)
    "bronze": {
        "d": {
            "0": "#362818",
            "1": "#4f3d23",
            "2": "#3d2e1b",
            "3": "#5b4728",
            "4": "#695330",
            "5": "#786139",
            "6": "#877043",
            "7": "#99804f",
            "8": "#ad935e",
            "9": "#bfa670",
            "p": "#d4c08a",
        },
        "c": {
            "0": "#3f2e1a",
            "1": "#5c4727",
            "2": "#47351e",
            "3": "#6a532f",
            "4": "#7a6137",
            "5": "#8c7142",
            "6": "#9e834e",
            "7": "#b0945b",
            "8": "#c4a86c",
            "9": "#d6bd82",
            "p": "#e6d29c",
        },
        "b": {
            "0": "#47341c",
            "1": "#68502b",
            "2": "#574222",
            "3": "#775e33",
            "4": "#886d3c",
            "5": "#9e8149",
            "6": "#b39557",
            "7": "#c4a664",
            "8": "#dbc07b",
            "9": "#edd798",
            "p": "#f2e6b8",
        },
        "a": {
            "0": "#4d381c",
            "1": "#70562c",
            "2": "#5f4724",
            "3": "#826635",
            "4": "#967840",
            "5": "#ad8d4e",
            "6": "#c4a35d",
            "7": "#d6b76e",
            "8": "#ebcf86",
            "9": "#fae6aa",
            "p": "#f7efc4",
        },
        "s": {
            "0": "#574021",
            "1": "#7e6333",
            "2": "#6b5229",
            "3": "#91743e",
            "4": "#a8894c",
            "5": "#bf9e5c",
            "6": "#d4b46e",
            "7": "#e6ca85",
            "8": "#f5e1a4",
            "9": "#fff5cf",
            "p": "#d5f0cc",
        },
    },
    # BRASS: Bright warm golden-brass (sunny gold, brighter & yellower than Bronze)
    "brass": {
        "d": {
            "0": "#4a3314",
            "1": "#6b4d1d",
            "2": "#543b16",
            "3": "#7a5921",
            "4": "#8c6828",
            "5": "#a17b31",
            "6": "#b58f3c",
            "7": "#c7a148",
            "8": "#dbb65a",
            "9": "#ebd074",
            "p": "#f5e396",
        },
        "c": {
            "0": "#543915",
            "1": "#7a5820",
            "2": "#614418",
            "3": "#8c6725",
            "4": "#a1792d",
            "5": "#b88e37",
            "6": "#cfa544",
            "7": "#e0b852",
            "8": "#f0cc67",
            "9": "#fae087",
            "p": "#fff0b0",
        },
        "b": {
            "0": "#5e4016",
            "1": "#876121",
            "2": "#70501b",
            "3": "#9c7328",
            "4": "#b38732",
            "5": "#cca03e",
            "6": "#e3b94e",
            "7": "#f2cd61",
            "8": "#ffe27d",
            "9": "#fff1a8",
            "p": "#fff7c7",
        },
        "a": {
            "0": "#664515",
            "1": "#946b22",
            "2": "#7c581c",
            "3": "#ab7f2a",
            "4": "#c49635",
            "5": "#deb143",
            "6": "#f2cb57",
            "7": "#ffe070",
            "8": "#fff099",
            "9": "#fff9cc",
            "p": "#fffbe0",
        },
        "s": {
            "0": "#75521b",
            "1": "#a67c2c",
            "2": "#8f6824",
            "3": "#bf9237",
            "4": "#d9ab45",
            "5": "#f0c759",
            "6": "#ffe073",
            "7": "#fff099",
            "8": "#fff9c7",
            "9": "#fffff0",
            "p": "#f2faff",
        },
    },
    # LEAD: Heavy dark blue-slate metallic (clearly darker and denser than Zinc)
    "lead": {
        "d": {
            "0": "#151822",
            "1": "#242938",
            "2": "#1b1f2b",
            "3": "#2c3242",
            "4": "#353c4f",
            "5": "#414a60",
            "6": "#4e5870",
            "7": "#5d6882",
            "8": "#6f7b96",
            "9": "#8390ab",
            "p": "#98a8c4",
        },
        "c": {
            "0": "#191d29",
            "1": "#2a3040",
            "2": "#212634",
            "3": "#333b4d",
            "4": "#3e475c",
            "5": "#4d5770",
            "6": "#5c6882",
            "7": "#6d7a96",
            "8": "#8493b0",
            "9": "#9baac7",
            "p": "#b0c2de",
        },
        "b": {
            "0": "#1e2330",
            "1": "#30384a",
            "2": "#272e3d",
            "3": "#3b4459",
            "4": "#48536b",
            "5": "#586580",
            "6": "#697794",
            "7": "#7c8ba8",
            "8": "#99a9c4",
            "9": "#b8c6de",
            "p": "#c2d4eb",
        },
        "a": {
            "0": "#202636",
            "1": "#343e54",
            "2": "#2a3245",
            "3": "#424e69",
            "4": "#515f7d",
            "5": "#637394",
            "6": "#7687a8",
            "7": "#8c9ebf",
            "8": "#abbad9",
            "9": "#cbd7f0",
            "p": "#b8d2f5",
        },
        "s": {
            "0": "#21293b",
            "1": "#36415c",
            "2": "#2b354b",
            "3": "#455373",
            "4": "#55668a",
            "5": "#677aa1",
            "6": "#798db5",
            "7": "#92a7cf",
            "8": "#b4c6e6",
            "9": "#d8e4f7",
            "p": "#9bc8ff",
        },
    },
    # SILVER: Bright luminous cool mirror-white silver (clearly brighter and purer than Tin)
    "silver": {
        "d": {
            "0": "#394250",
            "1": "#596578",
            "2": "#465060",
            "3": "#6a778c",
            "4": "#7f8da3",
            "5": "#99a7bd",
            "6": "#b2bfd4",
            "7": "#c8d4e6",
            "8": "#dce6f5",
            "9": "#edf3fc",
            "p": "#f2f8ff",
        },
        "c": {
            "0": "#404b5c",
            "1": "#637187",
            "2": "#505d70",
            "3": "#77879e",
            "4": "#8f9fb8",
            "5": "#aabacf",
            "6": "#c4d3e6",
            "7": "#d8e4f2",
            "8": "#eaf2fa",
            "9": "#f5f9ff",
            "p": "#f0faff",
        },
        "b": {
            "0": "#465468",
            "1": "#6c7f99",
            "2": "#5a6c85",
            "3": "#8599b5",
            "4": "#a1b4cf",
            "5": "#bed0e8",
            "6": "#d7e5f5",
            "7": "#eaf3fc",
            "8": "#f6fbff",
            "9": "#ffffff",
            "p": "#dff6ff",
        },
        "a": {
            "0": "#4a5b73",
            "1": "#7388a6",
            "2": "#617591",
            "3": "#8fa6c4",
            "4": "#adc2de",
            "5": "#cadcf2",
            "6": "#e2eefb",
            "7": "#f2f8ff",
            "8": "#fafdff",
            "9": "#ffffff",
            "p": "#d4f4ff",
        },
        "s": {
            "0": "#4e6380",
            "1": "#7991b3",
            "2": "#667d9e",
            "3": "#96afd1",
            "4": "#b5cce8",
            "5": "#cfe2f7",
            "6": "#e1effc",
            "7": "#f0f7ff",
            "8": "#fafdff",
            "9": "#ffffff",
            "p": "#a8ebff",
        },
    },
}


def build_legend(ramp: dict[str, str]) -> dict[str, tuple[int, int, int, int]]:
    legend: dict[str, tuple[int, int, int, int]] = {".": TRANSPARENT}
    for k, hex_color in ramp.items():
        legend[k] = hex_to_rgba(hex_color)
    return legend


def generate_ingots() -> dict[tuple[str, str], Image.Image]:
    TEX_ITEM_DIR.mkdir(parents=True, exist_ok=True)
    generated: dict[tuple[str, str], Image.Image] = {}

    for metal, tiers in METALS.items():
        for tier in TIERS:
            img = render_grid(TIER_GRIDS[tier], build_legend(tiers[tier]))
            out_path = TEX_ITEM_DIR / f"{metal}_ingot_{tier}.png"
            img.save(out_path, format="PNG")
            generated[(metal, tier)] = img
            print(f"wrote {out_path.relative_to(ROOT)}")

        # Overwrite base fallback texture with the _b Standard version
        fallback_path = TEX_ITEM_DIR / f"{metal}_ingot.png"
        generated[(metal, "b")].save(fallback_path, format="PNG")
        print(f"wrote {fallback_path.relative_to(ROOT)} (fallback = _b)")

    return generated


def generate_contact_sheet(
    generated: dict[tuple[str, str], Image.Image],
    rows: list[str],
    out_path: Path,
) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    scale = 4
    cell = 16 * scale  # 64px
    pad_x = 16
    pad_y = 14
    label_left = 80
    header_top = 34

    cols = list(TIERS)

    width = label_left + len(cols) * (cell + pad_x) + pad_x
    height = header_top + len(rows) * (cell + pad_y) + pad_y

    sheet = Image.new("RGBA", (width, height), (30, 32, 38, 255))
    draw = ImageDraw.Draw(sheet)

    # Column headers
    for ci, tier in enumerate(cols):
        cx = label_left + ci * (cell + pad_x)
        draw.text((cx + 2, 10), TIER_LABELS[tier], fill=(220, 224, 232, 255))

    # Draw rows
    for ri, metal in enumerate(rows):
        ry = header_top + ri * (cell + pad_y)
        draw.text((12, ry + cell // 2 - 6), metal.upper(), fill=(220, 224, 232, 255))
        for ci, tier in enumerate(cols):
            cx = label_left + ci * (cell + pad_x)
            # Subtle dark-neutral checkerboard slot background for readability
            slot_bg = (46, 49, 58, 255)
            draw.rectangle([cx - 2, ry - 2, cx + cell + 1, ry + cell + 1], fill=slot_bg, outline=(68, 72, 84, 255))

            if metal == "copper":
                cu_path = TEX_ITEM_DIR / f"copper_ingot_{tier}.png"
                if cu_path.exists():
                    img = Image.open(cu_path).convert("RGBA")
                else:
                    draw.text((cx + 8, ry + cell // 2 - 6), "vanilla", fill=(140, 145, 160, 255))
                    continue
            else:
                img = generated[(metal, tier)]

            upscaled = img.resize((cell, cell), Image.Resampling.NEAREST)
            sheet.alpha_composite(upscaled, (cx, ry))

    sheet.save(out_path, format="PNG")
    print(f"wrote {out_path.relative_to(ROOT)}")


def main() -> None:
    generated = generate_ingots()
    generate_contact_sheet(
        generated,
        ["copper", "tin", "zinc", "bronze", "brass", "lead", "silver"],
        CONTACT_SHEET_PATH,
    )
    generate_contact_sheet(
        generated,
        ["zinc", "lead", "tin", "silver"],
        LEAD_SILVER_SHEET_PATH,
    )
    print(f"Done: {len(generated)} graded ingot textures + {len(METALS)} fallback textures + contact sheets.")


if __name__ == "__main__":
    main()
