"""Assets and data of Act III (the temple realm). Run after build_boss_assets.py, which rewrites some shared files.

    python boss_mod/scripts/build_act3_assets.py
"""
import json
import shutil
from pathlib import Path

import build_boss_assets as base

HERE = Path(__file__).resolve()
ROOT = next(p for p in HERE.parents if (p / "output").is_dir())
MOD = HERE.parents[1]
MAIN = MOD / "src" / "main" / "resources"
ASSETS, DATA = MAIN / "assets" / "necromancy", MAIN / "data"
OURS = DATA / "necromancy"
CREATURES = {"moss_sentinel": "Moss Sentinel", "ancestral_spirit": "Ancestral Spirit", "thorn_stalker": "Thorn Stalker",
             "crystal_shardling": "Crystal Shardling", "blossom_stag": "Blossom Stag"}
FOLK = {"temple_priestess": "Temple Priestess", "temple_scholar": "Temple Scholar", "temple_gardener": "Temple Gardener",
        "temple_mason": "Temple Mason"}
write = base.write_json


def sounds():
    listed = ASSETS / "sounds.json"
    entries = json.loads(listed.read_text(encoding="utf-8"))
    boss, creature = ASSETS / "sounds" / "ancient_guardian", ASSETS / "sounds" / "creature"
    boss.mkdir(parents=True, exist_ok=True)
    creature.mkdir(parents=True, exist_ok=True)
    for source in sorted((ROOT / "sounds" / "boss_ogg").glob("ancient_guardian_*.ogg")):
        shutil.copy2(source, boss / source.name)
        entries[source.stem] = {"subtitle": "subtitles.necromancy.ancient_guardian", "sounds": [f"necromancy:ancient_guardian/{source.stem}"]}
    for level in (1, 2, 3):
        shutil.copy2(ROOT / "sounds" / "music" / "v1" / f"ancient_guardian_lv{level}.ogg", boss / f"music_{level}.ogg")
        entries[f"music_ancient_guardian_{level}"] = {"sounds": [{"name": f"necromancy:ancient_guardian/music_{level}", "stream": True}]}
    for name in CREATURES:
        for what in ("idle", "attack", "hurt", "death"):
            key = f"{name}_{what}"
            shutil.copy2(MOD / "audio" / "ogg" / f"{key}.ogg", creature / f"{key}.ogg")
            entries[key] = {"subtitle": f"entity.necromancy.{name}", "sounds": [f"necromancy:creature/{key}"]}
    write(listed, entries)


def cube(name, textures=None):
    write(ASSETS / "models" / "block" / f"{name}.json",
          {"parent": "minecraft:block/cube_all", "textures": {"all": textures or f"necromancy:block/{name}"}})


