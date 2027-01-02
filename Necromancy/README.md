# The Broken Seal (`Necromancy v2.2.0`)

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1%2B-D35400?style=for-the-badge)
![Bundle](https://img.shields.io/badge/All--in--One_JAR-67_Mods_in_1-5B2C6F?style=for-the-badge)
![Bosses](https://img.shields.io/badge/Bosses-4_Legendary_%C2%B7_72_Abilities-C0392B?style=for-the-badge)
![Mobs](https://img.shields.io/badge/Entities-62_Living_Mobs-2980B9?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)

**The Broken Seal** is a shadow-forged, 4-Act adventure, boss-rush, and world-overhaul experience for **Minecraft 1.21.1 (NeoForge)**. The full modpack is cleanly split into **2 self-contained, mutually compatible JARs** (each works standalone **and** both work together with zero duplicates):

1. **`create-mod-1.0.0.jar`** (`154.81 MB`, **38 nested JARs** / `54` loaded mods standalone) — All **Create** mod stuff, addons, Aeronautics, Sable, **GodTech: Ascension**, BridgingMod, Xaero's Minimap, JEI, **Iris + Sodium**, ImmediatelyFast, EntityCulling, FerriteCore, GeckoLib, YACL, and official `512×512` mod logo.
2. **`broken-seal-2.2.0.jar`** (`214.37 MB`, `modId = "necromancy"` + **24 nested JARs** / `20+` loaded mods standalone) — **Broken Seal (Necromancy v2.2.0)** directly as the mod, carrying all 4 custom realms, 4 Legendary Bosses (72 abilities), 62 living mobs, custom biomes, Runic Frost Trees, Animated Portals, Crimson Shipbreaker, official `512×512` mod logo, Necro Arsenal gear, Overworld flower limiter, smooth cascade Tree Chopping, **plus** GeckoLib, GodTech: Ascension, JEI, JER, BetterEnd, BetterNether, BCLib, WorldWeaver, WunderLib, Stellarity, Cult of Azazel, Aquamirae, Fragmentum, More Ornamental Plants, TerraBlender, and standalone performance mods (Sodium, FerriteCore, EntityCulling, ImmediatelyFast).

*(Running both together deduplicates shared libraries `geckolib`, `godtechascension`, `jei`, and `yet-another-config-lib` automatically for **67 loaded mods** with zero conflicts. Standalone `exports/necromancy-2.2.0.jar` is also tracked in this repository.)*

---

## Credits & Co-Authors (50/50 Equal Credit)

This project is equally credited to both creators:

| Creator | Role | Share |
| :--- | :--- | :---: |
| **[Abdur (`AbdurRhaman-Dev-AI`)](https://github.com/AbdurRhaman-Dev-AI)** | Mod Architecture, Gameplay Systems, Realms, Story, Boss AI, Worldgen, Overworld Flower Limiter & All-in-One Bundling | **50%** |
| **[Abdullah Al Kafi (`abdullahalkafi-dev`)](https://github.com/abdullahalkafi-dev)** | Boss 3D Models & Visual Design | **50%** |

> All bundled third-party mods inside `broken-seal-2.2.0.jar` belong to their respective authors and are included under NeoForge Jar-in-Jar for convenient single-JAR server/client setup.

---

## Architecture: Clean 2-Mod Split

| Mod File | Contents | Standalone | Together |
| :--- | :--- | :---: | :---: |
| **`create-mod-1.0.0.jar`** | Create `6.0.10` & all addons, Aeronautics, Sable, TFMG, Power Grid, GodTech `3.0.0`, Iris + Sodium, performance mods, Xaero's Minimap, JEI, GeckoLib, YACL | **54 mods** | **67 mods** *(shared libs auto-deduplicated)* |
| **`broken-seal-2.2.0.jar`** | Broken Seal / Necromancy `2.2.0` (`4` realms, `10` biomes, `4` bosses, `62` mobs, flower limiter) + GeckoLib, GodTech `3.0.0`, JEI, JER, BetterEnd, BetterNether, BCLib, WorldWeaver, WunderLib, Stellarity, Cult of Azazel, Aquamirae, Fragmentum, More Ornamental Plants, TerraBlender | **20 mods** | **67 mods** *(shared libs auto-deduplicated)* |

> **Note:** GitHub enforces a 100 MB per-file limit, so `create-mod-1.0.0.jar` (`154.81 MB`) and `broken-seal-2.2.0.jar` (`214.37 MB`) are built locally using `scripts/build_two_mods.py` (or distributed via Releases/direct share), while standalone `exports/necromancy-2.2.0.jar` (`24.29 MB`) is tracked directly in this repository.

---

## The 4-Act Campaign & Portal Guide

Defeat the **Ender Dragon** to claim the **Dragon's Seal Key**, then build each **2×3** (inner opening) portal frame in the Overworld and right-click the inside with the key. Corners do not matter.

| Act | Realm | Frame Bottom | Frame Sides | Frame Top | Required Key / Item | Boss | Signature Drop |
| :---: | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **I** | **Frost Pastel Realm** | Amethyst Blocks | Packed Ice | Glass | *None (Seal Key)* | **Frost Queen** | Eternal Frost Crown |
| **II** | **Demon Realm** | Magma Blocks | Red Nether Bricks | Shroomlight | Eternal Frost Crown | **Demon General** | Infernal Katana |
| **III** | **Ancient Temple Realm** | Moss Block | Mossy Stone Bricks | Gold Block | Infernal Katana | **Ancient Guardian** | Heart of Nature |
| **IV** | **Void Realm** | End Stone Bricks | Crying Obsidian | Purpur Pillar | Heart of Nature | **Void Leviathan** | Void Core |

**Inside any realm:**
- **Use Dragon's Seal Key in the air** → guides you to the **boss arena**.
- **Sneak + use Dragon's Seal Key** → guides you to a **village**.
- Place the collected boss relics on the ending **Relic Pedestals** at the **Dragon Nest** to choose your ending (`Purify` or `Keep`) and unlock the **Guardian Dragon Hatchling** companion.

---

## Bosses & Apex Encounters

### 4 Legendary Story Bosses (**72 Total Abilities**)

Every main boss features **3 escalating levels** (3 phases per level; Level 3 calls back Echoes of Levels 1 & 2), **18 unique telegraphed abilities**, custom voice lines & 3 music tracks per boss, ground-marker warnings, stagger punish windows, anti-cheese repositioning, damage-per-hit caps (`5%` max HP), and multiplayer scaling (`+70%` toughness per extra fighter).

| Boss | Entity ID | Act / Realm | Abilities | Key Counterplay |
| :--- | :--- | :--- | :---: | :--- |
| **Frost Queen** | `necromancy:frost_queen` | Act I — Frost Pastel Realm | 18 | Dodge ice lanes, break Ice Mirrors, use `Sundered` / `Warmth` potions |
| **Demon General** | `necromancy:demon_general` | Act II — Demon Realm | 18 | Respect melee arcs, slay Shadow Clones, use `Cinder Ward` / `Warbane` |
| **Ancient Guardian** | `necromancy:ancient_guardian` | Act III — Ancient Temple Realm | 18 | Break ward with **Heartward Charm**, counter regen with `Rootbane` |
| **Void Leviathan** | `necromancy:void_leviathan` | Act IV — Void Realm | 18 | Multi-hitbox serpent (head/heart/tail), use anchors/platforms & `Stillness` |

Full ability breakdowns are documented in [BOSS_DESIGN.md](./BOSS_DESIGN.md) and [BOSS_CATALOGUE.txt](./BOSS_CATALOGUE.txt).

### 3 Story & Arena Mini-Bosses

| Name | Entity ID | Location | Stats / Mechanic | Drops |
| :--- | :--- | :--- | :--- | :--- |
| **Masked Wanderer** | `necromancy:masked_wanderer` | Act II — Oni Shrine Trial | 90 HP, 8 DMG (invulnerable outside Soul Lantern light) | Oni Heart |
| **Red Leviathan** | `necromancy:red_leviathan` | Act IV — Underground Arena | 350 HP, 9 DMG, 5 Armor | Blood Essence, Red Scales, Leviathan Shards |
| **Golden Leviathan** | `necromancy:golden_leviathan` | Act IV — Sky Arena | 450 HP, 10 DMG, 6 Armor | Golden Essence, Golden Scales, Leviathan Shards |

### 3 Giant Apex World Creatures

| Name | Entity ID | Habitat | Stats |
| :--- | :--- | :--- | :--- |
| **Demon Leviathan** | `necromancy:demon_leviathan` | Demon Realm waters | 140 HP, 15 DMG |
| **Void Jellykraken** | `necromancy:void_jellykraken` | Demon Realm waters | 230 HP, 15 DMG (summons jellyfish) |
| **Hell Phoenix** | `necromancy:hell_phoenix` | Ancient Temple skies | 100 HP, 15 DMG (flying) |

---

## Complete 62-Mob Roster (`64` Registered EntityTypes)

- **Main Bosses (4):** `frost_queen`, `demon_general`, `ancient_guardian`, `void_leviathan`
- **Mini-Bosses (3):** `masked_wanderer`, `red_leviathan`, `golden_leviathan`
- **Giant Apex Creatures (3):** `demon_leviathan`, `void_jellykraken`, `hell_phoenix`
- **Frost Pastel Realm Mobs (6):** `frost_pales` *(+ Corrupted variant)*, `frost_wisp`, `frost_golem`, `ice_deer`, `snow_spirit`, `frost_cacel` *(+ Luma variant)*
- **Demon Realm Mobs (3):** `demon_soldier`, `demon_golem` *(+ Infernal Colossus / Flame / Void variants)*, `demon_spirit`
- **Ancient Temple Realm Mobs (5):** `moss_sentinel`, `ancestral_spirit`, `thorn_stalker`, `crystal_shardling` *(+ Void variant)*, `blossom_stag`
- **Void Realm Mobs (4):** `rift_stalker`, `void_jelly`, `shard_sentinel`, `star_moth`
- **Tameable Companions (3):** `hell_wolf` *(Nether, 250 HP)*, `demon_wolf` *(Demon Realm, 120 HP, Demon Wolf Armor)*, `guardian_hatchling` *(Ending reward, 40 HP)*
- **Aquatic & Ambient Wildlife (5):** `abyssal_fish`, `abyssal_lanternfish`, `void_butterfly`, `void_firefly`, `void_beetle`
- **Friendly Village NPCs (21):**
  - *Frost Village (3):* `frost_smith`, `frost_herbalist`, `frost_elder`
  - *Demon Samurai Village (4):* `samurai_merchant`, `samurai_swordsmith`, `samurai_shrine_keeper`, `samurai_archer_captain`
  - *Ancient Temple Village (4):* `temple_priestess`, `temple_scholar`, `temple_gardener`, `temple_mason`
  - *Void Lantern Haven (4):* `void_navigator`, `void_alchemist`, `void_quarrier`, `void_gardener`
  - *Void Village Folk (6):* `vv_farmer`, `vv_blacksmith`, `vv_merchant`, `vv_librarian`, `vv_miller`, `vv_villager`
- **Village Defenders (2):** `vv_guard` *(40 HP, 8 Armor)*, `vv_golem` *(160 HP, 10 Armor)*
- **Temporary Summons (3):** `ice_mirror`, `giant_summoned_jelly`, `grave_servant`
- **Projectiles (2, non-living):** `boss_projectile`, `thrown_star`

---

## Custom Dimensions, Biomes & World Generation

### Necromancy Realms (`4` Dimensions, `10` Biomes)
- **Dimensions:** `necromancy:frost_realm`, `necromancy:demon_realm`, `necromancy:ancient_realm`, `necromancy:void_realm`
- **Realm Biomes (8):** `frost_pastel`, `frost_sea`, `crimson_province`, `scarlet_forest`, `ember_marsh`, `ashen_highlands`, `ancient_temple`, `shattered_void`
- **Overworld Fallback Biomes (2):** `overworld_crimson_grove`, `overworld_sakura_hills` *(automatically active when `More Ornamental Plants` is absent)*
- **Structures:** Custom realm villages, towns, outposts, shrines, crypts, arenas, and large Overworld flowering villages/castles (`necromancy:overworld_village`, `necromancy:overworld_castle`).

### Bundled Worldgen Overhauls (Included in `broken-seal-2.2.0.jar`)
- **Overworld:** `More Ornamental Plants` (`1.3.6-DongZhi`) + `TerraBlender` (`4.1.0.8`) — blends Eastern blossom & miscanthus landscapes smoothly across the Overworld.
- **The End:** `BetterEnd` (`21.0.47`) + `Stellarity` (`3.1.0`) + `BCLib` / `WorldWeaver` / `WunderLib`.
- **The Nether:** `BetterNether` (`21.0.36`) + `Cult of Azazel` (`1.1.4.12`).
- **Frozen Oceans / Structures:** `Aquamirae` (`7.2.13`) + `Fragmentum` (`5.6.0`).

---

## Overworld Flower Density & Regrowth Limiter

To prevent wall-to-wall flower and ornamental-grass carpets (such as `more_orn_plants:miscanthus_fields` or flower meadows), **Necromancy v2.2.0** includes a built-in Overworld density and regrowth limiter (`FlowerLimiter`):

- **New Chunks:** Deterministically keeps `25%` of raw placement attempts and caps local density to `necromancyFlowerLimit` per `9×3×9` area (default **`2`**).
- **Cleared-Area Memory:** Every `8×8` cell where a player breaks a flower or runs `/clearflowers` is persisted in world save data (`necromancy_cleared_flowers`). Future bonemeal/feature regrowth in cleared cells is capped at **`≤ 1` plant per `11×3×11` area** (`90%` skip rate), and random-tick spread is throttled.
- **Safe by Design:** Leaves **saplings, crops, berry bushes, stems, mushrooms, nether wart, roots, wither roses, aquatic plants, all Necromancy realm flora, and manual player planting** completely untouched.

---

## Necro Arsenal & Progression Gear

- **Signature Weapons:** Sculpted 3D **Necromancy Scythe** (animated emissive texture & custom VFX), **Infernal Katana**, **Demon Blade**, and **Royal Throwing Stars**.
- **8 Glowing Animated Gear Sets:** Necro, Inferno, and 6 Knight color sets — full weapons, tools, armor, wings, and crates with randomized soul abilities (crafted with **GodTech: Ascension** materials).
- **Boss Counter-Potions:** `Warmth`, `Cinder Ward`, `Sundered`, `Warbane`, `Mending`, `Rootbane`, `Stonehide`, and `Stillness`.

---

## All-in-One Modpack Contents (`broken-seal-2.2.0.jar` — `51` Nested JARs / `67` Loaded Mods)

| Category | Bundled Mods |
| :--- | :--- |
| **Broken Seal Core** | `Necromancy 2.2.0`, `GeckoLib 4.9.6` *(deduplicated)*, `GodTech: Ascension 3.0.0` |
| **Worldgen & Adventure** | `BetterEnd 21.0.47`, `BetterNether 21.0.36`, `BCLib 21.0.37`, `WorldWeaver 21.0.38`, `WunderLib 21.0.12`, `Aquamirae 7.2.13`, `Fragmentum 5.6.0`, `Stellarity 3.1.0`, `Cult of Azazel 1.1.4.12`, `More Ornamental Plants 1.3.6-DongZhi`, `TerraBlender 4.1.0.8`, `BridgingMod 2.6.2` |
| **Create & Engineering** | `Create 6.0.10`, `Create Aeronautics 1.3.2` *(+ Toolgun & Transmission/Linkage)*, `Create Deep Seas 3.4.8`, `Create Diesel Generators 1.3.15`, `Create Nuclear 2.0.1`, `Create Propulsion 2.0`, `More Propulsion 1.8.3`, `Aeroworks 1.5.0`, `Coasters Simulated 0.1.6`, `Create: Connected 1.3.3`, `Flight Control 0.8.5`, `Power Grid 0.5.5.1`, `The Air War 5.00`, `TFMG 1.2.2`, `Tracks 1.0.1`, `Sable 2.0.6`, `Shield Generators 1.4.0`, `Dashpanels 2.1`, `Let it Walk 1.0.0` |
| **Graphics & Performance** | `Iris 1.8.14-beta.1`, `Sodium 0.8.13`, `ImmediatelyFast 1.6.15`, `EntityCulling 1.12.2`, `FerriteCore 7.0.3`, *Forgified Fabric API modules* |
| **Utility & Libraries** | `JEI 19.70.0.469` *(deduplicated)*, `JER 1.6.0.66`, `Xaero's Minimap 26.6.0`, `Architectury 13.0.11`, `YetAnotherConfigLib 3.8.2` *(deduplicated)* |

---

## Installation

### Option A — 2-Mod Pack Setup (`create-mod-1.0.0.jar` + `broken-seal-2.2.0.jar`, Recommended)
1. Install **Minecraft 1.21.1** with **NeoForge 21.1.265+**.
2. Allocate **`3.5–4 GB` RAM** on **8 GB RAM / integrated GPU PCs** (or **`5–6 GB`** on 16 GB PCs).
3. Empty your instance's `mods/` folder so no duplicate mods remain.
4. Drop **`create-mod-1.0.0.jar`** and **`broken-seal-2.2.0.jar`** into `mods/` and launch. *(You can also run either JAR by itself — both include Sodium, FerriteCore, EntityCulling, and ImmediatelyFast.)*

### Low-End / 8 GB RAM & No-GPU Optimizations (Built In — Low-Spec v6)
- **Demand-Loaded GeckoLib Cache (`LazyGeckoCache`):** Defers heavy models and animations across ALL non-excluded mods until rendered using an adaptive LRU (`8` on `<= 4 GB` heap, `16` otherwise) + `SoftReference` cache.
- **Optimized Texture Footprint & 75% Smaller Block Atlas:** `assets/minecraft/atlases/blocks.json` shrinks `blocks.png-atlas` to `4096×2048` by filtering unused standalone 3D/GUI textures; oversized static PNGs are downscaled and custom meshes (`hell_wolf`, `necromancy_scythe_3d`) are resized to `512×512`, entity base + glowmask pairs capped at `256px`, cutting uncompressed RGBA memory from **`106.15 MB` → `47.22 MB`**.
- **One-Time Safe Config Tuner (`EarlyLowSpecConfig` + `LowSpecTuner` v6):** Writes `config/broken-seal-lite-v6.marker` after tuning FerriteCore (`compactFastMap = true`), Sodium, ImmediatelyFast, EntityCulling (`tracingDistance = 48`), Iris (`enableShaders = false` when unselected), Flywheel (`workerThreads = 1`), Vortex Engine (`enabled = false`), FML (`maxThreads = 4`), `syncChunkWrites = false`, `menuBackgroundBlurriness = 0`, light Xaero minimap defaults, and `ClientBossTracker` / zero-alloc hot paths.
- **Visual Upgrades & Boss Variants:** Official `512×512` mod logos (`logo.png` / `pack.png`), **Runic Frost Trees**, **Animated Portals**, and the **Crimson Shipbreaker** (hostile, ice-breaking red-lit Frost Dimension variant) alongside the white-lit Frost Shipbreaker.
- **Rarer Overworld Ice Biomes & Frost-Only Shipbreaker:**
  - `IceRarity` narrows the Overworld frozen temperature band from `[-1.0, -0.45]` to `[-1.0, -0.68]` (gap-free, expanding cool land to `-0.68`), making Overworld ice & snow biomes **~2–3× rarer** in newly generated chunks without removing any biome or mob. `AquamiraeIceMazeRarityMixin` also keeps Aquamirae's Ice Maze out of `minecraft:deep_cold_ocean` so it only spawns in the rarer `deep_frozen_ocean` and the Frost Dimension.
  - **Shipbreaker is permanently removed from the Overworld** (works on both existing and new worlds) via 3 layers: `data/aquamirae/tags/worldgen/biome/spawns_shipbreaker.json` (`replace: true`, only `necromancy:frost_pastel` and `necromancy:frost_sea`), `ShipbreakerSpawnerMixin`, and `ShipbreakerEventMixin`. In the **Frost Dimension (`necromancy:frost_realm`)**, `FrostShipbreaker` continues spawning 1–2 times per night as usual.
- **Third-Party Pack Error Patches (`scripts/build_two_mods.py`):** Patches 9 unsigned bundled JARs in memory (without altering source packs) to eliminate `wdUtils` missing AT, `Stellarity` conflicting `rendertype_text` shader & invalid 1.21.5 `firefly_bush` loot entry, 38 `more_orn_plants` optional `farmersdelight` recipe errors, `tracks` namespace/rotation/tag errors, `tfmg`/`create_the_air_wars` invalid rotations, `create_connected` missing `dye_depot` loot tables, orphaned `createdieselgenerators` loot table, and `simulatedcoasters` missing blockstate variants.

### Option B — Standalone Core Mod (`necromancy-2.2.0.jar`)
1. Install **Minecraft 1.21.1** with **NeoForge 21.1+**.
2. Put **`necromancy-2.2.0.jar`** and **`godtechascension-3.0.0.jar`** into `mods/` (`GeckoLib 4.9.6` is bundled inside Necromancy automatically).

---

## Useful Commands

| Command | Purpose |
| :--- | :--- |
| `/clearflowers [radius]` | Clears Overworld flowers & ornamental plants within `1`–`128` blocks (default `32`, OP level 2) and marks the area to restrict regrowth. |
| `/gamerule necromancyFlowerLimit <n>` | Sets max local automatic Overworld flower density (default `2`; `0` disables automatic generation/regrowth). |
| `/gamerule necromancyTreeChop <true\|false>` | Toggles Smooth Cascade Tree Chopping (default `true`): chops bottom-to-top (`5` logs/tick) with house/build protection, Shift-to-disable, axe-tier caps (`48`/`96`/`192`), durability safety (stops at 1 left), neat stump drops, fast leaf decay, and auto-sapling replant. |
| `/gamerule necromancyStoryEvents <true\|false>` | Toggles story events such as the Ender Dragon dropping the Seal Key. |
| `/give @s necromancy:dragons_seal_key` | Gives the portal & guidance key for testing. |
| `/locate structure necromancy:overworld_village` | Locates a Broken Seal Overworld village. |
| `/locate biome more_orn_plants:wisteria_valley` | Locates an Ornamental Plants biome in the Overworld. |

---

## Building from Source

```bash
# Build standalone necromancy-2.2.0.jar and run unit tests
./gradlew build

# Run all 180 NeoForge GameTests
./gradlew runGameTestServer

# Build the 2 self-contained JARs: create-mod-1.0.0.jar + broken-seal-2.2.0.jar
python scripts/build_two_mods.py

# (Optional) Build the single combined JAR instead
python scripts/build_all_in_one_jar.py
```

---

## License

Core mod (`Necromancy` / `Broken Seal`) is released under the **MIT License**.
Bundled third-party mods retain their respective original licenses and copyrights.
