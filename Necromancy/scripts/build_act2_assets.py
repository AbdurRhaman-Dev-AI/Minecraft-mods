"""Act II assets: the Demon General, demon creatures and samurai models, sounds, textures, recipes-side data and the realm.

    python work/act2/scripts/build_act2_assets.py     (run from anywhere; after the copy back: boss_mod/scripts/...)
Writes only into the mod folder this script stands in.
"""
import json
import shutil
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ROOT = next(p for p in MOD.parents if (p / "output").is_dir())
sys.path.insert(0, str(MOD / "scripts"))
import build_boss_assets as base  # noqa: E402  (only its drawing and writing helpers are used)
import import_boss_models as models  # noqa: E402

MAIN = MOD / "src" / "main" / "resources"
ASSETS, DATA = MAIN / "assets" / "necromancy", MAIN / "data" / "necromancy"
models.ROOT, models.ASSETS = ROOT, ASSETS
write, png = base.write_json, base.png

FOLK = {"samurai_merchant": "Samurai Merchant", "samurai_swordsmith": "Swordsmith", "samurai_shrine_keeper": "Shrine Keeper",
        "samurai_archer_captain": "Archer Captain"}
CREATURES = {"demon_soldier": "Demon Soldier", "demon_golem": "Demon Golem", "demon_spirit": "Demon Spirit",
             "masked_wanderer": "Masked Wanderer"}
TIERS = ["basic", "medium", "hard"]


def import_models():
    for name in ["demon_general"] + ["demon_soldier", "demon_golem", "demon_spirit"]:
        for tier in TIERS:
            full = f"{name}_{tier}"
            if not models.import_model(full, full, [f"{full}.png", f"{full}_glowmask.png"]):
                raise SystemExit(f"no model {full}")
    for name in FOLK:
        if not models.import_model(name, name, [f"{name}.png"]):
            raise SystemExit(f"no model {name}")
    # The Wanderer is the spirit's strongest shape in a ghostly white: mask, bone and violet
    pale = [(0.0, (30, 12, 46)), (0.1, (86, 52, 120)), (0.3, (150, 132, 184)), (0.55, (214, 208, 232)), (1.0, (255, 252, 255))]
    for tier in TIERS:
        for kind, suffix in (("geo", ".geo.json"), ("animations", ".animation.json"), ("textures", ".png"), ("textures", "_glowmask.png")):
            source = ASSETS / kind / "entity" / f"demon_spirit_hard{suffix}"
            target = ASSETS / kind / "entity" / f"masked_wanderer_{tier}{suffix}"
            if kind == "textures":
                shutil.copy2(source, target)
                models.recolour(target, pale)
            else:
                target.write_text(source.read_text(encoding="utf-8").replace("demon_spirit_hard", f"masked_wanderer_{tier}"), encoding="utf-8")


def sounds():
    listed = ASSETS / "sounds.json"
    entries = json.loads(listed.read_text(encoding="utf-8"))
    boss, mob = ASSETS / "sounds" / "demon_general", ASSETS / "sounds" / "creature"
    boss.mkdir(parents=True, exist_ok=True)
    mob.mkdir(parents=True, exist_ok=True)
    for source in sorted((ROOT / "sounds" / "boss_ogg").glob("demon_general_*.ogg")):
        shutil.copy2(source, boss / source.name)
        entries[source.stem] = {"subtitle": "entity.necromancy.demon_general", "sounds": [f"necromancy:demon_general/{source.stem}"]}
    for level in (1, 2, 3):
        shutil.copy2(ROOT / "sounds" / "music" / "v1" / f"demon_general_lv{level}.ogg", boss / f"music_{level}.ogg")
        entries[f"music_demon_general_{level}"] = {"sounds": [{"name": f"necromancy:demon_general/music_{level}", "stream": True}]}
    for name in CREATURES:
        for what in ("idle", "attack", "hurt", "death"):
            voice = "demon_spirit" if name == "masked_wanderer" else name
            source = ROOT / "sounds" / "creature_ogg" / f"{voice}_{what}.ogg"
            if source.is_file():
                shutil.copy2(source, mob / source.name)
                entries[f"{name}_{what}"] = {"subtitle": f"entity.necromancy.{name}", "sounds": [f"necromancy:creature/{voice}_{what}"]}
            else:
                print("missing voice", source.name)
    write(listed, entries)