def block_item(name, model=None):
    write(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{model or name}"})


def blocks():
    textures = ASSETS / "textures" / "block"
    stone, amber = (112, 122, 100), [(255, 236, 150), (236, 164, 40), (158, 92, 20)]
    base.speck_block(textures / "amber_ore.png", (125, 125, 125), amber, 11)
    base.speckled(textures / "elder_leaves.png", [(70, 168, 116), (94, 196, 132), (48, 136, 98), (150, 224, 160)], 13, holes=14)
    base.speckled(textures / "ancient_portal.png", [(120, 255, 180), (180, 255, 214), (90, 220, 160), (255, 232, 150)], 19, alpha=170)
    for kind, colors in enumerate(([(196, 255, 196), (60, 208, 96), (24, 120, 60)], [(255, 240, 170), (240, 180, 40), (160, 100, 20)],
                                   [(220, 180, 255), (150, 90, 230), (90, 40, 160)])):
        base.speck_block(textures / f"trial_stone_{kind}.png", stone, colors, 21 + kind, 12)
        cube(f"trial_stone_{kind}")
    write(ASSETS / "blockstates" / "trial_stone.json", {"variants": {
        f"kind={kind},woken={woken}": {"model": f"necromancy:block/trial_stone_{kind}"} for kind in range(3) for woken in ("false", "true")}})
    block_item("trial_stone", "trial_stone_0")
    cube("amber_ore")
    write(ASSETS / "models" / "block" / "elder_leaves.json", {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped",
                                                             "textures": {"all": "necromancy:block/elder_leaves"}})
    cube("boss_roots", "minecraft:block/mangrove_roots_side")
    cube("boss_rubble", "minecraft:block/mossy_cobblestone")
    faces = ("down", "up", "north", "south", "east", "west")
    write(ASSETS / "models" / "block" / "ancient_throne.json", {"parent": "minecraft:block/block", "textures": {
        "all": "minecraft:block/mossy_stone_bricks", "trim": "minecraft:block/chiseled_stone_bricks",
        "gem": "minecraft:block/emerald_block", "particle": "minecraft:block/mossy_stone_bricks"}, "elements": [
        {"from": [1, 0, 1], "to": [15, 7, 15], "faces": {f: {"texture": "#all"} for f in faces}},
        {"from": [1, 7, 1], "to": [15, 8, 15], "faces": {f: {"texture": "#trim"} for f in faces[1:]}},
        {"from": [2, 8, 1], "to": [14, 16, 4], "faces": {f: {"texture": "#all"} for f in faces[1:]}},
        {"from": [6, 11, 4], "to": [10, 15, 5], "faces": {f: {"texture": "#gem"} for f in faces}}]})
    write(ASSETS / "models" / "block" / "ancient_portal.json", {"render_type": "minecraft:translucent", "textures": {
        "all": "necromancy:block/ancient_portal", "particle": "necromancy:block/ancient_portal"},
        "elements": [{"from": [0, 0, 7], "to": [16, 16, 9], "faces": {f: {"texture": "#all"} for f in ("north", "south")}}]})
    write(ASSETS / "blockstates" / "ancient_portal.json", {"variants": {
        "axis=x": {"model": "necromancy:block/ancient_portal"}, "axis=z": {"model": "necromancy:block/ancient_portal", "y": 90}}})
    for name in ("amber_ore", "elder_leaves", "boss_roots", "boss_rubble", "ancient_throne"):
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"necromancy:block/{name}"}}})
    for name in ("amber_ore", "elder_leaves", "ancient_throne"):
        block_item(name)

    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    write(OURS / "loot_table" / "blocks" / "amber_ore.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [
        {"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": "necromancy:amber_ore", "conditions": [silk]},
            {"type": "minecraft:item", "name": "necromancy:ancient_amber", "functions": [
                {"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"},
                {"function": "minecraft:explosion_decay"}]}]}]}]})
    for tag in ("mineable/pickaxe", "needs_iron_tool"):
        path = DATA / "minecraft" / "tags" / "block" / f"{tag}.json"
        kept = json.loads(path.read_text(encoding="utf-8"))["values"]
        write(path, {"replace": False, "values": kept + [o for o in ["necromancy:amber_ore"] if o not in kept]})

    path = DATA / "minecraft" / "tags" / "block" / "leaves.json"
    kept = json.loads(path.read_text(encoding="utf-8"))["values"] if path.exists() else []
    write(path, {"replace": False, "values": kept + [o for o in ["necromancy:elder_leaves"] if o not in kept]})


