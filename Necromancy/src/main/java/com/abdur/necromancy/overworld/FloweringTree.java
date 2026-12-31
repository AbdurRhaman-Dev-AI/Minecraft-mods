package com.abdur.necromancy.overworld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.fml.ModList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FloweringTree extends Feature<NoneFeatureConfiguration> {
    private final boolean red;

    public FloweringTree(boolean red) {
        super(NoneFeatureConfiguration.CODEC);
        this.red = red;
    }

    private static volatile BlockState cachedRedFoliage, cachedPinkFoliage;

    public static BlockState foliage(boolean red) {
        BlockState cached = red ? cachedRedFoliage : cachedPinkFoliage;
        if (cached != null)
            return cached;
        BlockState state = (red ? Blocks.NETHER_WART_BLOCK : Blocks.CHERRY_LEAVES).defaultBlockState();
        if (ModList.get().isLoaded("more_orn_plants")) {
            var id = ResourceLocation.fromNamespaceAndPath("more_orn_plants", red ? "red_mei_leaves" : "double_pink_mei_leaves");
            if (BuiltInRegistries.BLOCK.containsKey(id)) state = BuiltInRegistries.BLOCK.get(id).defaultBlockState();
        }
        if (state.hasProperty(LeavesBlock.PERSISTENT)) state = state.setValue(LeavesBlock.PERSISTENT, true);
        if (red)
            cachedRedFoliage = state;
        else
            cachedPinkFoliage = state;
        return state;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        var level = context.level();
        var base = context.origin();
        if (!level.getBlockState(base.below()).is(BlockTags.DIRT)) return false;
        var random = context.random();
        int height = 8 + random.nextInt(6);
        BlockState log = Ornamental.swap(Blocks.CHERRY_LOG.defaultBlockState(), red ? "red_mei_log" : "double_pink_mei_log");
        BlockState leaf = foliage(red);
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (int y = 0; y < height; y++) blocks.put(base.above(y), log);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos tip = base.above(height - 3 - random.nextInt(3));
            for (int step = 0; step < 3; step++) {
                tip = tip.relative(dir);
                blocks.put(tip, log.setValue(RotatedPillarBlock.AXIS, dir.getAxis()));
            }
            crown(blocks, tip.above(), leaf, 3);
        }
        crown(blocks, base.above(height), leaf, 4);
        for (var entry : blocks.entrySet()) {
            BlockPos pos = entry.getKey();
            if (level.isOutsideBuildHeight(pos) || !level.ensureCanWrite(pos)) return false;
            if (!level.getBlockState(pos).isAir()) return false;
        }
        blocks.forEach((pos, state) -> level.setBlock(pos, state, 2));
        return true;
    }

    private static void crown(Map<BlockPos, BlockState> blocks, BlockPos center, BlockState leaf, int radius) {
        for (int y = -1; y <= 2; y++) {
            int r = radius - Math.abs(y);
            for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++)
                if (x*x + z*z <= r*r + 1) blocks.putIfAbsent(center.offset(x,y,z), leaf);
        }
    }
}

