# Giants integration

In `src/main/java/com/abdur/necromancy/NecromancyMod.java`, in the constructor alongside the other entity registries, add:

```java
com.abdur.necromancy.giants.ModGiants.register(modEventBus);
```

In `src/main/java/com/abdur/necromancy/registry/ModCreativeTabs.java`, in the Necromancy tab displayItems callback, add:

```java
com.abdur.necromancy.giants.ModGiants.SPAWN_EGGS.forEach(item -> output.accept(item.get()));
```

In `src/main/resources/assets/necromancy/lang/en_us.json`, add the following entries to the existing object:

```json
"entity.necromancy.demon_leviathan": "Demon Leviathan",
"entity.necromancy.void_jellykraken": "Void Jellykraken",
"entity.necromancy.hell_phoenix": "Hell Phoenix",
"entity.necromancy.giant_summoned_jelly": "Void Jellyfish",
"item.necromancy.demon_leviathan_spawn_egg": "Demon Leviathan Spawn Egg",
"item.necromancy.void_jellykraken_spawn_egg": "Void Jellykraken Spawn Egg",
"item.necromancy.hell_phoenix_spawn_egg": "Hell Phoenix Spawn Egg"
```

The three new biome modifiers are automatically loaded from data/necromancy/neoforge/biome_modifier. They refer to the currently existing demon and ancient dimension biomes, crimson_province and ancient_temple. Client render registration is autonomous through GiantsClient. All generated assets use the normal GeckoLib entity paths.
