"""Waterfall and pool bed textures, the swaying grove vine, and the optional Demon Realm flora data.

    python boss_mod/scripts/build_finishing_assets.py
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

RES = Path(__file__).resolve().parents[1] / "src" / "main" / "resources"
ASSETS = RES / "assets" / "necromancy"
DATA = RES / "data" / "necromancy"
BLOCK = ASSETS / "textures" / "block"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def write_png(path, rows):
    def chunk(tag, body):
        return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body) & 0xffffffff)

    raw = b"".join(b"\0" + b"".join(bytes(p) for p in row) for row in rows)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", len(rows[0]), len(rows), 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def read_png(path):
    """8 bit RGBA only, which is what the asset scripts write."""
    data, at, body = path.read_bytes(), 8, b""
    while at < len(data):
        size = struct.unpack(">I", data[at:at + 4])[0]
        tag, part = data[at + 4:at + 8], data[at + 8:at + 8 + size]
        if tag == b"IHDR":
            width, height, depth, kind = struct.unpack(">IIBB", part[:10])
            assert (depth, kind) == (8, 6)
        elif tag == b"IDAT":
            body += part
        at += size + 12
    raw, stride, rows, prior = zlib.decompress(body), width * 4, [], bytearray(width * 4)
    for y in range(height):
        start = y * (stride + 1)
        mode, line = raw[start], bytearray(raw[start + 1:start + 1 + stride])
        for i in range(stride):
            a = line[i - 4] if i >= 4 else 0
            b = prior[i]
            c = prior[i - 4] if i >= 4 else 0
            p = a + b - c
            paeth = a if abs(p - a) <= abs(p - b) and abs(p - a) <= abs(p - c) else b if abs(p - b) <= abs(p - c) else c
            line[i] = (line[i] + (0, a, b, (a + b) // 2, paeth)[mode]) & 255
        rows.append([tuple(line[x * 4:x * 4 + 4]) for x in range(width)])
        prior = line
    return rows


def animate(path, frametime):
    write(path.with_name(path.name + ".mcmeta"), {"animation": {"frametime": frametime, "interpolate": True}})


def waterfall():
    rng = random.Random(4471)
    streaks = [(rng.randrange(16), rng.randrange(16), rng.randrange(3, 8)) for _ in range(20)]
    base = [rng.choice([(24, 176, 204), (32, 196, 220), (44, 210, 230), (18, 150, 190)]) for _ in range(16)]
    rows = []
    for frame in range(8):
        for y in range(16):
            row = []
            for x in range(16):
                # Every streak falls two pixels a frame, so the eight frames loop
                pixel = base[x] + (170,)
                for sx, sy, length in streaks:
                    d = (y - sy - frame * 2) % 16
                    if x == sx and d < length:
                        pixel = (210, 255, 255, 235) if d >= length - 2 else (110, 232, 244, 205)
                row.append(pixel)
            rows.append(row)
    write_png(BLOCK / "voidworld_waterfall.png", rows)
    animate(BLOCK / "voidworld_waterfall.png", 2)
    face = {"texture": "#all", "uv": [0, 0, 16, 16]}
    write(ASSETS / "models" / "block" / "voidworld_waterfall.json", {
        "parent": "minecraft:block/block", "render_type": "minecraft:translucent",
        "textures": {"all": "necromancy:block/voidworld_waterfall", "particle": "necromancy:block/voidworld_waterfall"},
        "elements": [{"from": [1, 0, 1], "to": [15, 16, 15], "shade": False,
                      "faces": {side: face for side in ("north", "south", "east", "west", "up", "down")}}]})


def pool_bed():
    rng = random.Random(9023)
    rows = [[rng.choice([(30, 10, 54, 255), (44, 14, 74, 255), (58, 20, 96, 255), (38, 12, 66, 255)]) for x in range(16)]
            for y in range(16)]
    for y in range(16):
        for x in range(16):
            if math.sin((x + 2 * y) * math.pi / 8) > .85:
                rows[y][x] = (104, 50, 160, 255)
    for colour in ((80, 240, 255), (255, 130, 220), (240, 248, 255), (255, 176, 72)):
        for _ in range(3):
            x, y = rng.randrange(1, 15), rng.randrange(1, 15)
            rows[y][x] = colour + (255,)
            rows[y][x + 1] = tuple(v * 2 // 3 for v in colour) + (255,)
    write_png(BLOCK / "voidworld_pool_bed.png", rows)
    write(ASSETS / "models" / "block" / "voidworld_pool_bed.json",
          {"parent": "minecraft:block/cube_all", "textures": {"all": "necromancy:block/voidworld_pool_bed"}})
    for name in ("voidworld_waterfall", "voidworld_pool_bed"):
        write(ASSETS / "blockstates" / (name + ".json"), {"variants": {"": {"model": "necromancy:block/" + name}}})
    write(DATA / "loot_table" / "blocks" / "voidworld_pool_bed.json",
          {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "minecraft:obsidian"}]}]})


def vine_sway():
    """The strand hangs still at the top and bottom edges, so stacked blocks stay joined, and swings between."""
    path = BLOCK / "grove_aurora_vine.png"
    still = read_png(path)[:16]
    rows = []
    for frame in range(8):
        swing = math.sin(frame * math.pi / 4) * 1.6
        for y in range(16):
            shift = round(swing * math.sin(y * math.pi / 15))
            rows.append([still[y][x - shift] if 0 <= x - shift < 16 else (0, 0, 0, 0) for x in range(16)])
    write_png(path, rows)
    animate(path, 6)


def flora():
    name = "demonworld_foreign_flora"
    write(DATA / "worldgen" / "configured_feature" / (name + ".json"), {"type": "necromancy:" + name, "config": {}})
    write(DATA / "worldgen" / "placed_feature" / (name + ".json"), {"feature": "necromancy:" + name, "placement": [
        {"type": "minecraft:count", "count": 3}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"}, {"type": "minecraft:biome"}]})
    write(DATA / "neoforge" / "biome_modifier" / (name + ".json"), {
        "type": "neoforge:add_features",
        "biomes": ["necromancy:" + b for b in ("crimson_province", "scarlet_forest", "ember_marsh", "ashen_highlands")],
        "features": "necromancy:" + name, "step": "vegetal_decoration"})


waterfall()
pool_bed()
vine_sway()
flora()
print("finishing assets written")
