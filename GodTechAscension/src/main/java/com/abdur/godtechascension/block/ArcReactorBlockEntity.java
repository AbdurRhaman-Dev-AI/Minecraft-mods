package com.abdur.godtechascension.block;

import com.abdur.godtechascension.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fallback BlockEntity for Arc Reactor when Create is not installed.
 */
public class ArcReactorBlockEntity extends BlockEntity {

    public ArcReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_REACTOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ArcReactorBlockEntity be) {
        boolean powered = ArcReactorBlock.hasReactorRedstonePower(level, pos);
        if (state.hasProperty(ArcReactorBlock.LIT) && state.getValue(ArcReactorBlock.LIT) != powered) {
            level.setBlock(pos, state.setValue(ArcReactorBlock.LIT, powered), Block.UPDATE_ALL);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, ArcReactorBlockEntity be) {
        ArcReactorClientHooks.syncSound(pos, state.getOptionalValue(ArcReactorBlock.LIT).orElse(false));
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && level.isClientSide) {
            ArcReactorClientHooks.syncSound(worldPosition, false);
        }
    }
}
