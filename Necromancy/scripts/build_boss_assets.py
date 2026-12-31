"""Writes the small assets and data of the boss and the Frost Pastel Realm: textures, block and item models,
damage types, world data, sounds and lang texts.

    python boss_mod/scripts/build_boss_assets.py

Safe to run again. Uses only the standard library. The boss models come from import_boss_models.py.
"""
import json
import random
import shutil
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MAIN = Path(__file__).resolve().parents[1] / "src" / "main" / "resources"
ASSETS = MAIN / "assets" / "necromancy"
DATA = MAIN / "data"


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8", newline="\n")


def png(path, rows):
    """rows: list of rows of (r, g, b, a)."""
    height, width = len(rows), len(rows[0])
    raw = b"".join(b"\x00" + bytes(c for pixel in row for c in pixel) for row in rows)

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def icon(path, art, colors):
    empty = (0, 0, 0, 0)
    png(path, [[colors[c] + (255,) if c in colors else empty for c in row] for row in art])


ICONS = {
    "eternal_frost_crown": ([
        "................", ".......w........", "......kwk.......", "..w...kbk....w..", ".kwk..kbk...kwk.", ".kbk.kbWbk..kbk.",
        ".kbbkkbWbkkkbbk.", ".kbBbbbBbbbbBbk.", ".kbBBBBBBBBBBbk.", ".kBBcBBCCBBcBBk.", ".kbBBBBBBBBBBbk.", ".kbbbbbbbbbbbbk.",
        "..kkkkkkkkkkkk..", "................", "................", "................"],
        {"k": (28, 40, 100), "b": (80, 140, 230), "B": (140, 190, 250), "w": (235, 250, 255), "W": (200, 235, 255),
         "c": (60, 220, 255), "C": (180, 250, 255)}),
    "dragons_seal_key": ([
        "................", "....kkkk........", "...kpPPpk.......", "..kpk..kpk......", "..kPk.ekPk......", "..kpk..kpk......",
        "...kpPPpkk......", "....kkkkgGk.....", "........kgGk....", ".........kgGk...", "..........kgGkk.", "...........kgGGk",
        "..........kgkgGk", "..........kk.kgk", "..............k.", "................"],
        {"k": (20, 8, 40), "p": (110, 50, 180), "P": (180, 110, 255), "g": (120, 190, 230), "G": (225, 248, 255), "e": (90, 255, 200)}),
}


def noise(x, y, seed):
    n = (x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)
    return ((n >> 5) ^ n) % 100


def speckled(path, shades, seed, holes=0, alpha=255):
    """A 16x16 block texture mottled from a few shades, with some see-through pixels."""
    png(path, [[(0, 0, 0, 0) if noise(x, y, seed + 5) < holes else
                tuple(shades[noise(x, y, seed) % len(shades)]) + (alpha,) for x in range(16)] for y in range(16)])


def effect_icon(path, art, color):
    png(path, [[color + (255,) if c == "#" else ((20, 20, 20, 255) if c == "+" else (0, 0, 0, 0)) for c in row] for row in art])


SNARED = [
    "..................", "..................", "....#.....#.......", "....##...##...#...", ".....#...#...##...", ".....##.##...#....",
    "..#...###...##....", "..##...#...##.....", "...##..#..##......", "....##.#.##.......", ".....#####........", "......###.........",
    "......###.........", ".....#####........", "...###.#.###......", "..##...#...##.....", "..................", ".................."]
