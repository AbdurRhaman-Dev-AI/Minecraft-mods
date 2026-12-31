package com.abdur.necromancy.voidworld;

import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Small formations that only occupy natural terrain and free space. */
public final class VoidLandscape extends Feature<NoneFeatureConfiguration> {
    public VoidLandscape() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        boolean fell = context.random().nextBoolean() && waterfall(context.level(), context.origin(), context.random());
        return decorate(context.level(), context.origin(), context.random()) || fell;
    }

    /**
     * Walk from open ground to the rim of the island and hang a fixed sheet of falling water just past it.
     * No heightmaps and no fluid: only a short local scan.
     */
    public static boolean waterfall(WorldGenLevel level, BlockPos base, RandomSource random) {
        if (!level.getBlockState(base.below()).is(ModVoid.TURF.get()))
            return false;
        int first = random.nextInt(4);
        for (int turn = 0; turn < 4; turn++) {
            Direction way = Direction.from2DDataValue(first + turn);
            BlockPos ground = base.below();
            for (int step = 0; step < 14 && ground != null; step++) {
                BlockPos out = ground.relative(way);
                if (!level.ensureCanWrite(out))
                    break;
                if (openBelow(level, out)) {
                    pour(level, ground, way, random);
                    return true;
                }
                ground = surfaceNear(level, out);
            }
        }
        return false;
    }

    private static boolean openBelow(WorldGenLevel level, BlockPos top) {
        for (int y = -8; y <= 1; y++)
            if (!level.isEmptyBlock(top.above(y)))
                return false;
        return true;
    }

    private static BlockPos surfaceNear(WorldGenLevel level, BlockPos at) {
        for (int y = 2; y >= -2; y--) {
            BlockPos pos = at.above(y);
            if (level.getBlockState(pos).isSolid() && level.isEmptyBlock(pos.above()))
                return pos;
        }
        return null;
    }

    private static void pour(WorldGenLevel level, BlockPos lip, Direction way, RandomSource random) {
        BlockState water = VoidWorldRegistry.WATERFALL.get().defaultBlockState();
        Direction side = way.getClockWise();
        int length = 18 + random.nextInt(20);
        for (int w = -1; w <= 1; w++) {
            BlockPos edge = lip.relative(side, w);
            BlockPos out = edge.relative(way);
            // Side strands only where the rim carries on beside the middle one.
            if (!level.ensureCanWrite(out) || !level.getBlockState(edge).isSolid() || !level.isEmptyBlock(out))
                continue;
            int reach = w == 0 ? length : length - 4 - random.nextInt(8);
            for (int i = 0; i < reach; i++) {
                BlockPos pos = out.below(i);
                if (level.isOutsideBuildHeight(pos) || !level.isEmptyBlock(pos))
                    break;
                level.setBlock(pos, water, 2);
            }
        }
    }

    public static boolean decorate(WorldGenLevel level, BlockPos base, RandomSource random) {
        if (!level.getBlockState(base.below()).is(ModVoid.TURF.get()) || !level.isEmptyBlock(base))
            return false;
        int choice = random.nextInt(12);
        if (choice < 7)
            return crystal(level, base, random, choice == 0);
        if (choice < 10)
            return pool(level, base);
        return vines(level, base);
    }

    private static boolean crystal(WorldGenLevel level, BlockPos base, RandomSource random, boolean tall) {
        int radius = tall ? 3 : 1;
        int height = tall ? 10 + random.nextInt(7) : 2 + random.nextInt(3);
        // Reject sites without a complete natural foundation or with a tree in the intended volume.
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                if (!level.getBlockState(base.offset(x, -1, z)).is(ModVoid.TURF.get()))
                    return false;
                for (int y = 0; y < height; y++)
                    if (!level.isEmptyBlock(base.offset(x, y, z)))
                        return false;
            }
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                int column = height - (Math.abs(x) + Math.abs(z)) * (tall ? 3 : 1) - random.nextInt(2);
                for (int y = 0; y < column; y++) {
                    BlockState state = y >= column - 2 || random.nextInt(6) == 0
                            ? ModVoid.CRYSTAL_BLOCK.get().defaultBlockState() : Blocks.BASALT.defaultBlockState();
                    level.setBlock(base.offset(x, y, z), state, 2);
                }
            }
        return true;
    }

    /** Shallow, enclosed pools with a crystal at the centre. */
    private static boolean pool(WorldGenLevel level, BlockPos base) {
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                if (!level.getBlockState(base.offset(x, -1, z)).is(ModVoid.TURF.get())
                        || !level.getBlockState(base.offset(x, -2, z)).isSolid()
                        || !level.isEmptyBlock(base.offset(x, 0, z)))
                    return false;
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                level.setBlock(base.offset(x, -2, z), VoidWorldRegistry.POOL_BED.get().defaultBlockState(), 2);
                level.setBlock(base.offset(x, -1, z), Blocks.WATER.defaultBlockState(), 2);
            }
        level.setBlock(base.below(2), ModVoid.CRYSTAL_BLOCK.get().defaultBlockState(), 2);
        return true;
    }

    /** Find an island underside and let luminous berries hang into open air. */
    private static boolean vines(WorldGenLevel level, BlockPos base) {
        BlockPos cursor = base.below(2);
        while (cursor.getY() > Math.max(12, base.getY() - 48) && !level.isEmptyBlock(cursor))
            cursor = cursor.below();
        if (!level.isEmptyBlock(cursor) || !level.getBlockState(cursor.above()).isSolid())
            return false;
        for (int i = 0; i < 5 && level.isEmptyBlock(cursor); i++, cursor = cursor.below()) {
            BlockState vine = (i == 4 || !level.isEmptyBlock(cursor.below()) ? Blocks.CAVE_VINES : Blocks.CAVE_VINES_PLANT)
                    .defaultBlockState().setValue(CaveVines.BERRIES, true);
            level.setBlock(cursor, vine, 2);
        }
        return true;
    }
}