def items_and_blocks():
    textures = ASSETS / "textures"
    for name, colors, shape in (("demon_essence", [(255, 150, 120), (206, 36, 44), (92, 8, 24)], "gem"),
                                ("soul_shard", [(232, 252, 255), (110, 224, 220), (30, 110, 130)], "gem"),
                                ("demon_core", [(255, 220, 110), (214, 84, 24), (70, 16, 16)], "lump"),
                                ("oni_heart", [(255, 190, 210), (190, 30, 90), (60, 6, 46)], "lump")):
        base.material_icon(textures / "item" / f"{name}.png", shape, colors)
    for name, edge, core in (("demon_blade", (120, 24, 28), (236, 90, 80)), ("infernal_katana", (84, 8, 20), (255, 190, 70))):
        px = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
        for i in range(3, 14):
            x, y = i, 15 - i
            px[y][x], px[y][x - 1], px[y - 1][x] = core + (255,), edge + (255,), edge + (255,)
        for i in range(0, 3):
            px[15 - i][i] = (40, 24, 20, 255)
        for dx, dy in ((2, 11), (3, 12), (4, 13), (1, 10), (5, 14)):
            px[dy][dx] = (222, 172, 40, 255)
        png(textures / "item" / f"{name}.png", px)
    for name in ("demon_essence", "soul_shard", "demon_core", "oni_heart"):
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"necromancy:item/{name}"}})
    for name in ("demon_blade", "infernal_katana"):
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"necromancy:item/{name}"}})
    for name in list(FOLK) + list(CREATURES) + ["demon_general"]:
        write(ASSETS / "models" / "item" / f"{name}_spawn_egg.json", {"parent": "minecraft:item/template_spawn_egg"})
    base.speckled(textures / "block" / "demon_portal.png", [(255, 70, 40), (220, 20, 40), (150, 10, 60), (255, 150, 60)], 23, alpha=180)
    write(ASSETS / "models" / "block" / "demon_portal.json", {"render_type": "minecraft:translucent", "textures": {"all": "necromancy:block/demon_portal", "particle": "necromancy:block/demon_portal"},
          "elements": [{"from": [0, 0, 6], "to": [16, 16, 10], "faces": {d: {"texture": "#all"} for d in ("north", "south", "east", "west", "up", "down")}}]})
    write(ASSETS / "blockstates" / "demon_portal.json", {"variants": {"axis=x": {"model": "necromancy:block/demon_portal"},
                                                                       "axis=z": {"model": "necromancy:block/demon_portal", "y": 90}}})

    def box(low, high, texture):
        return {"from": low, "to": high, "faces": {d: {"texture": texture} for d in ("north", "south", "east", "west", "up", "down")}}
    write(ASSETS / "models" / "block" / "war_banner.json", {"parent": "minecraft:block/block", "textures": {
        "base": "minecraft:block/polished_blackstone", "cloth": "minecraft:block/red_wool", "gold": "minecraft:block/gold_block",
        "particle": "minecraft:block/red_wool"}, "elements": [box([3, 0, 3], [13, 3, 13], "#base"), box([7, 3, 7], [9, 16, 9], "#base"),
        box([2, 5, 6], [14, 15, 7], "#cloth"), box([1, 15, 6], [15, 16, 9], "#gold")]})
    write(ASSETS / "models" / "block" / "oni_shrine.json", {"parent": "minecraft:block/block", "textures": {
        "stone": "minecraft:block/chiseled_stone_bricks", "red": "minecraft:block/red_nether_bricks", "eye": "minecraft:block/shroomlight",
        "particle": "minecraft:block/stone_bricks"}, "elements": [box([2, 0, 2], [14, 4, 14], "#stone"), box([4, 4, 5], [12, 13, 11], "#red"),
        box([3, 13, 4], [13, 15, 12], "#stone"), box([5, 9, 11], [7, 11, 12], "#eye"), box([9, 9, 11], [11, 11, 12], "#eye")]})
    for name in ("war_banner", "oni_shrine"):
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"necromancy:block/{name}"}}})
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{name}"})
        write(DATA / "loot_table" / "blocks" / f"{name}.json", {"type": "minecraft:block", "pools": []})
    for tag in ("demon_essence", "soul_shard"):
        pass


