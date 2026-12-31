# Void wildlife (butterfly, firefly, beetle): changes to existing files

## src/main/java/com/abdur/necromancy/NecromancyMod.java
In the constructor, after `com.abdur.necromancy.registry.ModVoid.register(modEventBus);`:

    com.abdur.necromancy.wildlife.Wildlife.register(modEventBus);

## src/main/java/com/abdur/necromancy/registry/ModCreativeTabs.java
After the `ModVoid.TAB_ITEMS.forEach(...)` line:

    com.abdur.necromancy.wildlife.Wildlife.TAB_ITEMS.forEach(item -> output.accept(item.get()));

## src/main/resources/assets/necromancy/lang/en_us.json

    "entity.necromancy.void_butterfly": "Void Butterfly",
    "entity.necromancy.void_firefly": "Void Firefly",
    "entity.necromancy.void_beetle": "Void Beetle",
    "item.necromancy.void_butterfly_spawn_egg": "Void Butterfly Spawn Egg",
    "item.necromancy.void_firefly_spawn_egg": "Void Firefly Spawn Egg",
    "item.necromancy.void_beetle_spawn_egg": "Void Beetle Spawn Egg"

Nothing else: spawning is in the new biome modifier, client setup subscribes itself.
