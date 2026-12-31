package com.abdur.necromancy.demonworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A glowing plant of the Demon Realm. */
public class DemonworldPlant extends BushBlock {
    public static final MapCodec<DemonworldPlant> CODEC = simpleCodec(DemonworldPlant::new);

    public DemonworldPlant(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BushBlock> codec() {
        return CODEC;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(BlockTags.DIRT) || state.is(DemonWorld.MOSS.get()) || state.is(DemonWorld.SILT.get())
                || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.BLACKSTONE);
    }
}
