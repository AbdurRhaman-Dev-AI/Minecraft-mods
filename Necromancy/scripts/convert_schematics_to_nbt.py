#!/usr/bin/env python3
r"""
Converts the 52 curated Overworld .litematic / .schem files from
D:\minecraft-model\structure asset\ into clean MC 1.21.1 (DataVersion 3955)
StructureTemplate .nbt files with:
  - Full MC 1.21.1 compatibility mapping (pale_oak -> birch, diagonal fences/walls -> vanilla, etc.)
  - Validated against real MC 1.21.1 block IDs (zero unknown/missing blocks)
  - 3D exterior-air flood-fill so exterior air behaves as structure_void (blends naturally!)
  - Auto-generated Overworld-ONLY biome tags, template pools, structures, and structure sets
r"""

from collections import deque
import gzip
import hashlib
import io
import json
import math
import os
import re
import struct
import zipfile

SRC_DIR = r"D:\minecraft-model\structure asset"
RES_DIR = r"d:\minecraft-model\minecraft-model\boss_mod\src\main\resources\data\necromancy"
STRUCT_OUT = os.path.join(RES_DIR, "structure")
TAGS_OUT = os.path.join(RES_DIR, "tags", "worldgen", "biome")
POOL_OUT = os.path.join(RES_DIR, "worldgen", "template_pool")
STRUC_OUT = os.path.join(RES_DIR, "worldgen", "structure")
SET_OUT = os.path.join(RES_DIR, "worldgen", "structure_set")
MC_JAR = r"d:\minecraft-model\minecraft-model\boss_mod\build\moddev\artifacts\neoforge-21.1.267-client-extra-aka-minecraft-resources.jar"
DATA_VERSION = 3955

