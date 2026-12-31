# Demon Wolf: changes to existing files

## src/main/java/com/abdur/necromancy/NecromancyMod.java
Add next to the other `register(modEventBus)` calls (use the bus variable of that class):

    com.abdur.necromancy.wolf.ModWolf.register(modEventBus);

## src/main/java/com/abdur/necromancy/registry/ModCreativeTabs.java
Add to the tab's displayed items:

    output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_BONE.get());
    output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_WOLF_ARMOR.get());
    output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_WOLF_EGG.get());

## src/main/resources/assets/necromancy/lang/en_us.json

    "entity.necromancy.demon_wolf": "Demon Wolf",
    "item.necromancy.demon_bone": "Demon Bone",
    "item.necromancy.demon_wolf_armor": "Demon Wolf Armor",
    "item.necromancy.demon_wolf_spawn_egg": "Demon Wolf Spawn Egg",

`pet.necromancy.stay` and `pet.necromancy.follow` are reused and already there.

## Nothing else
Client setup subscribes itself (client/wolf/WolfClient). Spawns, recipes and models are new files.
If another task adds a new biome to the demon dimension, add its id to
data/necromancy/neoforge/biome_modifier/add_demon_wolf_spawns.json ("biomes": [...]); this is written by
scripts/build_wolf_assets.py, so change it there too.
