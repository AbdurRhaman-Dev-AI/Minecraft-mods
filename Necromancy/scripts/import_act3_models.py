"""Copies the Act III models from <project>/output into the mod's assets. Safe to run again at any time.

    python boss_mod/scripts/import_act3_models.py
"""
import shutil
from pathlib import Path

HERE = Path(__file__).resolve()
ROOT = next(p for p in HERE.parents if (p / "output").is_dir())
ASSETS = HERE.parents[1] / "src" / "main" / "resources" / "assets" / "necromancy"
MODELS = {"ancient_guardian_tiers": ["ancient_guardian_basic", "ancient_guardian_medium", "ancient_guardian_hard"],
          "moss_sentinel": ["moss_sentinel"], "ancestral_spirit": ["ancestral_spirit"], "thorn_stalker": ["thorn_stalker"],
          "crystal_shardling": ["crystal_shardling"], "blossom_stag": ["blossom_stag"],
          "ancient_people": ["temple_priestess", "temple_scholar", "temple_gardener", "temple_mason"]}


def newest(group, file_name):
    found = [f for f in (ROOT / "output" / group).rglob(file_name) if "preview" not in f.parts]
    if not found:
        raise SystemExit(f"no {file_name} under output/{group}")
    return max(found, key=lambda f: f.stat().st_mtime)


def copy(source, kind):
    folder = ASSETS / kind / "entity"
    folder.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source, folder / source.name)


def main():
    count = 0
    for group, names in MODELS.items():
        for name in names:
            geo = newest(group, f"{name}.geo.json")
            copy(geo, "geo")
            copy(geo.parent / f"{name}.animation.json", "animations")
            for texture in geo.parent.glob(f"{name}*.png"):
                copy(texture, "textures")
            count += 1
    print(f"imported {count} models")


if __name__ == "__main__":
    main()