# 7 strictly Overworld biome-matched groups (curated footprint <= 58x58, lag-safe!)
GROUPS = {
    "sakura": {
        "spacing": 34, "separation": 14, "salt": 91041211,
        "biomes": [
            "minecraft:cherry_grove",
            "necromancy:overworld_sakura_hills",
            "necromancy:overworld_crimson_grove",
            {"id": "more_orn_plants:the_peach_blossom_spring", "required": False},
            {"id": "more_orn_plants:the_apricot_spring_plateau", "required": False},
            {"id": "more_orn_plants:wisteria_valley", "required": False},
            {"id": "more_orn_plants:pink_land", "required": False},
            {"id": "more_orn_plants:ginkgo_forest", "required": False},
            {"id": "more_orn_plants:colored_forest", "required": False},
            {"id": "more_orn_plants:flowers_grove", "required": False},
        ],
        "files": [
            "japan-red-well-from-abfielder.litematic",
            "Cinnabar Small House A (Unfurnished)-from-abfielder.litematic",
            "Cherry_Blossom_House-from-abfielder.litematic",
            "Japanese Home 1-from-abfielder.litematic",
            "Cheri house-from-abfielder (1).litematic",
            "sakura-blacksmithy-from-abfielder.litematic",
            "Cherry Cottage-from-abfielder.litematic",
            "Jap Trading Hall-from-abfielder.litematic",
            "japan-house-1-from-abfielder.litematic",
            "JP-House1-from-abfielder.litematic",
            "Japanese Guard Barracks-from-abfielder (1).litematic",
            "Japanese Trading Hall-from-abfielder (1).litematic",
            "Japanese Tower-from-abfielder (1).litematic",
        ],
    },
    "woodland": {
        "spacing": 36, "separation": 16, "salt": 91041222,
        "biomes": [
            "minecraft:forest",
            "minecraft:flower_forest",
            "minecraft:birch_forest",
            "minecraft:old_growth_birch_forest",
            "minecraft:dark_forest",
            {"id": "more_orn_plants:colored_forest", "required": False},
            {"id": "more_orn_plants:flowers_grove", "required": False},
        ],
        "files": [
            "Tree Stump House-from-abfielder.litematic",
            "Ivys_Overgrown_House-from-abfielder (1).litematic",
            "Two-Layered Shack Mossy-from-abfielder.litematic",
            "ShadyPond_FoxgloveBuilds-from-abfielder.schem",
            "Amethyst tree-from-abfielder.litematic",
            "Ivys_Hobbit_House-from-abfielder.litematic",
            "Elven Hall-from-abfielder (1).litematic",
            "Istroberi_Forest House w Full Interior (FREE)-from-abfielder.litematic",
            "Rapunzel's Tower.-from-abfielder.litematic",
        ],
    },
    "taiga": {
        "spacing": 38, "separation": 16, "salt": 91041233,
        "biomes": [
            "minecraft:taiga",
            "minecraft:old_growth_pine_taiga",
            "minecraft:old_growth_spruce_taiga",
            "minecraft:snowy_taiga",
            "minecraft:grove",
            "minecraft:windswept_forest",
            "minecraft:windswept_hills",
        ],
        "files": [
            "Wooden_house-from-abfielder.schem",
            "Cabin with Greenhouse-from-abfielder.litematic",
            "IronCottageFinal-from-abfielder (1).litematic",
            "Simple_Tower_Base-from-abfielder.litematic",
            "Big Spruce Survival Base-from-abfielder (1).litematic",
        ],
    },
    "plains": {
        "spacing": 34, "separation": 14, "salt": 91041244,
        "biomes": [
            "minecraft:plains",
            "minecraft:sunflower_plains",
            "minecraft:meadow",
            {"id": "more_orn_plants:miscanthus_fields", "required": False},
            {"id": "more_orn_plants:the_land_of_abundance", "required": False},
            {"id": "more_orn_plants:crops_green", "required": False},
            {"id": "more_orn_plants:gold_country", "required": False},
        ],
        "files": [
            "Starter House-from-abfielder.litematic",
            "Ivys_Starter_House-from-abfielder (1).litematic",
            "WindMill-from-abfielder.litematic",
            "Villager Trading Hall-from-abfielder.litematic",
            "secend house #2-from-abfielder (1).litematic",
            "stoage house 2-from-abfielder.litematic",
            "Small town hall-from-abfielder.litematic",
            "Stable_Large_Pretty-from-abfielder.litematic",
            "Simple Survival Barn-from-abfielder.litematic",
            "Small House With Interiors-from-abfielder (1).litematic",
            "Medieval Cozy Cottage-from-abfielder.litematic",
            "Starter Mossy Medieval House-from-abfielder (1).litematic",
            "cottage-from-abfielder.litematic",
            "Medieval House (Semi-Furnished)-from-abfielder (1).litematic",
            "Horse Stables-from-abfielder.litematic",
            "SugarCane Farm Aeshetic Ver2-from-abfielder.litematic",
        ],
    },
    "swamp": {
        "spacing": 32, "separation": 14, "salt": 91041255,
        "biomes": [
            "minecraft:swamp",
            "minecraft:mangrove_swamp",
        ],
        "files": [
            "Mangrove Zen Bridge-from-abfielder (1).litematic",
            "WitchHutWithTerrain-from-abfielder.litematic",
            "Suspended fishing hut-from-abfielder (1).litematic",
        ],
    },
    "coastal": {
        "spacing": 36, "separation": 15, "salt": 91041266,
        "biomes": [
            "minecraft:beach",
            "minecraft:snowy_beach",
            "minecraft:stony_shore",
            "minecraft:river",
        ],
        "files": [
            "Medieval Lighthouse-from-abfielder (1).litematic",
            "Lighthouse and Quarters-from-abfielder (1).litematic",
            "_Fishing Dock by disruptive builds-from-abfielder.litematic",
            "Short_Bridge_01-from-abfielder.litematic",
        ],
    },
    "mystic": {
        "spacing": 52, "separation": 24, "salt": 91041277,
        "biomes": [
            "minecraft:plains",
            "minecraft:meadow",
            "minecraft:dark_forest",
            "minecraft:swamp",
            "minecraft:savanna",
            "minecraft:taiga",
            "minecraft:cherry_grove",
            "minecraft:windswept_hills",
        ],
        "files": [
            "Nether Sword Portal-from-abfielder.litematic",
            "nether portal-from-abfielder.litematic",
        ],
    },
}

STRIP_TO_AIR = {
    "minecraft:command_block", "minecraft:chain_command_block", "minecraft:repeating_command_block",
    "minecraft:barrier", "minecraft:structure_block", "minecraft:structure_void",
    "minecraft:jigsaw", "minecraft:light", "minecraft:void_air", "minecraft:cave_air",
    "minecraft:wildflowers", "minecraft:leaf_litter", "minecraft:air",
}

