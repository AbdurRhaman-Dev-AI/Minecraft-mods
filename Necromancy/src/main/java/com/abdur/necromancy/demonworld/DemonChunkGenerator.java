package com.abdur.necromancy.demonworld;

import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Keeps procedural structure starts clear of the realm's existing seed-derived story locations. */
public final class DemonChunkGenerator extends NoiseBasedChunkGenerator {
    public static final MapCodec<DemonChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(DemonChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(generator -> generator.baseSettings),
            NoiseGeneratorSettings.CODEC.fieldOf("integrated_settings").forGetter(generator -> generator.integratedSettings)
    ).apply(instance, DemonChunkGenerator::new));

    private static final int LANDING_SLOPE = 32;
    private final Holder<NoiseGeneratorSettings> baseSettings;
    private final Holder<NoiseGeneratorSettings> integratedSettings;
    private volatile List<BoundingBox> protectedSites = List.of();
    private volatile List<BoundingBox> landings = List.of();
    private volatile int roadEndX, roadEndZ;

    public DemonChunkGenerator(BiomeSource source, Holder<NoiseGeneratorSettings> settings,
                               Holder<NoiseGeneratorSettings> integratedSettings) {
        super(source, source instanceof DemonBiomeSource demon && demon.integrated() ? integratedSettings : settings);
        this.baseSettings = settings;
        this.integratedSettings = integratedSettings;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> structures, RandomState random, long seed) {
        if (getBiomeSource() instanceof DemonBiomeSource source && source.integrated()) {
            double heading = new Random(seed ^ "demon".hashCode()).nextDouble() * Math.PI * 2;
            roadEndX = (int) (Math.cos(heading) * 560);
            roadEndZ = (int) (Math.sin(heading) * 560);
            landings = landings(seed);
            protectedSites = sites(seed, landings);
            source.protect(protectedSites, landings, roadEndX, roadEndZ);
        }
        return super.createState(structures, random, seed);
    }

    private static List<BoundingBox> landings(long seed) {
        List<BoundingBox> boxes = new ArrayList<>();
        double heading = new Random(seed ^ "demon".hashCode()).nextDouble() * Math.PI * 2;
        double outposts = new Random(seed ^ "demonoutposts".hashCode()).nextDouble();
        add(boxes, 0, 0, 20);
        add(boxes, heading, RealmSites.ARENA_DISTANCE, 68);
        add(boxes, heading + .5, RealmSites.VILLAGE_DISTANCE, 50);
        add(boxes, heading - .8, RealmSites.CRYPT_DISTANCE, 18);
        add(boxes, heading + 1.7, RealmSites.CRYPT_DISTANCE, 8);
        for (Outposts.Site site : Outposts.of("demon")) {
            if (site.id().startsWith("village_"))
                add(boxes, (outposts + site.turn()) * Math.PI * 2, site.distance(), 50);
        }
        return List.copyOf(boxes);
    }

    private static List<BoundingBox> sites(long seed, List<BoundingBox> landings) {
        List<BoundingBox> boxes = new ArrayList<>();
        double heading = new Random(seed ^ "demon".hashCode()).nextDouble() * Math.PI * 2;
        for (BoundingBox site : landings)
            boxes.add(new BoundingBox(site.minX() - LANDING_SLOPE - 4, -64, site.minZ() - LANDING_SLOPE - 4,
                    site.maxX() + LANDING_SLOPE + 4, 319, site.maxZ() + LANDING_SLOPE + 4));
        double outposts = new Random(seed ^ "demonoutposts".hashCode()).nextDouble();
        for (Outposts.Site site : Outposts.of("demon"))
            add(boxes, (outposts + site.turn()) * Math.PI * 2, site.distance(), 64);
        return List.copyOf(boxes);
    }

    private static void add(List<BoundingBox> boxes, double heading, int distance, int radius) {
        int x = (int) (Math.cos(heading) * distance), z = (int) (Math.sin(heading) * distance);
        boxes.add(new BoundingBox(x - radius, -64, z - radius, x + radius, 319, z + radius));
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager manager, RandomState random, ChunkAccess chunk) {
        if (getBiomeSource() instanceof DemonBiomeSource source && source.integrated()) {
            prepareNetherCaves(chunk);
            prepareLandings(chunk);
        }
        super.buildSurface(region, manager, random, chunk);
    }

    /** BetterNether's cave features and cities expect dry space above the Nether's usual sea level of 32. */
    private void prepareNetherCaves(ChunkAccess chunk) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        int sea = getSeaLevel();
        int seaQuart = sea >> 2;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int qx = 0; qx < 4; qx++) {
            for (int qz = 0; qz < 4; qz++) {
                var biome = chunk.getNoiseBiome((minX >> 2) + qx, seaQuart, (minZ >> 2) + qz);
                if (biome.unwrapKey().filter(key -> key.location().getNamespace().equals("betternether")).isEmpty())
                    continue;
                int baseX = qx << 2, baseZ = qz << 2;
                for (int dx = 0; dx < 4; dx++) {
                    for (int dz = 0; dz < 4; dz++) {
                        int x = baseX + dx, z = baseZ + dz;
                        if (chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) < sea + 5)
                            continue;
                        int blockX = minX + x, blockZ = minZ + z;
                        for (int y = 32; y < sea; y++) {
                            pos.set(blockX, y, blockZ);
                            if (chunk.getBlockState(pos).is(Blocks.WATER))
                                chunk.setBlockState(pos, Blocks.CAVE_AIR.defaultBlockState(), false);
                        }
                    }
                }
            }
        }
    }

    /** Dry natural ground under the original structures, with a thirty-two-block slope into surrounding terrain. */
    private void prepareLandings(ChunkAccess chunk) {
        int minX = chunk.getPos().getMinBlockX(), minZ = chunk.getPos().getMinBlockZ();
        List<BoundingBox> all = landings;
        List<BoundingBox> nearby = null;
        for (int i = 0; i < all.size(); i++) {
            BoundingBox box = all.get(i);
            if (box.intersects(minX - LANDING_SLOPE, minZ - LANDING_SLOPE, minX + 15 + LANDING_SLOPE, minZ + 15 + LANDING_SLOPE)) {
                if (nearby == null)
                    nearby = new ArrayList<>();
                nearby.add(box);
            }
        }
        if (nearby == null)
            return;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState rock = generatorSettings().value().defaultBlock();
        int sea = getSeaLevel();
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                int blockX = minX + x, blockZ = minZ + z;
                int distance = LANDING_SLOPE;
                for (BoundingBox box : nearby) {
                    int dx = Math.max(0, Math.max(box.minX() - blockX, blockX - box.maxX()));
                    int dz = Math.max(0, Math.max(box.minZ() - blockZ, blockZ - box.maxZ()));
                    distance = Math.min(distance, Math.max(dx, dz));
                }
                if (distance >= LANDING_SLOPE)
                    continue;
                int ground = chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                float blend = 1 - distance / (float) LANDING_SLOPE;
                int target = Math.round(ground + (sea + 11 - ground) * blend);
                for (int y = Math.min(ground, target - 8); y <= Math.max(top, target); y++) {
                    BlockState block = y <= target ? rock : y < sea ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    chunk.setBlockState(pos.set(blockX, y, blockZ), block, false);
                }
            }
        }
        Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
                             StructureManager manager, ChunkAccess chunk, GenerationStep.Carving step) {
        // Do not cut new ravine mouths through the dry foundations of the original locations.
        var pos = chunk.getPos();
        int minX = pos.getMinBlockX(), minZ = pos.getMinBlockZ(), maxX = pos.getMaxBlockX(), maxZ = pos.getMaxBlockZ();
        List<BoundingBox> all = landings;
        for (int i = 0; i < all.size(); i++)
            if (all.get(i).intersects(minX, minZ, maxX, maxZ))
                return;
        super.applyCarvers(region, seed, random, biomes, manager, chunk, step);
    }

    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager manager,
                                 ChunkAccess chunk, StructureTemplateManager templates) {
        super.createStructures(registries, state, manager, chunk, templates);
        List<BoundingBox> sites = protectedSites;
        if (sites.isEmpty())
            return;
        var structures = registries.registryOrThrow(Registries.STRUCTURE);
        double lenSq = (double) roadEndX * roadEndX + (double) roadEndZ * roadEndZ;
        // Examine actual generated bounds, including structures starting outside a story site.
        chunk.getAllStarts().forEach((structure, start) -> {
            var id = structures.getKey(structure);
            if (id == null || id.getNamespace().equals("necromancy") || !start.isValid())
                return;
            BoundingBox bb = start.getBoundingBox();
            int cx = (bb.minX() + bb.maxX()) / 2, cz = (bb.minZ() + bb.maxZ()) / 2;
            if (lenSq > 0) {
                double t = Math.max(0.0, Math.min(1.0, (cx * (double) roadEndX + cz * (double) roadEndZ) / lenSq));
                double dx = cx - t * roadEndX, dz = cz - t * roadEndZ;
                if (dx * dx + dz * dz <= 168.0 * 168.0) {
                    chunk.setStartForStructure(structure, StructureStart.INVALID_START);
                    return;
                }
            }
            for (int i = 0; i < sites.size(); i++) {
                if (sites.get(i).intersects(bb)) {
                    chunk.setStartForStructure(structure, StructureStart.INVALID_START);
                    return;
                }
            }
        });
    }
}
