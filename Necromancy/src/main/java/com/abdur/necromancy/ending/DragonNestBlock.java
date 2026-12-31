package com.abdur.necromancy.ending;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The obsidian nest and the sleeping Dragon Egg. Touching it, once the four relics stand around it, offers the choice. */
public class DragonNestBlock extends Block {
    public static final BooleanProperty HATCHED = BooleanProperty.create("hatched");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);

    public DragonNestBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HATCHED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HATCHED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && !server.isSpectator())
            Ending.touch(server.serverLevel(), pos, server);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
