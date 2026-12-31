# Necromancy (`v2.2.0`)

A shadow-forged 4-Act adventure & boss mod for **Minecraft 1.21.1** (**NeoForge 21.1.267**), with **GeckoLib 4.9.6** bundled via Jar-in-Jar.

## Credits & Co-Authors (50/50 Credit)

This project is equally credited to both creators:

- **[Abdur (`AbdurRhaman-Dev-AI`)](https://github.com/AbdurRhaman-Dev-AI)** — Mod Architecture, Gameplay Systems, Realms, Story, AI & Engineering (**50%**)
- **[Abdullah Al Kafi (`abdullahalkafi-dev`)](https://github.com/abdullahalkafi-dev)** — Boss 3D Models & Visual Design (**50%**)

## Features

- **4-Act Campaign & 4 Custom Realms**
  - Act I — **Frost Pastel Realm** (*Frost Queen*)
  - Act II — **Demon Realm** (*Demon General* & *Masked Wanderer* shrine trial)
  - Act III — **Ancient Temple Realm** (*Ancient Guardian*)
  - Act IV — **Void Realm** (*Red Leviathan*, *Golden Leviathan*, and *Void Leviathan*)
- **4 Legendary Bosses (72 Abilities Total)**
  - Escalating 3-level fights with 3 phases per level, telegraphed ground warnings, custom voice lines & music, stagger windows, anti-cheese repositioning, and multiplayer toughness scaling.
  - See [BOSS_DESIGN.md](./BOSS_DESIGN.md) and [BOSS_CATALOGUE.txt](./BOSS_CATALOGUE.txt) for boss design details.
- **62 Living Mobs & NPCs** (64 registered EntityTypes including projectiles)
  - 4 Main Bosses, 3 Mini-Bosses, 3 Giant Apex creatures (*Demon Leviathan*, *Void Jellykraken*, *Hell Phoenix*), 18 realm creatures, 3 tameable companions (*Hell Wolf*, *Demon Wolf*, *Guardian Dragon Hatchling*), 5 aquatic/ambient species, 21 friendly village NPCs, 2 village defenders, and 3 temporary summons.
- **Necro Arsenal & Story Gear**
  - Sculpted 3D Necromancy Scythe, Inferno Katana, eight animated gear sets (weapons, tools, armor, wings, and crates with soul abilities), custom counter-potions (`Sundered`, `Rootbane`, `Stillness`, `Cinder Ward`), and ending relic pedestals.
- **Overworld Flower Density & Regrowth Limiter**
  - Thins dense Overworld flower & `more_orn_plants` ornamental-plant generation on newly generated chunks and strictly limits regrowth in areas cleared by players (while leaving saplings, crops, and manual planting untouched).
  - Commands / GameRules:
    - `/clearflowers [radius]` — Clears flowers & ornamental plants within `1`–`128` blocks (default `32`, OP level 2) and marks the area to limit regrowth.
    - `/gamerule necromancyFlowerLimit <n>` — Controls maximum automatic local flower density (default `2`; `0` disables automatic generation and regrowth).

## Requirements

- **Minecraft:** `1.21.1`
- **NeoForge:** `[21.1,)` (developed against `21.1.267`)
- **Required Mod:** `GodTech: Ascension` (`[3.0,)`) — used by Arsenal recipes
- **Bundled:** `GeckoLib 4.9.6` (Jar-in-Jar, no separate install needed)
- **Optional Integrations:** JEI, Just Enough Resources (JER), BetterEnd, BetterNether, Stellarity, TerraBlender, More Ornamental Plants, Aquamirae

## Building from Source

```bash
./gradlew build
```

Compiled JAR output: `build/libs/necromancy-2.2.0.jar`

## License

MIT License. See project metadata in `gradle.properties` and `src/main/resources/META-INF/neoforge.mods.toml`.
