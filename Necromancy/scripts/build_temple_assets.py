"""Assets of the temple road: the Sanctum's door and mural stone, and the lines of the road. Safe to run again;
language keys are merged into the existing file.

    python boss_mod/scripts/build_temple_assets.py
"""
import json
from pathlib import Path

ASSETS = Path(__file__).resolve().parents[1] / "src" / "main" / "resources" / "assets" / "necromancy"

D = "dialogue.necromancy."

LANG = {
    "block.necromancy.sanctum_door": "Sanctum Door",
    "block.necromancy.sanctum_door.locked": "A spiral lock shaped like folded wings. Only the Dragon's Seal Key fits it.",
    "block.necromancy.sanctum_mural": "Mural Stone",
    "entity.necromancy.crystal_shardling.void": "Void Shardling",
    D + "temple.arrival": "Warm limestone, open sky, and islands hung over the clouds. A soft golden chime rolls across the grass.",
    D + "temple.arrival.next": "Luma lifts her scorched flank towards it: the Sacred Garden lies %s",
    D + "temple.garden": "Blossom Stags step out from under the petals. The air grows lighter and old burns fade.",
    D + "temple.garden.next": "Past the ridge a mossy stair plunges under the roots. The Crystal Cavern lies %s",
    D + "temple.cavern": "Every step rings like a bell. One of the sapphire clusters blinks... and deeper in, the floor is "
                         "turning black.",
    D + "temple.cavern.next": "Climb the far stair to daylight. The Ancient Ruins lie %s",
    D + "temple.ruins": "Sandstone colonnades, hanging ivy, and not one bird calling. Watch the walls.",
    D + "temple.ruins.next": "Beyond the plaza the Forgotten Temple lies %s",
    D + "temple.temple": "Centuries of dust. Carved giants kneel beside a winged black shape, and three pale lanterns wake in "
                         "the dark. A round door waits at the far end.",
    D + "temple.sanctum": "The Hidden Sanctum is dry, untouched by vine or rot. The Codex floats free and its glyphs sweep "
                          "out to read the walls. (Touch the stone under each mural.)",
    D + "temple.sanctum.next": "The far door opens onto the sky. The Guardian's court lies %s -- and only a Heartward Charm, "
                               "made from the runes of the three shrines, will pierce its ward.",
    D + "mural.title": "The Codex of the Broken Seal reads the wall:",
    D + "mural.1": "\"Here stood the First Builders: architects of the Grand Archive in the Overworld... and makers of the "
                   "Ancient Guardian.\"",
    D + "mural.1.sight": "Stone masons raise familiar bookshelves beneath Overworld oaks: the Secret Library where this "
                         "journey began.",
    D + "mural.2": "\"Their hands carved a warrior of emerald and stone, to keep watch over the roots and keep the keystones "
                   "of nature whole.\"",
    D + "mural.2.sight": "The same hands that shelved the books are shaping the Guardian's face.",
    D + "mural.3": "\"When the sky thinned, the Builders forged the Pact with the Ender Dragon. She bore the Seal in her "
                   "living chest.\"",
    D + "mural.3.sight": "A black winged serpent coils beside the masked Builders, pooling breath and runic fire into a "
                         "cage around a bottomless maw.",
    D + "mural.4": "\"Should one ever fall -- should the Dragon's blood ever touch the stone -- the Leviathan wakes beneath "
                   "a black eclipse.\"",
    D + "mural.4.sight": "A sun swallowed by black shadow, and a segmented colossus rising from shattered stone. The dried "
                         "dragon blood is still on your strap.",
    D + "ancient_guardian.forgive1": "Ancient Guardian: You... did not come to finish the breaking. You came to mend what fell.",
    D + "ancient_guardian.forgive2": "Ancient Guardian: Then take what my makers entrusted to me. Forgive an old shield for "
                                     "growing blind in the dark.",
    D + "ancient_guardian.forgive3": "Ancient Guardian: The Leviathan waits behind the black sun. Do not falter.",
}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def blocks():
    door = {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/chiseled_deepslate"}}
    write(ASSETS / "models" / "block" / "sanctum_door.json", door)
    write(ASSETS / "blockstates" / "sanctum_door.json", {"variants": {"": {"model": "necromancy:block/sanctum_door"}}})
    mural = {"parent": "minecraft:block/cube_column",
             "textures": {"end": "minecraft:block/chiseled_quartz_block_top", "side": "minecraft:block/chiseled_quartz_block"}}
    write(ASSETS / "models" / "block" / "sanctum_mural.json", mural)
    write(ASSETS / "blockstates" / "sanctum_mural.json",
          {"variants": {f"panel={i}": {"model": "necromancy:block/sanctum_mural"} for i in range(4)}})


def names():
    listed = ASSETS / "lang" / "en_us.json"
    lang = json.loads(listed.read_text(encoding="utf-8"))
    lang.update(LANG)
    write(listed, lang)


if __name__ == "__main__":
    blocks()
    names()
    print("temple assets written")