def items():
    textures = ASSETS / "textures" / "item"
    for name, shape, colors in (
            ("ancient_amber", "lump", [(255, 226, 130), (232, 156, 36), (146, 82, 16)]),
            ("verdant_rune", "plate", [(190, 255, 190), (58, 200, 92), (22, 108, 52)]),
            ("sun_rune", "plate", [(255, 240, 170), (238, 178, 40), (150, 96, 18)]),
            ("dusk_rune", "plate", [(226, 190, 255), (148, 86, 226), (82, 36, 148)]),
            ("heartward_charm", "gem", [(220, 255, 210), (80, 214, 130), (200, 140, 30)]),
            ("heart_of_nature", "gem", [(232, 255, 190), (110, 230, 80), (30, 120, 60)])):
        base.material_icon(textures / f"{name}.png", shape, colors)
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"necromancy:item/{name}"}})
    for name in list(CREATURES) + list(FOLK) + ["ancient_guardian"]:
        write(ASSETS / "models" / "item" / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    base.effect_icon(ASSETS / "textures" / "mob_effect" / "rootbane.png", base.SNARED, (200, 144, 44))
    write(OURS / "recipe" / "heartward_charm.json", {"type": "minecraft:crafting_shaped", "category": "equipment",
          "pattern": [" V ", "SAD", " A "], "key": {"V": {"item": "necromancy:verdant_rune"}, "S": {"item": "necromancy:sun_rune"},
                                                    "D": {"item": "necromancy:dusk_rune"}, "A": {"item": "necromancy:ancient_amber"}},
          "result": {"id": "necromancy:heartward_charm", "count": 1}})
    write(OURS / "advancement" / "recipes" / "heartward_charm.json", {
        "parent": "minecraft:recipes/root", "rewards": {"recipes": ["necromancy:heartward_charm"]}, "requirements": [["has_rune"]],
        "criteria": {"has_rune": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [
            {"items": ["necromancy:verdant_rune", "necromancy:sun_rune", "necromancy:dusk_rune"]}]}}}})


def spawn(name, weight, low, high):
    return {"type": f"necromancy:{name}", "weight": weight, "minCount": low, "maxCount": high}


def world():
    dimension_type = json.loads((OURS / "dimension_type" / "frost_realm.json").read_text(encoding="utf-8"))
    dimension_type.update({"fixed_time": 4000, "ambient_light": 0.08})
    write(OURS / "dimension_type" / "ancient_realm.json", dimension_type)
    write(OURS / "dimension" / "ancient_realm.json", {"type": "necromancy:ancient_realm", "generator": {
        "type": "minecraft:noise", "settings": "necromancy:ancient_realm",
        "biome_source": {"type": "minecraft:fixed", "biome": "necromancy:ancient_temple"}}})
    land = base.terrain()
    router = land["noise_router"]
    router["initial_density_without_jaggedness"]["argument2"]["argument1"] = 0.6
    router["final_density"]["argument"]["argument2"]["argument1"] = 0.6
    write(OURS / "worldgen" / "noise_settings" / "ancient_realm.json", land)

    steps = [[] for _ in range(11)]
    steps[6] = ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_coal_upper", "minecraft:ore_coal_lower",
                "minecraft:ore_iron_upper", "minecraft:ore_iron_middle", "minecraft:ore_iron_small", "minecraft:ore_gold",
                "necromancy:amber_ore"]
    steps[9] = ["necromancy:elder_tree", "necromancy:ruin_pillar", "minecraft:patch_grass_jungle", "minecraft:flower_default",
                "minecraft:patch_tall_grass"]
    write(OURS / "worldgen" / "biome" / "ancient_temple.json", {
        "has_precipitation": True, "temperature": 0.8, "downfall": 0.8,
        "effects": {"sky_color": 0x9FD9B8, "fog_color": 0xC3E2BE, "water_color": 0x3FBFA0, "water_fog_color": 0x0F4A40,
                    "grass_color": 0x6FA83C, "foliage_color": 0x3F8F52,
                    "particle": {"options": {"type": "minecraft:spore_blossom_air"}, "probability": 0.004}},
        "spawners": {"monster": [spawn("moss_sentinel", 8, 1, 1), spawn("thorn_stalker", 30, 1, 2), spawn("ancestral_spirit", 18, 1, 2),
                                 spawn("crystal_shardling", 24, 1, 2)],
                     "creature": [spawn("blossom_stag", 10, 1, 2)]},
        "creature_spawn_probability": 0.012, "spawn_costs": {}, "carvers": {}, "features": steps})

    write(OURS / "worldgen" / "configured_feature" / "amber_ore.json", {"type": "minecraft:ore", "config": {
        "size": 5, "discard_chance_on_air_exposure": 0, "targets": [
            {"target": {"predicate_type": "minecraft:tag_match", "tag": "minecraft:stone_ore_replaceables"},
             "state": {"Name": "necromancy:amber_ore"}}]}})
    write(OURS / "worldgen" / "placed_feature" / "amber_ore.json", {"feature": "necromancy:amber_ore", "placement": [
        {"type": "minecraft:count", "count": 9}, {"type": "minecraft:in_square"},
        {"type": "minecraft:height_range", "height": {"type": "minecraft:trapezoid", "min_inclusive": {"absolute": -16},
                                                    "max_inclusive": {"absolute": 60}}},
        {"type": "minecraft:biome"}]})
    tree = base.tree("necromancy:elder_leaves", 8, 3)
    tree["config"]["trunk_provider"] = {"type": "minecraft:simple_state_provider",
                                        "state": {"Name": "minecraft:jungle_log", "Properties": {"axis": "y"}}}
    write(OURS / "worldgen" / "configured_feature" / "elder_tree.json", tree)
    write(OURS / "worldgen" / "configured_feature" / "ruin_pillar.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "allowed_placement": {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}, "prioritize_tip": True,
        "layers": [{"height": {"type": "minecraft:uniform", "min_inclusive": 1, "max_inclusive": 6},
                    "provider": base.simple_state("minecraft:mossy_stone_bricks")},
                   {"height": 1, "provider": base.simple_state("minecraft:chiseled_stone_bricks")}]}})
    sapling = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
        {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
        {"type": "minecraft:would_survive", "state": {"Name": "minecraft:oak_sapling", "Properties": {"stage": "0"}}}]}}
    dry = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "offset": [0, -1, 0],
                                                                    "blocks": "minecraft:grass_block"}}
    for name, count, predicate in (("elder_tree", 5, sapling), ("ruin_pillar", 1, dry)):
        write(OURS / "worldgen" / "placed_feature" / f"{name}.json", base.spread(f"necromancy:{name}", count, predicate))


