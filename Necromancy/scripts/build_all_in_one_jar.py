#!/usr/bin/env python3
"""
Builds a single all-in-one NeoForge 1.21.1 Jar-in-Jar modpack JAR combining:
- The createmodaddons outer shell + 37 nested mods from create_mod-1.0.0.jar
- The 13 additional pack mods from for friend/server/server-mods-client.zip
- The freshly-built necromancy-2.2.0.jar from boss_mod/build/libs/

Output: ready to upload/broken-seal-2.2.0.jar
"""

import io
import json
import os
import zipfile

ROOT = r"d:\minecraft-model\minecraft-model"
PACK_ZIP = os.path.join(ROOT, "for friend", "server", "server-mods-client.zip")
NECRO_JAR = os.path.join(ROOT, "boss_mod", "build", "libs", "necromancy-2.2.0.jar")
OUT_JAR = os.path.join(ROOT, "ready to upload", "broken-seal-2.2.0.jar")

# Additional pack mods from server-mods-client.zip (excluding create_mod, duplicate JEI, and older Necromancy)
EXTRA_PACK_MODS = [
    ("BetterEnd-21.0.47.jar", "com.abdur.bundle.betterend", "betterend", "21.0.47"),
    ("BetterNether-21.0.36.jar", "com.abdur.bundle.betternether", "betternether", "21.0.36"),
    ("JustEnoughResources-NeoForge-1.21.1-1.6.0.66.jar", "com.abdur.bundle.jeresources", "jeresources", "1.6.0.66"),
    ("Stellarity-3.1.0.jar", "com.abdur.bundle.stellarity", "stellarity", "3.1.0"),
    ("TerraBlender-neoforge-1.21.1-4.1.0.8.jar", "com.abdur.bundle.terrablender", "terrablender", "4.1.0.8"),
    ("aquamirae-neoforge-1.21.1-7.2.13.jar", "com.abdur.bundle.aquamirae", "aquamirae", "7.2.13"),
    ("bclib-21.0.37.jar", "com.abdur.bundle.bclib", "bclib", "21.0.37"),
    ("cultofazazelneoforge-1.1.4.12.jar", "com.abdur.bundle.netherman", "netherman", "1.1.4.12"),
    ("fragmentum-5.6.0+1.21.1-neoforge.jar", "com.abdur.bundle.fragmentum", "fragmentum", "5.6.0"),
    ("iris-neoforge-1.8.14-beta.1+mc1.21.1.jar", "com.abdur.bundle.iris", "iris", "1.8.14-beta.1+mc1.21.1"),
    ("more_orn_plants-neoforge-1.21.1-1.3.6-DongZhi.jar", "com.abdur.bundle.more_orn_plants", "more_orn_plants", "1.3.6-DongZhi"),
    ("worldweaver-21.0.38.jar", "com.abdur.bundle.wover", "wover", "21.0.38"),
    ("wunderlib-21.0.12.jar", "com.abdur.bundle.wunderlib", "wunderlib", "21.0.12"),
]

# Canonical identifier overrides so NeoForge Jar-in-Jar deduplicates against nested libs in other mods
CANONICAL_OVERRIDES = {
    "META-INF/jarjar/geckolib-neoforge-1.21.1-4.9.6.jar": (
        "software.bernie.geckolib",
        "geckolib-neoforge-1.21.1",
        "4.9.6",
        "[4.9.6,5)",
    ),
    "META-INF/jarjar/yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar": (
        "dev.isxander",
        "yet-another-config-lib",
        "3.8.2+1.21.1-neoforge",
        "[3.8.2+1.21.1-neoforge,)",
    ),
}

MODS_TOML = """modLoader = "javafml"
loaderVersion = "[4,)"
license = "All Rights Reserved"

[[mods]]
modId = "createmodaddons"
version = "2.2.0"
displayName = "Broken Seal"
authors = "Abdur, Abdullah Al Kafi (abdullahalkafi-dev)"
credits = "Co-created with Abdullah Al Kafi (https://github.com/abdullahalkafi-dev) - Boss 3D Models & Visual Design (50/50 credit). Includes bundled third-party mods by their respective authors."
description = '''Broken Seal - All-in-one NeoForge 1.21.1 server & client modpack JAR bundling Necromancy v2.2.0 (4 Acts, 4 Legendary Bosses, 62 mobs, 4 custom realms, Overworld flower limiter), GodTech: Ascension, Create & addons, BetterEnd, BetterNether, BCLib, WorldWeaver, WunderLib, Aquamirae, Fragmentum, Stellarity, Cult of Azazel, More Ornamental Plants, TerraBlender, Iris, Sodium, JEI, JER, and Xaero's Minimap.'''

[[mixins]]
config = "createmodaddons.mixins.json"

[[dependencies.createmodaddons]]
modId = "neoforge"
type = "required"
versionRange = "[21.1.238,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.createmodaddons]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1]"
ordering = "NONE"
side = "BOTH"
"""


def make_entry(group: str, artifact: str, version: str, ver_range: str, path: str) -> dict:
    return {
        "identifier": {"group": group, "artifact": artifact},
        "version": {"range": ver_range, "artifactVersion": version},
        "path": path,
        "isObfuscated": False,
    }