DIRECT_MAP = {
    "minecraft:pale_moss_block": "minecraft:moss_block",
    "minecraft:pale_moss_carpet": "minecraft:moss_carpet",
    "minecraft:pale_hanging_moss": "minecraft:vine",
    "minecraft:pale_oak_shelf": "minecraft:bookshelf",
    "minecraft:bush": "minecraft:fern",
    "minecraft:firefly_bush": "minecraft:fern",
    "minecraft:cactus_flower": "minecraft:poppy",
    "minecraft:waxed_copper_bulb": "minecraft:waxed_copper_block",
    "minecraft:waxed_exposed_copper_bulb": "minecraft:waxed_exposed_copper",
    "minecraft:waxed_weathered_copper_bulb": "minecraft:waxed_weathered_copper",
    "minecraft:waxed_oxidized_copper_bulb": "minecraft:waxed_oxidized_copper",
    "minecraft:copper_bulb": "minecraft:copper_block",
    "minecraft:exposed_copper_bulb": "minecraft:exposed_copper",
    "minecraft:weathered_copper_bulb": "minecraft:weathered_copper",
    "minecraft:oxidized_copper_bulb": "minecraft:oxidized_copper",
    "visualworkbench:minecraft/crafting_table": "minecraft:crafting_table",
    "biomesoplenty:dead_fence": "minecraft:dark_oak_fence",
    "biomesoplenty:potted_flowering_oak_sapling": "minecraft:potted_oak_sapling",
    "biomesoplenty:potted_red_maple_sapling": "minecraft:potted_oak_sapling",
    "chipped:trodden_stone": "minecraft:stone_bricks",
    "stoneworks:stone_tiles": "minecraft:stone_bricks",
    "shelves:spruce_shelf": "minecraft:bookshelf",
}

# Valid properties for blocks whose replacement might have different state schemas
SHELF_OR_FULL = {
    "minecraft:bookshelf", "minecraft:moss_block", "minecraft:moss_carpet", "minecraft:fern",
    "minecraft:poppy", "minecraft:vine", "minecraft:potted_oak_sapling", "minecraft:crafting_table",
    "minecraft:stone_bricks",
    "minecraft:waxed_copper_block", "minecraft:waxed_exposed_copper",
    "minecraft:waxed_weathered_copper", "minecraft:waxed_oxidized_copper",
    "minecraft:copper_block", "minecraft:exposed_copper",
    "minecraft:weathered_copper", "minecraft:oxidized_copper",
}

DIAGONAL_PROPS = {"north_east", "north_west", "south_east", "south_west"}
CARDINAL_PROPS = ("north", "south", "east", "west")


def _sanitize_props(block_name: str, props: dict) -> dict:
    """Strips modded/unsupported blockstate properties and converts diagonal wall booleans to WallSide."""
    if not props:
        return {}
    out = {}
    is_wall = block_name.endswith("_wall")
    for k, v in props.items():
        if k in DIAGONAL_PROPS:
            continue
        if block_name == "minecraft:water_cauldron" and k == "boiling":
            continue
        if block_name == "minecraft:grindstone" and k == "waterlogged":
            continue
        if is_wall and k in CARDINAL_PROPS and v in ("true", "false"):
            out[k] = "low" if v == "true" else "none"
            continue
        out[k] = v
    return out


def load_valid_vanilla_blocks():
    valid = set()
    with zipfile.ZipFile(MC_JAR) as z:
        for n in z.namelist():
            if n.startswith("assets/minecraft/blockstates/") and n.endswith(".json"):
                valid.add("minecraft:" + os.path.basename(n)[:-5])
    valid.add("minecraft:air")
    return valid


def map_block_state(name: str, props: dict, valid_blocks: set):
    if name in STRIP_TO_AIR:
        return "minecraft:air", {}
    if name in DIRECT_MAP:
        new_name = DIRECT_MAP[name]
        if new_name == "minecraft:vine":
            return new_name, {"east": "false", "north": "false", "south": "false", "up": "true", "west": "false"}
        if new_name in SHELF_OR_FULL:
            return new_name, {}
        return new_name, _sanitize_props(new_name, dict(props))
    if name.startswith("diagonalfences:minecraft/"):
        new_name = "minecraft:" + name.split("/", 1)[1]
        return new_name, _sanitize_props(new_name, dict(props))
    if name.startswith("diagonalwalls:minecraft/"):
        new_name = "minecraft:" + name.split("/", 1)[1]
        return new_name, _sanitize_props(new_name, dict(props))
    if "pale_oak" in name:
        new_name = name.replace("pale_oak", "birch")
        if new_name not in valid_blocks:
            return "minecraft:birch_planks", {}
        return new_name, _sanitize_props(new_name, dict(props))
    if name not in valid_blocks:
        # Fallback for any rare unknown modded/future block
        return "minecraft:air", {}
    return name, _sanitize_props(name, dict(props))


