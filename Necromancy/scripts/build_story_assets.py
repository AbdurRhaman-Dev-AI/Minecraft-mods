"""Prologue assets: the Vault of the Seal's door and chest, the Codex, the five lore books and the corruption lines.

    python scripts/build_story_assets.py     (run from anywhere)
Writes only into the mod folder this script stands in. Lines already in the language file are left as they are.
"""
import json
import re
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(MOD / "scripts"))
import build_boss_assets as base  # noqa: E402  (only its drawing and writing helpers are used)

MAIN = MOD / "src" / "main" / "resources"
ASSETS = MAIN / "assets" / "necromancy"
JAVA = MOD / "src" / "main" / "java" / "com" / "abdur" / "necromancy" / "story"
write, png = base.write_json, base.png

# One entry is one page of the book. A page holds about 14 lines of 19 letters: keep each one short.
CODEX = [
    "§lThe Codex of the\nBroken Seal§r\n\nRecord of the\nForgotten Kingdom.\nSeal Directive IV.\n\nDo not mistake the\njailer for the\nprisoner.",
    "The Ender Dragon was\nnever evil. It was\nthe Outer Seal.\nWhile it lived, four\nrealms stayed bolted\naway from waking\nsoil: Frost, Flame,\nRoot and Void.",
    "You struck down the\nWarden. The cage is\nopen, and the\nOverworld will rot\nin stages as each\nrift is left to\nleak.\n\nWalk the road below\nand close them.",
    "§lOrder of Rebinding§r\n\nI. Frost Queen\nII. Demon General\nIII. Ancient\nGuardian\nIV. Void Leviathan\n\nEach way opens only\nto one who carries\nthe prize before it.",
    "§lThe frames§r\n\n2 wide, 3 tall\ninside. Corners do\nnot matter. Build it\nin the Overworld,\nstand by it and use\nthe Seal Key on a\nblock so that it\nfaces the inside.",
    "§lIn a realm§r\n\nUse the Key in the\nopen air: it points\nto the boss.\n\nSneak and use it: it\npoints to a village.\n\nThe Key is never\nused up.",
    "§lThe three shapes§r\n\nEach sovereign rises\nthree times. The\nthird calls the\nfirst two back again\nand again. Only the\nfall of the third\nends it.",
    "§lI. The Frost Gate§r\n\nSides: packed ice\nBelow: amethyst\nblocks\nAbove: glass\n\nYou need only the\nSeal Key.",
    "§lI. Make ready§r\n\nMine Ember Ore with\nan iron pickaxe,\nbelow height 56.\nSmelt Raw Ember into\ningots. Craft the\nInferno armour: it\nholds off her cold.",
    "§lI. Potions§r\n\nWarmth: Awkward\nPotion + Raw Ember.\n\nSundering: Awkward\nPotion + Amethyst\nShard. Gunpowder to\nthrow it. It stops\nher healing.",
    "§lI. The Queen§r\n\nAn Ancient Ember\nPlate makes the\nchestplate: from\ndeep ore, rarely, or\nthe shade in the\nFrozen Crypt.\n\nTouch her throne.",
    "§lII. The Demon Gate§r\n\nSides: red nether\nbricks\nBelow: magma blocks\nAbove: shroomlight\n\nCarry the Eternal\nFrost Crown.",
    "§lII. Make ready§r\n\nFrost Crystals make\nthe Frost armour\nagainst his furnace\nheat, or buy a\nPotion of Cinder\nWard. Splash\nSundering stops him\nhealing.",
    "§lII. The General§r\n\nA map leads to the\nOni Shrine. The\nMasked Wanderer can\nonly be hurt by a\nsoul lantern. Take\nits Oni Heart to\nthe War Banner.",
    "§lIII. The Root Gate§r\n\nSides: mossy stone\nbricks\nBelow: moss blocks\nAbove: gold blocks\n\nCarry the Infernal\nKatana.",
    "§lIII. Make ready§r\n\nWin a rune at the\nVerdant, Sun and\nDusk shrines: touch\nthe Trial Stone,\nbeat its keepers,\ntouch it again.\nVillagers sell the\nmaps.",
    "§lIII. The Guardian§r\n\nCraft, in rows:\n. Verdant .\nSun Amber Dusk\n. Amber .\ninto the Heartward\nCharm and carry it.\n\nRootbane: Awkward +\nAncient Amber.",
    "§lIV. The Void Gate§r\n\nSides: crying\nobsidian\nBelow: end stone\nbricks\nAbove: purpur\npillar\n\nCarry the Heart of\nNature.",
    "§lIV. Three arenas§r\n\nUnder the ground,\nthe Red Leviathan:\nBlood Essence.\nIn the sky, at the\nSerpent Altar, the\nGolden: Golden\nEssence. Last, the\nAltar of the Void.",
    "§lIV. Make ready§r\n\nStillness: Awkward +\nRed Scale.\n\nGolden Charm: four\nGolden Scales round\na Leviathan Shard.\n\nBring potions of\nSlow Falling.",
    "§lThe Reforged Seal§r\n\nWith the Void Core,\ngo home to the\nVault. Lay Crown,\nKatana, Heart and\nCore on the four\npedestals. Then\ntouch the Egg and\nchoose. It is\nchosen only once.",
]

