package com.abdur.lastremains.grave;

import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Safe placement helpers and atomic corpse-to-grave conversion.
 */
public final class GraveSystem {
    private GraveSystem() {
    }

    /**
     * Finds a safe non-void, non-lava position near the requested death point.
     */
    public static Vec3 findSafeCorpsePosition(ServerLevel level, Vec3 rawPos) {
        if (!CorpseConfig.isSafePlacementEnabled()) {
            return rawPos;
        }
        int minY = level.getMinBuildHeight() + 2;
        int maxY = level.getMaxBuildHeight() - 2;
        int x = (int) Math.floor(rawPos.x);
        int z = (int) Math.floor(rawPos.z);
        int y = Math.max(minY, Math.min(maxY, (int) Math.floor(rawPos.y)));
        BlockPos pos = new BlockPos(x, y, z);

        // If killed in the void or falling far down, build/find a safe resting block
        if (rawPos.y < level.getMinBuildHeight() + 1) {
            BlockPos platform = new BlockPos(x, minY, z);
            if (level.getBlockState(platform.below()).isAir()) {
                level.setBlock(platform.below(), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            }
            return new Vec3(x + 0.5D, platform.getY(), z + 0.5D);
        }

        // If inside lava, float up until air/surface and place a support block underneath
        if (level.getFluidState(pos).is(FluidTags.LAVA)) {
            BlockPos scan = pos;
            for (int i = 0; i < 24 && scan.getY() < maxY; i++) {
                scan = scan.above();
                if (!level.getFluidState(scan).is(FluidTags.LAVA) && level.getBlockState(scan).canBeReplaced()) {
                    BlockPos below = scan.below();
                    if (level.getFluidState(below).is(FluidTags.LAVA) || level.getBlockState(below).isAir()) {
                        level.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    return new Vec3(x + 0.5D, scan.getY(), z + 0.5D);
                }
            }
            BlockPos below = pos.below();
            if (level.getFluidState(below).is(FluidTags.LAVA) || level.getBlockState(below).isAir()) {
                level.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            }
            return new Vec3(x + 0.5D, pos.getY(), z + 0.5D);
        }

        // Preserve exact Y on slabs, stairs, carpets, and solid ground
        double clampedY = Math.max(minY, Math.min(maxY, rawPos.y));
        return new Vec3(rawPos.x, clampedY, rawPos.z);
    }

    /**
     * Atomically converts a {@link PlayerCorpseEntity} into a persistent {@link GraveBlock}
     * + {@link GraveBlockEntity}, moving every remaining item with zero loss or duplication.
     */
    public static BlockPos convertCorpseToGrave(PlayerCorpseEntity corpse) {
        if (corpse.isRemoved() || !(corpse.level() instanceof ServerLevel level)) {
            return null;
        }
        BlockPos target = findGraveSpot(level, corpse.blockPosition());
        if (target == null) {
            return null;
        }

        Direction facing = Direction.fromYRot(corpse.getClientDeathYaw()).getOpposite();
        BlockState graveState = ModRegistries.GRAVE_BLOCK.get().defaultBlockState().setValue(GraveBlock.FACING, facing);

        // Place support stone underneath if floating in void/air
        BlockPos below = target.below();
        if (level.getBlockState(below).isAir() || level.getFluidState(below).is(FluidTags.LAVA)) {
            level.setBlock(below, Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
        }

        if (!level.setBlock(target, graveState, Block.UPDATE_ALL)) {
            return null;
        }
        if (!(level.getBlockEntity(target) instanceof GraveBlockEntity grave)) {
            return null;
        }

        // Atomic move: copies all non-empty items into grave and clears corpse inventory before discard
        grave.initializeFrom(corpse.getCorpseData(), corpse.getCorpseInventory());
        corpse.discard();
        return target;
    }

    private static BlockPos findGraveSpot(ServerLevel level, BlockPos origin) {
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - 2;
        BlockPos clamped = new BlockPos(origin.getX(), Math.max(minY, Math.min(maxY, origin.getY())), origin.getZ());
        if (isReplaceableForGrave(level, clamped)) {
            return clamped;
        }
        // Search immediate ring + upwards
        for (int dy = 0; dy <= 4; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = clamped.offset(dx, dy, dz);
                    if (p.getY() >= minY && p.getY() <= maxY && isReplaceableForGrave(level, p)) {
                        return p;
                    }
                }
            }
        }
        // Scan upward for the nearest replaceable spot so we never overwrite bedrock/chests/graves
        for (int y = clamped.getY() + 5; y <= maxY; y++) {
            BlockPos p = new BlockPos(clamped.getX(), y, clamped.getZ());
            if (isReplaceableForGrave(level, p)) {
                return p;
            }
        }
        return null;
    }

    private static boolean isReplaceableForGrave(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return (state.isAir() || state.canBeReplaced()) && level.getBlockEntity(pos) == null;
    }
}
