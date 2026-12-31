# demonworld: prior integration notes and current world-generation rework

Historical integration instructions follow. The current source already includes the required DemonWorld registration. See the BetterNether rework section at the end for the current merge requirements.

## 1. `src/main/java/com/abdur/necromancy/NecromancyMod.java`
In the constructor, next to the other register calls:

```java
        com.abdur.necromancy.demonworld.DemonWorld.register(modEventBus);
```

## 2. `src/main/java/com/abdur/necromancy/registry/ModDemon.java` (bigger villages)
In `village()`, replace the last argument `ModDemon::villageExtras);` with:

```java
                (brush, floor) -> {
                    com.abdur.necromancy.demonworld.DemonTown.build(brush, floor);
                    villageExtras(brush, floor);
                });
```

## 3. `src/main/java/com/abdur/necromancy/realm/MoreVillages.java` (the three further demon villages)
In `build`, at the start of the extras lambda (before `if (kind == 0)`):

```java
                    if (id.equals("demon"))
                        com.abdur.necromancy.demonworld.DemonTown.build(b, floor);
```

## 4. `registry/ModCreativeTabs.java`
```java
                                com.abdur.necromancy.demonworld.DemonWorld.TAB_ITEMS.forEach(item -> output.accept(item.get()));
```

## 5. `assets/necromancy/lang/en_us.json`
```json
  "block.necromancy.demonworld_scarlet_log": "Scarlet Log",
  "block.necromancy.demonworld_scarlet_leaves": "Scarlet Leaves",
  "block.necromancy.demonworld_ember_silt": "Ember Silt",
  "block.necromancy.demonworld_scarlet_moss": "Scarlet Moss",
  "block.necromancy.demonworld_blood_lantern": "Blood Lantern Flower",
  "block.necromancy.demonworld_ember_reed": "Ember Reed",
  "block.necromancy.demonworld_ember_weed": "Ember Weed",
  "block.necromancy.demonworld_blood_vine": "Blood Vine"
```

## 6. Vanilla tags (append to "values")
- `data/minecraft/tags/block/leaves.json`: `"necromancy:demonworld_scarlet_leaves"`
- `data/minecraft/tags/block/logs.json`: `"necromancy:demonworld_scarlet_log"`
- `data/minecraft/tags/block/dirt.json`: `"necromancy:demonworld_scarlet_moss"`
- `data/minecraft/tags/block/mineable/axe.json`: `"necromancy:demonworld_scarlet_log"`
- `data/minecraft/tags/block/mineable/shovel.json`: `"necromancy:demonworld_ember_silt", "necromancy:demonworld_scarlet_moss"`

## Biome ids
Kept: `necromancy:crimson_province`. Added: `necromancy:scarlet_forest`, `necromancy:ember_marsh`,
`necromancy:ashen_highlands`. Wolf, leviathan and jellykraken spawns for the new three are in the new file
`neoforge/biome_modifier/demonworld_spawns.json`. Anything else keyed to `crimson_province` alone should list them too.

## Already edited (Demon Realm's own files)
`demon/DemonPlaces.java` builds the castle around the war court; `demon/DemonStory.java` keeps road places farther
from it (40 to 72); the dimension, noise settings and crimson_province biome are rewritten by
`scripts/build_demonworld_assets.py`.

## BetterNether world-generation rework

The existing constructor call in `NecromancyMod.java` is sufficient. Keep it exactly once:

```java
        com.abdur.necromancy.demonworld.DemonWorld.register(modEventBus);
```

`DemonWorld.register` now registers `necromancy:demon_biomes` in the biome-source registry and `necromancy:demon_terrain` in the chunk-generator registry. No further changes are needed in `NecromancyMod.java`, `neoforge.mods.toml`, `en_us.json` or `build.gradle` for this integration.

Use BetterNether-New-Dawn 21.0.36 as a separate jar, alongside its declared dependencies BCLib 21.0.37, WorldWeaver 21.0.38 and WunderLib 21.0.12. The inspected BetterNether jar is in the adjacent `scratchpad/jars` folder; the dependency jars are in `scratchpad/packmods`. No assets or data from those jars were copied into Necromancy.

The demon biome source looks up all 23 BetterNether biome IDs in the loaded registry. Real biome holders retain their original placed features, spawns and structure tags. WorldWeaver 21.0.38 injects its registered surface rules for the biome source into the active noise generator settings in every dimension, so BetterNether's own ground blocks support its original plants and template trees. The inspected tree placements scan each dry floor layer and use the WorldWeaver Nether terrain tag, with relative height ranges. The integrated settings combine the previous open terrain envelope with vanilla Nether 3D noise and keep the sea level at 63 with water as the default fluid. Lake and river noises select the native red-water marsh, with deeper channels for the aquatic giants. Under dry BetterNether land the generator drains cave water between Y=32 and the demon sea level before applying surface rules. This gives Nether floor and ceiling features dry layers at their expected height while the native river and lake biomes retain the red water. BetterNether's city starts at Y=35 and its cave piece explicitly supports dimensions without ceilings. Its registered lava features and lava-lake structure remain eligible in its biomes, although placements that require a continuous lava sea may be uncommon.

The generator reserves dry terrain under the landing, arena, main village, further villages, trial and deposit using the same seed-derived positions as the existing realm builders. It keeps external structure bounding boxes clear of those sites and the story road. Castle and town foundations reach deeper water beds, and the castle bridge has a stepped approach. The story builders and mob behavior remain as before.

Without BetterNether biomes the generator selects the original noise settings and the original four climate entries. All JSON registry references belong to Minecraft or Necromancy. There is no hard dependency on BetterNether classes or data at load time.

Verification for the merge builder: check both mod configurations using fresh worlds. In the integrated world, locate the imported biomes, confirm actual tree templates, flora and structures, inspect red-water depth and aquatic spawns, and travel from the portal to the villages and castle. Check upside-down forest and ceiling structures in dry cave pockets. Existing chunks and already serialized dimension generators require a fresh world or an explicit migration to see the rework. Neither Gradle nor Minecraft was run for this change.
