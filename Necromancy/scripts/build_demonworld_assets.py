"""Textures, models and worldgen data for the land of the Demon Realm.

    python boss_mod/scripts/build_demonworld_assets.py
Writes its own files, and rewrites the Demon Realm's dimension, noise settings and biomes.
"""
import json
import math
import random
import struct
import zlib
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
RES = MOD / "src" / "main" / "resources"
ASSETS = RES / "assets" / "necromancy"
DATA = RES / "data" / "necromancy"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def write_png(path, pixels, size=16):
    def chunk(tag, body):
        return struct.pack(">I", len(body)) + tag + body + struct.pack(">I", zlib.crc32(tag + body) & 0xffffffff)

    raw = b"".join(b"\0" + b"".join(bytes(pixels.get((x, y), (0, 0, 0, 0))) for x in range(size)) for y in range(size))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


# ---------------------------------------------------------------- textures

def rgb(value, k=1.0):
    return tuple(max(0, min(255, int(((value >> s) & 255) * k))) for s in (16, 8, 0)) + (255,)


def speckle(rng, palette, weights):
    return {(x, y): rgb(rng.choices(palette, weights)[0], rng.uniform(.92, 1.08)) for x in range(16) for y in range(16)}


def bark(rng):
    p = {}
    for x in range(16):
        ridge = rng.choice([0x3a1418, 0x4a191c, 0x581e20, 0x2c0e14])
        for y in range(16):
            p[x, y] = rgb(ridge, rng.uniform(.85, 1.15))
    for _ in range(9):
        x, y = rng.randrange(16), rng.randrange(16)
        for i in range(rng.randrange(2, 6)):
            p[x, (y + i) % 16] = rgb(0x1c080c)
    for _ in range(3):
        x, y = rng.randrange(16), rng.randrange(16)
        p[x, y], p[x, (y + 1) % 16] = rgb(0xff5a28), rgb(0xc62a18)
    return p


def rings(rng):
    p = {}
    for x in range(16):
        for y in range(16):
            r = max(abs(x - 7.5), abs(y - 7.5))
            colour = 0x3a1418 if r > 6.5 else (0x9a3a34 if int(r) % 2 else 0x7a2a2a)
            p[x, y] = rgb(colour, rng.uniform(.9, 1.1))
    return p


def leaves(rng):
    p = {}
    for x in range(16):
        for y in range(16):
            if rng.random() < .16:
                continue
            p[x, y] = rgb(rng.choice([0x6e0710, 0x8d0c14, 0x8d0c14, 0xaa1418]), rng.uniform(.9, 1.1))
    for _ in range(16):
        x, y = rng.randrange(16), rng.randrange(16)
        p[x, y] = rgb(0xe02a1c)
        p[(x + 1) % 16, y] = rgb(0xc41c18)
        p[x, (y + 1) % 16] = rgb(0x4c040c)
    for _ in range(5):
        p[rng.randrange(16), rng.randrange(16)] = rgb(0xff7a3a)
    return p


def silt(rng):
    p = speckle(rng, [0x5a0c10, 0x74100f, 0x8e1a12], [3, 4, 2])
    for _ in range(7):
        x, y = rng.randrange(16), rng.randrange(16)
        for i in range(rng.randrange(4, 9)):
            p[x % 16, y % 16] = rgb(0xff5a1e if i % 3 else 0xffb040)
            x += rng.choice([-1, 0, 1])
            y += rng.choice([-1, 1])
    return p


def moss(rng):
    p = speckle(rng, [0x6a0f1c, 0x841424, 0x9c1c2a, 0x4e0a16], [4, 4, 2, 2])
    for _ in range(14):
        p[rng.randrange(16), rng.randrange(16)] = rgb(rng.choice([0xd63a30, 0xf06a34]))
    return p


def moss_side(rng, top):
    p = speckle(rng, [0x241418, 0x30191c, 0x1a0e12], [3, 2, 2])
    for x in range(16):
        for y in range(rng.choice([2, 3, 3, 4, 5])):
            p[x, y] = top[x, y]
    return p


def lantern(rng):
    p = {}
    for y in range(7, 16):
        p[7 if y > 11 else 8, y] = rgb(0x4a1020)
    for x, y in ((6, 13), (5, 12), (9, 11), (10, 10)):
        p[x, y] = rgb(0x8a1c2a)
    for x in range(4, 13):
        for y in range(1, 9):
            d = math.hypot((x - 8) / 4.0, (y - 4.5) / 3.6)
            if d <= 1:
                p[x, y] = rgb(0xfff0b0 if d < .28 else 0xffa838 if d < .55 else 0xf0381c if d < .82 else 0x9a0c18)
    for x, y in ((6, 9), (10, 9), (8, 10)):
        p[x, y] = rgb(0xf0381c)
    return p


