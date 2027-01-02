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

Their body rests exactly where they fell—wearing their **real face, their real skin, and the armor they fought in**, while a **glowing 3D animated guardian soul spirit** rises above them surrounded by swirling cyan-violet energy ribbons, orbiting wisps, and a rotating pixel rune circle etched onto the ground beneath. Protected by that lingering spirit, the body **never drowns, never burns, never sinks into lava, and cannot be blasted away**. Every sword, potion, and emerald stays safely locked inside until you return.

The soul watches over the fallen **until you lay them to rest**. When you raise a shovel—or press **Bury** inside the recovery GUI—the spirit spirals skyward in a peaceful burst of soul light and chimes, leaving behind a **weathered stone headstone** etched with their name. No matter how far you respawn, how many chunks unload, or how many times the server restarts, your **last remains** wait patiently for your return.

<p align="center">
  <img src="./docs/images/soul_spirit_showcase.jpg" alt="A fallen player corpse guarded by the glowing 3D animated cyan soul spirit, swirling ribbons, orbiting wisps, and rotating pixel rune circle" width="100%" />
</p>

---

## Total Body & Item Safety — Never Drowns, Never Burns

<p align="center">
  <img src="./docs/images/safe_floating_corpse.jpg" alt="Left: player corpse floating safely on ocean water. Right: player corpse hovering safely above Nether lava with its glowing cyan guardian soul" width="100%" />
</p>

- **Floating Water Rescue:** Die in an ocean, river, or underwater cave and your body smoothly **floats to the water surface** (scans up to `64` blocks) instead of sinking to the sea floor.
- **Hovering Lava Immunity:** Die in a Nether lava lake—or have lava flow onto your body later—and the corpse **hovers safely above the lava surface** with cobblestone support underneath. All fire ticks, fire animations, and lava damage are permanently suppressed.
- **Explosion & Current Proof:** Ignores TNT/Creeper blasts (`ignoreExplosion`), projectiles, fluid currents (`isPushedByFluid = false`), attacks, and pushing.
- **In-Game Capture:** Even in deep craters and survival caves, your custom-skinned corpse stays safely in place until you recover your items and bury it.

<p align="center">
  <img src="./docs/images/ingame_corpse_screenshot.jpg" alt="In-game NeoForge 1.21.1 screenshot of a fallen custom-skinned player corpse resting safely in a crater" width="100%" />
</p>

---

## Visual Guardian Soul States

| Corpse State | Soul Appearance | Meaning |
| :---: | :--- | :--- |
| **Has Loot** | Vibrant glowing cyan-blue spirit + full swirling ribbons + soft mist column | Items are waiting inside for recovery |
| **Empty (Unburied)** | Calm pale lavender-blue glow + gentler ribbons *(no mist column)* | Loot has been recovered; ready to bury |
| **Owner-Protected** | Warm aqua-gold tint *(visible to other players)* | Protected by the owner's loot timer |
| **Buried** | Spirit spirals upward with `SOUL`, `END_ROD` & chimes, leaving a Grave | Body is laid to rest peacefully |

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
| **4 — Persistent Grave** | **When buried** *(optional auto timer)* | Carved stone headstone block with floating `R.I.P. <Player>` nameplate | **100% Safe** |

> **Never deletes loot.** By default, the corpse and its floating animated soul stay until you manually bury the body (with a shovel or the **Bury** button). Decay and grave conversion only change the visual monument—every single item remains recoverable until someone claims it.

---

## Key Features

