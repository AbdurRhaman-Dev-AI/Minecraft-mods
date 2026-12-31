import json
from pathlib import Path

VOICES = {
    "rift_stalker": "a lean six-limbed void hunter beast that slips through rifts: {}, dry rasping throat with a warped reversed echo",
    "void_jelly": "a large floating void jellyfish: {}, wet hollow bubbling tone with an eerie glassy hum",
    "shard_sentinel": "a heavy walking golem of purple crystal: {}, grinding stone and ringing crystal",
    "star_moth": "a gentle glowing giant moth: {}, soft fluttering wings with tiny chiming notes",
    "golden_leviathan": "a huge radiant golden sea-serpent dragon: {}, deep noble brassy roar with shimmering bells",
    "red_leviathan": "a huge crimson hellfire serpent dragon: {}, deep savage growling roar with burning crackle",
}
ACTS = {"idle": (1.8, "slow calm breathing call, quiet"), "attack": (1.2, "sharp aggressive strike cry"),
        "hurt": (0.7, "short pained cry"), "death": (2.0, "long falling death cry that fades")}
sounds = [{"id": f"{name}_{act}", "seconds": seconds,
           "text": "Fantasy game creature voice, clean studio recording, no music, no speech, " + voice.format(what)}
          for name, voice in VOICES.items() for act, (seconds, what) in ACTS.items()]
Path(__file__).with_name("prompts.json").write_text(json.dumps(
    {"model_id": "eleven_text_to_sound_v2", "prompt_influence": 0.5, "sounds": sounds}, indent=1), encoding="utf-8")
print(len(sounds), round(sum(s["seconds"] for s in sounds), 1))