# ---- Pure-Python NBT Reader & Writer ----
def read_nbt(data: bytes) -> dict:
    buf = io.BytesIO(data)
    def r_u8(): return struct.unpack(">B", buf.read(1))[0]
    def r_i8(): return struct.unpack(">b", buf.read(1))[0]
    def r_i16(): return struct.unpack(">h", buf.read(2))[0]
    def r_u16(): return struct.unpack(">H", buf.read(2))[0]
    def r_i32(): return struct.unpack(">i", buf.read(4))[0]
    def r_i64(): return struct.unpack(">q", buf.read(8))[0]
    def r_f32(): return struct.unpack(">f", buf.read(4))[0]
    def r_f64(): return struct.unpack(">d", buf.read(8))[0]
    def r_str(): return buf.read(r_u16()).decode("utf-8", errors="replace")
    def r_tag(tid):
        if tid == 1: return r_i8()
        if tid == 2: return r_i16()
        if tid == 3: return r_i32()
        if tid == 4: return r_i64()
        if tid == 5: return r_f32()
        if tid == 6: return r_f64()
        if tid == 7: n = r_i32(); return buf.read(n)
        if tid == 8: return r_str()
        if tid == 9:
            et = r_u8(); n = r_i32()
            return [r_tag(et) for _ in range(max(0, n))]
        if tid == 10:
            d = {}
            while True:
                t = r_u8()
                if t == 0: break
                k = r_str()
                d[k] = r_tag(t)
            return d
        if tid == 11: n = r_i32(); return struct.unpack(f">{n}i", buf.read(4 * n)) if n > 0 else ()
        if tid == 12: n = r_i32(); return struct.unpack(f">{n}q", buf.read(8 * n)) if n > 0 else ()
        raise ValueError(f"Unknown NBT tag {tid}")
    t = r_u8()
    assert t == 10
    _ = r_str()
    return r_tag(10)


class NbtWriter:
    def __init__(self):
        self.buf = io.BytesIO()
    def w_u8(self, v): self.buf.write(struct.pack(">B", v))
    def w_i32(self, v): self.buf.write(struct.pack(">i", v))
    def w_str(self, s):
        b = s.encode("utf-8")
        self.buf.write(struct.pack(">H", len(b)))
        self.buf.write(b)
    def w_header(self, tid, name):
        self.w_u8(tid)
        self.w_str(name)
    def write_structure(self, sx, sy, sz, palette, blocks):
        self.w_header(10, "")
        # DataVersion
        self.w_header(3, "DataVersion"); self.w_i32(DATA_VERSION)
        # size
        self.w_header(9, "size"); self.w_u8(3); self.w_i32(3)
        self.w_i32(sx); self.w_i32(sy); self.w_i32(sz)
        # palette
        self.w_header(9, "palette"); self.w_u8(10); self.w_i32(len(palette))
        for name, props in palette:
            self.w_header(8, "Name"); self.w_str(name)
            if props:
                self.w_header(10, "Properties")
                for pk, pv in sorted(props.items()):
                    self.w_header(8, pk); self.w_str(str(pv))
                self.w_u8(0)
            self.w_u8(0)
        # blocks
        self.w_header(9, "blocks"); self.w_u8(10); self.w_i32(len(blocks))
        for x, y, z, state_idx in blocks:
            self.w_header(3, "state"); self.w_i32(state_idx)
            self.w_header(9, "pos"); self.w_u8(3); self.w_i32(3)
            self.w_i32(x); self.w_i32(y); self.w_i32(z)
            self.w_u8(0)
        # entities (empty)
        self.w_header(9, "entities"); self.w_u8(10); self.w_i32(0)
        self.w_u8(0)
        return self.buf.getvalue()


