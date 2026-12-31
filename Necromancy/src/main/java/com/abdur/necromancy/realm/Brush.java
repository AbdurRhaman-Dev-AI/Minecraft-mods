package com.abdur.necromancy.realm;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Builds around a centre: every arena and village is drawn in coordinates relative to its own middle. */
public record Brush(ServerLevel level, int centerX, int centerZ) {

    public BlockPos at(int x, int y, int z) {
        return new BlockPos(centerX + x, y, centerZ + z);
    }

    public void set(int x, int y, int z, BlockState state) {
        BlockPos pos = at(x, y, z);
        if (level.getBlockState(pos) != state)
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    public void fill(int x1, int x2, int y1, int y2, int z1, int z2, BlockState state) {
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++)
                for (int y = y1; y <= y2; y++)
                    set(x, y, z, state);
    }

    public void clear(int x1, int x2, int y1, int y2, int z1, int z2) {
        fill(x1, x2, y1, y2, z1, z2, Blocks.AIR.defaultBlockState());
    }

    /** The first free height above the ground or water, leaves not counted. */
    public int surface(int x, int z) {
        BlockPos pos = at(x, 0, z);
        level.getChunk(pos.getX() >> 4, pos.getZ() >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
    }
}