LANG = {
    "entity.necromancy.frost_queen": "Frost Queen",
    "entity.necromancy.frost_queen.level2": "Awakened Ice Sovereign",
    "entity.necromancy.frost_queen.level3": "Eternal Winter Goddess",
    "entity.necromancy.ice_mirror": "Ice Mirror",
    "entity.necromancy.boss_projectile": "Projectile",
    "item.necromancy.eternal_frost_crown": "Eternal Frost Crown",
    "item.necromancy.frost_queen_spawn_egg": "Frost Queen Spawn Egg",
    "item.necromancy.dragons_seal_key": "Dragon's Seal Key",
    "block.necromancy.boss_ice": "Conjured Ice",
    "block.necromancy.frost_cover": "Conjured Snow",
    "block.necromancy.frost_throne": "Frozen Throne",
    "block.necromancy.frost_throne.peaceful": "The throne stays silent on Peaceful difficulty.",
    "block.necromancy.frost_throne.busy": "The Frost Queen is already here.",
    "block.necromancy.void_anchor": "Void Anchor",
    "block.necromancy.portal.forming": "The way is still forming. Stay in the portal.",
    "block.necromancy.frost_portal": "Frost Portal",
    "block.necromancy.pastel_leaves_purple": "Purple Frost Leaves",
    "block.necromancy.pastel_leaves_blue": "Blue Frost Leaves",
    "biome.necromancy.frost_pastel": "Frost Pastel Realm",
    "gamerule.necromancyStoryEvents": "Necromancy story events",
    "effect.necromancy.snared": "Snared",
    "tooltip.necromancy.eternal_frost_crown": "The crown of the Ice Sovereign",
    "jei.necromancy.eternal_frost_crown": "Dropped by the Frost Queen when her third level falls.",
    "jei.necromancy.boss_spawn_egg": "Calls a boss. Make sure there is plenty of room.",
    "jei.necromancy.dragons_seal_key": "Given when the Ender Dragon falls. Build a frame 2 wide and 3 tall inside, with packed ice at the sides, amethyst blocks below and glass above, then use the key inside it.",
    "dialogue.necromancy.seal_broken": "The Dragon's seal is broken. A key of frost and void falls to you.",
    "dialogue.necromancy.frost_queen.level1": "Frost Queen: You broke the Dragon's seal... so I will keep this world untouched. Freeze... Forever...",
    "dialogue.necromancy.frost_queen.level2": "Frost Queen: You wounded only the surface. Now see the winter underneath.",
    "dialogue.necromancy.frost_queen.level3": "Frost Queen: You struck down what I was... so fight us ALL. Eternal Mirror Recall!",
    "dialogue.necromancy.frost_queen.defeat": "Frost Queen: ...I heard it in the mirrors... Thank you, traveler. Let the thaw come.",
    "subtitles.necromancy.frost_queen": "Frost Queen",
    "death.attack.necromancy.boss_strike": "%1$s was struck down by %2$s",
    "death.attack.necromancy.boss_eruption": "%1$s did not get out of the way of %2$s",
    "death.attack.necromancy.boss_frost": "%1$s was frozen by %2$s",
    "death.attack.necromancy.boss_burn": "%1$s burned on the ground of %2$s",
    "death.attack.necromancy.boss_void": "%1$s was swallowed by the void of %2$s",
    "death.attack.necromancy.boss_soul": "%1$s had their soul drained by %2$s",
}

# Keys of the three other bosses, which are not part of this build
GONE = ("ancient_guardian", "demon_general", "void_leviathan", "stone_warrior", "spirit_warrior", "shadow_clone", "void_tentacle",
        "heart_of_nature", "infernal_katana", "void_core", "boss_roots", "boss_stone", "block.necromancy.hellfire", "rift_stone",
        "effect.necromancy.weighted")

