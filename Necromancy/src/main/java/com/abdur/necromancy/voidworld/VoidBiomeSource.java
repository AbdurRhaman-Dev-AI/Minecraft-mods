package com.abdur.necromancy.voidworld;

import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.voidvillage.VoidVillage;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.MapLike;
import com.mojang.serialization.RecordBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Random;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.neoforged.fml.ModList;

final class VoidBiomeSource extends BiomeSource {
    static final ResourceKey<Biome> FALLBACK = key("necromancy", "shattered_void");
    private static final String[] BETTER_END = {
            "amber_land", "blossoming_spires", "chorus_forest", "crystal_mountains", "dragon_graveyards",
            "dry_shrubland", "dust_wastelands", "empty_aurora_cave", "empty_end_cave", "empty_smaragdant_cave",
            "flower_islets", "foggy_mushroomland", "glowing_grasslands", "ice_starfield", "jade_cave",
            "lantern_woods", "lush_aurora_cave", "lush_smaragdant_cave", "megalake", "megalake_grove",
            "neon_oasis", "painted_mountains", "shadow_forest", "sulphur_springs", "umbra_valley",
            "umbrella_jungle", "waterfall_ponds"
    };

    static final MapCodec<VoidBiomeSource> CODEC = new MapCodec<>() {
        @Override public <T> DataResult<VoidBiomeSource> decode(DynamicOps<T> ops, MapLike<T> input) {
            if (!(ops instanceof RegistryOps<?> registry))
                return DataResult.error(() -> "Void biome source requires registry context");
            return registry.getter(Registries.BIOME).map(getter -> DataResult.success(new VoidBiomeSource(getter)))
                    .orElseGet(() -> DataResult.error(() -> "Missing biome registry"));
        }
        @Override public <T> RecordBuilder<T> encode(VoidBiomeSource source, DynamicOps<T> ops, RecordBuilder<T> prefix) {
            return prefix;
        }
        @Override public <T> Stream<T> keys(DynamicOps<T> ops) { return Stream.empty(); }
    };

    final Holder<Biome> fallback;
    final List<Holder<Biome>> imported;
    final BetterEndTerrain terrain;
    private final Map<ResourceKey<Biome>, Holder<Biome>> importedByKey;
    private volatile List<Site> sites = List.of(new Site(0, 0, 48));
    private record Site(int x, int z, int radius) {}
    private volatile long worldSeed;
    private final ThreadLocal<VillageCell> villageCells = ThreadLocal.withInitial(VillageCell::new);
    private static final class VillageCell {
        int x = Integer.MIN_VALUE, z = Integer.MIN_VALUE;
        long seed;
        VoidVillage.Site village;
    }

    private VoidBiomeSource(HolderGetter<Biome> getter) {
        fallback = getter.getOrThrow(FALLBACK);
        List<Holder<Biome>> available = new ArrayList<>();
        if (ModList.get().isLoaded("betterend"))
            for (String name : BETTER_END)
                getter.get(key("betterend", name)).ifPresent(available::add);
        imported = List.copyOf(available);
        Map<ResourceKey<Biome>, Holder<Biome>> byKey = new HashMap<>();
        for (Holder<Biome> biome : imported)
            byKey.put(biome.unwrapKey().orElseThrow(), biome);
        importedByKey = Map.copyOf(byKey);
        terrain = imported.isEmpty() ? null : new BetterEndTerrain(this);
    }