def main() -> None:
    if not os.path.isfile(PACK_ZIP):
        raise FileNotFoundError(f"Missing pack zip: {PACK_ZIP}")
    if not os.path.isfile(NECRO_JAR):
        raise FileNotFoundError(f"Missing Necromancy JAR: {NECRO_JAR}")

    os.makedirs(os.path.dirname(OUT_JAR), exist_ok=True)

    print(f"Reading base pack zip: {PACK_ZIP}")
    print(f"Reading latest Necromancy JAR: {NECRO_JAR}")

    with zipfile.ZipFile(PACK_ZIP, "r") as pack_zip:
        create_bytes = pack_zip.read("create_mod-1.0.0.jar")
        with zipfile.ZipFile(io.BytesIO(create_bytes), "r") as base_jar:
            base_meta = json.loads(base_jar.read("META-INF/jarjar/metadata.json").decode("utf-8-sig"))
            final_jars_meta = []

            with zipfile.ZipFile(OUT_JAR, "w", allowZip64=True) as out_zip:
                # 1. Copy outer shell files (non-jar, excluding metadata.json and neoforge.mods.toml)
                for info in base_jar.infolist():
                    name = info.filename
                    if name.endswith(".jar"):
                        continue
                    if name in ("META-INF/jarjar/metadata.json", "META-INF/neoforge.mods.toml"):
                        continue
                    data = base_jar.read(name)
                    out_info = zipfile.ZipInfo(name)
                    out_info.compress_type = zipfile.ZIP_STORED if name.endswith("/") else zipfile.ZIP_DEFLATED
                    out_zip.writestr(out_info, data)

                # 2. Write updated META-INF/neoforge.mods.toml
                out_zip.writestr("META-INF/neoforge.mods.toml", MODS_TOML.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)

                # 3. Copy the 37 nested JARs from create_mod-1.0.0.jar (with canonical overrides)
                seen_paths = set()
                for entry in base_meta["jars"]:
                    path = entry["path"]
                    if path in seen_paths:
                        raise ValueError(f"Duplicate path in base jar: {path}")
                    seen_paths.add(path)
                    if path in CANONICAL_OVERRIDES:
                        g, a, v, r = CANONICAL_OVERRIDES[path]
                        entry = make_entry(g, a, v, r, path)
                    final_jars_meta.append(entry)
                    raw = base_jar.read(path)
                    out_zip.writestr(path, raw, compress_type=zipfile.ZIP_STORED)

                # 4. Copy the 13 extra pack mods from server-mods-client.zip
                for filename, group, artifact, version in EXTRA_PACK_MODS:
                    path = f"META-INF/jarjar/{filename}"
                    if path in seen_paths:
                        raise ValueError(f"Duplicate nested jar path: {path}")
                    seen_paths.add(path)
                    raw = pack_zip.read(filename)
                    out_zip.writestr(path, raw, compress_type=zipfile.ZIP_STORED)
                    final_jars_meta.append(make_entry(group, artifact, version, f"[{version},)", path))

                # 5. Add latest freshly-built necromancy-2.2.0.jar
                necro_path = "META-INF/jarjar/necromancy-2.2.0.jar"
                if necro_path in seen_paths:
                    raise ValueError(f"Duplicate path for Necromancy: {necro_path}")
                seen_paths.add(necro_path)
                with open(NECRO_JAR, "rb") as nf:
                    necro_bytes = nf.read()
                out_zip.writestr(necro_path, necro_bytes, compress_type=zipfile.ZIP_STORED)
                final_jars_meta.append(
                    make_entry("com.abdur.necromancy", "necromancy", "2.2.0", "[2.2.0,)", necro_path)
                )

                # 6. Write final META-INF/jarjar/metadata.json
                meta_bytes = json.dumps({"jars": final_jars_meta}, indent=2).encode("utf-8")
                out_zip.writestr("META-INF/jarjar/metadata.json", meta_bytes, compress_type=zipfile.ZIP_DEFLATED)

    # 7. Integrity verification pass
    print(f"\nVerifying output JAR: {OUT_JAR}")
    with zipfile.ZipFile(OUT_JAR, "r") as check_zip:
        names = set(check_zip.namelist())
        meta = json.loads(check_zip.read("META-INF/jarjar/metadata.json").decode("utf-8"))
        jars = meta["jars"]
        seen_ga = set()
        print(f"{'#':>2}  {'Size MB':>7}  {'Group:Artifact':<55}  {'Version':<22}  Path")
        print("-" * 130)
        for idx, entry in enumerate(jars, 1):
            p = entry["path"]
            if p not in names:
                raise AssertionError(f"Missing nested jar in output: {p}")
            ga = f"{entry['identifier']['group']}:{entry['identifier']['artifact']}"
            if ga in seen_ga:
                raise AssertionError(f"Duplicate group:artifact in metadata.json: {ga}")
            seen_ga.add(ga)
            sz_mb = check_zip.getinfo(p).file_size / (1024 * 1024)
            ver = entry["version"]["artifactVersion"]
            print(f"{idx:2d}  {sz_mb:7.2f}  {ga:<55}  {ver:<22}  {p}")

        total_bytes = os.path.getsize(OUT_JAR)
        print("-" * 130)
        print(f"OK: {len(jars)} nested JARs verified, 0 duplicates, 0 missing paths.")
        print(f"Final JAR size: {total_bytes / (1024 * 1024):.2f} MB ({total_bytes:,} bytes)")
        print(f"Output: {OUT_JAR}")


if __name__ == "__main__":
    main()
