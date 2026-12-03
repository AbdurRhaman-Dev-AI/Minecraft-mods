# Create Mod Addons

An all-in-one **NeoForge 1.21.1** Jar-in-Jar bundling project (`modId = createmodaddons`, `version = 1.0.0`) that combines all 26 server/client mod `.jar` files into a single drop-in mod file (`createmodaddons-1.0.0.jar`).

Players only need to put **1 file** (`createmodaddons-1.0.0.jar`) in their Minecraft `mods/` folder. Inside NeoForge, every embedded mod keeps its original `modId`, registries, recipes, items, and world-save compatibility.

## How It Works

- Top-level loader uses NeoForge `javafml` (`[4,)`), requiring Minecraft `1.21.1` and NeoForge `[21.1.238,)` (tested against `21.1.267` and production client `21.1.266`).
- `XaeroModFileMixin` (`src/main/java/com/abdur/createmodaddons/mixin/XaeroModFileMixin.java`) resolves virtual Jar-in-Jar mod paths (`jij:`) back to the outer bundle `.jar` path on disk so Xaero's Minimap does not hit a `NullPointerException` when checking legacy `XaeroWaypoints` folders.
- `VeilBloomGuardMixin` (`src/main/java/com/abdur/createmodaddons/mixin/VeilBloomGuardMixin.java`) + `LitePerformanceHelper` (`src/main/java/com/abdur/createmodaddons/LitePerformanceHelper.java`) automatically apply lightweight integrated-GPU defaults on first client launch (disabling Create Deep Seas' deferred `Vortex Engine` raycast lighting/shadows/mist and Veil `RGBA16F` bloom, setting Flywheel `FLAT` lighting, `60 FPS`, `8`-chunk render distance, and `1` mipmap level), while letting players freely customize Video Settings afterwards (`config/createmodaddons-lite-v1.marker`).
- `prepareBundleMods` scans input `.jar` mods from `CreateModAddons/mods/` (or `../mods/` or `-PmodsDir=...`), extracts all metadata to `bundle-manifest.json`, and builds `META-INF/jarjar/metadata.json`.
- For **Sodium** (`sodium-neoforge-0.8.13+mc1.21.1.jar`), which ships an outer `FMLModType: LIBRARY` wrapper declaring `modId = "sodium"` alongside an inner `-mod.jar` that also declares `modId = "sodium"`, `prepareBundleMods` cleanly separates the outer service classes into `sodium-service-0.8.13+mc1.21.1.jar` (`LIBRARY`, without duplicate `neoforge.mods.toml`) and embeds the inner `sodium` mod jar plus its 4 Forgified Fabric API libraries so NeoForge `JarSelector` resolves zero duplicate `modId` conflicts.

## Building the Single JAR

1. Place your 26 NeoForge `1.21.1` `.jar` mods inside `CreateModAddons/mods/` (or `../mods/` at the repository root).
2. Run:

```powershell
.\gradlew.bat build
```

3. Output file: `CreateModAddons/build/libs/createmodaddons-1.0.0.jar` (~`142.8 MB`).

> **Note about GitHub download:** Because the compiled `createmodaddons-1.0.0.jar` (`~142.8 MB`) exceeds GitHub's `100 MB` single-file commit limit, the compiled binary is ignored by git and distributed via **GitHub Releases** (which supports files up to 2 GB) or built locally with `.\gradlew.bat build`.

## Included Mods (26 Source JARs -> 31 Direct JarInJar Entries)

See [bundle-manifest.json](./bundle-manifest.json) for exact file sizes and SHA-256 checksums:

- **Bridging Mod** (`bridgingmod` `2.6.2+1.21.1`)
- **Create: Aeroworks** (`aeroworks` `1.5.0`)
- **Architectury** (`architectury` `13.0.11`)
- **Create** (`create` `6.0.10`, plus nested `Flywheel`, `Ponder`, `Registrate`)
- **Create Aeronautics** (`aeronautics_bundled` `1.3.2`, plus nested `aeronautics`, `offroad`, `simulated`)
- **Create Aeronautics: Toolgun** (`create_aeronautics_toolgun` `0.3.9`)
- **Create: Connected** (`create_connected` `1.3.3-mc1.21.1`)
- **Create Deep Seas** (`create_submarine` `3.4.8`, `create_abyss` `1.0.0`, `create_high_seas` `0.1.2`, plus nested `Fusion`)
- **Create: The Air War** (`create_the_air_wars` `5.00`)
- **Create Diesel Generators** (`createdieselgenerators` `1.21.1-1.3.15`)
- **Create Nuclear** (`createnuclear` `2.0.1`)
- **Create Propulsion: Simulated** (`createpropulsion` `2.0`)
- **Dashpanels** (`dashpanels` `2.1`, plus nested `Fancy Tab Sections` & `wd's Utils`)
- **GodTech: Ascension** (`godtechascension` `3.0.0`)
- **GodTrades5050** (`godtrades5050` `2.0.0`)
- **Just Enough Items** (`jei` `19.70.0.469`, plus nested `MezzConfig`)
- **Let it Walk!** (`let_it_walk` `1.0.0`)
- **More Propulsion** (`morepropulsion` `1.8.3`)
- **Create: Power Grid** (`powergrid` `0.5.5.1`)
- **Sable** (`sable` `2.0.6`, plus nested `Veil`, `Sable Companion`, `sable_rapier`)
- **Shield Generators** (`shield_generators` `1.4.0`)
- **Sodium** (`sodium` `0.8.13+mc1.21.1` + `sodium-service` + Forgified Fabric API modules)
- **Create: The Factory Must Grow** (`tfmg` `1.2.2`)
- **Create Tracks** (`tracks` `1.0.1`)
- **Xaero's Minimap** (`xaerominimap` `26.6.0`, plus nested `XaeroLib`)
- **YetAnotherConfigLib** (`yet_another_config_lib_v3` `3.8.2+1.21.1-neoforge`)

Each bundled mod remains subject to its respective author's license included inside its embedded archive.
