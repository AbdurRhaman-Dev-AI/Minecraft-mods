package com.abdur.necromancy.voidworld;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.structure.StructureSet;

/** Resolves optional worldgen data at decode time, keeping all saved references local. */
public final class VoidChunkGenerator extends NoiseBasedChunkGenerator {
    private static final MapCodec<Holder<NoiseGeneratorSettings>> SETTINGS =
            NoiseGeneratorSettings.CODEC.fieldOf("settings");
    public static final MapCodec<VoidChunkGenerator> CODEC = new MapCodec<>() {
        @Override public <T> DataResult<VoidChunkGenerator> decode(DynamicOps<T> ops, MapLike<T> input) {
            return SETTINGS.decode(ops, input).flatMap(settings ->
                    VoidBiomeSource.CODEC.decode(ops, input).flatMap(source -> {
                        try {
                            return DataResult.success(new VoidChunkGenerator(settings, source, (RegistryOps<?>) ops));
                        } catch (ReflectiveOperationException | IllegalStateException e) {
                            return DataResult.error(() -> "Cannot resolve BetterEnd Void settings: " + e.getMessage());
                        }
                    }));
        }
        @Override public <T> RecordBuilder<T> encode(VoidChunkGenerator generator, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            return SETTINGS.encode(generator.originalSettings, ops, prefix);
        }
        @Override public <T> Stream<T> keys(DynamicOps<T> ops) { return SETTINGS.keys(ops); }
    };

    private final Holder<NoiseGeneratorSettings> originalSettings;
    private final VoidBiomeSource source;
    private final java.util.Map<String, WeightedRandomList<MobSpawnSettings.SpawnerData>> spawnCache = new java.util.concurrent.ConcurrentHashMap<>();

    private VoidChunkGenerator(Holder<NoiseGeneratorSettings> originalSettings, VoidBiomeSource source,
            RegistryOps<?> registry) throws ReflectiveOperationException {
        super(source, settings(originalSettings, source, registry));
        this.originalSettings = originalSettings;
        this.source = source;
    }

    @Override protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    /** Called by WorldWeaver's optional generator mixin; our settings already include the assigned rules. */
    public void wover_injectSurfaceRules(Registry<LevelStem> dimensions, ResourceKey<LevelStem> dimension) {
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState randomState, long seed) {
        source.bind(seed, randomState.sampler());
        return super.createState(sets, randomState, seed);
    }

    @Override
    public WeightedRandomList<MobSpawnSettings.SpawnerData> getMobsAt(Holder<Biome> biome, StructureManager structures,
            MobCategory category, BlockPos pos) {
        var local = super.getMobsAt(biome, structures, category, pos);
        if (source.terrain == null || biome.equals(source.fallback))
            return local;
        // Preserve structure-specific spawn overrides as well as the original Void wildlife.
        if (local != biome.value().getMobSettings().getMobs(category))
            return local;
        String cacheKey = biome.unwrapKey().map(k -> k.location().toString()).orElse("") + "|" + category.name();
        return spawnCache.computeIfAbsent(cacheKey, k -> {
            List<MobSpawnSettings.SpawnerData> combined = new ArrayList<>(local.unwrap());
            combined.addAll(source.fallback.value().getMobSettings().getMobs(category).unwrap());
            return WeightedRandomList.create(combined);
        });
    }

    private static Holder<NoiseGeneratorSettings> settings(Holder<NoiseGeneratorSettings> original,
            VoidBiomeSource source, RegistryOps<?> registry) throws ReflectiveOperationException {
        if (source.terrain == null)
            return original;
        NoiseGeneratorSettings base = original.value();
        NoiseRouter old = base.noiseRouter();
        DensityFunction density = DensityFunctions.interpolated(source.terrain);
        NoiseRouter router = new NoiseRouter(old.barrierNoise(), old.fluidLevelFloodednessNoise(),
                old.fluidLevelSpreadNoise(), old.lavaNoise(), old.temperature(), old.vegetation(),
                old.continents(), DensityFunctions.endIslands(0), old.depth(), old.ridges(), source.terrain, density,
                old.veinToggle(), old.veinRidged(), old.veinGap());
        List<SurfaceRules.RuleSource> rules = new ArrayList<>();
        rules.add(SurfaceRules.ifTrue(SurfaceRules.isBiome(VoidBiomeSource.FALLBACK),
                SurfaceRules.sequence(base.surfaceRule(), SurfaceRules.state(Blocks.DEEPSLATE.defaultBlockState()))));
        // The normal WorldWeaver End hook does not own this dimension. Read the
        // very same assigned rules from its registry and scope each to its biome.
        Class<?> ruleRegistry = Class.forName("org.betterx.wover.surface.api.SurfaceRuleRegistry");
        @SuppressWarnings("unchecked")
        ResourceKey<Registry<Object>> ruleKey = (ResourceKey<Registry<Object>>) ruleRegistry
                .getField("SURFACE_RULES_REGISTRY").get(null);
        var getter = registry.getter(ruleKey).orElseThrow(() -> new IllegalStateException("Missing WorldWeaver surface rules"));
        Class<?> assigned = Class.forName("org.betterx.wover.surface.api.AssignedSurfaceRule");
        for (Holder<Biome> biome : source.imported) {
            ResourceKey<Biome> key = biome.unwrapKey().orElseThrow();
            Object rule = getter.getOrThrow(ResourceKey.create(ruleKey, key.location())).value();
            SurfaceRules.RuleSource material = (SurfaceRules.RuleSource) assigned.getField("ruleSource").get(rule);
            rules.add(SurfaceRules.ifTrue(SurfaceRules.isBiome(key), material));
        }
        rules.add(SurfaceRules.state(Blocks.END_STONE.defaultBlockState()));
        return Holder.direct(new NoiseGeneratorSettings(base.noiseSettings(), Blocks.END_STONE.defaultBlockState(),
                Blocks.AIR.defaultBlockState(), router, SurfaceRules.sequence(rules.toArray(SurfaceRules.RuleSource[]::new)),
                base.spawnTarget(), base.seaLevel(), base.disableMobGeneration(), false, false, base.useLegacyRandomSource()));
    }
}