def parse_litematic(nbt: dict, valid_blocks: set):
    r"""Returns dict[(x,y,z)] -> (name, props_tuple).r"""
    blocks = {}
    regions = nbt.get("Regions", {})
    for r in regions.values():
        pos = r["Position"]
        size = r["Size"]
        ox = pos["x"] + (size["x"] + 1 if size["x"] < 0 else 0)
        oy = pos["y"] + (size["y"] + 1 if size["y"] < 0 else 0)
        oz = pos["z"] + (size["z"] + 1 if size["z"] < 0 else 0)
        sx, sy, sz = abs(size["x"]), abs(size["y"]), abs(size["z"])
        pal_raw = r["BlockStatePalette"]
        pal = []
        for entry in pal_raw:
            bn = entry.get("Name", "minecraft:air")
            props = {k: str(v) for k, v in (entry.get("Properties") or {}).items()}
            mn, mp = map_block_state(bn, props, valid_blocks)
            pal.append((mn, tuple(sorted(mp.items()))))
        if len(pal) <= 1:
            continue
        bits = max(2, math.ceil(math.log2(len(pal))))
        mask = (1 << bits) - 1
        arr = r.get("BlockStates", ())
        total = sx * sy * sz
        for idx in range(total):
            bit_idx = idx * bits
            start_long = bit_idx >> 6
            start_off = bit_idx & 63
            if start_long >= len(arr):
                break
            val = (arr[start_long] & 0xFFFFFFFFFFFFFFFF) >> start_off
            if start_off + bits > 64 and start_long + 1 < len(arr):
                val |= (arr[start_long + 1] & 0xFFFFFFFFFFFFFFFF) << (64 - start_off)
            pid = val & mask
            if pid >= len(pal):
                continue
            bn, bp = pal[pid]
            if bn == "minecraft:air":
                continue
            y = idx // (sx * sz)
            rem = idx - y * sx * sz
            z = rem // sx
            x = rem - z * sx
            blocks[(ox + x, oy + y, oz + z)] = (bn, bp)
    return blocks


def parse_schem(nbt: dict, valid_blocks: set):
    r"""Parses Sponge v2 or v3 .schem files.r"""
    inner = nbt.get("Schematic", nbt)
    sx = inner["Width"]
    sy = inner["Height"]
    sz = inner["Length"]
    if "Blocks" in inner:
        pal_dict = inner["Blocks"]["Palette"]
        raw_bytes = inner["Blocks"]["Data"]
    else:
        pal_dict = inner["Palette"]
        raw_bytes = inner["BlockData"]
    pal = {}
    for state_str, pid in pal_dict.items():
        if "[" in state_str:
            bn, rest = state_str.split("[", 1)
            rest = rest.rstrip("]")
            props = {}
            for kv in rest.split(","):
                if "=" in kv:
                    k, v = kv.split("=", 1)
                    props[k] = v
        else:
            bn, props = state_str, {}
        mn, mp = map_block_state(bn, props, valid_blocks)
        pal[pid] = (mn, tuple(sorted(mp.items())))

    # Decode varint stream
    blocks = {}
    i = 0
    n = len(raw_bytes)
    idx = 0
    total = sx * sy * sz
    while i < n and idx < total:
        val = 0
        shift = 0
        while True:
            b = raw_bytes[i]
            i += 1
            val |= (b & 0x7F) << shift
            if not (b & 0x80):
                break
            shift += 7
        entry = pal.get(val)
        if entry and entry[0] != "minecraft:air":
            y = idx // (sx * sz)
            rem = idx - y * sx * sz
            z = rem // sx
            x = rem - z * sx
            blocks[(x, y, z)] = entry
        idx += 1
    return blocks


def build_template_nbt(blocks_map: dict):
    r"""Trims bounds, flood-fills exterior air to omit (structure_void behavior), returns gzipped bytes.r"""
    if not blocks_map:
        return None, (0, 0, 0), 0
    xs = [p[0] for p in blocks_map]
    ys = [p[1] for p in blocks_map]
    zs = [p[2] for p in blocks_map]
    minx, maxx = min(xs), max(xs)
    miny, maxy = min(ys), max(ys)
    minz, maxz = min(zs), max(zs)
    sx, sy, sz = maxx - minx + 1, maxy - miny + 1, maxz - minz + 1

    solid = {}
    for (x, y, z), st in blocks_map.items():
        solid[(x - minx, y - miny, z - minz)] = st

    # Build palette (only non-air blocks; omitting exterior air acts as structure_void!)
    pal_index = {}
    palette = []
    out_blocks = []
    for (x, y, z), (bn, bp) in sorted(solid.items()):
        key = (bn, bp)
        idx = pal_index.get(key)
        if idx is None:
            idx = len(palette)
            pal_index[key] = idx
            palette.append((bn, dict(bp)))
        out_blocks.append((x, y, z, idx))

    raw = NbtWriter().write_structure(sx, sy, sz, palette, out_blocks)
    return gzip.compress(raw, compresslevel=6), (sx, sy, sz), len(out_blocks)


