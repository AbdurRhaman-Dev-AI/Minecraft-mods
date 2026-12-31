package com.abdur.necromancy.demonworld;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Patches of BetterNether's ground and plants, looked up by id. Without that mod the lists are empty and nothing is
 * placed. Where a plant will not stand on the realm's own soil, the patch takes a soil that accepts it.
 */
public final class DemonworldFloraFeature extends Feature<NoneFeatureConfiguration> {
    private static final String[] PLANTS = {"nether_grass", "soul_grass", "bone_grass", "sepia_bone_grass", "swamp_grass",
            "swampland_grass", "jungle_plant", "mushroom_grass", "sepia_mushroom_grass", "black_bush", "ink_bush",
            "magma_flower", "orange_mushroom", "red_mold", "gray_mold", "barrel_cactus", "agave", "feather_fern"};
    private static final String[] GROUNDS = {"netherrack_moss", "nether_mycelium", "jungle_grass"};
    private static volatile List<Block> cachedPlants;
    private static volatile List<Block> cachedGrounds;
    private static final java.util.Map<Block, BlockState> SOIL_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public DemonworldFloraFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (cachedPlants == null) {
            cachedPlants = List.copyOf(foreign(PLANTS));
            cachedGrounds = List.copyOf(foreign(GROUNDS));
        }
        return scatter(context.level(), context.origin(), context.random(), cachedPlants, cachedGrounds);
    }

    private static List<Block> foreign(String[] names) {
        List<Block> found = new ArrayList<>();
        for (String name : names)
            BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("betternether", name)).ifPresent(found::add);
        return found;
    }

    public static boolean scatter(WorldGenLevel level, BlockPos origin, RandomSource random, List<Block> plants,
                                  List<Block> grounds) {
        if (plants.isEmpty())
            return false;
        Block plantBlock = plants.get(random.nextInt(plants.size()));
        BlockState plant = plantBlock.defaultBlockState();
        List<Block> soils = new ArrayList<>(grounds);
        soils.add(Blocks.SOUL_SOIL);
        soils.add(Blocks.NETHERRACK);
        soils.add(Blocks.GRAVEL);
        BlockState patch = grounds.isEmpty() ? null : grounds.get(random.nextInt(grounds.size())).defaultBlockState();
        BlockState knownSoil = SOIL_CACHE.get(plantBlock);
        int placed = 0;
        for (int i = 0; i < 32; i++) {
            BlockPos pos = surface(level, origin.offset(random.nextInt(7) - random.nextInt(7), 0,
                    random.nextInt(7) - random.nextInt(7)));
            if (pos == null)
                continue;
            BlockPos below = pos.below();
            BlockState ground = level.getBlockState(below);
            if (patch != null && random.nextBoolean())
                level.setBlock(below, patch, 2);
            boolean stands = plant.canSurvive(level, pos);
            if (!stands && knownSoil != null) {
                level.setBlock(below, knownSoil, 2);
                stands = plant.canSurvive(level, pos);
                if (!stands)
                    level.setBlock(below, ground, 2);
            }
            for (int s = 0; !stands && s < soils.size(); s++) {
                BlockState candidate = soils.get(s).defaultBlockState();
                level.setBlock(below, candidate, 2);
                stands = plant.canSurvive(level, pos);
                if (stands) {
                    knownSoil = candidate;
                    SOIL_CACHE.putIfAbsent(plantBlock, candidate);
                } else {
                    level.setBlock(below, ground, 2);
                }
            }
            if (stands && random.nextInt(3) != 0) {
                level.setBlock(pos, plant, 2 | 16);
                placed++;
            }
        }
        return placed > 0;
    }

    /** Dry air on the realm's natural ground, near the given height. */
    private static BlockPos surface(WorldGenLevel level, BlockPos at) {
        if (!level.ensureCanWrite(at))
            return null;
        for (int y = 3; y >= -3; y--) {
            BlockPos pos = at.above(y);
            BlockState ground = level.getBlockState(pos.below());
            if (level.isEmptyBlock(pos) && (ground.is(DemonWorld.MOSS.get()) || ground.is(BlockTags.DIRT)
                    || ground.is(Blocks.SOUL_SOIL) || ground.is(Blocks.BLACKSTONE)))
                return pos;
        }
        return null;
    }
}
