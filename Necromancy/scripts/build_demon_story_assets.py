"""Assets for the road of Act II: the war edict block and the words of the road.

    python boss_mod/scripts/build_demon_story_assets.py
Writes only into the mod folder this script stands in. Language keys are merged into en_us.json.
"""
import json
from pathlib import Path

MOD = Path(__file__).resolve().parents[1]
ASSETS = MOD / "src" / "main" / "resources" / "assets" / "necromancy"


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def block():
    side, face = "minecraft:block/obsidian", "minecraft:block/crying_obsidian"
    write(ASSETS / "models" / "block" / "war_edict.json", {"parent": "minecraft:block/cube", "textures": {
        "north": face, "south": face, "east": face, "west": face, "up": side, "down": side, "particle": side}})
    write(ASSETS / "blockstates" / "war_edict.json", {"variants": {"": {"model": "necromancy:block/war_edict"}}})


def names():
    words = {
        "block.necromancy.war_edict": "War Edict",
        "entity.necromancy.demon_golem.infernal_colossus": "Infernal Colossus",
        "entity.necromancy.demon_golem.flame_golem": "Flame Golem",
        "entity.necromancy.demon_golem.void_golem": "Void Golem",
        "dialogue.necromancy.war_edict.title": "The war edict of the Demon General",
        "dialogue.necromancy.war_edict.1": "Let the weak pray to vanishing sky. Three centuries past, I looked beyond the seam of stars and beheld the Void.",
        "dialogue.necromancy.war_edict.2": "It does not bargain. It does not forgive mercy. So I forged this realm into anvil and furnace.",
        "dialogue.necromancy.war_edict.3": "Let blood temper iron. Let every banner scream until nothing soft remains inside my walls.",
        "dialogue.necromancy.war_edict.4": "When the dark arrives to devour the worlds, only supreme strength survives.",
        "dialogue.necromancy.war_edict.after": "He saw the same monster you are hunting, and chose tyranny to survive it.",
        "dialogue.necromancy.demon_road.arrival": "Under the blood moon the road to the General's fortress begins in the Crimson Forest. Follow the lanterns.",
        "dialogue.necromancy.demon_road.crimson_forest": "The Crimson Forest. At its far bend yawns the Demon Cavern.",
        "dialogue.necromancy.demon_road.demon_cavern": "The Demon Cavern. Boots march in the red glare below.",
        "dialogue.necromancy.demon_road.soul_graveyard": "The Soul Bone Graveyard and the Soul Prison. The air has stopped moving.",
        "dialogue.necromancy.demon_road.sacred_shrine": "The Sacred Demon Shrine. An old edict is carved on the slab by the altar.",
        "dialogue.necromancy.demon_road.blood_bridge": "The Blood Bridge. Something heavy keeps it.",
        "dialogue.necromancy.demon_road.demon_tower": "The Demon Tower. Beyond its shadow squats the fortress.",
        "dialogue.necromancy.demon_road.next": "The way onward: %s",
    }
    signs = {
        "crimson_forest": ["Crimson Forest", "Follow the", "lanterns to the", "Demon Cavern"],
        "demon_cavern": ["Demon Cavern", "Soldiers march", "below. Go", "straight through"],
        "soul_graveyard": ["Soul Bone", "Graveyard", "and the", "Soul Prison"],
        "sacred_shrine": ["Sacred Demon", "Shrine", "Read the edict", "at the altar"],
        "blood_bridge": ["Blood Bridge", "Three colossi", "keep the", "crossing"],
        "demon_tower": ["Demon Tower", "Climb to see", "the fortress.", "Walk on"],
        "fortress": ["The fortress", "lies ahead.", "Bring the", "Oni Heart"],
    }
    for key, lines in signs.items():
        for number, line in enumerate(lines):
            words[f"sign.necromancy.{key}.{number}"] = line
    lang = ASSETS / "lang" / "en_us.json"
    have = json.loads(lang.read_text(encoding="utf-8"))
    have.update(words)
    write(lang, have)


if __name__ == "__main__":
    block()
    names()
    print("demon road assets written")
