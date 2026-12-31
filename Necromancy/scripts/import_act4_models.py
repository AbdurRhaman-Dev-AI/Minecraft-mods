"""Copies the Act IV models from <project>/output into the mod's assets. Safe to run again at any time.

    python boss_mod/scripts/import_act4_models.py
"""
import json
import shutil
from pathlib import Path

HERE = Path(__file__).resolve()
ROOT = next(p for p in HERE.parents if (p / "output" / "act4").is_dir())
ASSETS = HERE.parents[1] / "src" / "main" / "resources" / "assets" / "necromancy"
MODELS = ["rift_stalker", "void_jelly", "shard_sentinel", "star_moth", "golden_leviathan", "red_leviathan",
          "void_navigator", "void_alchemist", "void_quarrier", "void_gardener"]
# Level of the fight to the colours it wears
TIERS = {"basic": "", "medium": "_storm", "hard": "_fury"}


def target(kind, name):
    folder = ASSETS / kind / "entity"
    folder.mkdir(parents=True, exist_ok=True)
    return folder / name


def main():
    for name in MODELS:
        source = ROOT / "output" / "act4" / name
        shutil.copy2(source / f"{name}.geo.json", target("geo", f"{name}.geo.json"))
        shutil.copy2(source / f"{name}.animation.json", target("animations", f"{name}.animation.json"))
        for texture in source.glob(f"{name}*.png"):
            shutil.copy2(texture, target("textures", texture.name))
    source = ROOT / "output" / "leviathan" / "void_leviathan"
    animations = json.loads((source / "void_leviathan.animation.json").read_text(encoding="utf-8"))
    for tier, colour in TIERS.items():
        own = f"void_leviathan_{tier}"
        shutil.copy2(source / "void_leviathan.geo.json", target("geo", f"{own}.geo.json"))
        shutil.copy2(source / f"void_leviathan{colour}.png", target("textures", f"{own}.png"))
        shutil.copy2(source / f"void_leviathan{colour}_glowmask.png", target("textures", f"{own}_glowmask.png"))
        renamed = dict(animations, animations={key.replace("animation.void_leviathan.", f"animation.{own}."): value
                                               for key, value in animations["animations"].items()})
        target("animations", f"{own}.animation.json").write_text(json.dumps(renamed), encoding="utf-8")
    print(f"imported {len(MODELS) + 3} models")


if __name__ == "__main__":
    main()
