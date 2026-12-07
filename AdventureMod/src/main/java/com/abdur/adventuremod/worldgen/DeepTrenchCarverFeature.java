package com.abdur.adventuremod.worldgen;

import com.abdur.adventuremod.registry.ModBlocks;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Carves lightweight, dramatic deep-ocean trenches lined with Abyssal Stone and
 * glowing Abyssal Vent Crystals without heavy noise-density overhead.
 */
public class DeepTrenchCarverFeature extends Feature<NoneFeatureConfiguration> {

    public DeepTrenchCarverFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();

        int floorY = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, origin.getX(), origin.getZ());
        if (floorY > 48 || floorY <= level.getMinBuildHeight() + 18) {
            return false;
        }
        // Must actually be underwater
        if (!level.getBlockState(new BlockPos(origin.getX(), Math.min(floorY + 2, 62), origin.getZ())).is(Blocks.WATER)) {
            return false;
        }

        int radiusX = 4 + random.nextInt(4);
        int radiusZ = 5 + random.nextInt(5);
        int targetBottom = Math.max(level.getMinBuildHeight() + 10, -40 + random.nextInt(10));
        if (floorY - targetBottom < 10) {
            return false;
        }

        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState stone = ModBlocks.ABYSSAL_STONE.get().defaultBlockState();
        BlockState crystal = ModBlocks.ABYSSAL_VENT_CRYSTAL.get().defaultBlockState();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -radiusX; dx <= radiusX; dx++) {
            for (int dz = -radiusZ; dz <= radiusZ; dz++) {
                double norm = (dx * dx) / (double) (radiusX * radiusX) + (dz * dz) / (double) (radiusZ * radiusZ);
                if (norm > 1.0D) {
                    continue;
                }
                int wx = origin.getX() + dx;
                int wz = origin.getZ() + dz;
                int localFloor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, wx, wz);
                if (localFloor > 50) {
                    continue;
                }
                int depth = (int) Math.round((localFloor - targetBottom) * (1.0D - norm * 0.72D));
                int bottomY = Math.max(level.getMinBuildHeight() + 8, localFloor - depth);

                for (int y = bottomY + 1; y <= localFloor; y++) {
                    cursor.set(wx, y, wz);
                    BlockState existing = level.getBlockState(cursor);
                    if (!existing.is(Blocks.BEDROCK)) {
                        level.setBlock(cursor, water, 2);
                    }
                }
                cursor.set(wx, bottomY, wz);
                if (!level.getBlockState(cursor).is(Blocks.BEDROCK)) {
                    level.setBlock(cursor, stone, 2);
                }
                if (norm < 0.35D && random.nextInt(14) == 0) {
                    cursor.set(wx, bottomY + 1, wz);
                    level.setBlock(cursor, crystal, 2);
                    if (random.nextBoolean()) {
                        cursor.set(wx, bottomY + 2, wz);
                        level.setBlock(cursor, crystal, 2);
                    }
                }
            }
        }
        return true;
    }
}
