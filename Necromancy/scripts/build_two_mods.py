#!/usr/bin/env python3
"""
Builds two clean, self-contained, mutually compatible NeoForge 1.21.1 JARs:

  1. ready to upload/create-mod-1.0.0.jar
     All Create mod stuff, Create dependencies, GodTech: Ascension, performance
     mods, Xaero's Minimap, Sodium, Iris, JEI, GeckoLib, and YACL (38 nested JARs).

  2. ready to upload/broken-seal-2.2.0.jar
     Necromancy / Broken Seal v2.2.0 as the outer mod directly (modId="necromancy",
     displayName="Broken Seal"), bundling 24 nested JARs (12 shared canonical JARs
     including GeckoLib, GodTech, JEI, Sodium, FerriteCore, EntityCulling, and
     ImmediatelyFast + 12 Broken Seal worldgen/adventure dependencies).

Shared libraries (geckolib, godtechascension, jei, yet-another-config-lib) use
identical canonical group:artifact coordinates in both JARs so each works
standalone AND deduplicates cleanly when both JARs are installed together.
"""

import hashlib
import io
import json
import os
import re
import zipfile
from PIL import Image

ROOT = r"d:\minecraft-model\minecraft-model"
PACK_ZIP = os.path.join(ROOT, "for friend", "server", "server-mods-client.zip")
NECRO_JAR = os.path.join(ROOT, "boss_mod", "build", "libs", "necromancy-2.2.0.jar")
OUT_CREATE = os.path.join(ROOT, "ready to upload", "create-mod-1.0.0.jar")
OUT_BROKEN_SEAL = os.path.join(ROOT, "ready to upload", "broken-seal-2.2.0.jar")

GODTECH_JAR_PATH = "META-INF/jarjar/godtechascension-3.0.0.jar"
GODTECH_JAR_CANDIDATES = [
    r"D:\minecraft-model\gravity mod\GodTechAscension\build\libs\godtechascension-3.0.0.jar",
    r"D:\minecraft-model\gravity mod\exports\godtechascension-3.0.0.jar",
]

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
    "META-INF/jarjar/entityculling-neoforge-1.12.2-mc1.21.1.jar": (
        "com.abdur.bundle.entityculling",
        "entityculling-neoforge-1.12.2-mc1.21.1",
        "1.12.2",
        "[1.12.2,)",
    ),
    "META-INF/jarjar/ferritecore-7.0.3-neoforge.jar": (
        "com.abdur.bundle.ferritecore",
        "ferritecore-7.0.3-neoforge",
        "7.0.3",
        "[7.0.3,)",
    ),
    "META-INF/jarjar/ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar": (
        "com.abdur.bundle.immediatelyfast",
        "ImmediatelyFast-NeoForge-1.6.15_1.21.1",
        "1.6.15+1.21.1",
        "[1.6.15+1.21.1,)",
    ),
    "META-INF/jarjar/net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar": (
        "net.caffeinemc",
        "neoforge",
        "0.8.13+mc1.21.1",
        "[0.8.13+mc1.21.1,)",
    ),
    "META-INF/jarjar/sodium-service-0.8.13_mc1.21.1.jar": (
        "net.caffeinemc",
        "sodium-service",
        "0.8.13+mc1.21.1",
        "[0.8.13+mc1.21.1,)",
    ),
    "META-INF/jarjar/fabric-api-base-0.4.42+d1308ded19.jar": (
        "org.sinytra.forgified-fabric-api",
        "fabric-api-base",
        "0.4.42+d1308ded19",
        "[0.4.42+d1308ded19,)",
    ),
    "META-INF/jarjar/fabric-block-view-api-v2-1.0.10+9afaaf8c19.jar": (
        "org.sinytra.forgified-fabric-api",
        "fabric-block-view-api-v2",
        "1.0.10+9afaaf8c19",
        "[1.0.10+9afaaf8c19,)",
    ),
    "META-INF/jarjar/fabric-renderer-api-v1-3.4.1+9125b6dc19.jar": (
        "org.sinytra.forgified-fabric-api",
        "fabric-renderer-api-v1",
        "3.4.1+9125b6dc19",
        "[3.4.1+9125b6dc19,)",
    ),
    "META-INF/jarjar/fabric-rendering-data-attachment-v1-0.3.48+73761d2e19.jar": (
        "org.sinytra.forgified-fabric-api",
        "fabric-rendering-data-attachment-v1",
        "0.3.48+73761d2e19",
        "[0.3.48+73761d2e19,)",
    ),
}

