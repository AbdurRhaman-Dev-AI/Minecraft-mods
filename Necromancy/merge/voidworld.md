# Void world generation integration

## Existing mod registration

Keep the following line in NecromancyMod.java, which is already present in the current sources.

    com.abdur.necromancy.voidworld.VoidWorldRegistry.register(modEventBus);

That method now registers the generator and biome source codecs, in addition to the existing blocks and feature.

No build.gradle, language file or mandatory dependency changes are required. BetterEnd and its dependencies remain separate runtime jars. For optional load ordering, the integrator can append these entries to META-INF/neoforge.mods.toml.

    [[dependencies.necromancy]]
    modId = "betterend"
    type = "optional"
    versionRange = "[21.0.47,)"
    ordering = "AFTER"
    side = "BOTH"

    [[dependencies.necromancy]]
    modId = "wover"
    type = "optional"
    versionRange = "[21.0.38,)"
    ordering = "AFTER"
    side = "BOTH"

## Generator

The dimension JSON names only necromancy:void_realm. Without BetterEnd, the generator keeps the original noise settings, shattered_void biome, features and spawning. With BetterEnd 21.0.47 and WorldWeaver 21.0.38, it resolves the installed BetterEnd biomes and assigned surface rules from the registries.

The native BetterEnd terrain density function and WorldWeaver End biome source are called with the world seed and translated outer-island coordinates. BetterEnd's terrain fields and terrain cache are scoped under its own lock because its normal initialization only targets minecraft:the_end. This adapter uses the private fields of the supplied BetterEnd version and should be rechecked against any other release.

The selected biome holders provide the original BetterEnd features, carvers, mob spawn lists and structure biome tags. The generator adds the existing Necromancy spawn table for normal spawns and reserves the landing, fixed landmarks and village candidate areas with dry shelves. Additional patches of shattered_void retain the original groves and scenery. The original dimension type, sky, procedural builders and fallback biome JSON are preserved.

## Verification for the integrator

The changed Java files passed a source compilation with the existing NeoForge artifacts and the JDK, without Gradle or Minecraft. The actual installed-mod runtime, native terrain state isolation, registry decode, structure placement, cave surfaces and feature generation, reachable stairs and paths, multiplayer performance, and the dependency-free game tests still require validation. The private BetterEnd/WorldWeaver APIs were inspected in the supplied jars, rather than tested in a running world.

Use a fresh Void dimension for generation checks. Existing chunks retain their saved blocks, and a world whose saved dimension generator still names minecraft:noise needs its dimension definition updated before it can use the new generator. Do not reset an existing world or erase its structures as part of this merge.