def world():
    write(DATA / "dimension_type" / "demon_realm.json", {
        "ultrawarm": False, "natural": False, "coordinate_scale": 1.0, "has_skylight": True, "has_ceiling": False,
        "ambient_light": 0.1, "fixed_time": 13000, "monster_spawn_light_level": 0, "monster_spawn_block_light_limit": 0,
        "piglin_safe": True, "bed_works": False, "respawn_anchor_works": False, "has_raids": False, "logical_height": 384,
        "min_y": -64, "height": 384, "infiniburn": "#minecraft:infiniburn_overworld", "effects": "minecraft:overworld"})
    write(DATA / "dimension" / "demon_realm.json", {"type": "necromancy:demon_realm", "generator": {
        "type": "minecraft:noise", "settings": "necromancy:demon_realm",
        "biome_source": {"type": "minecraft:fixed", "biome": "necromancy:crimson_province"}}})
    land = base.terrain()
    land["default_block"] = {"Name": "minecraft:stone"}
    write(DATA / "worldgen" / "noise_settings" / "demon_realm.json", land)
    steps = [[] for _ in range(11)]
    steps[6] = ["minecraft:ore_dirt", "minecraft:ore_gravel", "minecraft:ore_coal_upper", "minecraft:ore_coal_lower",
                "minecraft:ore_iron_upper", "minecraft:ore_iron_middle", "minecraft:ore_iron_small", "minecraft:ore_gold", "minecraft:ore_redstone"]
    steps[9] = ["necromancy:demon_maple", "necromancy:basalt_spike", "necromancy:spider_lily"]
    write(DATA / "worldgen" / "biome" / "crimson_province.json", {
        "has_precipitation": False, "temperature": 1.2, "downfall": 0.0,
        "effects": {"sky_color": 0x5A141C, "fog_color": 0x3A1014, "water_color": 0x7A1E28, "water_fog_color": 0x2A080C,
                    "grass_color": 0x6E3A34, "foliage_color": 0x8A2A22,
                    "particle": {"options": {"type": "minecraft:crimson_spore"}, "probability": 0.006}},
        "spawners": {"monster": [base.spawn("demon_soldier", 40, 1, 2), base.spawn("demon_spirit", 25, 1, 2), base.spawn("demon_golem", 5, 1, 1)]},
        "creature_spawn_probability": 0.012, "spawn_costs": {}, "carvers": {}, "features": steps})
    tree = base.tree("minecraft:nether_wart_block", 5, 2)
    tree["config"]["trunk_provider"]["state"] = {"Name": "minecraft:stripped_dark_oak_log", "Properties": {"axis": "y"}}
    tree["config"]["foliage_provider"]["state"] = {"Name": "minecraft:nether_wart_block"}
    write(DATA / "worldgen" / "configured_feature" / "demon_maple.json", tree)
    air = {"type": "minecraft:matching_block_tag", "tag": "minecraft:air"}
    write(DATA / "worldgen" / "configured_feature" / "basalt_spike.json", {"type": "minecraft:block_column", "config": {
        "direction": "up", "allowed_placement": air, "prioritize_tip": True, "layers": [
            {"height": {"type": "minecraft:uniform", "min_inclusive": 2, "max_inclusive": 7}, "provider": base.simple_state("minecraft:blackstone")},
            {"height": 1, "provider": base.simple_state("minecraft:magma_block")}]}})
    write(DATA / "worldgen" / "configured_feature" / "spider_lily.json", {"type": "minecraft:simple_block",
          "config": {"to_place": base.simple_state("minecraft:red_tulip")}})
    dry = {"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:matching_blocks", "offset": [0, -1, 0],
                                                                    "blocks": "minecraft:grass_block"}}
    for name, count in (("demon_maple", 3), ("basalt_spike", 1), ("spider_lily", 8)):
        write(DATA / "worldgen" / "placed_feature" / f"{name}.json", base.spread(f"necromancy:{name}", count, dry))


