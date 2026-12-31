package com.abdur.necromancy.grove;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;

public class GroveLeaves extends LeavesBlock {
    private final GroveKind kind;

    public GroveLeaves(GroveKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        boolean night = level.isNight() || level.dimensionType().fixedTime().isPresent()
                && level.dimensionType().fixedTime().getAsLong() >= 13000;
        if (random.nextInt(night ? 24 : 48) != 0 || !level.getBlockState(pos.below()).isAir())
            return;
        int count = random.nextInt(36) == 0 ? 3 : 1;
        for (int i = 0; i < count; i++) {
            level.addParticle(GroveRegistry.TREES.get(kind).particle().get(),
                    pos.getX() + random.nextDouble(), pos.getY() - .08, pos.getZ() + random.nextDouble(),
                    (random.nextDouble() - .5) * .06, -.015, (random.nextDouble() - .5) * .06);
        }
    }

    /**
     * Void energy: a living crown gives one spot beneath it an extra growth tick now and then.
     * A single short column is read, only when this leaf is randomly ticked anyway.
     */
    public static boolean voidEnergy(ServerLevel level, BlockPos leaf, RandomSource random) {
        BlockPos at = leaf.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
        if (!level.isLoaded(at))
            return false;
        for (int i = 0; i < 16; i++) {
            at = at.below();
            BlockState state = level.getBlockState(at);
            if (state.getBlock() instanceof CropBlock || state.getBlock() instanceof StemBlock
                    || state.getBlock() instanceof SaplingBlock) {
                state.randomTick(level, at, random);
                return true;
            }
            if (!(state.isAir() || state.getBlock() instanceof GroveLeaves || state.getBlock() instanceof GroveVine))
                return false;
        }
        return false;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(PERSISTENT);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(DISTANCE) == DECAY_DISTANCE) {
            super.randomTick(state, level, pos, random);
            return;
        }
        if (random.nextInt(12) == 0)
            voidEnergy(level, pos, random);
        // Fill small holes in a living crown without expanding its outside silhouette.
        if (state.getValue(DISTANCE) > 3 || random.nextInt(12) != 0)
            return;
        Direction face = Direction.from2DDataValue(random.nextInt(4));
        BlockPos gap = pos.relative(face);
        if (!level.isLoaded(gap.relative(face)) || !level.isEmptyBlock(gap))
            return;
        BlockState opposite = level.getBlockState(gap.relative(face));
        if (opposite.is(this) && !opposite.getValue(PERSISTENT) && opposite.getValue(DISTANCE) < 6)
            level.setBlock(gap, defaultBlockState().setValue(DISTANCE, state.getValue(DISTANCE) + 1), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
}

