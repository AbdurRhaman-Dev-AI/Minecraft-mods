"""Assets of the first act's story places: the shrine plaque and the story's lines. Safe to run again; language keys are
merged into the existing file.

    python boss_mod/scripts/build_frost_story_assets.py
"""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src" / "main" / "resources" / "assets" / "necromancy"

LANG = {
    "block.necromancy.frost_plaque": "Frost Shrine Plaque",
    "entity.necromancy.frost_cacel.luma": "Luma",
    "entity.necromancy.frost_pales.corrupted": "Void-corrupted Frost Pales",
    "frost.necromancy.to_lake": "Frost gathers to one side. The Frozen Lake lies %s",
    "frost.necromancy.lake": "The air snaps colder over the Frozen Lake. The Crystal Cave yawns on its northern rim.",
    "frost.necromancy.to_grove": "The Ice Deer looks off between the trees. The Mystic Grove lies %s",
    "frost.necromancy.cave": "Crystals chime in the dark. You are not alone in the Crystal Cave.",
    "frost.necromancy.grove": "A pack of Frost Pales has something cornered. Their leader bleeds violet-black.",
    "frost.necromancy.luma.cornered": "The pack is still circling her.",
    "frost.necromancy.luma.freed": "The grove falls quiet. The little Frost Cacel is hurt and shivering.",
    "frost.necromancy.luma.hurt": "She is too weak to stand. Offer a healing potion, a golden apple or a frost crystal.",
    "frost.necromancy.luma.already": "Luma already walks with you.",
    "frost.necromancy.luma.joined": "Luma presses her cool forehead into your palm. She is with you now. "
                                    "(Empty hand: stay or follow. Frost crystal: heal her.)",
    "frost.necromancy.to_shrine": "Luma's ears turn towards the Frost Shrine, %s",
    "frost.necromancy.luma.fell": "Luma's light slips away. Bring %s Frost Crystals to the Frost Shrine to call her back.",
    "frost.necromancy.luma.price": "The shrine stays dark. Calling Luma back takes %s Frost Crystals.",
    "frost.necromancy.luma.returned": "Pale light pours from the shrine, and Luma shakes the snow from her tails.",
    "frost.necromancy.plaque": "\"...When the outer sky began to rot, the Queen sealed every river, every leaf, every beating "
                               "heart beneath glass. Not to rule a tomb -- but to save her people from the dark.\"",
    "frost.necromancy.bridge.wake": "The bridge shudders. The castle doors freeze shut and the statues wake.",
    "frost.necromancy.bridge.queen": "A voice from the castle: \"I will keep this world untouched...\"",
    "frost.necromancy.bridge.wave": "Frost Golems, wave %s of %s",
    "frost.necromancy.bridge.open": "The last guardian crumbles. The frost-locked doors burst inward.",
}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def plaque():
    faces = ("down", "up", "north", "south", "east", "west")

    def box(low, high, texture):
        return {"from": low, "to": high, "faces": {f: {"texture": texture} for f in faces}}

    write(ASSETS / "models" / "block" / "frost_plaque.json", {
        "parent": "minecraft:block/block",
        "textures": {"stone": "minecraft:block/calcite", "runes": "minecraft:block/chiseled_quartz_block",
                     "particle": "minecraft:block/calcite"},
        "elements": [box([2, 0, 5], [14, 2, 11], "#stone"), box([3, 2, 6], [13, 14, 10], "#runes"),
                     box([2, 14, 5], [14, 15, 11], "#stone")]})
    write(ASSETS / "blockstates" / "frost_plaque.json", {"variants": {"": {"model": "necromancy:block/frost_plaque"}}})
    write(ASSETS / "models" / "item" / "frost_plaque.json", {"parent": "necromancy:block/frost_plaque"})


def names():
    listed = ASSETS / "lang" / "en_us.json"
    lang = json.loads(listed.read_text(encoding="utf-8"))
    lang.update(LANG)
    write(listed, lang)


if __name__ == "__main__":
    plaque()
    names()
    print("frost story assets written")