def names():
    listed = ASSETS / "lang" / "en_us.json"
    words = json.loads(listed.read_text(encoding="utf-8"))
    for name, title in (CREATURES | FOLK).items():
        words[f"entity.necromancy.{name}"] = title
        words[f"item.necromancy.{name}_spawn_egg"] = f"{title} Spawn Egg"
    for name, title in {"amber_ore": "Amber Ore", "ancient_throne": "Guardian's Altar", "ancient_portal": "Temple Portal",
                        "trial_stone": "Trial Stone", "elder_leaves": "Elder Leaves", "boss_roots": "Grasping Roots",
                        "boss_rubble": "Fallen Rubble"}.items():
        words[f"block.necromancy.{name}"] = title
    for name, title in {"ancient_amber": "Ancient Amber", "verdant_rune": "Verdant Rune", "sun_rune": "Sun Rune", "dusk_rune": "Dusk Rune",
                        "heartward_charm": "Heartward Charm", "heart_of_nature": "Heart of Nature",
                        "ancient_guardian_spawn_egg": "Ancient Guardian Spawn Egg"}.items():
        words[f"item.necromancy.{name}"] = title
    for kind, prefix in (("potion", "Potion of"), ("splash_potion", "Splash Potion of"), ("lingering_potion", "Lingering Potion of"),
                         ("tipped_arrow", "Arrow of")):
        words[f"item.minecraft.{kind}.effect.rootbane"] = f"{prefix} Rootbane"
        words[f"item.minecraft.{kind}.effect.stonehide"] = f"{prefix} Stonehide"
    words.update({
        "entity.necromancy.ancient_guardian": "Ancient Guardian",
        "entity.necromancy.ancient_guardian.level2": "Awakened Protector",
        "entity.necromancy.ancient_guardian.level3": "Primordial Titan",
        "entity.necromancy.ancient_guardian.ward": "Its ward turns your blows. The Heartward Charm would pierce it.",
        "subtitles.necromancy.ancient_guardian": "Ancient Guardian",
        "effect.necromancy.rootbane": "Rootbane",
        "biome.necromancy.ancient_temple": "Overgrown Temple",
        "tooltip.necromancy.heart_of_nature": "The living heart of the Forgotten Protector",
        "map.necromancy.verdant": "Map to the Verdant Shrine", "map.necromancy.sun": "Map to the Sun Shrine",
        "map.necromancy.dusk": "Map to the Dusk Shrine", "map.necromancy.amber": "Amber Seam Map",
        "block.necromancy.trial_stone.woken.0": "The Verdant trial: old stone rises against you.",
        "block.necromancy.trial_stone.woken.1": "The Sun trial: the thorns hunt.",
        "block.necromancy.trial_stone.woken.2": "The Dusk trial: the ancestors test you.",
        "block.necromancy.trial_stone.left": "%s keepers still stand",
        "block.necromancy.trial_stone.won": "The rune is yours.",
        "dialogue.necromancy.ancient_guardian.level1": "Ancient Guardian: Who carries winter and war into my grove? Sleep has ended.",
        "dialogue.necromancy.ancient_guardian.level2": "Ancient Guardian: Roots, wake. Old ones, stand with me.",
        "dialogue.necromancy.ancient_guardian.level3": "Ancient Guardian: I am the first stone and the last tree. FALL.",
        "dialogue.necromancy.ancient_guardian.defeat": "Ancient Guardian: ...Then you are strong enough for what waits in the void. Take my heart.",
        "jei.necromancy.verdant_rune": "Won at the Verdant Shrine: touch the Trial Stone, defeat its keepers, touch it again. The priestess sells a map.",
        "jei.necromancy.sun_rune": "Won at the Sun Shrine. The scholar sells a map.",
        "jei.necromancy.dusk_rune": "Won at the Dusk Shrine. The scholar sells a map.",
        "jei.necromancy.heartward_charm": "Carry it: your blows pierce the Ancient Guardian's ward, its own hit less hard and its roots let go sooner.",
        "jei.necromancy.ancient_amber": "Mined from Amber Ore in the temple realm, or sold by the gardener. Brews Rootbane and binds the Heartward Charm.",
        "jei.necromancy.heart_of_nature": "Dropped by the Ancient Guardian when its third level falls.",
        "jei.necromancy.rootbane_potion": "Brew: Awkward Potion + Ancient Amber, then gunpowder to throw it. A rootbaned Guardian cannot heal.",
        "pet.necromancy.stag_hint": "Glow Berries win a Blossom Stag over."})
    for who, title, lines in (
            ("temple_priestess", "Temple Priestess", ["Three runes, one charm, %s. Without it his ward drinks your blows.",
                                                     "Amber in an Awkward Potion becomes Rootbane. Throw it when he drinks from the ground.",
                                                     "The Blossom Stag trusts whoever brings it Glow Berries.",
                                                     "My map leads to the Verdant Shrine. Bring patience and a sharp edge."]),
            ("temple_scholar", "Temple Scholar", ["The Sun and Dusk shrines still test those who seek the altar.",
                                                  "Touch a Trial Stone to wake it. Touch it again when nothing stands.",
                                                  "Beyond him the sky falls away into the void. You will want to fall slowly.",
                                                  "His ring of force runs along the ground. Jump it."]),
            ("temple_gardener", "Temple Gardener", ["The amber sleeps under the roots. My map marks a rich seam.",
                                                    "Thorn Stalkers poison. Keep milk close.",
                                                    "The shardlings that glow violet are old and fierce.",
                                                    "The trees remember him as a gardener, once."]),
            ("temple_mason", "Temple Mason", ["His stones fall where the green light gathers. Move.",
                                              "Moss Sentinels mend their kin. Break them first.",
                                              "When the walls rise around you, climb or break out, fast.",
                                              "I cut the altar myself. I hope you wake him well armed."])):
        for number, line in enumerate(lines):
            words[f"dialogue.necromancy.{who}.{number}"] = f"{title}: {line}"
    write(listed, words)


def main():
    blocks()
    items()
    world()
    sounds()
    names()
    print("act 3 assets written")


if __name__ == "__main__":
    main()
