# Minecraft-mods

A collection of individual Minecraft mods. Each mod lives in its own folder with its source code, documentation, and compiled `.jar` file.

## Mods

| Mod | Minecraft / Loader | Version | Description | Download |
| :--- | :--- | :--- | :--- | :--- |
| [GodTrades5050](./GodTrades5050/README.md) | `1.21.1` / NeoForge (`21.1.267`) | `2.0.0` | Gives every villager profession, wandering trader, and mob a 50/50 chance per trade slot (levels 1–5) to offer a God-level trade for `1` Emerald, plus Ricardo Milos NPC with Mixamo dances, Jukebox & gear. | [godtrades5050-2.0.0.jar](./GodTrades5050/godtrades5050-2.0.0.jar) |
| [GodTech: Ascension](./GodTechAscension/README.md) | `1.21.1` / NeoForge (`21.1.267`) | `3.0.0` | Sci-fi & Create kinetic mod: 1-block & `4×2×2` MK-V Arc Reactors (`1,474,560 su` + `100k FE/t`), Alloy Synthesizer, Exosuit (Goggles Helmet), Blaze Powder Jetpack (`km/h` + `km` HUD), Railgun, and `Hold [W]` guides. | [godtechascension-3.0.0.jar](./GodTechAscension/godtechascension-3.0.0.jar) |
| [Create Mod Addons](./CreateModAddons/README.md) | `1.21.1` / NeoForge (`[21.1.238,)`) | `1.0.0` | Single-JAR NeoForge Jar-in-Jar bundler combining all 26 server/client mods (Create, Create addons, Aeronautics, Sable, GodTech, GodTrades, JEI, Xaero's Minimap, Sodium, etc.) into one `createmodaddons-1.0.0.jar`. | Build via `./gradlew build` or GitHub Releases (>100 MB limit) |
| [Broken Seal (Necromancy)](./Necromancy/README.md) | `1.21.1` / NeoForge (`21.1.267`) | `2.2.0` | Clean 2-Mod setup by **Abdur** & **[Abdullah Al Kafi](https://github.com/abdullahalkafi-dev)** (50/50 co-credit — boss models): **`create-mod-1.0.0.jar`** (Create + addons + Iris/Sodium + GodTech + JEI + Xaero's) and **`broken-seal-2.2.0.jar`** (4 Legendary Bosses / 72 abilities, 62 mobs, 4 realms, 10 biomes, Overworld flower limiter, smooth cascade Tree Chopping, 2–3× rarer Overworld ice biomes, Frost-only Shipbreaker, toggleable **Bushy Trees** 3D leaf pack + Sodium smart Fancy leaves + biome/texture-matched **Falling Leaves** + Sodium/FerriteCore/EntityCulling/ImmediatelyFast + BetterEnd/BetterNether/Aquamirae/Ornamental Plants/Stellarity/JER). Low-end **8 GB RAM / integrated GPU** tuned with lazy GeckoLib caching & optimized textures. See **[INSTALL-GUIDE.txt](./INSTALL-GUIDE.txt)** for setup & friend-sharing instructions. Built via `build_two_mods.py`. | [necromancy-2.2.0.jar](./exports/necromancy-2.2.0.jar) (standalone) / [Install Guide](./INSTALL-GUIDE.txt) |

## Low-End / 8 GB RAM & Integrated GPU Optimization

- **Lazy GeckoLib Model Loading:** Broken Seal's 152 heavy `.geo.json` models (~118,483 cubes) load on demand using a 16-entry LRU + `SoftReference` cache instead of sitting in Java heap at startup.
- **55% Lower Texture VRAM:** Custom-mesh textures downscaled to `512×512`, entity/boss base + glowmask pairs capped at `256px` (fixing mismatched glowmasks), and lossless PNG optimization cut uncompressed RGBA memory from **`106.15 MB` → `47.22 MB`** (`141.19 MB` → `62.80 MB` with mipmaps).
- **Performance Mods in Both JARs:** Both `create-mod-1.0.0.jar` and `broken-seal-2.2.0.jar` bundle **Sodium**, **FerriteCore**, **EntityCulling**, and **ImmediatelyFast** standalone with identical canonical IDs so they deduplicate cleanly together.
- **Automatic First-Run Tuning (`EarlyLowSpecConfig` + `LowSpecTuner` v4):** Safely runs on both client and dedicated servers (multiline-safe TOML/INI, never creates stub configs for uninstalled mods). On `<= 4 GB` JVMs, applies **old 8 GB PC mode** (`RD=6`, `sim=5`, `mipmap=0`, `biomeBlend=0`, `clouds=OFF`, `entityShadows=false`, `Sodium leaves_quality=FANCY / threads=1 / render-ahead=1 / no-error-GL=false`, `Flywheel threads=1`, `EntityCulling distance=48`, `JEI tooltipSearchMode=REQUIRE_PREFIX` saving ~80–150 MB RAM, and `Xaero` terrain depth/slopes/flowers off), enables the toggleable **Broken Seal: Bushy Trees** 3D leaf resource pack once (respecting manual toggles afterward), adaptive GeckoLib LRU (`6` models pinned), `BossAuraLayer` skipping on `FAST` graphics, and gentle FPS-guarded **Falling Leaves** (skips cherry leaves, pauses `< 25 FPS` or `MINIMAL` particles).
- **Recommended RAM & JVM Flags for Old 8 GB RAM PCs:** Allocate **`3584 MB` (`-Xmx3584M`)** (or `4096 MB` max if nothing else is open) with:
  ```text
  -Xmx3584M -XX:+UseG1GC -XX:+UnlockExperimentalVMOptions -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M
  ```