def blades(rng, stem, tip, glow, count, low):
    p = {}
    for i in range(count):
        x = 1 + i * 14 // max(1, count - 1)
        top = rng.randrange(1, low)
        lean = rng.choice([-1, 0, 1])
        for y in range(top, 16):
            at = min(15, max(0, x + (lean if y < top + 4 else 0)))
            p[at, y] = rgb(tip if y < top + 3 else stem, rng.uniform(.9, 1.1))
        p[min(15, max(0, x + lean)), top] = rgb(glow)
    return p


def vine(rng):
    p = {}
    for x0 in (5, 9):
        x = x0
        for y in range(16):
            x = max(3, min(12, x + rng.choice([-1, 0, 0, 1])))
            p[x, y] = rgb(0x7a0a1c)
            if y % 4 == 2:
                side = rng.choice([-1, 1])
                p[x + side, y], p[x + 2 * side, y + 0] = rgb(0xe8301c), rgb(0xffa040)
    return p


def textures():
    rng = random.Random(7310)
    top = moss(rng)
    out = ASSETS / "textures" / "block"
    for name, pixels in (
            ("demonworld_scarlet_log", bark(rng)), ("demonworld_scarlet_log_top", rings(rng)),
            ("demonworld_scarlet_leaves", leaves(rng)), ("demonworld_ember_silt", silt(rng)),
            ("demonworld_scarlet_moss", top), ("demonworld_scarlet_moss_side", moss_side(rng, top)),
            ("demonworld_blood_lantern", lantern(rng)),
            ("demonworld_ember_reed", blades(rng, 0x7a1418, 0xe0481c, 0xffd060, 7, 9)),
            ("demonworld_ember_weed", blades(rng, 0x8a0c30, 0xf02848, 0xff9a70, 6, 6)),
            ("demonworld_blood_vine", vine(rng))):
        write_png(out / (name + ".png"), pixels)


# ---------------------------------------------------------------- blocks

PLANTS = ("blood_lantern", "ember_reed", "ember_weed", "blood_vine")
BLOCKS = ("scarlet_log", "scarlet_leaves", "ember_silt", "scarlet_moss") + PLANTS