LORE = {
    "warden": [
        "§lThe Warden's Pact§r\n\nWe did not lock the\nEnder Dragon in\nstone out of fear of\nher fire. We asked\nher to swallow the\nkey.",
        "So long as her wings\nswept the obsidian\npillars, the Void's\nhinge remained cold\nand unrusted.",
        "Whoever strikes her\ndown does not free\nthe End.\n\nThey open the first\ndoor.",
    ],
    "echo": [
        "§lOn the Perpetual\nEcho§r\n\nNothing stolen by\nthe abyss dies\ncleanly. Every ruler\ncrowned by a Rift\nfights through three\nshapes.",
        "Fell the first and\nthe second arrives.\nFell the second and\nthe third awakens.",
        "Worse still, the\nthird uses its Void\nAnchor to raise BOTH\nthe others beside\nit, again and again.\nOnly shattering the\nthird silences all\nthree.",
    ],
    "lament": [
        "§lLament of the Ice\nSovereign§r\n\nThe Frost Queen did\nnot invade the\npeaks; winter simply\nobeyed her grief.",
        "When the outer sky\nbegan to rot, she\nsealed every river,\nleaf and beating\nheart beneath glass.",
        "Not to rule a tomb,\nbut to keep her\npeople untouched by\nthe dark.\n\nDo not hate the ice.\nThaw the anchor\nhiding underneath.",
    ],
    "edict": [
        "§lThe Crimson\nWar-Edict§r\n\nLet the weak pray to\nvanishing sky. Three\ncenturies past, the\nDemon General looked\nbeyond the seam of\nstars.",
        "He beheld the Void.\nIt does not bargain.\nIt does not forgive\nmercy.",
        "So he forged his\nrealm into anvil and\nfurnace, raising\nbanners until\nnothing soft\nremained inside his\nwalls: only supreme\nstrength survives.",
    ],
    "testament": [
        "§lThe Architect's\nTestament§r\n\nWe raised both the\nGrand Archive\nbeneath Overworld\noaks and the Ancient\nGuardian who keeps\nwatch over our\nroots.",
        "When the Forgotten\nProtector wakes\nalone beneath ruined\nblossom halls, he\nmay mistake the\nDragon's blood upon\nyour steel for\ntreason.",
        "Bring clarity to his\nemerald core, for\nthe green world\nremembers kindness\nlonger than stone.",
    ],
}

WORDS = {
    "block.necromancy.vault_door": "Vault Door",
    "block.necromancy.vault_door.locked": "Four carved rings and a single keyhole. It wants the Seal Key.",
    "block.necromancy.sealed_chest": "Sealed Chest",
    "block.necromancy.sealed_chest.locked": "Violet chains hold it shut. They answer only to the Seal Key.",
    "block.necromancy.sealed_chest.opened": "The chains peel open. The Codex is yours.",
    "block.necromancy.sealed_chest.empty": "You already carry the Codex.",
    "item.necromancy.codex_of_the_broken_seal": "Codex of the Broken Seal",
    "item.necromancy.codex_of_the_broken_seal.tooltip": "The road through the four realms. Use to read.",
    "compass.necromancy.vault": "The key pulls %s",
    "compass.necromancy.vault.here": "The key hums. The Vault is close by.",
    "story.necromancy.vault.calls": "The Seal Key grows warm. In the Overworld, use it to follow where it pulls.",
    "story.necromancy.stage.1": "Frost creeps over the green land. A dry whisper: \"The cage is open.\" (Overworld corruption: stage 1)",
    "story.necromancy.stage.2": "The winter throne is empty, and a red dusk settles. Iron drums, far away. (Overworld corruption: stage 2)",
    "story.necromancy.stage.3": "The ground shudders. Something green and violet stirs under the ruins. (Overworld corruption: stage 3)",
    "story.necromancy.stage.4": "The sky feels heavy and the earth light, as if the dark were pulling. (Overworld corruption: stage 4)",
    "story.necromancy.restored": "The void is quiet. The Overworld breathes again.",
    "story.necromancy.whisper.1.0": "A whisper at your ear: \"The cage is open.\"",
    "story.necromancy.whisper.1.1": "Your breath clouds, though the grass is green. Your steps grow stiff.",
    "story.necromancy.whisper.1.2": "Violet static snaps in the shade. The cold bites at your legs.",
    "story.necromancy.whisper.2.0": "Drums beat somewhere beyond the hills. You feel suddenly hungry.",
    "story.necromancy.whisper.2.1": "Crimson ash settles on your hands.",
    "story.necromancy.whisper.2.2": "A voice like a forge: \"Only the strong remain.\"",
    "story.necromancy.whisper.3.0": "The earth trembles and you lose your footing.",
    "story.necromancy.whisper.3.1": "Roots grind against stone somewhere below.",
    "story.necromancy.whisper.3.2": "A slow heartbeat rises through the soil.",
    "story.necromancy.whisper.4.0": "For a moment the sun goes black.",
    "story.necromancy.whisper.4.1": "Dust drifts upward instead of down. Your sight swims.",
    "story.necromancy.whisper.4.2": "Something vast turns its eye on the world.",
}


