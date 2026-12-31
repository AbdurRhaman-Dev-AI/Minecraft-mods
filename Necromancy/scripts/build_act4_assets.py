"""Assets and data of Act IV (the void realm). Run after import_act4_models.py, and after the build_boss_assets.py and
build_act3_assets.py scripts, which rewrite some shared files.

    python boss_mod/scripts/build_act4_assets.py
"""
import json
import shutil
from pathlib import Path

import build_boss_assets as base

HERE = Path(__file__).resolve()
MOD = HERE.parents[1]
ROOT = next(p for p in HERE.parents if (p / "output" / "act4").is_dir())
MAIN = MOD / "src" / "main" / "resources"
ASSETS, DATA = MAIN / "assets" / "necromancy", MAIN / "data"
OURS = DATA / "necromancy"
CREATURES = {"rift_stalker": "Rift Stalker", "void_jelly": "Void Jelly", "shard_sentinel": "Shard Sentinel", "star_moth": "Star Moth",
             "golden_leviathan": "Golden Leviathan", "red_leviathan": "Red Leviathan"}
FOLK = {"void_navigator": "Void Navigator", "void_alchemist": "Void Alchemist", "void_quarrier": "Void Quarrier",
        "void_gardener": "Void Gardener"}
write = base.write_json


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def append_tag(path, values):
    kept = read(path)["values"] if path.exists() else []
    write(path, {"replace": False, "values": kept + [v for v in values if v not in kept]})


def sounds():
    listed = ASSETS / "sounds.json"
    entries = read(listed)
    boss, creature = ASSETS / "sounds" / "void_leviathan", ASSETS / "sounds" / "creature"
    boss.mkdir(parents=True, exist_ok=True)
    creature.mkdir(parents=True, exist_ok=True)
    for source in sorted((ROOT / "sounds" / "boss_ogg").glob("void_leviathan_*.ogg")):
        shutil.copy2(source, boss / source.name)
        entries[source.stem] = {"subtitle": "subtitles.necromancy.void_leviathan", "sounds": [f"necromancy:void_leviathan/{source.stem}"]}
    for level in (1, 2, 3):
        shutil.copy2(ROOT / "sounds" / "music" / "v1" / f"void_leviathan_lv{level}.ogg", boss / f"music_{level}.ogg")
        entries[f"music_void_leviathan_{level}"] = {"sounds": [{"name": f"necromancy:void_leviathan/music_{level}", "stream": True}]}
    for name in CREATURES:
        for what in ("idle", "attack", "hurt", "death"):
            key = f"{name}_{what}"
            shutil.copy2(MOD / "audio" / "ogg" / f"{key}.ogg", creature / f"{key}.ogg")
            entries[key] = {"subtitle": f"entity.necromancy.{name}", "sounds": [f"necromancy:creature/{key}"]}
    write(listed, entries)


def cube(name, texture=None, render=None):
    model = {"parent": "minecraft:block/cube_all", "textures": {"all": texture or f"necromancy:block/{name}"}}
    if render:
        model["render_type"] = render
    write(ASSETS / "models" / "block" / f"{name}.json", model)


def state(name, variants=None):
    write(ASSETS / "blockstates" / f"{name}.json", {"variants": variants or {"": {"model": f"necromancy:block/{name}"}}})


