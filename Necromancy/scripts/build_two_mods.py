#!/usr/bin/env python3
"""
Builds two clean, self-contained, mutually compatible NeoForge 1.21.1 JARs:

  1. ready to upload/create-mod-1.0.0.jar
     All Create mod stuff, Create dependencies, GodTech: Ascension, performance
     mods, Xaero's Minimap, Sodium, Iris, JEI, GeckoLib, and YACL (38 nested JARs).

  2. ready to upload/broken-seal-2.2.0.jar
     Necromancy / Broken Seal v2.2.0 as the outer mod directly (modId="necromancy",
     displayName="Broken Seal"), bundling its 15 dependencies via Jar-in-Jar:
     GeckoLib, GodTech: Ascension (newer build), JEI, JER, BetterEnd, BetterNether,
     BCLib, WorldWeaver, WunderLib, Stellarity, Cult of Azazel, Aquamirae,
     Fragmentum, More Ornamental Plants, and TerraBlender.

Shared libraries (geckolib, godtechascension, jei, yet-another-config-lib) use
identical canonical group:artifact coordinates in both JARs so each works
standalone AND deduplicates cleanly when both JARs are installed together.
"""

import io
import json
import os
import zipfile

ROOT = r"d:\minecraft-model\minecraft-model"
PACK_ZIP = os.path.join(ROOT, "for friend", "server", "server-mods-client.zip")
NECRO_JAR = os.path.join(ROOT, "boss_mod", "build", "libs", "necromancy-2.2.0.jar")
OUT_CREATE = os.path.join(ROOT, "ready to upload", "create-mod-1.0.0.jar")
OUT_BROKEN_SEAL = os.path.join(ROOT, "ready to upload", "broken-seal-2.2.0.jar")

# Canonical coordinates shared identically across both JARs for clean JiJ deduplication
CANONICAL_OVERRIDES = {
    "META-INF/jarjar/geckolib-neoforge-1.21.1-4.9.6.jar": (
        "software.bernie.geckolib",
        "geckolib-neoforge-1.21.1",
        "4.9.6",
        "[4.9.6,5)",
    ),
    "META-INF/jarjar/godtechascension-3.0.0.jar": (
        "com.abdur.godtechascension",
        "godtechascension",
        "3.0.0",
        "[3.0.0,)",
    ),
    "META-INF/jarjar/jei-1.21.1-neoforge-19.70.0.469.jar": (
        "mezz.jei",
        "jei-1.21.1-neoforge",
        "19.70.0.469",
        "[19.70.0.469,)",
    ),
    "META-INF/jarjar/yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar": (
        "dev.isxander",
        "yet-another-config-lib",
        "3.8.2+1.21.1-neoforge",
        "[3.8.2+1.21.1-neoforge,)",
    ),
}

CREATE_EXTRA = [
    ("iris-neoforge-1.8.14-beta.1+mc1.21.1.jar", "com.abdur.bundle.iris", "iris", "1.8.14-beta.1+mc1.21.1"),
]

