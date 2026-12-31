# Grove integration

## Java

In `src/main/java/com/abdur/necromancy/NecromancyMod.java`, after the existing `ModVoid.register(modEventBus)` call, add:

```java
        com.abdur.necromancy.grove.GroveRegistry.register(modEventBus);
```

In `src/main/java/com/abdur/necromancy/registry/ModCreativeTabs.java`, after the ModVoid tab entry, add:

```java
                                com.abdur.necromancy.grove.GroveRegistry.TAB_ITEMS.forEach(item -> output.accept(item.get()));
```

The client particle subscriber discovers itself automatically.

## Void biome

In `src/main/resources/data/necromancy/worldgen/biome/shattered_void.json`, in the vegetation feature array (index 9), replace the entry `"necromancy:void_tree"` with `"necromancy:grove_cluster"`. Leave the spire and bloom features in the array.

## Vanilla block tags

Append these four values to `src/main/resources/data/minecraft/tags/block/leaves.json`:

```json
"necromancy:grove_aurora_leaves",
"necromancy:grove_sakura_leaves",
"necromancy:grove_crystal_leaves",
"necromancy:grove_eclipse_leaves"
```

Create or append to `src/main/resources/data/minecraft/tags/block/logs.json` (replace false):

```json
"necromancy:grove_aurora_log",
"necromancy:grove_sakura_log",
"necromancy:grove_crystal_log",
"necromancy:grove_eclipse_log"
```

Create or append to `src/main/resources/data/minecraft/tags/block/mineable/axe.json` (replace false):

```json
"necromancy:grove_aurora_log",
"necromancy:grove_sakura_log",
"necromancy:grove_crystal_log",
"necromancy:grove_eclipse_log",
"necromancy:grove_aurora_planks",
"necromancy:grove_sakura_planks",
"necromancy:grove_crystal_planks",
"necromancy:grove_eclipse_planks",
"necromancy:grove_aurora_root",
"necromancy:grove_sakura_root",
"necromancy:grove_crystal_root",
"necromancy:grove_eclipse_root"
```

## Language

Append the following entries inside `src/main/resources/assets/necromancy/lang/en_us.json`:

```json
"block.necromancy.grove_aurora_log": "Void Aurora Log",
"block.necromancy.grove_aurora_leaves": "Void Aurora Leaves",
"block.necromancy.grove_aurora_planks": "Void Aurora Planks",
"block.necromancy.grove_aurora_sapling": "Void Aurora Sapling",
"block.necromancy.grove_aurora_root": "Void Aurora Crystal Root",
"block.necromancy.grove_aurora_vine": "Void Aurora Vine",
"block.necromancy.grove_sakura_log": "Void Sakura Log",
"block.necromancy.grove_sakura_leaves": "Void Sakura Leaves",
"block.necromancy.grove_sakura_planks": "Void Sakura Planks",
"block.necromancy.grove_sakura_sapling": "Void Sakura Sapling",
"block.necromancy.grove_sakura_root": "Void Sakura Crystal Root",
"block.necromancy.grove_crystal_log": "Void Crystal Log",
"block.necromancy.grove_crystal_leaves": "Void Crystal Leaves",
"block.necromancy.grove_crystal_planks": "Void Crystal Planks",
"block.necromancy.grove_crystal_sapling": "Void Crystal Sapling",
"block.necromancy.grove_crystal_root": "Void Crystal Root",
"block.necromancy.grove_eclipse_log": "Void Eclipse Log",
"block.necromancy.grove_eclipse_leaves": "Void Eclipse Leaves",
"block.necromancy.grove_eclipse_planks": "Void Eclipse Planks",
"block.necromancy.grove_eclipse_sapling": "Void Eclipse Sapling",
"block.necromancy.grove_eclipse_root": "Void Eclipse Crystal Root"
```

The grove uses the current Void Turf and blackstone surface. Minecraft block light is scalar; colour is supplied by textures and full-bright particles. The Void's fixed night activates the higher particle frequency. Tree foliage can fill small holes; vine geometry is static.