def names():
    words = {
        "entity.necromancy.demon_general": "Demon General", "entity.necromancy.demon_general.level2": "Awakened Demon",
        "entity.necromancy.demon_general.level3": "Supreme Hell Emperor",
        "block.necromancy.war_banner": "War Banner", "block.necromancy.oni_shrine": "Oni Shrine", "block.necromancy.demon_portal": "Demon Portal",
        "block.necromancy.war_banner.needs": "The General ignores you. Bring the Oni Heart from the shrine in the wilds.",
        "biome.necromancy.crimson_province": "Crimson Province",
        "item.necromancy.demon_essence": "Demon Essence", "item.necromancy.soul_shard": "Soul Shard", "item.necromancy.demon_core": "Demon Core",
        "item.necromancy.oni_heart": "Oni Heart", "item.necromancy.demon_blade": "Demon Blade", "item.necromancy.infernal_katana": "Infernal Katana",
        "item.necromancy.demon_general_spawn_egg": "Demon General Spawn Egg",
        "map.necromancy.oni": "Map to the Oni Shrine", "map.necromancy.foundry": "Map to a Seam of Old Metal",
        "subtitles.necromancy.demon_general": "Demon General",
        "dialogue.necromancy.demon_general.level1": "Demon General: So you broke the winter. Draw your blade, then.",
        "dialogue.necromancy.demon_general.level2": "Demon General: You have earned my true face. Burn with it.",
        "dialogue.necromancy.demon_general.level3": "Demon General: No general now. I am the Emperor of this hell!",
        "dialogue.necromancy.demon_general.defeat": "Demon General: ...a clean cut. The banner is yours, warrior.",
        "dialogue.necromancy.masked_wanderer.come": "Masked Wanderer: You seek my heart? Strike me... if you can find my body.",
        "dialogue.necromancy.masked_wanderer.hidden": "Your blow passes through it. Draw it into the light of a soul lantern.",
        "jei.necromancy.war_banner": "Stands on the General's dais. Offer an Oni Heart to call him.",
        "jei.necromancy.oni_shrine": "In the wilds of the Demon Realm; the Shrine Keeper sells a map. Calls the Masked Wanderer.",
        "jei.necromancy.oni_heart": "Dropped by the Masked Wanderer. It can only be hurt near a soul lantern. Needed to challenge the Demon General.",
        "jei.necromancy.demon_essence": "Dropped by demons. The Samurai Merchant pays emeralds for it.",
        "jei.necromancy.soul_shard": "Dropped by demon spirits and soldiers. The Samurai Merchant pays emeralds for it.",
        "jei.necromancy.demon_core": "The heart of a Demon Golem. The Swordsmith pays well for it.",
        "jei.necromancy.demon_blade": "Dropped by demon soldiers or bought from the Swordsmith. Sets foes alight.",
        "jei.necromancy.infernal_katana": "The Demon General's own blade, from his third fall. Burns deeply and drinks a little life.",
        "jei.necromancy.demon_general_spawn_egg": "For building and testing.",
        "jei.necromancy.frost_armor": "Full set: holds off the Demon General's furnace heat and fire. Without it, or a Potion of Cinder Ward, "
                                       "you sear near him and his blows land far harder. Splash Sundering stops him healing."}
    for name, title in (FOLK | CREATURES).items():
        words[f"entity.necromancy.{name}"] = title
        words[f"item.necromancy.{name}_spawn_egg"] = f"{title} Spawn Egg"
    lines = {
        "samurai_merchant": ["Demons leave essence and shards behind. I pay well for both.", "My map leads to old metal under the earth.",
                             "The General answers no one without an Oni Heart.", "Cherry blossom, %s. Even here something flowers."],
        "samurai_swordsmith": ["Bring me the core of a golem and I will make you rich.", "His flames will not mind your iron. Frost crystal armour holds them.",
                               "A golem burns whoever strikes it. Keep your distance.", "A blade is patient. Be like it, %s."],
        "samurai_shrine_keeper": ["The Masked Wanderer has no body in the dark. Soul light gives it one.", "My map shows its shrine.",
                                  "The General mends himself with souls. Sundering breaks that.", "Cinder Ward, if your armour is not enough."],
        "samurai_archer_captain": ["Arrows pass through spirits as often as not. Keep swinging.", "When he draws the execution cut, run.",
                                   "His shadows strike along straight lines. Step aside.", "A soldier near death fights like three. Finish him."]}
    for who, said in lines.items():
        for number, line in enumerate(said):
            words[f"dialogue.necromancy.{who}.{number}"] = f"{FOLK[who]}: {line}"
    lang = ASSETS / "lang" / "en_us.json"
    have = json.loads(lang.read_text(encoding="utf-8"))
    have.update(words)
    write(lang, have)


if __name__ == "__main__":
    import_models()
    items_and_blocks()
    world()
    names()
    sounds()
    print("act II assets written")