CREATE_MODS_TOML = """modLoader = "javafml"
loaderVersion = "[4,)"
license = "All Rights Reserved"

[[mods]]
modId = "createmodaddons"
version = "1.0.0"
displayName = "Create Mod"
authors = "Abdur"
description = '''Self-contained NeoForge 1.21.1 Create mod bundle combining Create, Create addons, Aeronautics, Sable, GodTech: Ascension, BridgingMod, Xaero's Minimap, JEI, Iris, Sodium, ImmediatelyFast, EntityCulling, FerriteCore, GeckoLib, and YACL.'''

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

# Broken Seal extra deps from server-mods-client.zip (geckolib, godtech, jei come from base create_mod jar for newest builds)
BROKEN_SEAL_FROM_PACK_ZIP = [
    ("JustEnoughResources-NeoForge-1.21.1-1.6.0.66.jar", "com.abdur.bundle.jeresources", "jeresources", "1.6.0.66"),
    ("BetterEnd-21.0.47.jar", "com.abdur.bundle.betterend", "betterend", "21.0.47"),
    ("BetterNether-21.0.36.jar", "com.abdur.bundle.betternether", "betternether", "21.0.36"),
    ("bclib-21.0.37.jar", "com.abdur.bundle.bclib", "bclib", "21.0.37"),
    ("worldweaver-21.0.38.jar", "com.abdur.bundle.wover", "wover", "21.0.38"),
    ("wunderlib-21.0.12.jar", "com.abdur.bundle.wunderlib", "wunderlib", "21.0.12"),
    ("Stellarity-3.1.0.jar", "com.abdur.bundle.stellarity", "stellarity", "3.1.0"),
    ("cultofazazelneoforge-1.1.4.12.jar", "com.abdur.bundle.netherman", "netherman", "1.1.4.12"),
    ("aquamirae-neoforge-1.21.1-7.2.13.jar", "com.abdur.bundle.aquamirae", "aquamirae", "7.2.13"),
    ("fragmentum-5.6.0+1.21.1-neoforge.jar", "com.abdur.bundle.fragmentum", "fragmentum", "5.6.0"),
    ("more_orn_plants-neoforge-1.21.1-1.3.6-DongZhi.jar", "com.abdur.bundle.more_orn_plants", "more_orn_plants", "1.3.6-DongZhi"),
    ("TerraBlender-neoforge-1.21.1-4.1.0.8.jar", "com.abdur.bundle.terrablender", "terrablender", "4.1.0.8"),
]

SHARED_FOR_BROKEN_SEAL = [
    "META-INF/jarjar/geckolib-neoforge-1.21.1-4.9.6.jar",
    "META-INF/jarjar/godtechascension-3.0.0.jar",
    "META-INF/jarjar/jei-1.21.1-neoforge-19.70.0.469.jar",
]


def make_entry(group: str, artifact: str, version: str, ver_range: str, path: str) -> dict:
    return {
        "identifier": {"group": group, "artifact": artifact},
        "version": {"range": ver_range, "artifactVersion": version},
        "path": path,
        "isObfuscated": False,
    }


def verify_jar(jar_path: str, expected_count: int) -> None:
    print(f"\n=== VERIFYING {os.path.basename(jar_path)} ===")
    with zipfile.ZipFile(jar_path, "r") as z:
        names = z.namelist()
        if len(names) != len(set(names)):
            dups = [n for n in names if names.count(n) > 1]
            raise AssertionError(f"Duplicate ZIP entries in {jar_path}: {sorted(set(dups))[:10]}")
        name_set = set(names)
        meta = json.loads(z.read("META-INF/jarjar/metadata.json").decode("utf-8"))
        jars = meta["jars"]
        if len(jars) != expected_count:
            raise AssertionError(f"Expected {expected_count} nested jars in {jar_path}, found {len(jars)}")
        seen_ga = set()
        for idx, entry in enumerate(jars, 1):
            p = entry["path"]
            if p not in name_set:
                raise AssertionError(f"Missing nested jar path {p} in {jar_path}")
            ga = f"{entry['identifier']['group']}:{entry['identifier']['artifact']}"
            if ga in seen_ga:
                raise AssertionError(f"Duplicate group:artifact {ga} in {jar_path}")
            seen_ga.add(ga)
            sz_mb = z.getinfo(p).file_size / (1024 * 1024)
            print(f"  {idx:2d}. {sz_mb:6.2f} MB  {ga:<58} {entry['version']['artifactVersion']}")
    total_mb = os.path.getsize(jar_path) / (1024 * 1024)
    print(f"OK: {expected_count} nested JARs verified, 0 duplicates, 0 missing paths. Total: {total_mb:.2f} MB")


def main() -> None:
    if not os.path.isfile(PACK_ZIP):
        raise FileNotFoundError(f"Missing pack zip: {PACK_ZIP}")
    if not os.path.isfile(NECRO_JAR):
        raise FileNotFoundError(f"Missing Necromancy JAR: {NECRO_JAR}")
    os.makedirs(os.path.dirname(OUT_CREATE), exist_ok=True)

    with zipfile.ZipFile(PACK_ZIP, "r") as pack_zip:
        create_bytes = pack_zip.read("create_mod-1.0.0.jar")
        with zipfile.ZipFile(io.BytesIO(create_bytes), "r") as base_create:
            base_meta = json.loads(base_create.read("META-INF/jarjar/metadata.json").decode("utf-8-sig"))

            # ------------------------------------------------------------------
            # 1. Build create-mod-1.0.0.jar (38 nested JARs)
            # ------------------------------------------------------------------
            create_jars_meta = []
            with zipfile.ZipFile(OUT_CREATE, "w", allowZip64=True) as out_c:
                for info in base_create.infolist():
                    name = info.filename
                    if name.endswith(".jar") or name in ("META-INF/jarjar/metadata.json", "META-INF/neoforge.mods.toml"):
                        continue
                    data = base_create.read(name)
                    zi = zipfile.ZipInfo(name)
                    zi.compress_type = zipfile.ZIP_STORED if name.endswith("/") else zipfile.ZIP_DEFLATED
                    out_c.writestr(zi, data)

                out_c.writestr("META-INF/neoforge.mods.toml", CREATE_MODS_TOML.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)

                for entry in base_meta["jars"]:
                    path = entry["path"]
                    if path in CANONICAL_OVERRIDES:
                        g, a, v, r = CANONICAL_OVERRIDES[path]
                        entry = make_entry(g, a, v, r, path)
                    create_jars_meta.append(entry)
                    out_c.writestr(path, base_create.read(path), compress_type=zipfile.ZIP_STORED)

                for filename, group, artifact, version in CREATE_EXTRA:
                    path = f"META-INF/jarjar/{filename}"
                    out_c.writestr(path, pack_zip.read(filename), compress_type=zipfile.ZIP_STORED)
                    create_jars_meta.append(make_entry(group, artifact, version, f"[{version},)", path))

                out_c.writestr(
                    "META-INF/jarjar/metadata.json",
                    json.dumps({"jars": create_jars_meta}, indent=2).encode("utf-8"),
                    compress_type=zipfile.ZIP_DEFLATED,
                )

            # ------------------------------------------------------------------
            # 2. Build broken-seal-2.2.0.jar (Necromancy directly + 15 nested JARs)
            # ------------------------------------------------------------------
            bs_jars_meta = []
            with zipfile.ZipFile(NECRO_JAR, "r") as necro_in, zipfile.ZipFile(OUT_BROKEN_SEAL, "w", allowZip64=True) as out_b:
                # Copy all outer Necromancy files, skipping old META-INF/jarjar/* entries
                for info in necro_in.infolist():
                    name = info.filename
                    if name.startswith("META-INF/jarjar/"):
                        continue
                    data = necro_in.read(name)
                    zi = zipfile.ZipInfo(name)
                    zi.compress_type = zipfile.ZIP_STORED if name.endswith("/") else zipfile.ZIP_DEFLATED
                    out_b.writestr(zi, data)

                out_b.writestr(zipfile.ZipInfo("META-INF/jarjar/"), b"")

                # Add shared canonical JARs (taking newest godtechascension from create_mod-1.0.0.jar!)
                for path in SHARED_FOR_BROKEN_SEAL:
                    g, a, v, r = CANONICAL_OVERRIDES[path]
                    out_b.writestr(path, base_create.read(path), compress_type=zipfile.ZIP_STORED)
                    bs_jars_meta.append(make_entry(g, a, v, r, path))

                # Add the 12 Broken Seal worldgen/adventure/utility dependencies
                for filename, group, artifact, version in BROKEN_SEAL_FROM_PACK_ZIP:
                    path = f"META-INF/jarjar/{filename}"
                    out_b.writestr(path, pack_zip.read(filename), compress_type=zipfile.ZIP_STORED)
                    bs_jars_meta.append(make_entry(group, artifact, version, f"[{version},)", path))

                out_b.writestr(
                    "META-INF/jarjar/metadata.json",
                    json.dumps({"jars": bs_jars_meta}, indent=2).encode("utf-8"),
                    compress_type=zipfile.ZIP_DEFLATED,
                )

    verify_jar(OUT_CREATE, len(base_meta["jars"]) + len(CREATE_EXTRA))
    verify_jar(OUT_BROKEN_SEAL, len(SHARED_FOR_BROKEN_SEAL) + len(BROKEN_SEAL_FROM_PACK_ZIP))


if __name__ == "__main__":
    main()
