package com.abdur.necromancy.demonworld;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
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
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Uses registered biomes, including their own features, spawns and structure tags. */
public final class DemonBiomeSource extends BiomeSource {
    public static final MapCodec<DemonBiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            RegistryOps.retrieveGetter(Registries.BIOME)).apply(instance, DemonBiomeSource::new));

    private static final String[] BETTER_NETHER = {
            "crimson_glowing_woods", "wart_forest", "nether_jungle", "nether_mushroom_forest", "gloomwood",
            "soul_plain", "bone_reef", "crimson_pinewood", "nether_swampland", "old_fungiwoods",
            "sulfuric_bone_reef", "old_warped_woods", "nether_grasslands", "gravel_desert", "magma_land",
            "nether_mushroom_forest_edge", "wart_forest_edge", "nether_swampland_terraces", "old_swampland",
            "poor_nether_grasslands", "flooded_deltas", "upside_down_forest", "upside_down_forest_cleared"
    };

    private final Climate.ParameterList<Holder<Biome>> nativeBiomes;
    private final Climate.ParameterList<Holder<Biome>> landBiomes;
    private final Holder<Biome> marsh;
    private final Holder<Biome> highlands;
    private final boolean integrated;
    private volatile List<BoundingBox> protectedSites = List.of();
    private volatile List<BoundingBox> landings = List.of();
    private volatile int roadEndX, roadEndZ;
    private volatile boolean hasRoad;

    private DemonBiomeSource(HolderGetter<Biome> registry) {
        Holder<Biome> crimson = registry.getOrThrow(key("necromancy", "crimson_province"));
        Holder<Biome> forest = registry.getOrThrow(key("necromancy", "scarlet_forest"));
        marsh = registry.getOrThrow(key("necromancy", "ember_marsh"));
        highlands = registry.getOrThrow(key("necromancy", "ashen_highlands"));
        nativeBiomes = new Climate.ParameterList<>(List.of(point(0, 0, crimson), point(0, .45F, forest),
                point(-.4F, -.1F, marsh), point(.4F, -.1F, highlands)));

        List<Holder<Biome>> foreign = new ArrayList<>();
        for (String name : BETTER_NETHER)
            registry.get(key("betternether", name)).ifPresent(foreign::add);
        integrated = !foreign.isEmpty();
        if (!integrated) {
            landBiomes = nativeBiomes;
            return;
        }

        List<Holder<Biome>> palette = new ArrayList<>(foreign);
        palette.add(0, crimson);
        palette.add(Math.min(7, palette.size()), forest);
        palette.add(Math.min(14, palette.size()), marsh);
        palette.add(Math.min(21, palette.size()), highlands);
        List<Pair<Climate.ParameterPoint, Holder<Biome>>> land = new ArrayList<>();
        int width = (int) Math.ceil(Math.sqrt(palette.size()));
        for (int i = 0; i < palette.size(); i++) {
            float temperature = (i % width - (width - 1) / 2F) * .24F;
            float humidity = (i / width - ((palette.size() + width - 1) / width - 1) / 2F) * .24F;
            land.add(point(temperature, humidity, palette.get(i)));
        }
        landBiomes = new Climate.ParameterList<>(land);
    }

    private static ResourceKey<Biome> key(String namespace, String name) {
        return ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(namespace, name));
    }

    private static Pair<Climate.ParameterPoint, Holder<Biome>> point(float temperature, float humidity, Holder<Biome> biome) {
        return Pair.of(Climate.parameters(temperature, humidity, 0, 0, 0, 0, 0), biome);
    }

    boolean integrated() {
        return integrated;
    }

    void protect(List<BoundingBox> sites, List<BoundingBox> landingSites, int roadX, int roadZ) {
        protectedSites = sites;
        landings = landingSites;
        roadEndX = roadX;
        roadEndZ = roadZ;
        hasRoad = roadX != 0 || roadZ != 0;
    }

    private boolean nearRoad(int blockX, int blockZ) {
        if (!hasRoad)
            return false;
        double lenSq = (double) roadEndX * roadEndX + (double) roadEndZ * roadEndZ;
        double t = Math.max(0.0, Math.min(1.0, (blockX * (double) roadEndX + blockZ * (double) roadEndZ) / lenSq));
        double dx = blockX - t * roadEndX, dz = blockZ - t * roadEndZ;
        return dx * dx + dz * dz <= 168.0 * 168.0;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(nativeBiomes.values().stream(), landBiomes.values().stream()).map(Pair::getSecond).distinct();
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        Climate.TargetPoint climate = sampler.sample(x, y, z);
        if (!integrated)
            return nativeBiomes.findValue(climate);
        int blockX = x * 4, blockZ = z * 4;
        if (Math.abs(blockX) < 900 && Math.abs(blockZ) < 900) {
            // Highlands have no tall native trees, keeping the original builders' surface-height scans reliable.
            for (BoundingBox site : landings)
                if (site.intersects(blockX, blockZ, blockX, blockZ))
                    return highlands;
            if (nearRoad(blockX, blockZ))
                return nativeBiomes.findValue(climate);
            for (BoundingBox site : protectedSites)
                if (site.intersects(blockX, blockZ, blockX, blockZ))
                    return nativeBiomes.findValue(climate);
        }
        // These are the same lake and river noises used by terrain density, keeping deep channels red.
        if (Climate.unquantizeCoord(climate.continentalness()) > .38F
                || Math.abs(Climate.unquantizeCoord(climate.erosion())) < .085F)
            return marsh;
        return landBiomes.findValue(climate);
    }
}