def block_item(name, model=None):
    write(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{model or name}"})


def altar(name, stone, trim, gem):
    faces = ("down", "up", "north", "south", "east", "west")
    write(ASSETS / "models" / "block" / f"{name}.json", {"parent": "minecraft:block/block", "textures": {
        "all": stone, "trim": trim, "gem": gem, "particle": stone}, "elements": [
        {"from": [1, 0, 1], "to": [15, 7, 15], "faces": {f: {"texture": "#all"} for f in faces}},
        {"from": [1, 7, 1], "to": [15, 8, 15], "faces": {f: {"texture": "#trim"} for f in faces[1:]}},
        {"from": [3, 8, 3], "to": [13, 11, 13], "faces": {f: {"texture": "#all"} for f in faces[1:]}},
        {"from": [6, 11, 6], "to": [10, 16, 10], "faces": {f: {"texture": "#gem"} for f in faces[1:]}}]})


def bloom(path):
    """A small glowing flower on a transparent ground."""
    art = ["................", "................", "......pp........", ".....pwwp.......", "....pwccwp.pp...", ".....pwwp.pwcp..",
           "......pp..pccp..", ".......s...pp...", ".......s..s.....", "...pp..s.s......", "..pccp.ss.......", "...pp..s...l....",
           ".....s.s..ll....", "......ss.ll.....", ".......sll......", ".......ss......."]
    base.icon(path, art, {"p": (150, 70, 220), "w": (232, 190, 255), "c": (120, 240, 255), "s": (44, 110, 104), "l": (70, 160, 140)})


def blocks():
    textures = ASSETS / "textures" / "block"
    crystals = [(236, 200, 255), (168, 96, 236), (90, 40, 160)]
    base.speck_block(textures / "void_ore.png", (60, 58, 68), crystals, 41)
    base.speckled(textures / "void_turf.png", [(62, 34, 92), (78, 42, 112), (48, 26, 76), (104, 70, 150)], 43)
    base.speckled(textures / "void_crystal_block.png", [(150, 92, 220), (186, 130, 250), (112, 62, 186), (222, 196, 255)], 47)
    base.speckled(textures / "void_leaves.png", [(96, 52, 150), (130, 74, 190), (64, 36, 110), (112, 220, 240)], 53, holes=14)
    base.speckled(textures / "void_portal.png", [(150, 70, 230), (190, 130, 255), (80, 30, 150), (130, 230, 255)], 59, alpha=170)
    bloom(textures / "void_bloom.png")

    for name in ("void_ore", "void_turf", "void_crystal_block"):
        cube(name)
        state(name)
        block_item(name)
    cube("void_leaves", render="minecraft:cutout_mipped")
    state("void_leaves")
    block_item("void_leaves")
    write(ASSETS / "models" / "block" / "void_bloom.json", {"parent": "minecraft:block/cross", "render_type": "minecraft:cutout",
                                                           "textures": {"cross": "necromancy:block/void_bloom"}})
    state("void_bloom")
    write(ASSETS / "models" / "item" / "void_bloom.json", {"parent": "minecraft:item/generated",
                                                          "textures": {"layer0": "necromancy:block/void_bloom"}})
    cube("boss_void_spikes", "necromancy:block/void_crystal_block")
    state("boss_void_spikes")

    altar("void_throne", "minecraft:block/obsidian", "minecraft:block/purpur_block", "necromancy:block/void_crystal_block")
    state("void_throne")
    block_item("void_throne")
    altar("serpent_altar_0", "minecraft:block/polished_blackstone", "minecraft:block/red_nether_bricks", "minecraft:block/redstone_block")
    altar("serpent_altar_1", "minecraft:block/end_stone_bricks", "minecraft:block/gold_block", "minecraft:block/gold_block")
    state("serpent_altar", {f"kind={kind}": {"model": f"necromancy:block/serpent_altar_{kind}"} for kind in (0, 1)})
    block_item("serpent_altar", "serpent_altar_0")
    altar("void_beacon", "minecraft:block/obsidian", "minecraft:block/crying_obsidian", "minecraft:block/black_concrete")
    altar("void_beacon_lit", "minecraft:block/obsidian", "minecraft:block/crying_obsidian", "minecraft:block/sea_lantern")
    state("void_beacon", {f"charge={c}": {"model": "necromancy:block/void_beacon" + ("_lit" if c else "")} for c in range(13)})
    block_item("void_beacon")

    write(ASSETS / "models" / "block" / "void_portal.json", {"render_type": "minecraft:translucent", "textures": {
        "all": "necromancy:block/void_portal", "particle": "necromancy:block/void_portal"},
        "elements": [{"from": [0, 0, 7], "to": [16, 16, 9], "faces": {f: {"texture": "#all"} for f in ("north", "south")}}]})
    state("void_portal", {"axis=x": {"model": "necromancy:block/void_portal"}, "axis=z": {"model": "necromancy:block/void_portal", "y": 90}})


def drop(name, *entries, conditions=None):
    pool = {"rolls": 1, "entries": list(entries)}
    if conditions:
        pool["conditions"] = conditions
    write(OURS / "loot_table" / "blocks" / f"{name}.json", {"type": "minecraft:block", "pools": [pool]})


def entry(item, low=None, high=None, weight=None):
    made = {"type": "minecraft:item", "name": item if ":" in item else f"necromancy:{item}"}
    if weight:
        made["weight"] = weight
    if high:
        made["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": low, "max": high}}]
    return made


