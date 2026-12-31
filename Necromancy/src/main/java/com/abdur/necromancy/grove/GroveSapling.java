package com.abdur.necromancy.grove;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

public class GroveSapling extends SaplingBlock {
    public GroveSapling(TreeGrower grower, Properties properties) {
        super(grower, properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return GroveFeature.validGround(state);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // The Void's fixed night must not prevent its native saplings from growing.
        if (random.nextInt(7) == 0 && level.hasChunksAt(pos.offset(-8, 0, -8), pos.offset(8, 0, 8)))
            advanceTree(level, pos, state, random);
    }
}


