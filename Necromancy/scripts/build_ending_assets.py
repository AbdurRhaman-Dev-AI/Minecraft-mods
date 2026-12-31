"""Epilogue assets: the relic pedestals, the Dragon Egg nest, the hatchling's skin, the lines and the Codex's last page.

    python scripts/build_ending_assets.py     (run from anywhere)
Writes only into the mod folder this script stands in. Lines already in the language file are left as they are.
"""
import json
import sys
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(MOD / "scripts"))
import build_boss_assets as base  # noqa: E402  (only its drawing and writing helpers are used)
from build_story_assets import CODEX  # noqa: E402

ASSETS = MOD / "src" / "main" / "resources" / "assets" / "necromancy"
write, png = base.write_json, base.png

WORDS = {
    "block.necromancy.relic_pedestal": "Relic Pedestal",
    "block.necromancy.dragon_nest": "Dragon Egg Nest",
    "entity.necromancy.guardian_hatchling": "Guardian Dragon Hatchling",
    "story.necromancy.core": "The Void Core is won, but the eclipse still hangs over home. Take all four relics to the Vault: "
                             "set them on the four pedestals and touch the Dragon Egg. (The Seal Key leads the way.)",
    "ending.necromancy.pedestal.waits": "This pedestal waits for: %s",
    "ending.necromancy.missing": "The Egg sleeps. Still missing from the pedestals: %s",
    "ending.necromancy.choice": "Four lights lean towards the Egg. Choose what becomes of the Void Core (click one):",
    "ending.necromancy.option.purify": "[ Purify the Core - the Reborn Protector ]",
    "ending.necromancy.option.purify.hover": "The canon ending. You will be asked once more.",
    "ending.necromancy.option.keep": "[ Keep the Core - Keeper of the Dimensions ]",
    "ending.necromancy.option.keep.hover": "The other ending. You will be asked once more.",
    "ending.necromancy.warning.purify": "The Core is unmade, the Egg hatches and the sky clears. "
                                        "This is chosen once for this whole world and cannot be undone.",
    "ending.necromancy.warning.keep": "You take the Core into yourself. The sky clears, but the Egg stays cold for ever. "
                                      "This is chosen once for this whole world and cannot be undone.",
    "ending.necromancy.confirm.purify": "[ Yes, purify the Core ]",
    "ending.necromancy.confirm.purify.hover": "There is no way back.",
    "ending.necromancy.confirm.keep": "[ Yes, keep the Core ]",
    "ending.necromancy.confirm.keep.hover": "There is no way back.",
    "ending.necromancy.expired": "The moment has passed. Touch the Egg again.",
    "ending.necromancy.title.purify": "The Reborn Protector",
    "ending.necromancy.title.keep": "Keeper of the Dimensions",
    "ending.necromancy.told.purify": "%s purified the Void Core. The eclipse breaks, and something small chirps in the Vault.",
    "ending.necromancy.told.keep": "\"I will carry the door.\" %s holds the Void Core now. The Egg stays silent and cold.",
    "ending.necromancy.done.purified": "The shell lies open. The Guardian has woken.",
    "ending.necromancy.done.kept": "The Egg is silent and cold.",
    "ending.necromancy.keeper": "%s, Keeper of the Dimensions",
}


def names():
    lang = ASSETS / "lang" / "en_us.json"
    have = json.loads(lang.read_text(encoding="utf-8"))
    last = len(CODEX) - 1
    for key, value in (WORDS | {f"codex.necromancy.{last}": CODEX[last]}).items():
        have.setdefault(key, value)
    write(lang, have)


def box(start, end, texture):
    return {"from": start, "to": end, "faces": {d: {"texture": texture}
                                                for d in ("north", "south", "east", "west", "up", "down")}}