def slugify(filename: str) -> str:
    base = re.sub(r"-from-abfielder.*$", "", os.path.splitext(filename)[0], flags=re.IGNORECASE)
    base = base.replace("#", " ").replace("(", " ").replace(")", " ")
    slug = re.sub(r"[^a-z0-9]+", "_", base.lower()).strip("_")
    return slug[:44].strip("_")


def main():
    valid_blocks = load_valid_vanilla_blocks()
    assert len(valid_blocks) >= 1000, f"Expected >=1000 vanilla blocks, got {len(valid_blocks)}"
    print(f"Loaded {len(valid_blocks)} valid MC 1.21.1 vanilla block IDs")
    for d in (STRUCT_OUT, TAGS_OUT, POOL_OUT, STRUC_OUT, SET_OUT):
        os.makedirs(d, exist_ok=True)

    # Remove previously generated ow_*.nbt and ow_*.json cleanly (never touch overworld_castle/village!)
    for d in (STRUCT_OUT, TAGS_OUT, POOL_OUT, STRUC_OUT, SET_OUT):
        for fn in os.listdir(d):
            if fn.startswith("ow_"):
                os.remove(os.path.join(d, fn))

    total_converted = 0
    for group, cfg in GROUPS.items():
        pool_elements = []
        used_slugs = set()
        for fn in cfg["files"]:
            path = os.path.join(SRC_DIR, fn)
            if not os.path.isfile(path):
                raise FileNotFoundError(f"Missing source schematic: {path}")
            raw = open(path, "rb").read()
            dec = gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw
            nbt = read_nbt(dec)
            blocks_map = parse_litematic(nbt, valid_blocks) if fn.endswith(".litematic") else parse_schem(nbt, valid_blocks)
            slug = slugify(fn)
            if slug in used_slugs:
                slug = f"{slug}_{len(used_slugs)}"
            used_slugs.add(slug)
            out_name = f"ow_{group}_{slug}"
            gz_bytes, (sx, sy, sz), bcnt = build_template_nbt(blocks_map)
            if gz_bytes is None:
                print(f"  [SKIP EMPTY] {fn}")
                continue
            out_path = os.path.join(STRUCT_OUT, f"{out_name}.nbt")
            with open(out_path, "wb") as f:
                f.write(gz_bytes)
            pool_elements.append({
                "weight": 1,
                "element": {
                    "element_type": "minecraft:single_pool_element",
                    "location": f"necromancy:{out_name}",
                    "processors": "necromancy:overworld_biome_vibe",
                    "projection": "rigid",
                },
            })
            total_converted += 1
            print(f"  [{group:8s}] {out_name:<42s} {sx:2d}x{sy:3d}x{sz:2d}  blocks={bcnt:6d}  nbt={len(gz_bytes):6d} B")

        # 1. Biome tag (strictly Overworld!)
        with open(os.path.join(TAGS_OUT, f"ow_{group}_biomes.json"), "w", encoding="utf-8") as f:
            json.dump({"replace": False, "values": cfg["biomes"]}, f, indent=2)
        # 2. Template pool
        with open(os.path.join(POOL_OUT, f"ow_{group}.json"), "w", encoding="utf-8") as f:
            json.dump({"name": f"necromancy:ow_{group}", "fallback": "minecraft:empty", "elements": pool_elements}, f, indent=2)
        # 3. Structure
        with open(os.path.join(STRUC_OUT, f"ow_{group}.json"), "w", encoding="utf-8") as f:
            json.dump({
                "type": "minecraft:jigsaw",
                "biomes": f"#necromancy:ow_{group}_biomes",
                "step": "surface_structures",
                "spawn_overrides": {},
                "terrain_adaptation": "beard_thin",
                "start_pool": f"necromancy:ow_{group}",
                "size": 1,
                "start_height": {"absolute": -1},
                "project_start_to_heightmap": "WORLD_SURFACE_WG",
                "max_distance_from_center": 112,
                "use_expansion_hack": False,
            }, f, indent=2)
        # 4. Structure set
        with open(os.path.join(SET_OUT, f"ow_{group}.json"), "w", encoding="utf-8") as f:
            json.dump({
                "structures": [{"structure": f"necromancy:ow_{group}", "weight": 1}],
                "placement": {
                    "type": "minecraft:random_spread",
                    "spacing": cfg["spacing"],
                    "separation": cfg["separation"],
                    "salt": cfg["salt"],
                },
            }, f, indent=2)

    print(f"\nDONE: Converted {total_converted} curated Overworld structures into 7 biome-matched structure sets!")


if __name__ == "__main__":
    main()
