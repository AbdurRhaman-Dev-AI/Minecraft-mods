package com.abdur.necromancy.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

/** Finds somewhere a player can stand: solid ground, room for the body, and nothing that burns or drowns beside it. */
public final class SafeSpot {
    private static final int NEAR = 32;
    private static final int FAR = 64;
    private static final int MAX_PROBES = 4000;

    private SafeSpot() {
    }

    /**
     * The feet position of a safe spot close to {@code first}, else close to {@code second}, else further out. Where
     * there is no ground at all a small obsidian ledge is made.
     */
    public static BlockPos find(ServerLevel level, BlockPos first, BlockPos second, int lowest) {
        int highest = highest(level);
        BlockPos spot = search(level, first, NEAR, 1, NEAR, lowest, highest);
        if (spot == null && !second.equals(first))
            spot = search(level, second, NEAR, 1, NEAR, lowest, highest);
        if (spot == null)
            spot = search(level, first, FAR, 4, level.getHeight(), lowest, highest);
        if (spot == null)
            spot = search(level, level.getSharedSpawnPos(), NEAR, 2, level.getHeight(), lowest, highest);
        return spot != null ? spot : ledge(level, clamp(first, lowest + 1, highest - 4));
    }

    public static boolean safe(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP) || ground.is(Blocks.MAGMA_BLOCK)
                || !level.getWorldBorder().isWithinBounds(feet))
            return false;
        if (!open(level.getBlockState(feet)) || !open(level.getBlockState(feet.above()))
                || !level.noCollision(EntityType.PLAYER.getSpawnAABB(feet.getX() + .5, feet.getY(), feet.getZ() + .5)))
            return false;
        // Lava next door or overhead would soon arrive
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1))) {
            FluidState fluid = level.getFluidState(pos);
            if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA))
                return false;
        }
        return true;
    }

    private static boolean open(BlockState state) {
        return state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE) && !state.is(BlockTags.PORTALS)
                && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.WITHER_ROSE) && !state.is(Blocks.SWEET_BERRY_BUSH)
                && !state.is(Blocks.COBWEB);
    }

    /** The highest a player may be put; under a roof that keeps them out of the space above it. */
    private static int highest(ServerLevel level) {
        return level.dimensionType().hasCeiling()
                ? level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 3
                : level.getMaxBuildHeight() - 2;
    }

    private static BlockPos clamp(BlockPos pos, int low, int high) {
        return new BlockPos(pos.getX(), Math.max(low, Math.min(high, pos.getY())), pos.getZ());
    }

    /** Rings of columns outwards from the centre, checking surface heightmap first when open sky. */
    private static BlockPos search(ServerLevel level, BlockPos around, int reach, int step, int rise, int lowest, int highest) {
        BlockPos center = clamp(around, lowest, highest);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean openSky = !level.dimensionType().hasCeiling();
        int checked = 0;
        for (int r = 0; r <= reach && checked < MAX_PROBES; r += step)
            for (int x = -r; x <= r && checked < MAX_PROBES; x += step)
                for (int z = -r; z <= r && checked < MAX_PROBES; z += Math.abs(x) == r ? step : Math.max(step, 2 * r)) {
                    int bx = center.getX() + x, bz = center.getZ() + z;
                    if (!level.isLoaded(pos.set(bx, center.getY(), bz)))
                        continue;
                    if (openSky) {
                        int surface = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                        checked++;
                        if (surface >= lowest && surface <= highest && safe(level, pos.set(bx, surface, bz)))
                            return pos.immutable();
                    }
                    for (int d = 0; d <= rise && checked < MAX_PROBES; d++)
                        for (int sign = 1; sign >= (d == 0 ? 1 : -1); sign -= 2) {
                            int y = center.getY() + d * sign;
                            if (y >= lowest && y <= highest) {
                                checked++;
                                if (safe(level, pos.set(bx, y, bz)))
                                    return pos.immutable();
                            }
                        }
                }
        return null;
    }

    private static BlockPos ledge(ServerLevel level, BlockPos feet) {
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-3, -1, -3), feet.offset(3, 3, 3))) {
            int dx = Math.abs(pos.getX() - feet.getX()), dz = Math.abs(pos.getZ() - feet.getZ()), dy = pos.getY() - feet.getY();
            if (level.getBlockEntity(pos) != null)
                continue;
            boolean inside = dx <= 2 && dz <= 2;
            if (inside && dy == -1)
                level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            else if (!level.getFluidState(pos).isEmpty())
                // A shell around the ledge holds back whatever would pour in
                level.setBlock(pos, (inside && dy < 3 ? Blocks.AIR : Blocks.OBSIDIAN).defaultBlockState(), Block.UPDATE_ALL);
            else if (inside && dx <= 1 && dz <= 1 && dy >= 0 && dy < 3)
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return feet;
    }
}