def blocks():
    for short in BLOCKS:
        name = "demonworld_" + short
        tex = "necromancy:block/" + name
        if short == "scarlet_log":
            model = {"parent": "minecraft:block/cube_column", "textures": {"end": tex + "_top", "side": tex}}
        elif short == "scarlet_moss":
            model = {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"top": tex, "side": tex + "_side", "bottom": "minecraft:block/blackstone"}}
        elif short in PLANTS:
            model = {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout", "textures": {"cross": tex}}
        else:
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": tex}}
            if short == "scarlet_leaves":
                model["render_type"] = "minecraft:cutout_mipped"
        write(ASSETS / "models" / "block" / (name + ".json"), model)
        here = "necromancy:block/" + name
        if short == "scarlet_log":
            variants = {"axis=y": {"model": here}, "axis=z": {"model": here, "x": 90},
                        "axis=x": {"model": here, "x": 90, "y": 90}}
        else:
            variants = {"": {"model": here}}
        write(ASSETS / "blockstates" / (name + ".json"), {"variants": variants})
        item = ({"parent": "minecraft:item/generated", "textures": {"layer0": tex}} if short in PLANTS
                else {"parent": here})
        write(ASSETS / "models" / "item" / (name + ".json"), item)
        write(DATA / "loot_table" / "blocks" / (name + ".json"),
              {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "necromancy:" + name}],
                                                     "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


# ---------------------------------------------------------------- chests

def entry(name, weight, low=1, high=1):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    if high > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
    return e


def chests():
    foreign = ["cincinnasite", "cincinnasite_ingot", "nether_ruby", "nether_lapis", "stalagnate_bowl", "black_apple",
               "cincinnasite_forged", "glowstone_pile"]
    write(DATA / "tags" / "item" / "demonworld" / "foreign_loot.json",
          {"values": [{"id": "betternether:" + n, "required": False} for n in foreign]})
    extra = {"rolls": 2, "entries": [{"type": "minecraft:tag", "name": "necromancy:demonworld/foreign_loot", "expand": True,
                                      "functions": [{"function": "minecraft:set_count",
                                                     "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}]}]}
    tables = {
        "house": (3, 6, [entry("minecraft:bread", 10, 2, 6), entry("minecraft:cooked_beef", 8, 2, 5),
                         entry("minecraft:coal", 8, 3, 9), entry("minecraft:emerald", 5, 1, 4),
                         entry("minecraft:iron_ingot", 6, 1, 4), entry("necromancy:demonworld_blood_lantern", 3, 1, 4),
                         entry("necromancy:demon_essence", 2, 1, 2)]),
        "supplies": (6, 10, [entry("minecraft:bread", 10, 4, 12), entry("minecraft:cooked_porkchop", 8, 4, 10),
                             entry("minecraft:golden_carrot", 5, 3, 8), entry("minecraft:arrow", 8, 8, 24),
                             entry("minecraft:torch", 6, 8, 24), entry("minecraft:iron_ingot", 6, 3, 9),
                             entry("minecraft:golden_apple", 2, 1, 2), entry("minecraft:experience_bottle", 3, 3, 8),
                             entry("minecraft:ender_pearl", 2, 1, 3)]),
        "armory": (4, 7, [entry("minecraft:iron_sword", 4), entry("minecraft:iron_chestplate", 3), entry("minecraft:iron_helmet", 3),
                          entry("minecraft:bow", 4), entry("minecraft:crossbow", 3), entry("minecraft:shield", 3),
                          entry("minecraft:spectral_arrow", 6, 8, 20), entry("minecraft:diamond_sword", 1),
                          entry("necromancy:demon_blade", 1), entry("minecraft:iron_ingot", 6, 3, 8)]),
        "treasury": (6, 10, [entry("minecraft:gold_ingot", 10, 4, 14), entry("minecraft:emerald", 9, 4, 12),
                             entry("minecraft:diamond", 5, 1, 4), entry("minecraft:netherite_scrap", 2, 1, 2),
                             entry("minecraft:golden_apple", 4, 1, 3), entry("minecraft:enchanted_golden_apple", 1),
                             entry("necromancy:demon_core", 2), entry("necromancy:soul_shard", 4, 2, 6)]),
    }
    for name, (low, high, entries) in tables.items():
        write(DATA / "loot_table" / "chests" / ("demonworld_%s.json" % name),
              {"type": "minecraft:chest", "pools": [{"rolls": {"type": "minecraft:uniform", "min": low, "max": high},
                                                     "entries": entries}, extra]})


# ---------------------------------------------------------------- worldgen

def state(name, **properties):
    s = {"Name": name}
    if properties:
        s["Properties"] = properties
    return s


def features():
    def patch(name, block, tries, predicate=None):
        inner = [{"type": "minecraft:block_predicate_filter", "predicate": predicate or {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"}}]
        write(DATA / "worldgen" / "configured_feature" / (name + ".json"),
              {"type": "minecraft:random_patch",
               "config": {"tries": tries, "xz_spread": 6, "y_spread": 2,
                          "feature": {"feature": {"type": "minecraft:simple_block",
                                                  "config": {"to_place": {"type": "minecraft:simple_state_provider", "state": state(block)}}},
                                      "placement": inner}}})

    def placed(name, feature, first, heightmap):
        write(DATA / "worldgen" / "placed_feature" / (name + ".json"),
              {"feature": "necromancy:" + feature,
               "placement": first + [{"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": heightmap},
                                     {"type": "minecraft:biome"}]})

    write(DATA / "worldgen" / "configured_feature" / "demonworld_tree.json", {"type": "necromancy:demonworld_tree", "config": {}})
    placed("demonworld_tree_forest", "demonworld_tree", [{"type": "minecraft:count", "count": 5}], "OCEAN_FLOOR_WG")
    placed("demonworld_tree_sparse", "demonworld_tree", [{"type": "minecraft:rarity_filter", "chance": 4}], "OCEAN_FLOOR_WG")
    patch("demonworld_blood_lantern", "necromancy:demonworld_blood_lantern", 24)
    patch("demonworld_ember_reed", "necromancy:demonworld_ember_reed", 48)
    patch("demonworld_ember_weed", "necromancy:demonworld_ember_weed", 64, {"type": "minecraft:matching_fluids", "fluids": "minecraft:water"})
    placed("demonworld_lanterns", "demonworld_blood_lantern", [{"type": "minecraft:count", "count": 1}], "WORLD_SURFACE_WG")
    placed("demonworld_lanterns_dense", "demonworld_blood_lantern", [{"type": "minecraft:count", "count": 4}], "WORLD_SURFACE_WG")
    placed("demonworld_reeds", "demonworld_ember_reed", [{"type": "minecraft:count", "count": 2}], "WORLD_SURFACE_WG")
    placed("demonworld_reeds_dense", "demonworld_ember_reed", [{"type": "minecraft:count", "count": 7}], "WORLD_SURFACE_WG")
    placed("demonworld_weeds", "demonworld_ember_weed", [{"type": "minecraft:count", "count": 6}], "OCEAN_FLOOR_WG")


def spawner(kind, weight, low, high):
    return {"type": "necromancy:" + kind, "weight": weight, "minCount": low, "maxCount": high}


ORES = ["minecraft:ore_" + n for n in ("dirt", "gravel", "coal_upper", "coal_lower", "iron_upper", "iron_middle", "iron_small",
                                       "gold", "redstone")]
# One order for every biome, so the features never disagree about which comes first
ORDER = ["demonworld_tree_forest", "demonworld_tree_sparse", "demon_maple", "basalt_spike", "spider_lily", "demonworld_lanterns",
         "demonworld_lanterns_dense", "demonworld_reeds", "demonworld_reeds_dense", "demonworld_weeds"]
BIOMES = {
    "crimson_province": dict(grass=0x6e3b34, sky=0x5a141c, fog=0x3a0a14, spore=.006,
                             plants=["demonworld_tree_sparse", "demon_maple", "basalt_spike", "spider_lily", "demonworld_lanterns",
                                     "demonworld_reeds", "demonworld_weeds"],
                             monsters=[spawner("demon_soldier", 40, 1, 2), spawner("demon_spirit", 25, 1, 2), spawner("demon_golem", 5, 1, 1)]),
    "scarlet_forest": dict(grass=0x8a1c24, sky=0x6a1018, fog=0x4a060c, spore=.012,
                           plants=["demonworld_tree_forest", "demon_maple", "spider_lily", "demonworld_lanterns_dense",
                                   "demonworld_reeds", "demonworld_weeds"],
                           monsters=[spawner("demon_soldier", 30, 1, 2), spawner("demon_spirit", 30, 1, 2)]),
    "ember_marsh": dict(grass=0x7a3418, sky=0x642010, fog=0x50160a, spore=.004,
                        plants=["demonworld_tree_sparse", "spider_lily", "demonworld_lanterns_dense", "demonworld_reeds_dense",
                                "demonworld_weeds"],
                        monsters=[spawner("demon_spirit", 35, 1, 3), spawner("demon_soldier", 20, 1, 2)]),
    "ashen_highlands": dict(grass=0x4a2a2e, sky=0x34101c, fog=0x241018, spore=.002,
                            plants=["basalt_spike", "demonworld_lanterns", "demonworld_weeds"],
                            monsters=[spawner("demon_soldier", 30, 1, 2), spawner("demon_golem", 12, 1, 1)]),
}
CLIMATE = {"crimson_province": (0, 0), "scarlet_forest": (0, .45), "ember_marsh": (-.4, -.1), "ashen_highlands": (.4, -.1)}


def biomes():
    for name, b in BIOMES.items():
        plants = sorted(b["plants"], key=ORDER.index)
        write(DATA / "worldgen" / "biome" / (name + ".json"), {
            "has_precipitation": False, "temperature": 1.2, "downfall": 0.0,
            "effects": {"sky_color": b["sky"], "fog_color": b["fog"], "water_color": 0xff1a14, "water_fog_color": 0x8a0806,
                        "grass_color": b["grass"], "foliage_color": 0x8a2822,
                        "particle": {"options": {"type": "minecraft:crimson_spore"}, "probability": b["spore"]}},
            "spawners": {"monster": b["monsters"]}, "creature_spawn_probability": 0.012, "spawn_costs": {},
            "carvers": {"air": ["minecraft:cave", "minecraft:cave_extra_underground", "minecraft:canyon"]},
            "features": [[], [], [], [], [], [], ORES, [], [], ["necromancy:" + p for p in plants], []]})
    others = ["necromancy:" + n for n in BIOMES if n != "crimson_province"]
    write(DATA / "neoforge" / "biome_modifier" / "demonworld_spawns.json", {
        "type": "neoforge:add_spawns", "biomes": others,
        "spawners": [spawner("demon_wolf", 10, 2, 4), spawner("demon_leviathan", 8, 2, 5), spawner("void_jellykraken", 3, 1, 1)]})
    write(DATA / "dimension" / "demon_realm.json", {
        "type": "necromancy:demon_realm",
        "generator": {"type": "minecraft:noise", "settings": "necromancy:demon_realm", "biome_source": {
            "type": "minecraft:multi_noise", "biomes": [
                {"biome": "necromancy:" + n, "parameters": {"temperature": t, "humidity": h, "continentalness": 0, "erosion": 0,
                                                            "weirdness": 0, "depth": 0, "offset": 0}}
                for n, (t, h) in CLIMATE.items()]}}})


def noise(name, xz=1.0):
    return {"type": "minecraft:noise", "noise": name, "xz_scale": xz, "y_scale": 0.0}


def op(kind, a, b):
    return {"type": "minecraft:" + kind, "argument1": a, "argument2": b}


def clamp(value, low, high):
    return {"type": "minecraft:clamp", "input": value, "min": low, "max": high}


def gradient(low, high, reach):
    return {"type": "minecraft:y_clamped_gradient", "from_y": low, "to_y": high, "from_value": reach, "to_value": -reach}


def terrain():
    for name, octave, amplitudes in (("demon_river", -8, [1.0, .35]), ("demon_lake", -7, [1.0, .5]), ("demon_hills", -7, [1.0, .6, .3]),
                                     ("demon_heat", -8, [1.0, .5]), ("demon_growth", -8, [1.0, .5])):
        write(DATA / "worldgen" / "noise" / (name + ".json"), {"firstOctave": octave, "amplitudes": amplitudes})
    path = DATA / "worldgen" / "noise_settings" / "demon_realm.json"
    settings = json.loads(path.read_text(encoding="utf-8"))
    land = op("add", gradient(40, 100, 1.0), op("add", op("mul", 0.45, noise("minecraft:surface", .5)),
                                                  op("mul", 1.1, clamp(op("add", noise("necromancy:demon_hills"), -.1), 0.0, .6))))
    # 1 in the middle of a river or a lake, 0 on dry land, sloping in between for the banks
    river = clamp(op("add", 2.2, op("mul", -22.0, {"type": "minecraft:abs", "argument": noise("necromancy:demon_river")})), 0.0, 1.0)
    lake = clamp(op("mul", 5.0, op("add", noise("necromancy:demon_lake"), -.35)), 0.0, 1.0)
    wet = op("max", river, lake)
    bed = gradient(40, 60, .34)
    shape = op("add", land, op("mul", wet, op("add", bed, op("mul", -1.0, land))))
    router = settings["noise_router"]
    router["temperature"] = noise("necromancy:demon_heat")
    router["vegetation"] = noise("necromancy:demon_growth")
    router["initial_density_without_jaggedness"] = shape
    caves = op("max", op("add", 0.32, {"type": "minecraft:noise", "noise": "minecraft:cave_cheese", "xz_scale": 1.0, "y_scale": 1.0}),
               {"type": "minecraft:y_clamped_gradient", "from_y": -60, "to_y": -48, "from_value": 1.0, "to_value": -1.0})
    router["final_density"] = {"type": "minecraft:interpolated", "argument": op("min", shape, caves)}

    def block(name, **properties):
        return {"type": "minecraft:block", "result_state": state(name, **properties)}

    def when(condition, then):
        return {"type": "minecraft:condition", "if_true": condition, "then_run": then}

    def seq(*rules):
        return {"type": "minecraft:sequence", "sequence": list(rules)}

    def biome(name):
        return {"type": "minecraft:biome", "biome_is": ["necromancy:" + name]}

    def patchy(low, high):
        return {"type": "minecraft:noise_threshold", "noise": "minecraft:surface", "min_threshold": low, "max_threshold": high}

    def depth(add):
        return {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": add,
                "secondary_depth_range": 0}

    dry = {"type": "minecraft:water", "offset": -1, "surface_depth_multiplier": 0, "add_stone_depth": False}
    top = seq(
        when(biome("scarlet_forest"), block("necromancy:demonworld_scarlet_moss")),
        when(biome("ember_marsh"), seq(when(patchy(0.0, 4.0), block("minecraft:mud")), block("necromancy:demonworld_scarlet_moss"))),
        when(biome("ashen_highlands"), seq(when(patchy(.15, 4.0), block("minecraft:soul_soil")), block("minecraft:blackstone"))),
        block("minecraft:grass_block", snowy="false"))
    settings["surface_rule"] = seq(
        when({"type": "minecraft:vertical_gradient", "random_name": "minecraft:bedrock_floor",
              "true_at_and_below": {"above_bottom": 0}, "false_at_and_above": {"above_bottom": 5}}, block("minecraft:bedrock")),
        when(depth(False), seq(when(dry, top),
                               # Under water: mostly glowing silt
                               when(patchy(-.25, 4.0), block("necromancy:demonworld_ember_silt")),
                               block("minecraft:blackstone"))),
        when(depth(True), seq(when(biome("ashen_highlands"), block("minecraft:blackstone")), block("minecraft:dirt"))))
    write(path, settings)


textures()
blocks()
chests()
features()
biomes()
terrain()
print("demon world data written")
