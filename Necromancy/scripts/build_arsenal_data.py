"""python scripts/build_arsenal_data.py -> writes recipes, tags, names, particle sprites and effect icons of the Necro arsenal and the Inferno and Knight sets."""
import json, math, os, random, struct, zlib
ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
A, D, NS = f"{ROOT}/assets/necromancy", f"{ROOT}/data", "necromancy"
G = "godtechascension:"


def dump(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as fh:
        json.dump(data, fh, indent=2); fh.write("\n")


# ---- recipes -------------------------------------------------------------------------------------------------
KEY = {"B": NS + ":black_bone", "K": NS + ":necro_skull", "A": G + "titanium_alloy", "V": G + "void_shard", "S": G + "singularity_shard",
       "C": G + "god_crystal", "G": G + "god_core", "O": "minecraft:bone_block", "T": "minecraft:string", "H": "minecraft:tripwire_hook", "X": "#c:chests/wooden",
       "E": NS + ":inferno_ember_core", "M": "minecraft:magma_block", "Z": "minecraft:blaze_rod"}
RECIPES = {  # name: (rows, recipe book tab)
    "skull": (["OBO", "OCO"], "misc"),
    "sword": ([" A ", " A ", "BKB"], "equipment"),
    "hammer": (["ASA", "AKA", " B "], "equipment"),
    "spear": (["  A", " K ", "B  "], "equipment"),
    "horned_staff": (["A A", "SKS", " B "], "equipment"),
    "claw_trident": (["AAA", "VKV", " B "], "equipment"),
    "scythe": (["AAA", "SK ", "B  "], "equipment"),
    "pickaxe": (["AAA", " K ", " B "], "equipment"),
    "axe": (["AA ", "AK ", " B "], "equipment"),
    "shovel": ([" A ", " K ", " B "], "equipment"),
    "hoe": (["AA ", " K ", " B "], "equipment"),
    "fishing_rod": (["  A", " AT", "K T"], "equipment"),
    "bow": ([" AT", "K T", " AT"], "equipment"),
    "crossbow": (["AKA", "THT", " A "], "equipment"),
    "shield": (["AKA", "AVA", " A "], "equipment"),
    "helmet": (["AAA", "AKA"], "equipment"),
    "chestplate": (["A A", "AGA", "AKA"], "equipment"),
    "leggings": (["AAA", "AKA", "A A"], "equipment"),
    "boots": (["AKA", "A A"], "equipment"),
    "crate": (["AKA", "BXB", "AAA"], "misc"),
}
TITLES = {"necro_" + name: "Necro " + name.replace("_", " ").title() for name in RECIPES}
TITLES["necro_scythe"] = "Necro Bone Reaper"
ALL = {"necro_" + name: (rows, tab, {}, 1) for name, (rows, tab) in RECIPES.items()}

# Inferno: the Necro patterns with an Ember Core in the middle
ember = lambda name: ([row.replace("K", "E") for row in RECIPES[name][0]], RECIPES[name][1])
INFERNO = {
    "ember_core": (["MBM", "ZCZ"], "misc", "Ember Core"), "sword": (*ember("sword"), "Inferno Greatsword"), "cutlass": (["  A", " A ", "BE "], "equipment", "Inferno Cutlass"),
    "axe": (["AAA", "AEA", " B "], "equipment", "Inferno Battle Axe"), "trident": (*ember("claw_trident"), "Inferno Trident"), "staff": (*ember("horned_staff"), "Inferno Staff"),
    "chest": (["AEA", "XBX", "AAA"], "misc", "Inferno Chest"),
}
for name in ("hammer", "spear", "scythe", "pickaxe", "shovel", "hoe", "fishing_rod", "bow", "crossbow", "shield", "helmet", "chestplate", "leggings", "boots", "crate"):
    INFERNO[name] = (*ember(name), "Inferno " + name.replace("_", " ").title())
for name, (rows, tab, title) in INFERNO.items():
    ALL["inferno_" + name] = (rows, tab, {}, 1); TITLES["inferno_" + name] = title

# Knights: every colour has its own gem. X is the gem, Y a second one, F a feather or a membrane
GEM = {"shadow": "amethyst_shard", "crimson": "redstone_block", "frost": "blue_ice", "venom": "emerald", "royal": "gold_block", "seraph": "ghast_tear"}
KNIGHT = {"sword": [" A ", "XAX", " B "], "axe": ["AXA", "ABA", " B "], "shield": ["AXA", "ABA", " A "], "helmet": ["AXA", "A A"],
          "chestplate": ["A A", "AGA", "XAX"], "leggings": ["AXA", "A A", "A A"], "boots": ["X X", "A A"]}


def knight(theme, name, rows, title=None, second=None, feather="feather", count=1):
    key = {"X": "minecraft:" + GEM[theme], "Y": "minecraft:" + GEM[second or theme], "F": "minecraft:" + feather}
    ALL[f"{theme}_{name}"] = (rows, "equipment", key, count); TITLES[f"{theme}_{name}"] = title or f"{theme} {name}".replace("_", " ").title()


for theme in GEM:
    for name in ("shield", "helmet", "chestplate", "leggings", "boots") + (("sword",) if theme != "seraph" else ()) + (("axe",) if theme in ("shadow", "frost", "royal") else ()):
        knight(theme, name, KNIGHT[name])
knight("crimson", "axe", ["AXA", "ABA", "ABA"], "Crimson Twin Axe")
knight("shadow", "mace", ["AAA", "AXA", " B "])
knight("shadow", "scythe", ["AAA", "XBY", "B  "], second="venom")
knight("royal", "star", [" A ", "AXA", " A "], "Royal Throwing Star")
knight("seraph", "bow", [" AT", "XBT", " AT"])
knight("seraph", "arrow", ["V", "B", "F"], count=8)
WINGS = ["XAY", "FGF", " B "]
knight("shadow", "demon_wings", WINGS, "Demon Wings", "crimson", "phantom_membrane")
knight("frost", "wings", WINGS)
knight("venom", "griffin_wings", WINGS, "Griffin Wings", "royal")
knight("seraph", "wings", WINGS)

# The fire armour and the frost armour are made from the story's own ores: build_boss_assets.py writes their recipes
STORY_MADE = {f"{theme}_{piece}" for theme in ("inferno", "frost") for piece in ("helmet", "chestplate", "leggings", "boots")}
for name, (rows, tab, own, count) in ALL.items():
    if name in STORY_MADE:
        continue
    used = sorted(set("".join(rows)) - {" "}); key = {**KEY, **own}
    dump(f"{D}/{NS}/recipe/{name}.json", {
        "type": "minecraft:crafting_shaped", "category": tab, "pattern": rows,
        "key": {k: ({"tag": key[k][1:]} if key[k][0] == "#" else {"item": key[k]}) for k in used},
        "result": {"id": f"{NS}:{name}", "count": count}})
# Picking up a Black Bone unlocks everything in the recipe book
ids = [f"{NS}:{n}" for n in ALL]
dump(f"{D}/{NS}/advancement/recipes/necro_arsenal.json", {
    "parent": "minecraft:recipes/root", "rewards": {"recipes": ids}, "requirements": [["has_black_bone"]],
    "criteria": {"has_black_bone": {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": NS + ":black_bone"}]}}}})

# ---- tags (the scythe entries were in the mod before) ------------------------------------------------------------
SCYTHE = NS + ":necromancy_scythe"
def n(*kinds):
    """Every item of these kinds, in all sets."""
    return [f"{NS}:{name}" for name in ALL if name.split("_", 1)[1] in kinds]


BLADES = n("sword", "cutlass", "hammer", "mace", "spear", "horned_staff", "staff", "claw_trident", "trident", "scythe")
WINGED = n("wings", "demon_wings", "griffin_wings")
HELD = [SCYTHE] + n("bow", "crossbow", "fishing_rod", "shield", "star")
TAGS = {
    "swords": [SCYTHE] + BLADES, "pickaxes": n("pickaxe"), "axes": n("axe"), "shovels": n("shovel"), "hoes": n("hoe"),
    "head_armor": n("helmet"), "chest_armor": n("chestplate") + WINGED, "leg_armor": n("leggings"), "foot_armor": n("boots"), "arrows": n("arrow"),
    "enchantable/bow": n("bow"), "enchantable/crossbow": n("crossbow"), "enchantable/fishing": n("fishing_rod"),
    "enchantable/durability": HELD, "enchantable/vanishing": HELD,
}
for tag, values in TAGS.items():
    dump(f"{D}/minecraft/tags/item/{tag}.json", {"replace": False, "values": values})
for tag, values in {"tools/bow": n("bow"), "tools/crossbow": n("crossbow"), "tools/fishing_rod": n("fishing_rod"), "tools/shield": n("shield"),
                    "tools/melee_weapon": BLADES + n("axe"), "tools/mining_tool": n("pickaxe")}.items():
    dump(f"{D}/c/tags/item/{tag}.json", {"replace": False, "values": values})
dump(f"{D}/minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": n("crate", "chest")})
for block in n("crate", "chest"):
    dump(f"{D}/{NS}/loot_table/blocks/{block.split(':')[1]}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": block}],
         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

# ---- names ---------------------------------------------------------------------------------------------------
lang = json.load(open(f"{A}/lang/en_us.json", encoding="utf-8"))
for name, title in TITLES.items():
    lang[f"{'block' if name.endswith(('_crate', '_chest')) else 'item'}.{NS}.{name}"] = title
ABILITIES = {
    "grave_grip": ("Grave Grip", "Bone hands hold the target for 0.5 to 2 seconds."),
    "soul_drain": ("Soul Drain", "Steals 1 to 3 hearts and heals you."),
    "bone_burst": ("Bone Burst", "Bone spikes hurt every enemy near the target."),
    "rot_curse": ("Rot Curse", "The target withers and heals only half as well."),
    "grave_call": ("Grave Call", "A skeleton fights for you for 8 seconds."),
    "terror": ("Terror", "Mobs run away. Players get darkness and slowness."),
    "hellfire": ("Hellfire", "Sets the target and every enemy next to it on fire."),
    "void_pull": ("Void Pull", "Drags enemies together and weakens them."),
    "blood_rage": ("Blood Rage", "You hit harder and run faster for 6 seconds."),
    "deep_freeze": ("Deep Freeze", "Ice slows the target for 3 seconds and keeps hurting it."),
    "venom_cloud": ("Venom Cloud", "Poisons every enemy near the target. The undead take damage instead."),
    "royal_smite": ("Royal Smite", "Golden lightning strikes the target for 3 to 5 hearts."),
    "blessing": ("Blessing", "Heals 3 hearts, removes bad effects and adds a short shield."),
}
for k, (title, text) in ABILITIES.items():
    lang[f"ability.{NS}.{k}"] = title
    lang[f"ability.{NS}.{k}.desc"] = text
lang.update({
    f"entity.{NS}.grave_servant": "Grave Servant", f"entity.{NS}.thrown_star": "Royal Throwing Star",
    f"effect.{NS}.grave_grip": "Grave Grip", f"effect.{NS}.rot_curse": "Rot Curse", f"effect.{NS}.terror": "Terror", f"effect.{NS}.grave_haste": "Grave Haste",
    f"message.{NS}.souls": "Souls: %s / %s", f"message.{NS}.souls_full": "Souls full! Your next hit triggers an ability",
    f"tooltip.{NS}.hit": "Hits have a 25% chance to trigger a random soul ability",
    f"tooltip.{NS}.favours": "Favours: %s",
    f"tooltip.{NS}.souls": "Every 10 kills guarantee one",
    f"tooltip.{NS}.necro_pickaxe": "Sometimes mines 1.5 to 3 times faster for a few seconds",
    f"tooltip.{NS}.necro_shovel": "Sometimes digs 1.5 to 3 times faster for a few seconds",
    f"tooltip.{NS}.necro_axe": "Sometimes fells the whole tree (sneak to cut one log)",
    f"tooltip.{NS}.necro_hoe": "Sometimes doubles the harvest of ripe crops",
    f"tooltip.{NS}.necro_fishing_rod": "Sometimes brings up a second catch",
    f"tooltip.{NS}.necro_bow": "Sometimes shoots a soul arrow that follows its target",
    f"tooltip.{NS}.necro_crossbow": "Sometimes shoots a soul arrow that follows its target",
    f"tooltip.{NS}.necro_shield": "Blocking sometimes traps the attacker in Grave Grip",
    f"tooltip.{NS}.necro_skull": "The heart of every Necro item",
    f"tooltip.{NS}.armor": "Each piece gives a 2.5% chance to dodge a hit completely",
    f"tooltip.{NS}.armor_set": "Full set: the undead ignore you until you attack them",
    f"tooltip.{NS}.armor_wolf": "Full set: your Hell Wolves deal 50% more damage",
    f"tooltip.{NS}.armor_set_inferno": "Full set: fire and lava can't hurt you, and attackers sometimes burn",
    f"tooltip.{NS}.armor_set_shadow": "Full set: you see in the dark, and attackers are sometimes blinded",
    f"tooltip.{NS}.armor_set_crimson": "Full set: Strength below half health, and hits sometimes heal you",
    f"tooltip.{NS}.armor_set_frost": "Full set: you never freeze, take less damage, and sometimes slow attackers",
    f"tooltip.{NS}.armor_set_venom": "Full set: poison can't hurt you, you jump higher, and sometimes poison attackers",
    f"tooltip.{NS}.armor_set_royal": "Full set: Haste and Luck, and attackers sometimes become weak",
    f"tooltip.{NS}.armor_set_seraph": "Full set: you fall slowly (sneak to drop), heal below half health, and sometimes push attackers away",
    f"tooltip.{NS}.wings": "Jump in the air to glide. Worn instead of a chestplate",
    f"tooltip.{NS}.shadow_demon_wings": "Counts for the Shadow and the Crimson set",
    f"tooltip.{NS}.venom_griffin_wings": "Counts for the Venom and the Royal set",
    f"tooltip.{NS}.inferno_ember_core": "The heart of every Inferno item",
    f"tooltip.{NS}.inferno_chest": "Holds as much as a double chest",
    f"tooltip.{NS}.royal_star": "Right click to throw. The star stays in your hand",
    f"tooltip.{NS}.seraph_arrow": "Always follows its target, from any bow",
    f"jei.{NS}.black_bone": "Dropped by Wither Skeletons in the Nether (35% chance, more with Looting). Tames, heals and breeds Hell Wolves, and is needed for every Necro, Inferno and Knight item.",
    f"jei.{NS}.abilities": "A hit has a 25% chance to trigger one of six soul abilities. You never know which one, but every weapon has a favourite. After 10 kills the next hit always triggers one.",
})
SOUNDS = {
    "swing_light": "Weapon swings", "swing_heavy": "Heavy weapon swings", "hit": "Bone weapon hits", "grave_grip": "Bone hands grab",
    "soul_drain": "Soul is drained", "bone_burst": "Bone spikes burst", "rot_curse": "Rot spreads", "grave_call": "Servant rises", "terror": "Ghostly scream",
    "soul_collect": "Soul is collected", "bow_draw": "Bow is drawn", "bow_shoot": "Bow shoots", "crossbow_load": "Crossbow loads", "crossbow_shoot": "Crossbow shoots",
    "soul_arrow": "Soul arrow whispers", "shield_block": "Shield blocks", "armor_equip": "Armor rattles", "armor_dodge": "Hit fades into smoke", "wing_flap": "Wings flap",
    "tool_luck": "Grave luck rings", "rod_cast": "Fishing Rod is cast", "crate_open": "Crate opens", "crate_close": "Crate closes",
    "swing_fire": "Burning weapon swings", "hellfire": "Hellfire roars", "void_pull": "Void pulls", "blood_rage": "Heart pounds with rage", "deep_freeze": "Ice cracks",
    "venom_cloud": "Venom hisses", "royal_smite": "Golden lightning strikes", "blessing": "Blessing chimes", "star_throw": "Star whirs"}
VARIANTS = {"swing_light": 3, "swing_heavy": 2, "hit": 3, "swing_fire": 2}
sounds = {}
for k, text in SOUNDS.items():
    lang[f"subtitles.{NS}.{k}"] = text
    names = [f"{k}{i + 1}" for i in range(VARIANTS[k])] if k in VARIANTS else [k]
    sounds[k] = {"subtitle": f"subtitles.{NS}.{k}", "sounds": [f"{NS}:{x}" for x in names]}
dump(f"{A}/sounds.json", sounds)
dump(f"{A}/lang/en_us.json", lang)


# ---- small pictures --------------------------------------------------------------------------------------------
def save(path, w, h, px):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = b"".join(b"\0" + bytes(v for x in range(w) for v in px[y][x]) for y in range(h))
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">2I5B", w, h, 8, 6, 0, 0, 0)) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


CLEAR = (0, 0, 0, 0)
PAL = {".": CLEAR, "G": (57, 255, 20, 255), "L": (170, 255, 120, 255), "D": (18, 130, 20, 255), "W": (232, 230, 214, 255), "g": (170, 168, 152, 255), "K": (20, 22, 34, 255), "N": (44, 52, 82, 255)}


def grey(px):
    """The same picture without colour, so the game can tint it."""
    return [[(max(80, max(c[:3])),) * 3 + (c[3],) if c[3] else c for c in row] for row in px]


def art(path, rows, pal=PAL):
    w = max(map(len, rows))
    save(path, w, len(rows), [[pal[c] for c in r.ljust(w, ".")] for r in rows])


rnd = random.Random(7)
for f in range(8):  # soul smoke: a ragged puff that thins out
    r, hole = 2.6 + f * .62, f / 9
    px = [[CLEAR] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) + rnd.uniform(-.9, .9)
            if d < r and rnd.random() > hole * .8:
                px[y][x] = PAL["L"][:3] + (255,) if d < r * .35 and f < 5 else PAL["G"][:3] + (230,) if d < r * .7 else PAL["D"][:3] + (190,)
    save(f"{A}/textures/particle/soul_smoke_{f}.png", 16, 16, px)
    save(f"{A}/textures/particle/glow_smoke_{f}.png", 16, 16, grey(px))
for f, s in enumerate((5, 4, 3, 1)):  # soul spark: a four-pointed star that shrinks
    px = [[CLEAR] * 11 for _ in range(11)]
    for i in range(-s, s + 1):
        c = PAL["L"] if abs(i) < 2 else PAL["G"]
        px[5][5 + i] = px[5 + i][5] = c
    px[5][5] = (240, 255, 230, 255)
    save(f"{A}/textures/particle/soul_spark_{f}.png", 11, 11, px)
    save(f"{A}/textures/particle/glow_spark_{f}.png", 11, 11, grey(px))
GHOST = ["....GGGGGG....", "...GLLLLLLG...", "..GLLLLLLLLG..", "..GLLLLLLLLG..", "..GLKKLLKKLG..", "..GLKKLLKKLG..", "..GLLLKKLLLG..", "...GLLLLLLG...",
         "...GLKLKLLG...", "....GGGGGG....", "...G.GG.G.....", "....G..G.G....", ".....G..G.....", "......G......."]
GP = dict(PAL, L=(150, 255, 110, 215), G=(57, 255, 20, 170), K=(6, 40, 10, 235))
for f in range(2):
    art(f"{A}/textures/particle/soul_ghost_{f}.png", GHOST if f == 0 else GHOST[:10] + [r[::-1] for r in GHOST[10:]], GP)
    art(f"{A}/textures/particle/glow_ghost_{f}.png", GHOST if f == 0 else GHOST[:10] + [r[::-1] for r in GHOST[10:]], {k: (max(c[:3]),) * 3 + (c[3],) for k, c in GP.items()})
for name, count in (("soul_smoke", 8), ("soul_spark", 4), ("soul_ghost", 2), ("glow_smoke", 8), ("glow_spark", 4), ("glow_ghost", 2)):
    dump(f"{A}/particles/{name}.json", {"textures": [f"{NS}:{name}_{i}" for i in range(count)]})

ICONS = {
    "grave_grip": ["..................", "...W..W..W........", "...W..W..W..W.....", "...W..W..W..W.....", "...g..W..W..g.....", "...W..g..g..W.....", "...W..W..W..W..W..", "...WW.W..W.WW.WW..", "....WWWWWWWW.WW...",
                   "....WWWWWWWWWW....", ".....WWWWWWWW.....", "......gWWWWg......", ".......WWWW.......", "..G....gWWg....G..", ".GGG...WWWW...GGG.", "GGLGGGGgWWgGGGGLGG", "DGGGDDGGGGGGDDGGGD", ".DDD.DDDDDDDD.DDD."],
    "rot_curse": ["..................", ".....WWWWWWWW.....", "....WWWWWWWWWW....", "...WWWWWWWWWWWg...", "...WWWWWWWWWWWg...", "...WKKKWWWKKKWg...", "...WKGKWWWKGKWg...", "...WKKKWWWKKKWg...", "...WWWWWKWWWWWg...",
                  "....WWWKKKWWWg....", ".....WWWWWWWg.....", ".....WKWKWKWg.....", ".....WKWKWKWg.....", "...G..GWWWG...G...", "...GG.G.G.G..GG...", "....G.G...G..G....", "......D......D....", ".................."],
    "terror": ["..................", "......GGGGGG......", "....GGLLLLLLGG....", "...GLLLLLLLLLLG...", "...GLKKLLLLKKLG...", "..GLKKKKLLKKKKLG..", "..GLKKKKLLKKKKLG..", "..GLLKKLLLLKKLLG..", "..GLLLLLLLLLLLLG..",
               "..GLLLLKKKKLLLLG..", "..GLLLKKKKKKLLLG..", "..GLLLKKKKKKLLLG..", "..GLLLKKKKKKLLLG..", "..GLLLLKKKKLLLLG..", "..GLLLLLLLLLLLLG..", "..GLGLLGLLGLLGLG..", "..G..GG..G..GG.G..", ".................."],
    "grave_haste": ["..................", "....GGGGGGGG......", "...GLLLLLLLLGG....", "..GG.....WWLLLG...", ".........WWWLLG...", "........gWW.GLLG..", ".......gWW...GLG..", "......gWW....GLG..", ".....gWW.....GLG..",
                    "....gWW.......G...", "...gWW............", "..gWW.....G...G...", "..WW......GG..GG..", "..........GLG.GLG.", "..........GG..GG..", "..........G...G...", "..................", ".................."],
}
for k, rows in ICONS.items():
    art(f"{A}/textures/mob_effect/{k}.png", rows)
eyes = [[CLEAR] * 64 for _ in range(32)]  # glowing eyes on top of the vanilla skeleton texture
for x in (9, 10, 13, 14):
    eyes[12][x] = PAL["G"]
save(f"{A}/textures/entity/grave_servant_eyes.png", 64, 32, eyes)
print(len(ALL), "recipes,", len(TAGS), "tags,", len(sounds), "sounds,", len(lang), "texts")