CREATE_EXTRA = [
    ("iris-neoforge-1.8.14-beta.1+mc1.21.1.jar", "com.abdur.bundle.iris", "iris", "1.8.14-beta.1+mc1.21.1"),
]

CREATE_LOGO_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "create_mod_logo.png")
CREATE_MODS_TOML = """modLoader = "javafml"
loaderVersion = "[4,)"
license = "All Rights Reserved"

[[mods]]
modId = "createmodaddons"
version = "1.0.0"
displayName = "Create Mod"
logoFile = "logo.png"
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
    "META-INF/jarjar/ferritecore-7.0.3-neoforge.jar",
    "META-INF/jarjar/entityculling-neoforge-1.12.2-mc1.21.1.jar",
    "META-INF/jarjar/ImmediatelyFast-NeoForge-1.6.15+1.21.1.jar",
    "META-INF/jarjar/net.caffeinemc.sodium-neoforge-0.8.13+mc1.21.1-mod.jar",
    "META-INF/jarjar/sodium-service-0.8.13_mc1.21.1.jar",
    "META-INF/jarjar/fabric-api-base-0.4.42+d1308ded19.jar",
    "META-INF/jarjar/fabric-block-view-api-v2-1.0.10+9afaaf8c19.jar",
    "META-INF/jarjar/fabric-renderer-api-v1-3.4.1+9125b6dc19.jar",
    "META-INF/jarjar/fabric-rendering-data-attachment-v1-0.3.48+73761d2e19.jar",
]


def _rewrite_jar(data: bytes, transform) -> bytes:
    """Rebuilds an unsigned JAR in memory using transform(name, bytes) -> bytes | None."""
    out_buf = io.BytesIO()
    with zipfile.ZipFile(io.BytesIO(data), "r") as zin, zipfile.ZipFile(out_buf, "w", allowZip64=True) as zout:
        for info in zin.infolist():
            raw = zin.read(info.filename)
            new_raw = transform(info.filename, raw)
            if new_raw is None:
                continue
            zi = zipfile.ZipInfo(info.filename)
            zi.date_time = info.date_time
            zi.compress_type = zipfile.ZIP_STORED if info.filename.endswith(("/", ".jar")) else zipfile.ZIP_DEFLATED
            zout.writestr(zi, new_raw)
    return out_buf.getvalue()


def _snap_angle(angle: float) -> float:
    valid = (-45.0, -22.5, 0.0, 22.5, 45.0)
    if angle in valid:
        return angle
    if abs(angle) >= 90.0:
        return 0.0
    return min(valid, key=lambda v: abs(v - angle))


def _downscale_png(raw: bytes, max_dim: int) -> bytes:
    """Downscales a PNG proportionally if its largest side exceeds max_dim."""
    with Image.open(io.BytesIO(raw)) as im:
        w, h = im.size
        if max(w, h) <= max_dim:
            return raw
        scale = max_dim / float(max(w, h))
        new_size = (max(1, int(round(w * scale))), max(1, int(round(h * scale))))
        resized = im.resize(new_size, Image.Resampling.LANCZOS)
        buf = io.BytesIO()
        resized.save(buf, format="PNG", optimize=True)
        return buf.getvalue()


def patch_godtech_jar(data: bytes) -> bytes:
    """Downscales oversized standalone 3D weapon textures in GodTechAscension."""
    targets = {
        "assets/godtechascension/textures/item/empire_axe_3d.png": 512,
        "assets/godtechascension/textures/item/empire_axe_3d_emissive.png": 512,
        "assets/godtechascension/textures/item/delta_axe_3d.png": 512,
        "assets/godtechascension/textures/item/delta_axe_3d_emissive.png": 512,
    }
    resized = 0
    def tx(name, raw):
        nonlocal resized
        if name in targets:
            out = _downscale_png(raw, targets[name])
            if out is not raw:
                resized += 1
            return out
        return raw
    result = _rewrite_jar(data, tx)
    print(f"  [patch] godtechascension-3.0.0.jar: downscaled {resized} oversized 3D weapon PNGs to <=512px")
    return result


def patch_nested_jar(filename: str, data: bytes) -> bytes:
    """Applies clean in-memory fixes for known third-party errors (never touches source ZIP)."""
    if filename == "Stellarity-3.1.0.jar":
        removed = 0
        resized = 0
        sky_re = re.compile(r"^assets/stellarity/sky/dark/[0-5]\.png$")
        def tx(name, raw):
            nonlocal removed, resized
            if name in ("assets/minecraft/shaders/core/rendertype_text.vsh",
                        "assets/minecraft/shaders/core/rendertype_text.json"):
                removed += 1
                return None
            if name == "data/stellarity/loot_table/void_fishing/drops/warped_marsh.json":
                obj = json.loads(raw.decode("utf-8-sig"))
                for pool in obj.get("pools", []):
                    pool["entries"] = [e for e in pool.get("entries", []) if e.get("name") != "minecraft:firefly_bush"]
                return json.dumps(obj, indent=2).encode("utf-8")
            if sky_re.match(name):
                out = _downscale_png(raw, 512)
                if out is not raw:
                    resized += 1
                return out
            if name == "pack.png":
                out = _downscale_png(raw, 256)
                if out is not raw:
                    resized += 1
                return out
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: removed {removed} conflicting rendertype_text shaders + fixed warped_marsh.json + downscaled {resized} oversized PNGs")
        return out

    if filename == "more_orn_plants-neoforge-1.21.1-1.3.6-DongZhi.jar":
        count = 0
        def tx(name, raw):
            nonlocal count
            if name.startswith("data/more_orn_plants/recipe/") and name.endswith(".json"):
                txt = raw.decode("utf-8-sig")
                if '"farmersdelight:' in txt:
                    obj = json.loads(txt)
                    obj.setdefault("neoforge:conditions", [{"type": "neoforge:mod_loaded", "modid": "farmersdelight"}])
                    count += 1
                    return json.dumps(obj, indent=2).encode("utf-8")
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: added farmersdelight mod_loaded condition to {count} recipes")
        return out

    if filename == "tracks-neoforge-1.21.1-1.0.1.jar":
        def tx(name, raw):
            if name.endswith(".json") and name.startswith("data/tracks/loot_table/blocks/"):
                txt = raw.decode("utf-8-sig").replace('"Tracks:', '"tracks:')
                return txt.encode("utf-8")
            if name in (
                "data/minecraft/tags/block/mineable/axe.json",
                "data/minecraft/tags/block/mineable/pickaxe.json",
                "data/create/tags/block/safe_nbt.json",
            ):
                obj = json.loads(raw.decode("utf-8-sig").replace('"Tracks:', '"tracks:'))
                new_vals = []
                for v in obj.get("values", []):
                    if isinstance(v, str) and v.startswith("tracks:"):
                        new_vals.append({"id": v, "required": False})
                    else:
                        new_vals.append(v)
                obj["values"] = new_vals
                return json.dumps(obj, indent=2).encode("utf-8")
            if name == "assets/trackwork/models/block/wheels.json":
                obj = json.loads(raw.decode("utf-8-sig"))
                for el in obj.get("elements", []):
                    rot = el.get("rotation")
                    if rot and "axis" not in rot:
                        el["rotation"] = {"angle": 0, "axis": "x", "origin": rot.get("origin", [8, 8, 8])}
                return json.dumps(obj, indent=2).encode("utf-8")
            if name in (
                "assets/tracks/models/block/track_link.json",
                "assets/tracks/models/block/track_link_down.json",
                "assets/trackwork/models/block/track_link.json",
                "assets/trackwork/models/block/wrapped_link.json",
            ):
                obj = json.loads(raw.decode("utf-8-sig"))
                if obj.get("parent") == "create:block/belt":
                    obj["parent"] = "minecraft:block/block"
                return json.dumps(obj, indent=2).encode("utf-8")
            return raw
        print(f"  [patch] {filename}: fixed Tracks: namespace, wheels.json rotations, track_link parents")
        return _rewrite_jar(data, tx)

    if filename == "tfmg-1.2.2.jar":
        def tx(name, raw):
            if name == "assets/tfmg/models/block/large_transformer/meow.json":
                obj = json.loads(raw.decode("utf-8-sig"))
                for el in obj.get("elements", []):
                    rot = el.get("rotation")
                    if rot and "angle" in rot:
                        rot["angle"] = _snap_angle(float(rot["angle"]))
                return json.dumps(obj, indent=2).encode("utf-8")
            if name == "assets/tfmg/models/block/electric_diode/block.json":
                obj = json.loads(raw.decode("utf-8-sig"))
                if obj.get("parent") == "block_block":
                    obj["parent"] = "minecraft:block/block"
                return json.dumps(obj, indent=2).encode("utf-8")
            return raw
        print(f"  [patch] {filename}: fixed meow.json angle & electric_diode parent")
        return _rewrite_jar(data, tx)

    if filename == "create_the_air_wars-5.00.jar":
        resized = 0
        biez_re = re.compile(r"^assets/create_the_air_wars/textures/biez_nazvaniia.*\.png$")
        mts_particle_re = re.compile(r"^assets/create_the_air_wars/textures/particle/mts.*\.png$")
        def tx(name, raw):
            nonlocal resized
            if name == "assets/create_the_air_wars/models/entity/fab_1500.json":
                obj = json.loads(raw.decode("utf-8-sig"))
                for el in obj.get("elements", []):
                    rot = el.get("rotation")
                    if rot and "angle" in rot:
                        rot["angle"] = _snap_angle(float(rot["angle"]))
                return json.dumps(obj, indent=2).encode("utf-8")
            if name == "logo.png" or biez_re.match(name):
                out = _downscale_png(raw, 512)
                if out is not raw:
                    resized += 1
                return out
            if mts_particle_re.match(name):
                out = _downscale_png(raw, 64)
                if out is not raw:
                    resized += 1
                return out
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: snapped fab_1500.json rotations to valid 1.21.1 angles + downscaled {resized} oversized PNGs")
        return out

    if filename == "create_submarine-3.4.8.jar":
        resized = 0
        def tx(name, raw):
            nonlocal resized
            if name in ("high_seas_logo_1.png", "logo.png"):
                out = _downscale_png(raw, 512)
                if out is not raw:
                    resized += 1
                return out
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: downscaled {resized} oversized logo PNGs to <=512px")
        return out

    if filename == "createnuclear-2.0.1-neoforge.jar":
        resized = 0
        def tx(name, raw):
            nonlocal resized
            if name == "assets/createnuclear/textures/particle/nuclear_mushroom_cloud.png":
                out = _downscale_png(raw, 128)
                if out is not raw:
                    resized += 1
                return out
            if name == "assets/createnuclear/textures/misc/irradiated_vision/irradiated_vision.png":
                out = _downscale_png(raw, 960)
                if out is not raw:
                    resized += 1
                return out
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: downscaled {resized} oversized particle/overlay PNGs")
        return out

    if filename == "create_connected-1.3.3-mc1.21.1.jar":
        removed = 0
        def tx(name, raw):
            nonlocal removed
            if name.startswith("data/create_connected/loot_table/blocks/dye_depot_") and name.endswith(".json"):
                removed += 1
                return None
            return raw
        out = _rewrite_jar(data, tx)
        print(f"  [patch] {filename}: removed {removed} optional dye_depot compat loot tables")
        return out

    if filename == "createdieselgenerators-1.21.1-1.3.15.jar":
        def tx(name, raw):
            if name == "data/createdieselgenerators/loot_table/blocks/andesite_girder_strut.json":
                return None
            return raw
        print(f"  [patch] {filename}: removed orphaned andesite_girder_strut loot table")
        return _rewrite_jar(data, tx)

    if filename == "simulatedcoasters-0.1.6.jar":
        def tx(name, raw):
            if name == "assets/simulatedcoasters/blockstates/coaster_track_material.json":
                return json.dumps(
                    {"variants": {"": {"model": "simulatedcoasters:block/coaster_track_material"}}},
                    indent=2,
                ).encode("utf-8")
            return raw
        print(f"  [patch] {filename}: replaced coaster_track_material.json variants with wildcard")
        return _rewrite_jar(data, tx)

    if filename == "dashpanels-2.1+neoforge1.21.1.jar":
        def patch_wdutils(name, raw):
            if name == "META-INF/neoforge.mods.toml":
                txt = raw.decode("utf-8-sig")
                txt = re.sub(
                    r"\[\[accessTransformers\]\]\s*\r?\nfile\s*=\s*\"META-INF/accesstransformer\.cfg\"\s*\r?\n?",
                    "",
                    txt,
                )
                return txt.encode("utf-8")
            return raw

        def patch_fts(name, raw):
            if name == "META-INF/jarjar/wdUtils-1.2-NEOFORGE-1.21.1.jar":
                return _rewrite_jar(raw, patch_wdutils)
            return raw

        def tx(name, raw):
            if name == "META-INF/jarjar/fancytabsections-6.0-NEOFORGE-1.21.1.jar":
                return _rewrite_jar(raw, patch_fts)
            return raw
        print(f"  [patch] {filename}: stripped missing accesstransformer.cfg declaration from nested wdUtils")
        return _rewrite_jar(data, tx)

    return data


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
        if GODTECH_JAR_PATH in name_set:
            gt_bytes = z.read(GODTECH_JAR_PATH)
            gt_sha = hashlib.sha256(gt_bytes).hexdigest()[:16]
            with zipfile.ZipFile(io.BytesIO(gt_bytes), "r") as gt_zip:
                clean_glass = [n for n in gt_zip.namelist() if n.startswith("resourcepacks/clean_glass/")]
                if clean_glass:
                    raise AssertionError(
                        f"Stale clean_glass pack found inside {jar_path} -> {GODTECH_JAR_PATH}: {len(clean_glass)} files"
                    )
            print(f"  [verify] {GODTECH_JAR_PATH}: sha256={gt_sha}... clean_glass=0 files")
    total_mb = os.path.getsize(jar_path) / (1024 * 1024)
    print(f"OK: {expected_count} nested JARs verified, 0 duplicates, 0 missing paths. Total: {total_mb:.2f} MB")


def main() -> None:
    if not os.path.isfile(PACK_ZIP):
        raise FileNotFoundError(f"Missing pack zip: {PACK_ZIP}")
    if not os.path.isfile(NECRO_JAR):
        raise FileNotFoundError(f"Missing Necromancy JAR: {NECRO_JAR}")
    godtech_src = next((p for p in GODTECH_JAR_CANDIDATES if os.path.isfile(p)), None)
    if godtech_src is None:
        raise FileNotFoundError(f"Missing latest GodTech JAR. Checked: {GODTECH_JAR_CANDIDATES}")
    with open(godtech_src, "rb") as f:
        godtech_raw = f.read()
    godtech_bytes = patch_godtech_jar(godtech_raw)
    godtech_sha = hashlib.sha256(godtech_bytes).hexdigest()
    print(f"  [override] {GODTECH_JAR_PATH} <- {godtech_src} ({len(godtech_bytes) / (1024 * 1024):.2f} MB patched, sha256={godtech_sha[:16]}...)")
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
                    if name.endswith(".jar") or name in (
                        "META-INF/jarjar/metadata.json",
                        "META-INF/neoforge.mods.toml",
                        "logo.png",
                        "pack.png",
                    ):
                        continue
                    data = base_create.read(name)
                    zi = zipfile.ZipInfo(name)
                    zi.compress_type = zipfile.ZIP_STORED if name.endswith("/") else zipfile.ZIP_DEFLATED
                    out_c.writestr(zi, data)

                out_c.writestr("META-INF/neoforge.mods.toml", CREATE_MODS_TOML.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)
                if os.path.isfile(CREATE_LOGO_PATH):
                    with open(CREATE_LOGO_PATH, "rb") as lf:
                        logo_bytes = lf.read()
                    out_c.writestr("logo.png", logo_bytes, compress_type=zipfile.ZIP_DEFLATED)
                    out_c.writestr("pack.png", logo_bytes, compress_type=zipfile.ZIP_DEFLATED)
                    print(f"  [logo] create-mod-1.0.0.jar: embedded logo.png & pack.png ({len(logo_bytes)} bytes)")
                else:
                    raise FileNotFoundError(f"Missing Create logo: {CREATE_LOGO_PATH}")

                for entry in base_meta["jars"]:
                    path = entry["path"]
                    if path in CANONICAL_OVERRIDES:
                        g, a, v, r = CANONICAL_OVERRIDES[path]
                        entry = make_entry(g, a, v, r, path)
                    create_jars_meta.append(entry)
                    if path == GODTECH_JAR_PATH:
                        patched = godtech_bytes
                    else:
                        patched = patch_nested_jar(os.path.basename(path), base_create.read(path))
                    out_c.writestr(path, patched, compress_type=zipfile.ZIP_STORED)

                for filename, group, artifact, version in CREATE_EXTRA:
                    path = f"META-INF/jarjar/{filename}"
                    patched = patch_nested_jar(filename, pack_zip.read(filename))
                    out_c.writestr(path, patched, compress_type=zipfile.ZIP_STORED)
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

                # Add shared canonical JARs (overriding GodTech with latest clean build without clean_glass)
                for path in SHARED_FOR_BROKEN_SEAL:
                    g, a, v, r = CANONICAL_OVERRIDES[path]
                    nested_bytes = godtech_bytes if path == GODTECH_JAR_PATH else base_create.read(path)
                    out_b.writestr(path, nested_bytes, compress_type=zipfile.ZIP_STORED)
                    bs_jars_meta.append(make_entry(g, a, v, r, path))

                # Add the 12 Broken Seal worldgen/adventure/utility dependencies
                for filename, group, artifact, version in BROKEN_SEAL_FROM_PACK_ZIP:
                    path = f"META-INF/jarjar/{filename}"
                    patched = patch_nested_jar(filename, pack_zip.read(filename))
                    out_b.writestr(path, patched, compress_type=zipfile.ZIP_STORED)
                    bs_jars_meta.append(make_entry(group, artifact, version, f"[{version},)", path))

                out_b.writestr(
                    "META-INF/jarjar/metadata.json",
                    json.dumps({"jars": bs_jars_meta}, indent=2).encode("utf-8"),
                    compress_type=zipfile.ZIP_DEFLATED,
                )

    verify_jar(OUT_CREATE, len(base_meta["jars"]) + len(CREATE_EXTRA))
    verify_jar(OUT_BROKEN_SEAL, len(SHARED_FOR_BROKEN_SEAL) + len(BROKEN_SEAL_FROM_PACK_ZIP))
    with zipfile.ZipFile(OUT_CREATE, "r") as zc, zipfile.ZipFile(OUT_BROKEN_SEAL, "r") as zb:
        sha_c = hashlib.sha256(zc.read(GODTECH_JAR_PATH)).hexdigest()
        sha_b = hashlib.sha256(zb.read(GODTECH_JAR_PATH)).hexdigest()
        if sha_c != sha_b or sha_c != godtech_sha:
            raise AssertionError(f"GodTech JAR mismatch across outputs: create={sha_c} broken_seal={sha_b} src={godtech_sha}")
        print(f"\nOK: byte-identical {GODTECH_JAR_PATH} verified across both JARs ({sha_c[:16]}...)")


if __name__ == "__main__":
    main()