    static ResourceKey<Biome> key(String namespace, String name) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(namespace, name));
    }

    void bind(long seed, Climate.Sampler sampler) {
        if (terrain == null)
            return;
        worldSeed = seed;
        List<Site> reserved = new ArrayList<>();
        VoidVillage.Site first = VoidVillage.first(seed);
        reserved.add(new Site(first.x(), first.z(), 100));
        double outpostAngle = new Random(seed ^ "voidoutposts".hashCode()).nextDouble();
        for (Outposts.Site outpost : Outposts.of("void"))
            add(reserved, (outpostAngle + outpost.turn()) * Math.PI * 2, outpost.distance(), 40);
        reserved.add(new Site(0, 0, 48));
        double heading = new Random(seed ^ "void".hashCode()).nextDouble() * Math.PI * 2;
        add(reserved, heading, 640, 120);
        add(reserved, heading + .5, 230, 72);
        add(reserved, heading - .8, 330, 40);
        add(reserved, heading + 1.7, 330, 40);
        double beacons = new Random(seed ^ "beacons".hashCode()).nextDouble() * Math.PI * 2;
        for (int i = 0; i < 3; i++)
            add(reserved, beacons + Math.PI * 2 * i / 3, 300, 24);
        for (int i = 0; i < 2; i++)
            add(reserved, beacons + Math.PI / 3 + Math.PI * i, 420, 105);
        sites = List.copyOf(reserved);
        terrain.bind(seed, sampler);
    }

    private static void add(List<Site> sites, double angle, int distance, int radius) {
        sites.add(new Site((int) (Math.cos(angle) * distance), (int) (Math.sin(angle) * distance), radius));
    }

    double reserve(int x, int z) {
        double weight = 0;
        if (Math.abs((long) x) <= 1000 && Math.abs((long) z) <= 1000) {
            List<Site> localSites = sites;
            for (int i = 0; i < localSites.size(); i++) {
                Site site = localSites.get(i);
                double dx = x - site.x(), dz = z - site.z();
                double distSq = dx * dx + dz * dz;
                double outer = site.radius() + 24;
                if (distSq < outer * outer) {
                    double r = site.radius();
                    if (distSq <= r * r)
                        return 1.0;
                    double w = (outer - Math.sqrt(distSq)) / 24.0;
                    if (w > weight)
                        weight = w;
                }
                double sx = site.x(), sz = site.z();
                double lengthSquared = sx * sx + sz * sz;
                if (lengthSquared > 0) {
                    double along = (x * sx + z * sz) / lengthSquared;
                    if (along < 0) along = 0;
                    else if (along > 1) along = 1;
                    double px = x - along * sx, pz = z - along * sz;
                    double pathDistSq = px * px + pz * pz;
                    if (pathDistSq < 26 * 26) {
                        if (pathDistSq <= 12 * 12)
                            return 1.0;
                        double w = (26.0 - Math.sqrt(pathDistSq)) / 14.0;
                        if (w > weight)
                            weight = w;
                    }
                }
            }
        }
        int cellX = Math.floorDiv(x, 768), cellZ = Math.floorDiv(z, 768);
        VillageCell cell = villageCells.get();
        if (cell.seed != worldSeed || cell.x != cellX || cell.z != cellZ) {
            cell.seed = worldSeed;
            cell.x = cellX;
            cell.z = cellZ;
            cell.village = VoidVillage.inCell(worldSeed, cellX, cellZ);
        }
        if (cell.village != null) {
            double dx = x - cell.village.x(), dz = z - cell.village.z();
            double distSq = dx * dx + dz * dz;
            if (distSq < 124 * 124) {
                if (distSq <= 100 * 100)
                    return 1.0;
                double w = (124.0 - Math.sqrt(distSq)) / 24.0;
                if (w > weight)
                    weight = w;
            }
        }
        return weight;
    }

    @Override protected MapCodec<? extends BiomeSource> codec() { return CODEC; }

    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(Stream.of(fallback), imported.stream());
    }

    @Override public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        if (terrain == null || y < 0 || y >= 64 || reserve(x * 4, z * 4) > .5)
            return fallback;
        Holder<Biome> selected = terrain.biome(x, y, z);
        // Occasional surface pockets retain natural groves even far from the
        // reserved landmarks, while leaving BetterEnd's cave biomes below them.
        long grove = worldSeed ^ (Math.floorDiv(x, 16) * 341873128712L) ^ (Math.floorDiv(z, 16) * 132897987541L);
        grove ^= grove >>> 33;
        grove *= 0xff51afd7ed558ccdL;
        grove ^= grove >>> 33;
        if (y >= 12 && Math.floorMod(grove, 11) == 0)
            return fallback;
        Holder<Biome> importedBiome = selected.unwrapKey().map(importedByKey::get).orElse(null);
        if (importedBiome != null)
            return importedBiome;
        // Keep the Necromancy groves and their spawning biome on the barren islands.
        return fallback;
    }
}