def loot_and_tags():
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    shears = {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}
    survives = [{"condition": "minecraft:survives_explosion"}]
    drop("void_ore", {"type": "minecraft:alternatives", "children": [
        entry("void_ore") | {"conditions": [silk]},
        entry("void_crystal") | {"functions": [
            {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
            {"function": "minecraft:explosion_decay"}]}]})
    for name in ("void_turf", "void_crystal_block", "void_bloom"):
        drop(name, entry(name), conditions=survives)
    drop("void_leaves", entry("void_leaves"), conditions=[{"condition": "minecraft:any_of", "terms": [shears, silk]}])
    write(OURS / "loot_table" / "chests" / "void_ruin.json", {"type": "minecraft:chest", "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
            entry("void_crystal", 2, 5, 8), entry("minecraft:ender_pearl", 1, 3, 6), entry("minecraft:diamond", 1, 3, 4),
            entry("minecraft:golden_apple", 1, 2, 3), entry("minecraft:experience_bottle", 4, 10, 6),
            entry("minecraft:obsidian", 2, 6, 4), entry("leviathan_shard", 1, 1, 1)]}]})
    write(OURS / "loot_table" / "chests" / "void_store.json", {"type": "minecraft:chest", "pools": [
        {"rolls": {"type": "minecraft:uniform", "min": 3, "max": 6}, "entries": [
            entry("minecraft:bread", 2, 6, 8), entry("minecraft:golden_carrot", 2, 6, 6), entry("void_bloom", 2, 6, 5),
            entry("minecraft:arrow", 6, 20, 5), entry("minecraft:iron_ingot", 2, 5, 4), entry("void_crystal", 1, 2, 3)]}]})

    tags = DATA / "minecraft" / "tags" / "block"
    append_tag(tags / "mineable" / "pickaxe.json", ["necromancy:void_ore", "necromancy:void_crystal_block", "necromancy:boss_void_spikes"])
    append_tag(tags / "mineable" / "shovel.json", ["necromancy:void_turf"])
    append_tag(tags / "needs_iron_tool.json", ["necromancy:void_ore"])
    append_tag(tags / "leaves.json", ["necromancy:void_leaves"])
    append_tag(tags / "small_flowers.json", ["necromancy:void_bloom"])


