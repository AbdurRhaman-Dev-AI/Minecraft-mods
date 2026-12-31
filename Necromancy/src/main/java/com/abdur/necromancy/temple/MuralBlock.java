package com.abdur.necromancy.temple;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** The stone under a mural of the Sanctum: the Codex reads the wall aloud. It gives words only, nothing else. */
public class MuralBlock extends Block {
    public static final IntegerProperty PANEL = IntegerProperty.create("panel", 0, 3);

    public MuralBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PANEL, 0));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            int panel = state.getValue(PANEL) + 1;
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.mural.title").withStyle(ChatFormatting.GOLD));
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.mural." + panel).withStyle(ChatFormatting.DARK_GREEN));
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.mural." + panel + ".sight").withStyle(ChatFormatting.GRAY));
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, .7f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PANEL);
    }
}
