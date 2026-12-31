package com.abdur.necromancy.boss;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A block a boss puts into empty air. It removes itself with a scheduled block tick, which the game stores with the
 * chunk, so it also disappears after a save and reload or when the boss is long gone. It has no item and drops nothing.
 */
public class TempBlock extends Block {
    private final VoxelShape shape;

    public TempBlock(Properties properties, double height) {
        super(properties);
        this.shape = Block.box(0, 0, 0, 16, height, 16);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.removeBlock(pos, false);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
}