BLOCKS = {
    "boss_ice": {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/packed_ice"}},
    "frost_cover": {"parent": "minecraft:block/carpet", "textures": {"wool": "minecraft:block/snow"}},
    "frost_throne": {"parent": "minecraft:block/block", "textures": {"all": "minecraft:block/blue_ice", "trim": "minecraft:block/quartz_block_side",
                                                                   "particle": "minecraft:block/blue_ice"},
                     "elements": [
                         {"from": [1, 0, 1], "to": [15, 7, 15], "faces": {f: {"texture": "#all"} for f in ("down", "up", "north", "south", "east", "west")}},
                         {"from": [1, 7, 1], "to": [15, 8, 15], "faces": {f: {"texture": "#trim"} for f in ("up", "north", "south", "east", "west")}},
                         {"from": [2, 8, 1], "to": [14, 16, 4], "faces": {f: {"texture": "#all"} for f in ("up", "north", "south", "east", "west")}},
                         {"from": [1, 8, 4], "to": [3, 11, 15], "faces": {f: {"texture": "#trim"} for f in ("up", "north", "south", "east", "west")}},
                         {"from": [13, 8, 4], "to": [15, 11, 15], "faces": {f: {"texture": "#trim"} for f in ("up", "north", "south", "east", "west")}}]},
    "frost_portal": {"render_type": "minecraft:translucent", "textures": {"all": "necromancy:block/frost_portal", "particle": "necromancy:block/frost_portal"},
                     "elements": [{"from": [0, 0, 7], "to": [16, 16, 9], "faces": {f: {"texture": "#all"} for f in ("north", "south")}}]},
    "void_anchor": {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/respawn_anchor_top_off"}},
    "void_anchor_active": {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/respawn_anchor_top"}},
    "pastel_leaves_purple": {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped", "textures": {"all": "necromancy:block/pastel_leaves_purple"}},
    "pastel_leaves_blue": {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped", "textures": {"all": "necromancy:block/pastel_leaves_blue"}},
}

STATES = {
    "boss_ice": {"": {"model": "necromancy:block/boss_ice"}},
    "frost_cover": {"": {"model": "necromancy:block/frost_cover"}},
    "frost_throne": {"": {"model": "necromancy:block/frost_throne"}},
    "frost_portal": {"axis=x": {"model": "necromancy:block/frost_portal"}, "axis=z": {"model": "necromancy:block/frost_portal", "y": 90}},
    "void_anchor": {"active=false": {"model": "necromancy:block/void_anchor"}, "active=true": {"model": "necromancy:block/void_anchor_active"}},
    "pastel_leaves_purple": {"": {"model": "necromancy:block/pastel_leaves_purple"}},
    "pastel_leaves_blue": {"": {"model": "necromancy:block/pastel_leaves_blue"}},
}

DAMAGE = ("boss_strike", "boss_eruption", "boss_frost", "boss_burn", "boss_void", "boss_soul")
TAGS = {
    "bypasses_shield": ("boss_eruption", "boss_burn", "boss_void", "boss_soul"),
    "bypasses_armor": ("boss_soul",),
    "is_fire": ("boss_burn",),
    "is_freezing": ("boss_frost",),
}


def simple_state(block):
    return {"type": "minecraft:simple_state_provider", "state": {"Name": block}}


def tree(leaves, height, radius):
    return {"type": "minecraft:tree", "config": {
        "trunk_provider": {"type": "minecraft:simple_state_provider", "state": {"Name": "minecraft:stripped_birch_log", "Properties": {"axis": "y"}}},
        "trunk_placer": {"type": "minecraft:straight_trunk_placer", "base_height": height, "height_rand_a": 2, "height_rand_b": 0},
        "foliage_provider": {"type": "minecraft:simple_state_provider", "state": {"Name": leaves, "Properties": {
            "distance": "7", "persistent": "false", "waterlogged": "false"}}},
        "foliage_placer": {"type": "minecraft:blob_foliage_placer", "radius": radius, "offset": 0, "height": 3},
        "dirt_provider": simple_state("minecraft:dirt"),
        "minimum_size": {"type": "minecraft:two_layers_feature_size", "limit": 1, "lower_size": 0, "upper_size": 1},
        "decorators": [], "ignore_vines": True, "force_dirt": False}}


def spread(feature, count, predicate):
    """Places a feature a few times per chunk on the ground."""
    return {"feature": feature, "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "OCEAN_FLOOR"}, predicate, {"type": "minecraft:biome"}]}


def terrain():
    """Gentle snowy hills with a few lakes, the same kind of land for every world seed."""
    def block(name):
        return {"type": "minecraft:block", "result_state": {"Name": name}}

    def when(condition, then):
        return {"type": "minecraft:condition", "if_true": condition, "then_run": then}

    def under_floor(deep):
        return {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": deep, "secondary_depth_range": 0}

    height = {"type": "minecraft:y_clamped_gradient", "from_y": 40, "to_y": 100, "from_value": 1.0, "to_value": -1.0}
    hills = {"type": "minecraft:mul", "argument1": 0.45, "argument2": {
        "type": "minecraft:noise", "noise": "minecraft:surface", "xz_scale": 0.5, "y_scale": 0.0}}
    land = {"type": "minecraft:add", "argument1": height, "argument2": hills}
    router = {key: 0 for key in ("barrier", "fluid_level_floodedness", "fluid_level_spread", "lava", "temperature", "vegetation",
                                 "continents", "erosion", "depth", "ridges", "vein_toggle", "vein_ridged", "vein_gap")}
    router["initial_density_without_jaggedness"] = land
    router["final_density"] = {"type": "minecraft:interpolated", "argument": land}
    bedrock = when({"type": "minecraft:vertical_gradient", "random_name": "minecraft:bedrock_floor",
                    "true_at_and_below": {"above_bottom": 0}, "false_at_and_above": {"above_bottom": 5}}, block("minecraft:bedrock"))
    top = {"type": "minecraft:sequence", "sequence": [
        when({"type": "minecraft:water", "offset": -1, "surface_depth_multiplier": 0, "add_stone_depth": False},
             block("minecraft:grass_block")),
        block("minecraft:dirt")]}
    return {"sea_level": 63, "disable_mob_generation": False, "aquifers_enabled": False, "ore_veins_enabled": False,
            "legacy_random_source": False, "default_block": {"Name": "minecraft:stone"},
            "default_fluid": {"Name": "minecraft:water", "Properties": {"level": "0"}},
            "noise": {"min_y": -64, "height": 384, "size_horizontal": 1, "size_vertical": 2}, "noise_router": router,
            "spawn_target": [], "surface_rule": {"type": "minecraft:sequence", "sequence": [
                bedrock, when(under_floor(False), top), when(under_floor(True), block("minecraft:dirt"))]}}


def spawn(name, weight, low, high):
    return {"type": f"necromancy:{name}", "weight": weight, "minCount": low, "maxCount": high}


CREATURES = {"frost_pales": "Frost Pales", "frost_wisp": "Frost Wisp", "frost_golem": "Frost Golem", "ice_deer": "Ice Deer",
             "snow_spirit": "Snow Spirit", "frost_cacel": "Frost Cacel"}
FOLK = {"frost_smith": "Frost Smith", "frost_herbalist": "Frost Herbalist", "frost_elder": "Frost Elder"}


def realm_folk():
    """Voices, names and spawn eggs of the creatures and village people."""
    listed = ASSETS / "sounds.json"
    entries = json.loads(listed.read_text(encoding="utf-8"))
    folder = ASSETS / "sounds" / "creature"
    folder.mkdir(parents=True, exist_ok=True)
    for name, title in CREATURES.items():
        for what in ("idle", "attack", "hurt", "death"):
            key = f"{name}_{what}"
            shutil.copy2(ROOT / "sounds" / "creature_ogg" / f"{key}.ogg", folder / f"{key}.ogg")
            entries[key] = {"subtitle": f"entity.necromancy.{name}", "sounds": [f"necromancy:creature/{key}"]}
    write_json(listed, entries)
    names = {}
    for name, title in (CREATURES | FOLK).items():
        write_json(ASSETS / "models" / "item" / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
        names[f"entity.necromancy.{name}"] = title
        names[f"item.necromancy.{name}_spawn_egg"] = f"{title} Spawn Egg"
    names.update({
        "block.necromancy.throne.peaceful": "Nothing answers while the world is Peaceful.",
        "block.necromancy.throne.busy": "Its master is already here.",
        "item.necromancy.dragons_seal_key.needs": "The way stays shut until you carry the %s.",
        "item.necromancy.dragons_seal_key.tooltip": "Opens a portal frame. In a realm, use it to find the castle (sneak: the village).",
        "compass.necromancy.arena": "The castle lies %s",
        "compass.necromancy.village": "The village lies %s",
        "compass.necromancy.way": "%s, %s blocks away"})
    for eighth in ("north", "south", "east", "west", "north_east", "north_west", "south_east", "south_west"):
        names[f"compass.necromancy.{eighth}"] = eighth.replace("_", "-")
    return names


# Story armour is made from the ores of the road: pattern letters A = the metal, P = the plate or core
STORY_ARMOUR = {
    "inferno": ("necromancy:ember_ingot", {"helmet": ["AAA", "A A"], "chestplate": ["A A", "APA", "AAA"], "leggings": ["AAA", "A A", "A A"],
                                           "boots": ["A A", "A A"]}, "necromancy:ancient_ember_plate"),
    "frost": ("necromancy:frost_crystal", {"helmet": ["AAA", "A A"], "chestplate": ["A A", "APA", "AAA"], "leggings": ["AAA", "A A", "A A"],
                                          "boots": ["A A", "A A"]}, "minecraft:blue_ice"),
}


def material_icon(path, shape, colors):
    """A 16x16 item picture built from a simple outline, lit from the top left."""
    inside = {"lump": lambda x, y: (x - 7.5) ** 2 + (y - 8.5) ** 2 < 26 + (x * 3 + y * 5) % 7,
              "bar": lambda x, y: 4 <= y <= 11 and 2 <= x + (y - 8) // 2 <= 13,
              "gem": lambda x, y: abs(x - 7.5) * 1.5 + abs(y - 8) < 8,
              "plate": lambda x, y: 2 <= y <= 13 and 3 <= x <= 12 and not (y > 10 and (x < 5 or x > 10)) and not (y < 4 and 6 < x < 9)}[shape]
    px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if not inside(x, y):
                continue
            edge = not all(inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            light = colors[2] if edge else colors[0] if x + y < 13 else colors[1]
            px[y][x] = light + (255,)
    png(path, px)


def speck_block(path, base, specks, seed, amount=9):
    """Stone with a few bright crystals in it."""
    rnd = random.Random(seed)
    px = [[tuple(max(0, min(255, c + rnd.randint(-9, 9))) for c in base) for _ in range(16)] for _ in range(16)]
    for _ in range(amount):
        x, y = rnd.randint(1, 13), rnd.randint(1, 13)
        for dx, dy, shade in ((0, 0, 1), (1, 0, 0), (0, 1, 2), (1, 1, 1)):
            px[y + dy][x + dx] = specks[shade]
    png(path, [[p + (255,) for p in row] for row in px])


def preparation():
    """Ores, materials, recipes, potion icons, names and world generation of the preparation road."""
    data, textures = DATA / "necromancy", ASSETS / "textures"
    speck_block(textures / "block" / "ember_ore.png", (125, 125, 125), [(255, 214, 92), (240, 120, 32), (176, 52, 24)], 4)
    speck_block(textures / "block" / "deepslate_ember_ore.png", (74, 74, 82), [(255, 214, 92), (240, 120, 32), (176, 52, 24)], 5)
    speck_block(textures / "block" / "frost_crystal_ore.png", (150, 170, 196), [(240, 252, 255), (130, 214, 255), (70, 130, 214)], 6)
    speck_block(textures / "block" / "crypt_seal.png", (44, 38, 60), [(220, 180, 255), (150, 90, 230), (90, 40, 160)], 7, 12)
    for name, colors, shape in (("raw_ember", [(255, 190, 70), (232, 108, 30), (150, 40, 20)], "lump"),
                                ("ember_ingot", [(255, 214, 110), (228, 116, 40), (142, 44, 24)], "bar"),
                                ("frost_crystal", [(240, 252, 255), (138, 214, 255), (64, 120, 204)], "gem"),
                                ("ancient_ember_plate", [(255, 196, 84), (196, 72, 34), (86, 24, 20)], "plate")):
        material_icon(textures / "item" / f"{name}.png", shape, colors)
        write_json(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"necromancy:item/{name}"}})
    for name in ("ember_ore", "deepslate_ember_ore", "frost_crystal_ore", "crypt_seal"):
        write_json(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": f"necromancy:block/{name}"}})
        write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"necromancy:block/{name}"}}})
        write_json(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{name}"})
    for name, color in (("warmth", (255, 154, 60)), ("sundered", (122, 43, 194)), ("cinder_ward", (200, 64, 44))):
        effect_icon(textures / "mob_effect" / f"{name}.png", SNARED, color)

    # Ore drops: silk touch keeps the block, fortune adds more; deep ember ore now and then holds a plate
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    for block, drop in (("ember_ore", "raw_ember"), ("deepslate_ember_ore", "raw_ember"), ("frost_crystal_ore", "frost_crystal")):
        pools = [{"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": f"necromancy:{block}", "conditions": [silk]},
            {"type": "minecraft:item", "name": f"necromancy:{drop}", "functions": [
                {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                {"function": "minecraft:explosion_decay"}]}]}]}]
        if block == "deepslate_ember_ore":
            pools.append({"rolls": 1, "conditions": [{"condition": "minecraft:random_chance", "chance": 0.015}],
                          "entries": [{"type": "minecraft:item", "name": "necromancy:ancient_ember_plate"}]})
        write_json(data / "loot_table" / "blocks" / f"{block}.json", {"type": "minecraft:block", "pools": pools})
    ores = ["necromancy:ember_ore", "necromancy:deepslate_ember_ore", "necromancy:frost_crystal_ore"]
    for tag in ("mineable/pickaxe", "needs_iron_tool"):
        path = DATA / "minecraft" / "tags" / "block" / f"{tag}.json"
        kept = json.loads(path.read_text(encoding="utf-8"))["values"] if path.is_file() else []
        write_json(path, {"replace": False, "values": kept + [o for o in ores if o not in kept]})

    for kind, time in (("smelting", 200), ("blasting", 100)):
        write_json(data / "recipe" / f"ember_ingot_from_{kind}.json", {"type": f"minecraft:{kind}", "category": "misc",
                   "ingredient": {"item": "necromancy:raw_ember"}, "result": {"id": "necromancy:ember_ingot"},
                   "experience": 0.7, "cookingtime": time})
    for theme, (metal, pieces, plate) in STORY_ARMOUR.items():
        for piece, rows in pieces.items():
            used = sorted(set("".join(rows)) - {" "})
            write_json(data / "recipe" / f"{theme}_{piece}.json", {"type": "minecraft:crafting_shaped", "category": "equipment",
                       "pattern": rows, "key": {k: {"item": metal if k == "A" else plate} for k in used},
                       "result": {"id": f"necromancy:{theme}_{piece}", "count": 1}})
    # Holding the first ore unlocks its recipes in the recipe book
    for theme, (metal, pieces, _) in STORY_ARMOUR.items():
        ids = [f"necromancy:{theme}_{piece}" for piece in pieces]
        if theme == "inferno":
            ids += ["necromancy:ember_ingot_from_smelting", "necromancy:ember_ingot_from_blasting"]
        first = "necromancy:raw_ember" if theme == "inferno" else metal
        write_json(data / "advancement" / "recipes" / f"story_{theme}.json", {
            "parent": "minecraft:recipes/root", "rewards": {"recipes": ids}, "requirements": [["has_ore"]],
            "criteria": {"has_ore": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": first}]}}}})

    def ore_feature(name, targets, size):
        write_json(data / "worldgen" / "configured_feature" / f"{name}.json", {"type": "minecraft:ore", "config": {
            "size": size, "discard_chance_on_air_exposure": 0, "targets": [
                {"target": {"predicate_type": "minecraft:tag_match", "tag": tag}, "state": {"Name": block}} for tag, block in targets]}})

    def ore_placed(name, count, low, high):
        write_json(data / "worldgen" / "placed_feature" / f"{name}.json", {"feature": f"necromancy:{name}", "placement": [
            {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
            {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": low},
                                                        "max_inclusive": {"absolute": high}}},
            {"type": "minecraft:biome"}]})
    ore_feature("ember_ore", [("minecraft:stone_ore_replaceables", "necromancy:ember_ore"),
                              ("minecraft:deepslate_ore_replaceables", "necromancy:deepslate_ember_ore")], 5)
    ore_placed("ember_ore", 9, -48, 56)
    ore_feature("frost_crystal_ore", [("minecraft:stone_ore_replaceables", "necromancy:frost_crystal_ore")], 4)
    ore_placed("frost_crystal_ore", 8, -16, 56)
    write_json(data / "neoforge" / "biome_modifier" / "ember_ore.json", {
        "type": "neoforge:add_features", "biomes": "#minecraft:is_overworld", "features": "necromancy:ember_ore", "step": "underground_ores"})

    names = {"block.necromancy.ember_ore": "Ember Ore", "block.necromancy.deepslate_ember_ore": "Deepslate Ember Ore",
             "block.necromancy.frost_crystal_ore": "Frost Crystal Ore", "block.necromancy.crypt_seal": "Crypt Seal",
             "item.necromancy.raw_ember": "Raw Ember", "item.necromancy.ember_ingot": "Ember Ingot",
             "item.necromancy.frost_crystal": "Frost Crystal", "item.necromancy.ancient_ember_plate": "Ancient Ember Plate",
             "effect.necromancy.warmth": "Warmth", "effect.necromancy.sundered": "Sundered", "effect.necromancy.cinder_ward": "Cinder Ward",
             "entity.necromancy.frost_queen.shade": "Shade of the Frost Queen",
             "map.necromancy.crypt": "Map to the Frozen Crypt", "map.necromancy.crystal": "Frost Crystal Map",
             "jei.necromancy.ember_ore": "Found under the Overworld from height 56 down to -48, most near the middle. Needs an iron pickaxe. Smelt Raw Ember into Ember Ingots for fire armour.",
             "jei.necromancy.frost_crystal": "Mined from Frost Crystal Ore under the Frost Realm; the smith sells a map to a rich seam. Makes the Frost armour that stands against fire.",
             "jei.necromancy.ancient_ember_plate": "The heart of the fire chestplate. Win it from the queen's shade in the Frozen Crypt (the elder sells a map), or find it rarely in Deepslate Ember Ore.",
             "jei.necromancy.fire_armor": "Full set: warmth against the Frost Queen's cold, fire resistance and regeneration. Without it, or a Potion of Warmth, her cold freezes you and her blows land far harder.",
             "jei.necromancy.warmth_potion": "Brew: Awkward Potion + Raw Ember. Keeps the Frost Queen's cold away for three minutes.",
             "jei.necromancy.sundering_potion": "Brew: Awkward Potion + Amethyst Shard, then gunpowder to throw it. A sundered Frost Queen cannot regenerate for a minute."}
    for potion, title in (("warmth", "Warmth"), ("sundering", "Sundering"), ("cinder_ward", "Cinder Ward"),
                          ("greater_mending", "Greater Mending"), ("warbane", "Warlord's Bane")):
        for kind, prefix in (("potion", "Potion of"), ("splash_potion", "Splash Potion of"), ("lingering_potion", "Lingering Potion of"),
                             ("tipped_arrow", "Arrow of")):
            names[f"item.minecraft.{kind}.effect.{potion}"] = f"{prefix} {title}"
    names.update({"pet.necromancy.tamed": "%s trusts you now. Right-click with an empty hand to make it stay or follow.",
                  "pet.necromancy.stay": "%s waits here", "pet.necromancy.follow": "%s follows you",
                  "jei.necromancy.ice_deer": "Win an Ice Deer over with Sweet Berries. It follows, heals you and shields you."})
    for who, title, lines in (
            ("frost_smith", "Frost Smith", ["Warm hands win here, %s. Steel alone will not: wear ember-forged armour.",
                                             "My map leads to a crystal seam. The Frost armour made from it holds against fire.",
                                             "The golems shrug off blades, but not flame.",
                                             "A Frost Cacel will follow whoever brings it a Frost Crystal. Few manage it."]),
            ("frost_herbalist", "Frost Herbalist", ["Raw Ember in an Awkward Potion keeps her cold away.",
                                                     "The deer love Sweet Berries. Be patient and one may stay with you.",
                                                     "Beyond her lies fire. Buy my Cinder Ward before you go looking for it.",
                                                     "She heals on her own ground. Amethyst can break that, if you throw it."]),
            ("frost_elder", "Frost Elder", ["She was not always winter, %s.",
                                             "Her shade sleeps under the snow. It is weaker, and it guards an ember plate. My map shows the way.",
                                             "A sundered queen cannot mend herself.",
                                             "When she calls her old selves, do not let them surround you."])):
        for number, line in enumerate(lines):
            names[f"dialogue.necromancy.{who}.{number}"] = f"{title}: {line}"
    return names


def world():
    base = DATA / "necromancy"
    write_json(base / "dimension_type" / "frost_realm.json", {
        "ultrawarm": False, "natural": True, "coordinate_scale": 1.0, "has_skylight": True, "has_ceiling": False,
        "ambient_light": 0.0,
        "monster_spawn_light_level": {"type": "minecraft:uniform", "min_inclusive": 0, "max_inclusive": 7},
        "monster_spawn_block_light_limit": 0,
        "piglin_safe": False, "bed_works": True, "respawn_anchor_works": False, "has_raids": False, "logical_height": 384,
        "height": 384, "min_y": -64, "infiniburn": "#minecraft:infiniburn_overworld", "effects": "minecraft:overworld"})
    write_json(base / "dimension" / "frost_realm.json", {"type": "necromancy:frost_realm", "generator": {
        "type": "minecraft:noise", "settings": "necromancy:frost_realm",
        "biome_source": {"type": "minecraft:fixed", "biome": "necromancy:frost_pastel"}}})
    write_json(base / "worldgen" / "noise_settings" / "frost_realm.json", terrain())
    steps = [[] for _ in range(11)]
    steps[6] = ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_coal_upper", "minecraft:ore_coal_lower",
                "minecraft:ore_iron_upper", "minecraft:ore_iron_middle", "minecraft:ore_iron_small", "necromancy:frost_crystal_ore"]
    steps[9] = ["necromancy:frost_tree_purple", "necromancy:frost_tree_blue", "necromancy:ice_crystal"]
    steps[10] = ["minecraft:freeze_top_layer"]
    write_json(base / "worldgen" / "biome" / "frost_pastel.json", {
        "has_precipitation": True, "temperature": -0.5, "downfall": 0.5,
        "effects": {"sky_color": 0xB9A6F0, "fog_color": 0xD7CCF6, "water_color": 0x8FB8F2, "water_fog_color": 0x3A4A8A,
                    "grass_color": 0xC9D8EE, "foliage_color": 0xB7B0E8,
                    "particle": {"options": {"type": "minecraft:snowflake"}, "probability": 0.0015}},
        "spawners": {"monster": [spawn("frost_pales", 40, 1, 3), spawn("frost_wisp", 30, 1, 2), spawn("frost_golem", 8, 1, 1)],
                     "creature": [spawn("ice_deer", 12, 1, 2), spawn("snow_spirit", 6, 1, 2), spawn("frost_cacel", 4, 1, 1)]},
        "creature_spawn_probability": 0.012, "spawn_costs": {}, "carvers": {}, "features": steps})
    write_json(base / "worldgen" / "configured_feature" / "frost_tree_purple.json", tree("necromancy:pastel_leaves_purple", 5, 2))
    write_json(base / "worldgen" / "configured_feature" / "frost_tree_blue.json", tree("necromancy:pastel_leaves_blue", 6, 2))
    write_json(base / "worldgen" / "configured_feature" / "ice_crystal.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "allowed_placement": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, "prioritize_tip": True,
        "layers": [{"height": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 4}, "provider": simple_state("minecraft:blue_ice")},
                   {"height": 1, "provider": simple_state("minecraft:sea_lantern")}]}})
    # Only on dry ground: a sapling would also "survive" on the bed of a lake
    sapling = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
        {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        {"type": "minecraft:would_survive", "state": {"Name": "minecraft:oak_sapling", "Properties": {"stage": "0"}}}]}}
    dry = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "offset": [0, -1, 0],
                                                                    "blocks": "minecraft:grass_block"}}
    for name, count, predicate in (("frost_tree_purple", 3, sapling), ("frost_tree_blue", 2, sapling), ("ice_crystal", 1, dry)):
        write_json(base / "worldgen" / "placed_feature" / f"{name}.json", spread(f"necromancy:{name}", count, predicate))


