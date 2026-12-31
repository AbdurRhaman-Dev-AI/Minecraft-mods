# Overworld integration

In `src/main/java/com/abdur/necromancy/NecromancyMod.java`, add inside the constructor:

```java
com.abdur.necromancy.overworld.OverworldRegistry.register(modEventBus);
```

Append to `src/main/resources/META-INF/neoforge.mods.toml`:

```toml
[[mixins]]
config = "necromancy.overworld.mixins.json"
```

The mixins add narrow climate regions in the standard Overworld preset and check only our two new jigsaw pools for steep terrain. They require the TOML entry.

Add to `src/main/resources/assets/necromancy/lang/en_us.json` as entries:

```json
"biome.necromancy.overworld_crimson_grove": "Crimson Blossom Grove",
"biome.necromancy.overworld_sakura_hills": "Sakura Hills"
```

New structure IDs `necromancy:overworld_village` and `necromancy:overworld_castle` work with `/locate structure`. The biome IDs above work with `/locate biome`.

No existing worldgen resource needs removal. Templates use vanilla material palettes; natural trees and garden processors resolve optional Ornamental Plants foliage by exact block ID at runtime. Generation uses vanilla jigsaw pieces and a terrain check. No new item textures are required.

The brief prohibits builds. Game tests have been added but compilation and in-game generation have not been run.

