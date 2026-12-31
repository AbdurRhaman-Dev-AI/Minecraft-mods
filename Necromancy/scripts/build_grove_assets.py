"""Build the grove's original pixel textures, models and data files."""
import json
import math
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/necromancy"
DATA = ROOT / "data/necromancy"
COLORS = {
    "aurora": ((13, 50, 72), (23, 150, 194), (102, 246, 255)),
    "sakura": ((76, 17, 63), (203, 44, 137), (255, 166, 224)),
    "crystal": ((50, 85, 111), (155, 209, 227), (245, 255, 255)),
    "eclipse": ((86, 35, 21), (219, 105, 24), (255, 229, 115)),
}


def png(path, pixels):
    h, w = len(pixels), len(pixels[0])
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
    raw = b"".join(b"\0" + bytes(v for pixel in row for v in pixel) for row in pixels)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def rgba(color, variation=0):
    return tuple(max(0, min(255, c + variation)) for c in color) + (255,)


def texture(name, colors, mode, seed):
    rng = random.Random(seed)
    dark, mid, bright = colors
    pixels = []
    for y in range(16):
        row = []
        for x in range(16):
            noise = rng.randrange(-12, 13)
            if mode == "bark":
                groove = (x + (y // 5) % 2) % 5
                mark = (x - y // 3) % 8
                color = bright if mark == 0 and y % 8 < 5 else mid if mark in (0, 1) and y % 8 < 6 else dark
                pixel = rgba(color, noise - (20 if groove == 0 else 0))
            elif mode == "end":
                ring = max(abs(x - 7.5), abs(y - 7.5))
                color = bright if 2.5 < ring < 3.5 else mid if int(ring) % 3 == 0 else dark
                pixel = rgba(color, noise)
            elif mode == "planks":
                seam = y % 4 == 0 or (x + (y // 4) * 7) % 16 == 0
                pixel = rgba(dark if seam else mid, noise + (10 if y % 4 == 1 else -10))
            elif mode == "leaves":
                a, b = x % 5 - 2, y % 5 - 2
                phase = (x // 5 + y // 5) % 3
                if name.startswith("grove_crystal"):
                    shape = abs(a) + abs(b) <= 2 or (a == 0 and b == -2)
                    pixel = rgba(bright if a < 0 or b < 0 else mid, noise) if shape else rgba(dark, noise)
                elif name.startswith("grove_sakura"):
                    shape = abs(a) + abs(b) <= 3
                    pixel = rgba(bright if (a == 0 or b == 0) and phase != 1 else mid, noise) if shape else rgba(dark, noise)
                else:
                    pixel = rgba(bright if a == b and phase == 0 else mid if abs(a) + abs(b) <= 3 else dark, noise)
                if rng.random() < .12 and abs(a) + abs(b) >= 3:
                    pixel = (0, 0, 0, 0)
            elif mode == "sapling":
                stem = abs(x - 7) <= 1 and y >= 5
                branch = abs(x - (7 + (9-y))) <= 1 and 5 <= y <= 9 or abs(x - (7 - (11-y))) <= 1 and 7 <= y <= 11
                bud = (x-7)**2 + (y-4)**2 <= 12 or (x-11)**2 + (y-6)**2 <= 5 or (x-3)**2 + (y-8)**2 <= 5
                pixel = rgba(bright if (x+y)%4 == 0 else mid, noise) if bud else rgba(dark, noise) if stem or branch else (0, 0, 0, 0)
            elif mode == "vine":
                stem = 8 + round(2 * math.sin(y * .55))
                width = 1 if y % 5 else 3
                pixel = rgba(bright if x == stem else mid, noise) if abs(x-stem) <= width else (0,0,0,0)
            else:  # root
                pixel = rgba(bright if (x+y//2)%7 == 0 else mid if (x+y)%4 == 0 else dark, noise)
            row.append(pixel)
        pixels.append(row)
    png(ASSETS / "textures/block" / (name + ".png"), pixels)


def model(name, parent, textures, **extra):
    write(ASSETS / "models/block" / (name + ".json"), {"parent": "minecraft:block/" + parent, "textures": textures, **extra})


def state(name, variants):
    write(ASSETS / "blockstates" / (name + ".json"), {"variants": variants})


def blockref(name):
    return "necromancy:block/" + name


def itemref(name):
    return "necromancy:" + name


def simple(name, parent, mode, palette, seed):
    texture(name, palette, mode, seed)
    model(name, parent, {"all": blockref(name)} if parent == "cube_all" else {"cross": blockref(name)},
          **({"render_type": "minecraft:cutout"} if parent == "cross" or mode == "leaves" else {}))
    state(name, {"": {"model": blockref(name)}})


def item(name, flat=False):
    write(ASSETS / "models/item" / (name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": blockref(name)}} if flat
          else {"parent": blockref(name)})


def loot(name, leaves=False):
    entry = {"type": "minecraft:item", "name": itemref(name)}
    explosion = {"condition": "minecraft:survives_explosion"}
    if leaves:
        tools = {"condition": "minecraft:any_of", "terms": [
            {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
            {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
                {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
        sapling = {"type": "minecraft:item", "name": itemref(name.replace("_leaves", "_sapling")),
                   "conditions": [{"condition": "minecraft:random_chance", "chance": .055}, explosion]}
        entries = [{"type": "minecraft:alternatives", "children": [{**entry, "conditions": [tools]}, sapling]}]
        pool = {"rolls": 1, "entries": entries}
    else:
        pool = {"rolls": 1, "entries": [entry], "conditions": [explosion]}
    write(DATA / "loot_table/blocks" / (name + ".json"), {"type": "minecraft:block", "pools": [pool]})


def mote(name, palette, kind):
    dark, mid, bright = palette
    pixels = []
    for y in range(8):
        row = []
        for x in range(8):
            a, b = x-3.5, y-3.5
            if kind == "sakura":
                inside = (a+b*.5)**2/7 + b*b/4 < 1
            elif kind == "crystal":
                inside = abs(a)*1.6 + abs(b) <= 3.5
            elif kind == "eclipse":
                inside = a*a/3 + (b-1)**2/7 <= 1
            else:
                inside = abs(a)+abs(b) <= 3
            row.append(rgba(bright if abs(a)+abs(b)<2 else mid) if inside else (0,0,0,0))
        pixels.append(row)
    png(ASSETS / "textures/particle" / (name + ".png"), pixels)
    write(ASSETS / "particles" / (name + ".json"), {"textures": [itemref(name)]})


for index, (kind, palette) in enumerate(COLORS.items()):
    prefix = "grove_" + kind
    log, leaf, plank, sap, root = [prefix + "_" + suffix for suffix in ("log","leaves","planks","sapling","root")]
    texture(log, palette, "bark", index)
    texture(log+"_top", palette, "end", index)
    model(log, "cube_column", {"side": blockref(log), "end": blockref(log+"_top")})
    state(log, {"axis=y": {"model": blockref(log)}, "axis=x": {"model": blockref(log), "x": 90, "y": 90}, "axis=z": {"model": blockref(log), "x": 90}})
    simple(leaf, "cube_all", "leaves", palette, index+20)
    simple(plank, "cube_all", "planks", palette, index+40)
    simple(sap, "cross", "sapling", palette, index+60)
    texture(root, palette, "root", index+80)
    faces = {d: {"texture": "#root"} for d in ("up","down","east","west","north","south")}
    write(ASSETS / "models/block" / (root + ".json"), {"textures": {"root": blockref(root), "particle": blockref(root)},
          "elements": [{"from": [0,0,5], "to": [16,3,11], "faces": faces}]})
    state(root, {"axis=x": {"model": blockref(root)}, "axis=y": {"model": blockref(root)}, "axis=z": {"model": blockref(root), "y": 90}})
    for name in (log,leaf,plank,sap,root):
        item(name, name == sap)
        loot(name, name == leaf)
    write(DATA / "recipe" / (plank+".json"), {"type":"minecraft:crafting_shapeless", "ingredients":[{"item":itemref(log)}],
          "result":{"id":itemref(plank),"count":4}})
    write(DATA / "worldgen/configured_feature" / (prefix+"_tree.json"), {"type": itemref(prefix+"_tree"), "config": {}})
    mote(prefix+"_mote", palette, kind)

vine = "grove_aurora_vine"
simple(vine, "cross", "vine", COLORS["aurora"], 100)
item(vine, True)
loot(vine)
write(DATA / "worldgen/configured_feature/grove_cluster.json", {"type": "necromancy:grove_cluster", "config": {}})
write(DATA / "worldgen/placed_feature/grove_cluster.json", {"feature": "necromancy:grove_cluster", "placement": [
    {"type":"minecraft:rarity_filter","chance":4}, {"type":"minecraft:biome"}]})
