<div align="center">

<img src="./docs/images/logo.png" alt="Last Remains Official Logo" width="240" />

# Last Remains

**A Realistic Player Death Body, Decay & Grave System for Minecraft 1.21.1 (NeoForge)**

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=for-the-badge&logo=minecraft&logoColor=white)
![NeoForge](https://img.shields.io/badge/NeoForge-21.1.267-D35400?style=for-the-badge)
![Standalone](https://img.shields.io/badge/Standalone_JAR-No_Dependencies-5B2C6F?style=for-the-badge)
![License](https://img.shields.io/badge/License-MIT-blue?style=for-the-badge)

</div>

---

## The Story of Last Remains

> *In the quiet dark after a fall, nothing should simply vanish into scattered pixels.*

When an adventurer falls in battle, in a deep cave, or beneath a moonlit forest canopy, **Last Remains** refuses to let their story end in an exploding pile of loot. Instead, the world remembers them.

Their body rests exactly where they fell—wearing their **real face, their real skin, and the armor they fought in**, while a soft blue **soul flame** rises through the night air to mark the spot. For the first five minutes, the magic of that lingering soul protects every treasure inside. Time slowly passes: fresh remains weather into moss and decay, and eventually only bone remains—still faithfully guarding every sword, potion, and emerald inside.

When an hour passes—or when a friend raises a shovel to lay them to rest—the earth gently closes over the fallen, raising a **weathered stone headstone** etched with their name. No matter how far you respawn, how many chunks unload, or how many times the server restarts, your **last remains** wait patiently for your return.

<p align="center">
  <img src="./docs/images/corpse_showcase.jpg" alt="A fallen player corpse resting in a moonlit Minecraft forest with glowing soul particles" width="100%" />
</p>

---

## From Fall to Headstone — The 3-Stage Decay & Grave Lifecycle

<p align="center">
  <img src="./docs/images/decay_and_grave.jpg" alt="Four-stage progression: Fresh Body, Decayed Body, Skeleton Remains, and Stone Grave Headstone" width="100%" />
</p>

| Stage | Time After Death | Appearance | Stored Items |
| :---: | :---: | :--- | :---: |
| **1 — Fresh Body** | `0 – 20 min` | Original player skin (classic Steve or slim Alex) + equipped armor | **100% Safe** |
| **2 — Decayed Body** | `20 – 40 min` | Weathered mossy-green tint + subtle drifting soul particles | **100% Safe** |
| **3 — Skeleton Remains** | `40 – 60 min` | Dedicated `64×32` skeleton remains model still wearing your armor | **100% Safe** |
| **4 — Persistent Grave** | `60+ min` *(or buried)* | Carved stone headstone block with floating `R.I.P. <Player>` nameplate | **100% Safe** |

> **Never deletes loot.** Decay and grave conversion only change the visual monument—every single item remains recoverable until someone claims it.

---

## Key Features

- **Exact Skin & Model Fidelity:** Resolves every dead player's real Minecraft skin using native `ResolvableProfile` + `SkinManager` caching (zero custom HTTP downloaders, works offline after the player logs out). Supports both **classic Steve (4px)** and **slim Alex (3px)** arm models.
- **Equipped Armor & Dyed Leather Support:** Renders helmets, chestplates, leggings, and boots—including custom **dyed leather armor** colors—accurately matched to every pose and decay stage.
- **5 Grounded Death Poses + Smooth Settling Animation:** Randomly chooses **Back Death**, **Face Down**, **Side Death**, **Kneeling Death**, or **Combat Death**, playing a smooth 20-tick settling drop with subtle dust particles on impact.
- **Zero-Dupe, Zero-Loss 41-Slot Recovery:** Captures **main inventory (27)**, **hotbar (9)**, **armor (4)**, **offhand (1)**, and even **GUI cursor-carried items** atomically on death. Respects `keepInventory`, spectator mode, and *Curse of Vanishing*.
- **Safe Void, Lava & Slab Placement:** Automatically rescues void deaths onto a cobblestone platform, lifts lava deaths to the surface with a safe support block underneath, and keeps exact `Y` coordinates on slabs, stairs, and carpets.
- **Server-Authoritative Recovery GUI:** Right-click any corpse or grave to view the dead player's **skin face portrait**, name, decay/grave status, death coordinates, all 41 withdrawal-only slots, a **Take All** button (auto-equips empty armor/offhand slots first, leaves overflow safely), and a **Bury** button.
- **Configurable UUID Loot Protection:** Default `OWNER_THEN_PUBLIC` locks loot to the owner for `5 minutes` (`300s`), then opens it to others. Also supports `OWNER_ONLY`, `TEAM_OR_OWNER`, and `PUBLIC` (operators can always bypass). Protected graves cannot be mined by unauthorized players.
- **Shovel Burial & Persistent Headstones:** Right-click a corpse with any **Shovel** (or click **Bury**) to immediately convert it into a decorative **Grave Block** with zero idle entity-ticking lag and full chunk/restart persistence.
- **Lightweight Soul Markers & Death History:** Subtle configurable floating particles above corpses plus persistent overworld death logs (`20` entries per player).

---

## Commands

| Command | Description |
| :--- | :--- |
| `/lastremains list` | Displays your last 5 recorded deaths with exact `X, Y, Z` coordinates and dimension. |
| `/lastremains info` | Shows the currently active server config timings and loot access rules. |

---

## Configuration (`lastremains-common.toml` & `lastremains-client.toml`)

### Common (Server-Authoritative)
| Key | Default | Description |
| :--- | :---: | :--- |
| `enabled` | `true` | Master toggle for the player corpse system. |
| `randomPosesEnabled` | `true` | Pick randomly from all 5 poses (`false` = always `BACK_DEATH`). |
| `accessMode` | `OWNER_THEN_PUBLIC` | `OWNER_ONLY`, `TEAM_OR_OWNER`, `OWNER_THEN_PUBLIC`, or `PUBLIC`. |
| `lootProtectionSeconds` | `300` | Seconds before `OWNER_THEN_PUBLIC` unlocks for other players (`5 min`). |
| `decayStage2Minutes` | `20` | Minutes until **Decayed Body** stage. |
| `decayStage3Minutes` | `40` | Minutes until **Skeleton Remains** stage. |
| `corpseLifetimeMinutes` | `60` | Minutes until automatic conversion into a **Grave**. |
| `graveConversionEnabled` | `true` | Convert expired corpses into persistent grave blocks. |
| `burialEnabled` | `true` | Allow burying corpses via Shovel or the GUI **Bury** button. |
| `safePlacementEnabled` | `true` | Rescue corpses from void and lava onto safe ground. |
| `notifyCoordinatesOnDeath` | `true` | Send death coordinates and dimension to the player in chat. |
| `spawnOnEmptyInventory` | `false` | Spawn a corpse even when the player died with zero items. |
| `autoDespawnEmptySeconds` | `0` | Seconds before an empty corpse disappears (`0` = stay until buried/expired). |

### Client (Visuals)
| Key | Default | Description |
| :--- | :---: | :--- |
| `deathAnimationEnabled` | `true` | Play the 20-tick falling/settling animation on spawn. |
| `armorRenderingEnabled` | `true` | Render equipped armor (including dyed leather) on corpses. |
| `soulParticlesEnabled` | `true` | Show subtle floating soul marker particles above corpses. |
| `soulParticleIntervalTicks` | `12` | Ticks between soul marker particles (higher = lighter on FPS). |

---

## Installation

1. Requires **Minecraft `1.21.1`**, **NeoForge `21.1.174+`**, and **Java 21**.
2. Drop [`lastremains-1.0.0.jar`](../exports/lastremains-1.0.0.jar) into your `mods/` folder.
3. No extra library mods required! Works completely standalone **and** alongside **Broken Seal** & **Create**.
4. *(Multiplayer)* Install the same `lastremains-1.0.0.jar` on both the server and all clients.

---

## Credits (50/50 Equal Co-Authors)

| Creator | Role | Share |
| :--- | :--- | :---: |
| **[Abdur (`AbdurRhaman-Dev-AI`)](https://github.com/AbdurRhaman-Dev-AI)** | Architecture, Gameplay Systems, Rendering, Persistence & Testing | **50%** |
| **[Abdullah Al Kafi (`abdullahalkafi-dev`)](https://github.com/abdullahalkafi-dev)** | Co-Author & Visual Direction | **50%** |