- **Floating 3D Animated Guardian Soul (Zero External Deps, `< 16 KB` VRAM):** Custom native Minecraft `ModelPart` voxel spirit with bright fullbright square eyes, flickering flame crest, swaying arms, 3-segment curved ghostly tail, **2 swirling cyan-violet energy ribbons**, **4 orbiting mini wisps**, a **rotating pixel rune circle** on the ground, and a subtle vertical mist column when items remain—smoothly facing nearby players.
- **Rest-in-Peace Burial Ascent:** Burying a corpse with a shovel (or the GUI **Bury** button) releases the soul in an ascending spiral of `SOUL` / `SOUL_FIRE_FLAME` / `END_ROD` particles with soft `SOUL_ESCAPE` and amethyst chimes.
- **100% Anti-Drown, Anti-Burn & Explosion-Proof:** Floats safely on water surfaces, hovers above lava surfaces (even if lava flows onto the body later), suppresses all fire ticks/animations/lava damage, ignores explosions, projectiles, and fluid currents, and rescues void deaths onto a safe cobblestone platform.
- **Exact Skin & Model Fidelity:** Resolves every dead player's real Minecraft skin using native `ResolvableProfile` + `SkinManager` caching (zero custom HTTP downloaders, works offline after the player logs out). Supports both **classic Steve (4px)** and **slim Alex (3px)** arm models.
- **Equipped Armor & Dyed Leather Support:** Renders helmets, chestplates, leggings, and boots—including custom **dyed leather armor** colors—accurately matched to every pose and decay stage.
- **5 Grounded Death Poses + Smooth Settling Animation:** Randomly chooses **Back Death**, **Face Down**, **Side Death**, **Kneeling Death**, or **Combat Death**, playing a smooth 20-tick settling drop with subtle dust particles on impact.
- **Zero-Dupe, Zero-Loss 41-Slot Recovery:** Captures **main inventory (27)**, **hotbar (9)**, **armor (4)**, **offhand (1)**, and even **GUI cursor-carried items** atomically on death. Respects `keepInventory`, spectator mode, and *Curse of Vanishing*.
- **Server-Authoritative Recovery GUI:** Right-click any corpse or grave to view the dead player's **skin face portrait**, name, decay/grave status, death coordinates, all 41 withdrawal-only slots, a **Take All** button (auto-equips empty armor/offhand slots first, leaves overflow safely), and a **Bury** button.
- **Configurable UUID Loot Protection:** Default `OWNER_THEN_PUBLIC` locks loot to the owner for `5 minutes` (`300s`), then opens it to others. Also supports `OWNER_ONLY`, `TEAM_OR_OWNER`, and `PUBLIC` (operators can always bypass). Protected graves cannot be mined by unauthorized players.
- **Shovel Burial & Persistent Headstones:** Right-click a corpse with any **Shovel** (or click **Bury**) to immediately convert it into a decorative **Grave Block** with zero idle entity-ticking lag and full chunk/restart persistence.
- **Lightweight Ambient Chime & Death History:** Optional soft amethyst chime when standing near an unburied corpse plus persistent overworld death logs (`20` entries per player).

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
| `corpseLifetimeMinutes` | `60` | Minutes until automatic conversion into a **Grave** (when `graveConversionEnabled = true`). |
| `graveConversionEnabled` | `false` | Auto-convert expired corpses into graves (`false` = soul floats until manually buried). |
| `burialEnabled` | `true` | Allow burying corpses via Shovel or the GUI **Bury** button. |
| `safePlacementEnabled` | `true` | Rescue corpses from void, water, and lava onto safe ground/surface. |
| `floatOnFluids` | `true` | Float corpses safely on water and hover above lava so items never drown or burn. |
| `notifyCoordinatesOnDeath` | `true` | Send death coordinates and dimension to the player in chat. |
| `spawnOnEmptyInventory` | `false` | Spawn a corpse even when the player died with zero items. |
| `autoDespawnEmptySeconds` | `0` | Seconds before an empty corpse disappears (`0` = stay until buried/expired). |

### Client (Visuals)
| Key | Default | Description |
| :--- | :---: | :--- |
| `deathAnimationEnabled` | `true` | Play the 20-tick falling/settling animation on spawn. |
| `armorRenderingEnabled` | `true` | Render equipped armor (including dyed leather) on corpses. |
| `animatedSoulEnabled` | `true` | Render the glowing 3D animated floating soul spirit, swirling ribbons & wisps. |
| `soulRuneCircleEnabled` | `true` | Render the rotating glowing cyan pixel rune circle beneath unburied corpses. |
| `soulMistBeamEnabled` | `true` | Render a subtle vertical cyan mist column above corpses that still hold items. |
| `soulAmbientSoundEnabled` | `true` | Play a soft amethyst chime occasionally when near an unburied corpse. |
| `soulParticlesEnabled` | `true` | Show subtle floating soul marker particles above corpses. |
| `soulParticleIntervalTicks` | `12` | Ticks between soul marker particles (higher = lighter on FPS). |

---

## Installation

1. Requires **Minecraft `1.21.1`**, **NeoForge `21.1.174+`**, and **Java 21**.
2. Drop [`lastremains-1.0.0.jar`](../exports/lastremains-1.0.0.jar) into your `mods/` folder.
3. No extra library mods required! Works completely standalone **and** alongside **Broken Seal** & **Create**.
4. *(Multiplayer)* Install the same `lastremains-1.0.0.jar` on both the server and all clients.

---

## Author

Created by **[Abdur (`AbdurRhaman-Dev-AI`)](https://github.com/AbdurRhaman-Dev-AI)**.
