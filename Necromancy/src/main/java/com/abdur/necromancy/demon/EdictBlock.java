package com.abdur.necromancy.demon;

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
import net.minecraft.world.phys.BlockHitResult;

/** The slab of the Sacred Demon Shrine: reading it gives the General's war edict. It gives words only, nothing else. */
public class EdictBlock extends Block {
    private static final int LINES = 4;

    public EdictBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.war_edict.title").withStyle(ChatFormatting.GOLD));
            for (int line = 1; line <= LINES; line++)
                player.sendSystemMessage(Component.translatable("dialogue.necromancy.war_edict." + line).withStyle(ChatFormatting.RED));
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.war_edict.after").withStyle(ChatFormatting.GRAY));
            level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, .8f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