def recipe(name, pattern, key, unlock, result=None, count=1):
    write(OURS / "recipe" / f"{name}.json", {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": pattern,
          "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": f"necromancy:{result or name}", "count": count}})
    write(OURS / "advancement" / "recipes" / f"{name}.json", {
        "parent": "minecraft:recipes/root", "rewards": {"recipes": [f"necromancy:{name}"]}, "requirements": [["has_material"]],
        "criteria": {"has_material": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": unlock}]}}}})


def items():
    textures = ASSETS / "textures" / "item"
    for name, shape, colors in (
            ("void_crystal", "gem", [(236, 206, 255), (166, 92, 236), (86, 36, 150)]),
            ("seal_shard", "lump", [(200, 244, 255), (92, 170, 210), (36, 70, 120)]),
            ("seal_of_anchoring", "plate", [(214, 248, 255), (108, 150, 232), (52, 40, 130)]),
            ("golden_charm", "gem", [(255, 248, 200), (240, 188, 40), (150, 96, 12)]),
            ("void_core", "gem", [(200, 170, 255), (80, 30, 160), (20, 6, 50)]),
            ("golden_scale", "plate", [(255, 240, 160), (228, 170, 30), (136, 88, 10)]),
            ("red_scale", "plate", [(255, 150, 140), (188, 26, 40), (90, 8, 22)]),
            ("leviathan_shard", "lump", [(190, 250, 255), (116, 96, 220), (44, 20, 96)]),
            ("golden_essence", "lump", [(255, 252, 214), (255, 200, 56), (176, 110, 8)]),
            ("blood_essence", "lump", [(255, 170, 170), (206, 20, 48), (100, 0, 28)])):
        base.material_icon(textures / f"{name}.png", shape, colors)
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"necromancy:item/{name}"}})
    for name in list(CREATURES) + list(FOLK) + ["void_leviathan"]:
        write(ASSETS / "models" / "item" / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    base.effect_icon(ASSETS / "textures" / "mob_effect" / "stillness.png", base.SNARED, (110, 214, 240))

    recipe("seal_of_anchoring", ["CSC", "CPC", "S S"],
           {"C": "necromancy:void_crystal", "S": "necromancy:seal_shard", "P": "minecraft:ender_pearl"}, "necromancy:seal_shard")
    recipe("golden_charm", [" G ", "GLG", " G "], {"G": "necromancy:golden_scale", "L": "necromancy:leviathan_shard"},
           "necromancy:golden_scale")
    # So that a lost key never ends the story
    for colour, key in (("red", "blood_essence"), ("golden", "golden_essence")):
        recipe(f"{key}_again", ["SSS", " C "], {"S": f"necromancy:{colour}_scale", "C": "necromancy:void_crystal"},
               f"necromancy:{colour}_scale", result=key)


def spawn(name, weight, low, high):
    return {"type": f"necromancy:{name}", "weight": weight, "minCount": low, "maxCount": high}


def noise_settings():
    """Broad floating islands with gaps between them: no water, dark stone under a violet turf."""
    def block(name):
        return {"type": "minecraft:block", "result_state": {"Name": name}}

    def when(condition, then):
        return {"type": "minecraft:condition", "if_true": condition, "then_run": then}

    def under_floor(deep):
        return {"type": "minecraft:stone_depth", "offset": 0, "surface_type": "floor", "add_surface_depth": deep, "secondary_depth_range": 0}

    def gradient(low, high, first, last):
        return {"type": "minecraft:y_clamped_gradient", "from_y": low, "to_y": high, "from_value": first, "to_value": last}

    def surface(scale):
        return {"type": "minecraft:noise", "noise": "minecraft:surface", "xz_scale": scale, "y_scale": 0.0}

    def both(kind, a, b):
        return {"type": f"minecraft:{kind}", "argument1": a, "argument2": b}

    body = both("add", both("min", gradient(30, 70, -1.0, 1.0), gradient(66, 90, 1.0, -1.0)), both("mul", 0.8, surface(0.5)))
    land = both("min", body, both("add", surface(1.7), 0.6))
    router = {key: 0 for key in ("barrier", "fluid_level_floodedness", "fluid_level_spread", "lava", "temperature", "vegetation",
                                 "continents", "erosion", "depth", "ridges", "vein_toggle", "vein_ridged", "vein_gap")}
    router["initial_density_without_jaggedness"] = land
    router["final_density"] = {"type": "minecraft:interpolated", "argument": land}
    top = {"type": "minecraft:sequence", "sequence": [when(under_floor(False), block("necromancy:void_turf")),
                                                      when(under_floor(True), block("minecraft:blackstone"))]}
    return {"sea_level": 78, "disable_mob_generation": False, "aquifers_enabled": False, "ore_veins_enabled": False,
            "legacy_random_source": False, "default_block": {"Name": "minecraft:deepslate"},
            "default_fluid": {"Name": "minecraft:air"},
            "noise": {"min_y": -64, "height": 384, "size_horizontal": 1, "size_vertical": 2}, "noise_router": router,
            "spawn_target": [], "surface_rule": top}


def ore(name, block, size, count, low, high):
    write(OURS / "worldgen" / "configured_feature" / f"{name}.json", {"type": "minecraft:ore", "config": {
        "size": size, "discard_chance_on_air_exposure": 0, "targets": [
            {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:deepslate_ore_replaceables"},
             "state": {"Name": block}}]}})
    write(OURS / "worldgen" / "placed_feature" / f"{name}.json", {"feature": f"necromancy:{name}", "placement": [
        {"type": "minecraft:count", "count": count}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:uniform", "min_inclusive": {"absolute": low},
                                                    "max_inclusive": {"absolute": high}}},
        {"type": "minecraft:biome"}]})