def sounds():
    """Copies the Frost Queen's effects and music into the mod and lists them in sounds.json."""
    listed = ASSETS / "sounds.json"
    entries = json.loads(listed.read_text(encoding="utf-8"))
    folder = ASSETS / "sounds" / "frost_queen"
    folder.mkdir(parents=True, exist_ok=True)
    for source in sorted((ROOT / "sounds" / "boss_ogg").glob("frost_queen_*.ogg")):
        shutil.copy2(source, folder / source.name)
        entries[source.stem] = {"subtitle": "subtitles.necromancy.frost_queen", "sounds": [f"necromancy:frost_queen/{source.stem}"]}
    for level in (1, 2, 3):
        shutil.copy2(ROOT / "sounds" / "music" / "v1" / f"frost_queen_lv{level}.ogg", folder / f"music_{level}.ogg")
        entries[f"music_frost_queen_{level}"] = {"sounds": [{"name": f"necromancy:frost_queen/music_{level}", "stream": True}]}
    write_json(listed, entries)


def main():
    for name, (art, colors) in ICONS.items():
        assert len(art) == 16 and all(len(row) == 16 for row in art), name
        icon(ASSETS / "textures" / "item" / f"{name}.png", art, colors)
        write_json(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"necromancy:item/{name}"}})
    write_json(ASSETS / "models" / "item" / "frost_queen_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    for name, model in BLOCKS.items():
        write_json(ASSETS / "models" / "block" / f"{name}.json", model)
    for name, variants in STATES.items():
        write_json(ASSETS / "blockstates" / f"{name}.json", {"variants": variants})
    for name in ("frost_throne", "void_anchor", "pastel_leaves_purple", "pastel_leaves_blue"):
        write_json(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{name}"})
    textures = ASSETS / "textures" / "block"
    speckled(textures / "pastel_leaves_purple.png", [(178, 140, 222), (196, 164, 236), (158, 118, 206), (214, 188, 244)], 3, holes=14)
    speckled(textures / "pastel_leaves_blue.png", [(150, 190, 238), (176, 212, 248), (124, 164, 224), (204, 230, 252)], 9, holes=14)
    speckled(textures / "frost_portal.png", [(150, 220, 255), (190, 236, 255), (170, 170, 250), (225, 248, 255)], 17, alpha=170)
    effect_icon(ASSETS / "textures" / "mob_effect" / "snared.png", SNARED, (111, 163, 74))
    for name in DAMAGE:
        write_json(DATA / "necromancy" / "damage_type" / f"{name}.json",
                   {"message_id": f"necromancy.{name}", "scaling": "when_caused_by_living_non_player", "exhaustion": 0.1})
    for tag, names in TAGS.items():
        write_json(DATA / "minecraft" / "tags" / "damage_type" / f"{tag}.json", {"replace": False, "values": [f"necromancy:{n}" for n in names]})
    write_json(DATA / "minecraft" / "tags" / "block" / "leaves.json",
               {"replace": False, "values": ["necromancy:pastel_leaves_purple", "necromancy:pastel_leaves_blue"]})
    world()
    sounds()
    lang = ASSETS / "lang" / "en_us.json"
    texts = json.loads(lang.read_text(encoding="utf-8"))
    texts = {key: value for key, value in texts.items() if not any(gone in key for gone in GONE)
             and not key.startswith("block.necromancy.frost_throne.")}
    texts.update(LANG)
    texts.update(realm_folk())
    texts.update(preparation())
    write_json(lang, texts)
    print("boss assets written")


if __name__ == "__main__":
    main()
