#!/usr/bin/env python3
"""
Procedural Minecraft .nbt Natural Structure Generator + Isometric 3D Preview Renderer.

Writes valid gzipped Minecraft structure templates into
src/main/resources/data/impmat/structure/*.nbt AND renders a 3D isometric visual
preview sheet at build/art/structure_previews.png so every landmark can be visually
inspected before entering Minecraft.
"""
import gzip
import io
import math
import os
import random
import struct
from PIL import Image, ImageDraw

DATA_VERSION = 4671  # Minecraft 26.1.2

# --- Minimal pure-stdlib NBT writer ---
TAG_END, TAG_BYTE, TAG_SHORT, TAG_INT, TAG_LONG = 0, 1, 2, 3, 4
TAG_FLOAT, TAG_DOUBLE, TAG_BYTE_ARRAY, TAG_STRING, TAG_LIST, TAG_COMPOUND = 5, 6, 7, 8, 9, 10

def _w_str(buf, s):
    b = s.encode("utf-8")
    buf.write(struct.pack(">H", len(b)))
    buf.write(b)

def _w_tag(buf, tid, name, val):
    buf.write(struct.pack(">B", tid))
    _w_str(buf, name)
    _w_payload(buf, tid, val)

def _w_payload(buf, tid, val):
    if tid == TAG_INT:
        buf.write(struct.pack(">i", val))
    elif tid == TAG_STRING:
        _w_str(buf, val)
    elif tid == TAG_LIST:
        elem_type, items = val
        buf.write(struct.pack(">Bi", elem_type, len(items)))
        for item in items:
            _w_payload(buf, elem_type, item)
    elif tid == TAG_COMPOUND:
        for k, (ct, cv) in val.items():
            _w_tag(buf, ct, k, cv)
        buf.write(struct.pack(">B", TAG_END))