def world():
    dimension_type = read(OURS / "dimension_type" / "frost_realm.json")
    dimension_type.update({"fixed_time": 18000, "ambient_light": 0.15, "effects": "minecraft:the_end"})
    write(OURS / "dimension_type" / "void_realm.json", dimension_type)
    write(OURS / "dimension" / "void_realm.json", {"type": "necromancy:void_realm", "generator": {
        "type": "minecraft:noise", "settings": "necromancy:void_realm",
        "biome_source": {"type": "minecraft:fixed", "biome": "necromancy:shattered_void"}}})
    write(OURS / "worldgen" / "noise_settings" / "void_realm.json", noise_settings())

    ore("void_ore", "necromancy:void_ore", 6, 12, 30, 84)
    ore("void_diamond", "minecraft:deepslate_diamond_ore", 4, 3, 30, 70)
    ore("void_iron", "minecraft:deepslate_iron_ore", 8, 10, 30, 80)
    steps = [[] for _ in range(11)]
    steps[6] = ["necromancy:void_ore", "necromancy:void_diamond", "necromancy:void_iron"]
    steps[9] = ["necromancy:void_tree", "necromancy:void_spire", "necromancy:void_bloom_patch"]
    write(OURS / "worldgen" / "biome" / "shattered_void.json", {
        "has_precipitation": False, "temperature": 0.5, "downfall": 0.0,
        "effects": {"sky_color": 0x12061F, "fog_color": 0x2A1248, "water_color": 0x5A3FBF, "water_fog_color": 0x1A0F4A,
                    "grass_color": 0x5A3A86, "foliage_color": 0x7A4ABF,
                    "particle": {"options": {"type": "minecraft:reverse_portal"}, "probability": 0.003}},
        "spawners": {"monster": [spawn("rift_stalker", 30, 1, 2), spawn("void_jelly", 20, 1, 2), spawn("shard_sentinel", 6, 1, 1)],
                     "creature": [spawn("star_moth", 10, 1, 2)]},
        "creature_spawn_probability": 0.012, "spawn_costs": {}, "carvers": {}, "features": steps})

    ground = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
        {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        {"type": "minecraft:matching_blocks", "offset": [0, -1, 0], "blocks": "necromancy:void_turf"}]}}
    tree = base.tree("necromancy:void_leaves", 6, 2)
    tree["config"]["trunk_provider"] = {"type": "minecraft:simple_state_provider",
                                        "state": {"Name": "minecraft:stripped_warped_stem", "Properties": {"axis": "y"}}}
    tree["config"]["dirt_provider"] = base.simple_state("necromancy:void_turf")
    tree["config"]["force_dirt"] = True
    write(OURS / "worldgen" / "configured_feature" / "void_tree.json", tree)
    write(OURS / "worldgen" / "configured_feature" / "void_spire.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "allowed_placement": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, "prioritize_tip": True,
        "layers": [{"height": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 5},
                    "provider": base.simple_state("minecraft:obsidian")},
                   {"height": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 3},
                    "provider": base.simple_state("necromancy:void_crystal_block")}]}})
    write(OURS / "worldgen" / "configured_feature" / "void_bloom_patch.json", {"type": "minecraft:flower", "config": {
        "tries": 24, "xz_spread": 6, "y_spread": 2, "feature": {
            "feature": {"type": "minecraft:simple_block", "config": {"to_place": base.simple_state("necromancy:void_bloom")}},
            "placement": [ground]}}})
    for name, count in (("void_tree", 2), ("void_spire", 1), ("void_bloom_patch", 1)):
        write(OURS / "worldgen" / "placed_feature" / f"{name}.json", base.spread(f"necromancy:{name}", count, ground))


