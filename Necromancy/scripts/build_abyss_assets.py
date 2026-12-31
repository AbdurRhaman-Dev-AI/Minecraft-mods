"""Assets for the road of Act IV: the rune mooring and the words of the temple, the ocean and the golden shield.

    python boss_mod/scripts/build_abyss_assets.py
Writes only into the mod folder this script stands in. Language keys are merged into en_us.json.
"""
import json
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ASSETS = MOD / "src" / "main" / "resources" / "assets" / "necromancy"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def mooring():
    write(ASSETS / "models" / "block" / "rune_mooring.json", {"parent": "minecraft:block/cube_bottom_top", "textures": {
        "side": "minecraft:block/crying_obsidian", "top": "minecraft:block/chiseled_polished_blackstone",
        "bottom": "minecraft:block/obsidian"}})
    write(ASSETS / "blockstates" / "rune_mooring.json", {"variants": {"": {"model": "necromancy:block/rune_mooring"}}})
    write(ASSETS / "models" / "item" / "rune_mooring.json", {"parent": "necromancy:block/rune_mooring"})


def names():
    words = {
        "block.necromancy.rune_mooring": "Rune Mooring",
        "block.necromancy.rune_mooring.key": "The runes stay dark without the Dragon's Seal Key.",
        "block.necromancy.rune_mooring.launch": "The runes wake. Row west, past the wreck.",
        "entity.necromancy.rune_skiff": "Rune Skiff",
        "title.necromancy.divine_shield": "Divine Shield",
        "dialogue.necromancy.abyss.shrine.0": "An echo from the first shrine: the tinkling snap of glacial glass.",
        "dialogue.necromancy.abyss.shrine.1": "An echo from the second shrine: the scrape of infernal steel.",
        "dialogue.necromancy.abyss.shrine.2": "An echo from the third shrine: the deep creak of weeping roots.",
        "dialogue.necromancy.abyss.shrine.3": "An echo from the last shrine, faintest of all: a lonely dragon's sigh.",
        "dialogue.necromancy.abyss.shrine.all": "Cold air breathes from the stair beneath the altar. The Abyssal Cavern waits below.",
        "dialogue.necromancy.abyss.ocean": "Beyond the cavern lies the Void Ocean. A rune skiff waits %s",
        "dialogue.necromancy.abyss.gift.1": "Golden Leviathan: You mourn her. Good. The dark cannot harvest a heart that still remembers what it broke.",
        "dialogue.necromancy.abyss.gift.2": "Golden Leviathan: Go forward. End what she died trying to hold shut.",
        "dialogue.necromancy.abyss.gift.3": "Golden Leviathan: And when the star turns black, let my light bear one final blow.",
        "dialogue.necromancy.abyss.shield": "Golden light erupts. The Divine Shield takes the blow. Strike now!",
    }
    lang = ASSETS / "lang" / "en_us.json"
    have = json.loads(lang.read_text(encoding="utf-8"))
    have.update(words)
    write(lang, have)


if __name__ == "__main__":
    mooring()
    names()
    print("abyss road assets written")