def write_structure_nbt(path, size, voxels):
    """voxels: dict[(x, y, z)] -> (block_name, dict_of_props)."""
    palette_map = {}
    palette_list = []
    blocks_list = []

    for (x, y, z), (name, props) in sorted(voxels.items()):
        key = (name, tuple(sorted(props.items())))
        if key not in palette_map:
            palette_map[key] = len(palette_list)
            entry = {"Name": (TAG_STRING, name)}
            if props:
                entry["Properties"] = (TAG_COMPOUND, {pk: (TAG_STRING, pv) for pk, pv in props.items()})
            palette_list.append(entry)
        blocks_list.append({
            "pos": (TAG_LIST, (TAG_INT, [x, y, z])),
            "state": (TAG_INT, palette_map[key]),
        })

    root = {
        "DataVersion": (TAG_INT, DATA_VERSION),
        "size": (TAG_LIST, (TAG_INT, list(size))),
        "palette": (TAG_LIST, (TAG_COMPOUND, palette_list)),
        "blocks": (TAG_LIST, (TAG_COMPOUND, blocks_list)),
        "entities": (TAG_LIST, (TAG_COMPOUND, [])),
    }
    buf = io.BytesIO()
    _w_tag(buf, TAG_COMPOUND, "", root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with gzip.open(path, "wb") as f:
        f.write(buf.getvalue())

# --- Natural Landmark Generators ---

def build_geothermal_spring(seed=101):
    """9x6x9 sunken hot-spring pool ringed by terraced basalt/tuff and 2 smoking sulfur vents."""
    rng = random.Random(seed)
    v = {}
    cx, cz = 4.0, 4.0
    for x in range(9):
        for z in range(9):
            r = math.hypot(x - cx, z - cz) + rng.uniform(-0.35, 0.35)
            if r <= 2.1:
                # Sunken hot spring basin: magma/tuff floor + steaming water
                v[(x, 0, z)] = ("minecraft:magma_block" if r < 1.3 else "minecraft:tuff", {})
                v[(x, 1, z)] = ("minecraft:water", {"level": "0"})
            elif r <= 3.5:
                # Natural terraced volcanic rock rim
                rock = rng.choice(["minecraft:basalt", "minecraft:basalt", "minecraft:tuff", "minecraft:blackstone"])
                props = {"axis": "y"} if rock == "minecraft:basalt" else {}
                v[(x, 0, z)] = (rock, props)
                v[(x, 1, z)] = (rock, props)
                if r < 2.9 and rng.random() < 0.45:
                    v[(x, 2, z)] = ("minecraft:tuff" if rng.random() < 0.5 else "minecraft:basalt",
                                    {"axis": "y"} if rng.random() >= 0.5 else {})
            elif r <= 4.3 and rng.random() < 0.55:
                v[(x, 0, z)] = ("minecraft:tuff", {})

    # Place exactly 2 dramatic smoking Sulfur Vent chimneys on opposite sides of the rim
    v[(2, 2, 3)] = ("impmat:sulfur_vent", {})
    v[(6, 2, 5)] = ("impmat:sulfur_vent", {})
    return (9, 5, 9), v

def build_tar_pit(seed=202):
    """9x4x9 recessed natural tar pit with mud/blackstone banks and exposed Oil Shale seams."""
    rng = random.Random(seed)
    v = {}
    cx, cz = 4.0, 4.0
    for x in range(9):
        for z in range(9):
            r = math.hypot(x - cx, z - cz) + rng.uniform(-0.4, 0.4)
            if r <= 2.3:
                v[(x, 0, z)] = ("impmat:oil_shale", {})
                if r > 1.5 and rng.random() < 0.35:
                    v[(x, 1, z)] = ("minecraft:mud", {})
            elif r <= 3.7:
                blk = "impmat:oil_shale" if rng.random() < 0.35 else ("minecraft:mud" if rng.random() < 0.6 else "minecraft:blackstone")
                v[(x, 0, z)] = (blk, {})
                v[(x, 1, z)] = ("minecraft:mud" if rng.random() < 0.7 else "impmat:oil_shale", {})
            elif r <= 4.4 and rng.random() < 0.5:
                v[(x, 0, z)] = ("minecraft:mud", {})
    return (9, 4, 9), v

def build_volcanic_cone(seed=303):
    """15x11x15 basalt-and-obsidian mini volcano with glowing lava caldera & rim sulfur vents."""
    rng = random.Random(seed)
    v = {}
    cx, cz = 7.0, 7.0
    max_h = 9
    for y in range(max_h):
        outer_r = 7.0 - y * 0.52
        inner_r = 1.6 + max(0, y - 5) * 0.25
        for x in range(15):
            for z in range(15):
                r = math.hypot(x - cx, z - cz) + rng.uniform(-0.32, 0.32)
                if r <= inner_r:
                    if y <= 6:
                        v[(x, y, z)] = ("minecraft:lava", {"level": "0"})
                elif r <= outer_r:
                    if y == 0 and rng.random() < 0.12:
                        blk = "impmat:galena_ore"
                    elif r < inner_r + 0.9 and rng.random() < 0.45:
                        blk = "minecraft:obsidian"
                    elif rng.random() < 0.65:
                        blk = "minecraft:basalt"
                    else:
                        blk = "minecraft:blackstone"
                    props = {"axis": "y"} if blk == "minecraft:basalt" else {}
                    v[(x, y, z)] = (blk, props)
    # 3 smoking Sulfur Vents perched naturally on the upper caldera rim
    for vx, vy, vz in [(5, 8, 7), (9, 8, 6), (7, 8, 9)]:
        v[(vx, vy, vz)] = ("impmat:sulfur_vent", {})
    return (15, 11, 15), v

# --- Isometric 3D Preview Renderer ---

BLOCK_COLORS = {
    "minecraft:basalt":     (68, 70, 78),
    "minecraft:tuff":       (108, 110, 102),
    "minecraft:blackstone": (46, 44, 52),
    "minecraft:obsidian":   (32, 22, 46),
    "minecraft:mud":        (62, 56, 60),
    "minecraft:water":      (48, 128, 212),
    "minecraft:lava":       (242, 118, 26),
    "minecraft:magma_block":(168, 64, 24),
    "impmat:oil_shale":     (34, 38, 44),
    "impmat:sulfur_vent":   (196, 174, 64),
    "impmat:galena_ore":    (96, 88, 118),
}

def shade(rgb, mult):
    return tuple(max(0, min(255, int(c * mult))) for c in rgb)

def render_iso(title, size, voxels, cell_w=340, cell_h=280):
    im = Image.new("RGBA", (cell_w, cell_h), (20, 23, 29, 255))
    d = ImageDraw.Draw(im)
    sx, sy, sz = size
    tw = 9 if sx > 10 else 13
    th = 5 if sx > 10 else 7
    ox = cell_w // 2
    oy = cell_h - 46

    # Painter's algorithm back-to-front: sort by (x + z, y)
    for (x, y, z), (name, _) in sorted(voxels.items(), key=lambda kv: (kv[0][0] + kv[0][2], kv[0][1])):
        base = BLOCK_COLORS.get(name, (140, 140, 140))
        px = ox + (x - z) * tw
        py = oy + (x + z - sx) * th - y * (th * 2)
        top = [(px, py - th * 2), (px + tw, py - th), (px, py), (px - tw, py - th)]
        left = [(px - tw, py - th), (px, py), (px, py + th * 2), (px - tw, py + th)]
        right = [(px + tw, py - th), (px, py), (px, py + th * 2), (px + tw, py + th)]
        d.polygon(top, fill=shade(base, 1.12), outline=shade(base, 0.7))
        d.polygon(left, fill=shade(base, 0.85), outline=shade(base, 0.6))
        d.polygon(right, fill=shade(base, 0.68), outline=shade(base, 0.5))

    d.text((14, 12), f"{title} ({sx}x{sy}x{sz}, {len(voxels)} blocks)", fill=(224, 232, 240, 255))
    return im

def main():
    out_dir = "src/main/resources/data/impmat/structure"
    specs = [
        ("geothermal_spring", "Geothermal Sulfur Spring", build_geothermal_spring()),
        ("tar_pit",           "Natural Tar Pit",          build_tar_pit()),
        ("volcanic_cone",     "Volcanic Cone",            build_volcanic_cone()),
    ]
    panels = []
    for fid, title, (size, voxels) in specs:
        nbt_path = os.path.join(out_dir, f"{fid}.nbt")
        write_structure_nbt(nbt_path, size, voxels)
        print(f"Wrote {nbt_path} ({os.path.getsize(nbt_path)} bytes, {len(voxels)} blocks)")
        panels.append(render_iso(title, size, voxels))

    sheet = Image.new("RGBA", (340 * len(panels) + 20, 300), (14, 16, 20, 255))
    for i, p in enumerate(panels):
        sheet.alpha_composite(p, (10 + i * 340, 10))
    os.makedirs("build/art", exist_ok=True)
    preview = "build/art/structure_previews.png"
    sheet.save(preview)
    print(f"Wrote 3D isometric preview: {preview}")

if __name__ == "__main__":
    main()