def names():
    listed = ASSETS / "lang" / "en_us.json"
    words = read(listed)
    for name, title in (CREATURES | FOLK).items():
        words[f"entity.necromancy.{name}"] = title
        words[f"item.necromancy.{name}_spawn_egg"] = f"{title} Spawn Egg"
    for name, title in {"void_ore": "Void Ore", "void_turf": "Void Turf", "void_crystal_block": "Void Crystal Block",
                        "void_leaves": "Void Leaves", "void_bloom": "Void Bloom", "void_portal": "Void Portal",
                        "void_throne": "Altar of the Void", "serpent_altar": "Serpent Altar", "void_beacon": "Dark Beacon",
                        "boss_void_spikes": "Void Spikes"}.items():
        words[f"block.necromancy.{name}"] = title
    for name, title in {"void_crystal": "Void Crystal", "seal_shard": "Seal Shard", "seal_of_anchoring": "Seal of Anchoring",
                        "golden_charm": "Golden Charm", "void_core": "Void Core", "golden_scale": "Golden Scale",
                        "red_scale": "Red Scale", "leviathan_shard": "Leviathan Shard", "golden_essence": "Golden Essence",
                        "blood_essence": "Blood Essence", "void_leviathan_spawn_egg": "Void Leviathan Spawn Egg"}.items():
        words[f"item.necromancy.{name}"] = title
    for kind, prefix in (("potion", "Potion of"), ("splash_potion", "Splash Potion of"), ("lingering_potion", "Lingering Potion of"),
                         ("tipped_arrow", "Arrow of")):
        words[f"item.minecraft.{kind}.effect.stillness"] = f"{prefix} Stillness"
    words.update({
        "entity.necromancy.void_leviathan": "Void Leviathan",
        "entity.necromancy.void_leviathan.level2": "Storm of the Void",
        "entity.necromancy.void_leviathan.level3": "The World Devourer",
        "entity.necromancy.void_leviathan.ward": "The void drags at you and your blows fall short. The Seal of Anchoring would hold you.",
        "subtitles.necromancy.void_leviathan": "Void Leviathan",
        "effect.necromancy.stillness": "Stillness",
        "biome.necromancy.shattered_void": "Shattered Void",
        "tooltip.necromancy.void_core": "All that is left of the thing that would have eaten the world",
        "map.necromancy.beacon_west": "Map to a Dark Beacon (first)", "map.necromancy.beacon_east": "Map to a Dark Beacon (second)",
        "map.necromancy.beacon_south": "Map to a Dark Beacon (third)", "map.necromancy.seam": "Void Crystal Seam Map",
        "map.necromancy.red_arena": "Map to the Crimson Depths", "map.necromancy.sky_arena": "Map to the Golden Terrace",
        "map.necromancy.void_arena": "Map to the Court of the Void", "map.necromancy.crystal_hollow": "Map to Crystal Hollow",
        "map.necromancy.moonbloom_terraces": "Map to Moonbloom Terraces", "map.necromancy.astral_market": "Map to the Astral Market",
        "map.necromancy.ruin_north": "Map to the Northern Ruin", "map.necromancy.ruin_far": "Map to the Far Ruin",
        "map.necromancy.star_crater": "Map to the Fallen Star", "map.necromancy.geode_west": "Map to the Western Geode",
        "map.necromancy.geode_east": "Map to the Eastern Geode",
        "block.necromancy.arena.sealed.0": "Sealed. The Red Leviathan below still lives.",
        "block.necromancy.arena.sealed.1": "Sealed. The Golden Leviathan above still lives.",
        "block.necromancy.arena.key.1": "The sky opens to whoever carries the Blood Essence.",
        "block.necromancy.arena.key.2": "The altar answers to whoever carries the Golden Essence.",
        "block.necromancy.void_beacon.needs": "The beacon is cold. It takes %s Void Crystals.",
        "block.necromancy.void_beacon.lit": "The beacon takes light. Stay close and hold it.",
        "block.necromancy.void_beacon.charging": "Holding: %s of %s",
        "dialogue.necromancy.arena.red_won": "The Red Leviathan is still. Its essence opens the sky, and its scales brew Stillness against the Void.",
        "dialogue.necromancy.arena.golden_won": "The Golden Leviathan is still. Its essence wakes the last altar, and its scales make a charm against the pull.",
        "dialogue.necromancy.void_rescue": "Something in the void throws you back.",
        "dialogue.necromancy.void_leviathan.level1": "Void Leviathan: Three seals, two children of mine, and still you come.",
        "dialogue.necromancy.void_leviathan.level2": "Void Leviathan: Then feel the storm that unmade the first sky.",
        "dialogue.necromancy.void_leviathan.level3": "Void Leviathan: There is no world after me. THERE IS ONLY HUNGER.",
        "dialogue.necromancy.void_leviathan.defeat": "Void Leviathan: ...So quiet. Is this what you fought to keep?",
        "dialogue.necromancy.ending.1": "The Void Leviathan falls, and its Core is yours.",
        "dialogue.necromancy.ending.2": "The seal is still broken. Carry the four relics to the Vault of the Seal.",
        "dialogue.necromancy.ending.3": "There you must choose how the story ends.",
        "title.necromancy.ending": "The Void is Still",
        "title.necromancy.ending.sub": "You have finished the story",
        "jei.necromancy.void_crystal": "Mined from Void Ore in the void realm, or sold by the quarrier. Lights the Dark Beacons and binds the Seal of Anchoring.",
        "jei.necromancy.seal_shard": "Feed a Dark Beacon 4 Void Crystals and stay close until it is fully lit. The navigator sells maps.",
        "jei.necromancy.seal_of_anchoring": "Carry it: the Void Leviathan cannot drag or lift you, and your blows reach it in full.",
        "jei.necromancy.red_scale": "From the Red Leviathan. In an Awkward Potion it brews Stillness, which stops the Void Leviathan healing.",
        "jei.necromancy.golden_scale": "From the Golden Leviathan. Four of them and a Leviathan Shard make the Golden Charm.",
        "jei.necromancy.golden_charm": "Carry it: the void's pull and lift on you are far weaker.",
        "jei.necromancy.blood_essence": "First arena: the Red Leviathan, under the ground. Carry this to the Serpent Altar in the sky.",
        "jei.necromancy.golden_essence": "Second arena: the Golden Leviathan, in the sky. Carry this to the Altar of the Void.",
        "jei.necromancy.void_core": "Dropped by the Void Leviathan when its third level falls. The end of the story.",
        "jei.necromancy.stillness_potion": "Brew: Awkward Potion + Red Scale, then gunpowder to throw it. A stilled Leviathan cannot heal.",
        "pet.necromancy.moth_hint": "Chorus Fruit wins a Star Moth over."})
    for who, title, lines in (
            ("void_navigator", "Void Navigator", ["Three arenas, one after another. Below first, then above, and only then the court.",
                                                  "I sell the way, %s, not the courage to walk it.",
                                                  "Light the three Dark Beacons. Their shards make a seal that holds your feet.",
                                                  "Our villages are scattered. My maps find them all."]),
            ("void_alchemist", "Void Alchemist", ["The Red one's scales brew Stillness. Throw it when the great one mends.",
                                                  "Drink slow falling before you cross the gaps.",
                                                  "Eat between its changes. Even it needs a breath.",
                                                  "The Golden one hides behind a shield of light. Wait it out."]),
            ("void_quarrier", "Void Quarrier", ["The crystals grow where the dark is deepest. My map marks a thick seam.",
                                                "Shard Sentinels are slow. Do not stand where they can reach.",
                                                "Iron at least for the void ore, or it gives you nothing.",
                                                "Old ruins hold old chests. Some still have something in them."]),
            ("void_gardener", "Void Gardener", ["The blooms give light where no sun comes.",
                                                "Star Moths are kind. Bring them chorus fruit.",
                                                "Rift Stalkers step through the air. Watch your back.",
                                                "When the story ends I will plant a real garden."])):
        for number, line in enumerate(lines):
            words[f"dialogue.necromancy.{who}.{number}"] = f"{title}: {line}"
    write(listed, words)


def main():
    blocks()
    loot_and_tags()
    items()
    world()
    sounds()
    names()
    print("act 4 assets written")


if __name__ == "__main__":
    main()
