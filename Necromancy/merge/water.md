# water: changes needed in existing files

## `src/main/java/com/abdur/necromancy/NecromancyMod.java`
Add in the constructor, next to the other register calls:

```java
        com.abdur.necromancy.water.WaterLife.register(modEventBus);
```

## `src/main/resources/assets/necromancy/lang/en_us.json`
```json
  "entity.necromancy.abyssal_fish": "Abyssal Fish",
  "entity.necromancy.abyssal_lanternfish": "Abyssal Lanternfish",
  "item.necromancy.abyssal_fish_spawn_egg": "Abyssal Fish Spawn Egg",
  "item.necromancy.abyssal_lanternfish_spawn_egg": "Abyssal Lanternfish Spawn Egg",
  "block.necromancy.abyss_glow": "Lantern Glow"
```

## Optional: `registry/ModCreativeTabs.java`
The eggs are already in the vanilla spawn egg tab. To list them in the mod tab too, accept
`com.abdur.necromancy.water.WaterLife.FISH_EGG.get()` and `WaterLife.LANTERNFISH_EGG.get()`.

Nothing else: client renderers subscribe themselves; the spawns are in the new file
`data/necromancy/neoforge/biome_modifier/water_spawns.json` (biome `necromancy:frost_pastel`).
