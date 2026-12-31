package com.abdur.necromancy.ending;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The nest and the four pedestals in the Vault's hall. */
public final class EndingRoom {
    /** Where the nest stands, counted from the middle of the hall. */
    private static final int NEST_Z = -8;
    /** x and z of each pedestal, in the order of {@link Relic}: a half circle before the nest. */
    private static final int[][] PEDESTALS = {{-5, -8}, {-2, -5}, {2, -5}, {5, -8}};

    private EndingRoom() {
    }

    /** {@code floor} is the block of the hall's floor under its middle. Safe to call on a hall that has them already. */
    public static void place(ServerLevel level, BlockPos floor) {
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                level.setBlock(floor.offset(x, 0, NEST_Z + z), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos nest = floor.offset(0, 1, NEST_Z);
        if (!level.getBlockState(nest).is(ModEnding.DRAGON_NEST.get()))
            level.setBlock(nest, ModEnding.DRAGON_NEST.get().defaultBlockState().setValue(DragonNestBlock.HATCHED,
                    EndingData.of(level.getServer()).chosen == EndingData.PURIFIED), Block.UPDATE_CLIENTS);
        for (Relic relic : Relic.values()) {
            int[] at = PEDESTALS[relic.ordinal()];
            BlockPos pos = floor.offset(at[0], 1, at[1]);
            if (!level.getBlockState(pos).is(ModEnding.RELIC_PEDESTAL.get()))
                level.setBlock(pos, ModEnding.RELIC_PEDESTAL.get().defaultBlockState()
                        .setValue(RelicPedestalBlock.RELIC, relic), Block.UPDATE_CLIENTS);
        }
    }
}