def pages():
    books = {"codex.necromancy": CODEX} | {f"lore.necromancy.{name}": text for name, text in LORE.items()}
    words = {f"{key}.{number}": page for key, text in books.items() for number, page in enumerate(text)}
    # The page counts written in Books.java must be the ones written here
    code = (JAVA / "Books.java").read_text(encoding="utf-8")
    codex = int(re.search(r"CODEX_PAGES = (\d+)", code).group(1))
    lore = {name: int(count) for name, count in re.findall(r'new Lore\("(\w+)", "[^"]*", (\d+)\)', code)}
    if codex != len(CODEX) or lore != {name: len(text) for name, text in LORE.items()}:
        raise SystemExit("page counts in Books.java do not match this script")
    return words


def names():
    lang = ASSETS / "lang" / "en_us.json"
    have = json.loads(lang.read_text(encoding="utf-8"))
    for key, value in (WORDS | pages()).items():
        have.setdefault(key, value)
    write(lang, have)


def pictures():
    textures = ASSETS / "textures"

    def stone(x, y):
        shade = 58 + base.noise(x, y, 41) % 16
        return (shade, shade, shade + 6, 255)

    # The door: carved deepslate with four interlocking rings and a keyhole between them
    door = [[stone(x, y) for x in range(16)] for y in range(16)]
    for cx, cy in ((4.5, 4.5), (10.5, 4.5), (4.5, 10.5), (10.5, 10.5)):
        for y in range(16):
            for x in range(16):
                if 2.6 <= ((x - cx) ** 2 + (y - cy) ** 2) ** .5 < 3.6:
                    door[y][x] = (138, 126, 164, 255)
    for x, y in ((7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (7, 8), (8, 8), (7, 9), (8, 9), (7, 10), (8, 10)):
        door[y][x] = (222, 184, 92, 255) if y == 6 else (14, 10, 20, 255)
    png(textures / "block" / "vault_door.png", door)
    # The chest: dark iron-bound wood crossed by violet chains
    for name, lock in (("sealed_chest_side", True), ("sealed_chest_top", False)):
        px = [[(46 + base.noise(x, y // 4, 7) % 14, 32, 30, 255) for x in range(16)] for y in range(16)]
        for i in range(16):
            for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
                px[y][x] = (84, 82, 92, 255)
            for x, y in ((i, i), (i, 15 - i)):
                px[y][x] = (176, 96, 232, 255) if i % 3 else (108, 52, 156, 255)
        if lock:
            for x in range(6, 10):
                for y in range(6, 10):
                    px[y][x] = (222, 184, 92, 255)
            px[7][7] = px[8][7] = (20, 14, 24, 255)
        png(textures / "block" / f"{name}.png", px)
    # The Codex: a dark leather tome with iron corners and a violet ring
    book = [[(0, 0, 0, 0)] * 16 for _ in range(16)]
    for y in range(1, 15):
        for x in range(2, 14):
            book[y][x] = (64, 34, 58, 255) if x > 3 else (38, 20, 36, 255)
        book[y][13] = (214, 204, 176, 255) if 1 < y < 14 else (38, 20, 36, 255)
    for x, y in ((4, 2), (5, 2), (4, 3), (12, 2), (11, 2), (12, 3), (4, 13), (5, 13), (4, 12), (12, 13), (11, 13), (12, 12)):
        book[y][x] = (156, 158, 172, 255)
    for y in range(16):
        for x in range(16):
            if 2.2 <= ((x - 8) ** 2 + (y - 7.5) ** 2) ** .5 < 3.2:
                book[y][x] = (184, 112, 240, 255)
    book[7][8] = book[8][8] = (232, 252, 255, 255)
    png(textures / "item" / "codex_of_the_broken_seal.png", book)


def models():
    write(ASSETS / "models" / "item" / "codex_of_the_broken_seal.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": "necromancy:item/codex_of_the_broken_seal"}})
    write(ASSETS / "models" / "block" / "vault_door.json",
          {"parent": "minecraft:block/cube_all", "textures": {"all": "necromancy:block/vault_door"}})

    def face(texture):
        return {"texture": texture}
    sides = {d: face("#side") for d in ("north", "south", "east", "west")}
    write(ASSETS / "models" / "block" / "sealed_chest.json", {"parent": "minecraft:block/block", "textures": {
        "side": "necromancy:block/sealed_chest_side", "top": "necromancy:block/sealed_chest_top",
        "particle": "necromancy:block/sealed_chest_side"}, "elements": [{"from": [1, 0, 1], "to": [15, 14, 15],
        "faces": sides | {"up": face("#top"), "down": face("#top")}}]})
    for name in ("vault_door", "sealed_chest"):
        write(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"necromancy:block/{name}"}}})
        write(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"necromancy:block/{name}"})


if __name__ == "__main__":
    names()
    pictures()
    models()
    print("story assets written")