def models():
    states = {}
    for relic, trim in (("crown", "minecraft:block/blue_ice"), ("katana", "minecraft:block/magma"),
                        ("heart", "minecraft:block/emerald_block"), ("core", "minecraft:block/amethyst_block")):
        write(ASSETS / "models" / "block" / f"relic_pedestal_{relic}.json", {
            "parent": "minecraft:block/block",
            "textures": {"stone": "minecraft:block/polished_deepslate", "carved": "minecraft:block/chiseled_deepslate",
                         "trim": trim, "particle": "minecraft:block/polished_deepslate"},
            "elements": [box([2, 0, 2], [14, 3, 14], "#stone"), box([4, 3, 4], [12, 11, 12], "#carved"),
                         box([2, 11, 2], [14, 13, 14], "#stone"), box([4, 13, 4], [12, 14, 12], "#trim")]})
        states[f"relic={relic}"] = {"model": f"necromancy:block/relic_pedestal_{relic}"}
    write(ASSETS / "blockstates" / "relic_pedestal.json", {"variants": states})
    write(ASSETS / "models" / "item" / "relic_pedestal.json", {"parent": "necromancy:block/relic_pedestal_core"})

    textures = {"nest": "minecraft:block/obsidian", "egg": "minecraft:block/dragon_egg",
                "glow": "minecraft:block/crying_obsidian", "gold": "minecraft:block/gold_block",
                "particle": "minecraft:block/obsidian"}
    rim = [box([1, 0, 1], [15, 2, 15], "#nest"), box([1, 2, 1], [15, 5, 3], "#nest"), box([1, 2, 13], [15, 5, 15], "#nest"),
           box([1, 2, 3], [3, 5, 13], "#nest"), box([13, 2, 3], [15, 5, 13], "#nest")]
    egg = [box([5, 2, 5], [11, 4, 11], "#egg"), box([4, 4, 4], [12, 9, 12], "#egg"),
           box([5, 9, 5], [11, 11, 11], "#egg"), box([6, 11, 6], [10, 12, 10], "#egg")]
    shell = [box([4, 2, 4], [12, 4, 12], "#gold"), box([4, 4, 4], [6, 8, 9], "#egg"), box([10, 4, 6], [12, 7, 12], "#egg"),
             box([6, 4, 10], [10, 6, 12], "#glow"), box([8, 4, 4], [12, 5, 6], "#glow")]
    for name, inside in (("dragon_nest", egg), ("dragon_nest_hatched", shell)):
        write(ASSETS / "models" / "block" / f"{name}.json",
              {"parent": "minecraft:block/block", "textures": textures, "elements": rim + inside})
    write(ASSETS / "blockstates" / "dragon_nest.json", {"variants": {
        "hatched=false": {"model": "necromancy:block/dragon_nest"},
        "hatched=true": {"model": "necromancy:block/dragon_nest_hatched"}}})
    write(ASSETS / "models" / "item" / "dragon_nest.json", {"parent": "necromancy:block/dragon_nest"})


def pictures():
    """The hatchling's 64 by 64 skin: dark violet scales, gold wing edges and belly; the eyes are a glow layer."""
    skin = [[(34 + base.noise(x, y, 11) % 18, 22, 54 + base.noise(x, y, 23) % 26, 255) for x in range(64)]
            for y in range(64)]
    gold = (222, 184, 92, 255)

    def fill(x0, y0, width, height, color):
        for y in range(y0, y0 + height):
            for x in range(x0, x0 + width):
                skin[y][x] = color

    # Body underside (box 6 x 6 x 9 at 0,0: the bottom face is at 15,0), horns, snout tip and wing edges
    fill(15, 0, 6, 9, (176, 140, 84, 255))
    fill(40, 16, 12, 4, gold)
    fill(0, 47, 20, 1, gold)
    png(ASSETS / "textures" / "entity" / "guardian_hatchling.png", skin)

    eyes = [[(0, 0, 0, 0)] * 64 for _ in range(64)]
    # The head's front face (6 x 5 x 5 box at 0,16) starts at 5,21
    for x in (5, 10):
        eyes[22][x] = (208, 120, 255, 255)
    png(ASSETS / "textures" / "entity" / "guardian_hatchling_eyes.png", eyes)


if __name__ == "__main__":
    names()
    models()
    pictures()
    print("ending assets written")
