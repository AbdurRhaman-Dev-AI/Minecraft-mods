package com.abdur.necromancy.temple;

import com.abdur.necromancy.registry.ModRealm;
import java.util.ArrayDeque;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The winged door of the Hidden Sanctum. The Dragon's Seal Key opens it, and the key is not used up. */
public class SanctumDoorBlock extends Block {
    /** The most blocks one turn of the key moves. */
    private static final int MOST = 32;

    public SanctumDoorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModRealm.DRAGONS_SEAL_KEY.get()))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server)
            open(server, pos);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide)
            player.displayClientMessage(Component.translatable("block.necromancy.sanctum_door.locked"), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Takes away this block and every door block joined to it. */
    private void open(ServerLevel level, BlockPos start) {
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(start);
        int moved = 0;
        while (!next.isEmpty() && moved < MOST) {
            BlockPos pos = next.poll();
            if (!level.getBlockState(pos).is(this))
                continue;
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 6, .3, .3, .3, .02);
            moved++;
            for (Direction direction : Direction.values())
                next.add(pos.relative(direction));
        }
        level.playSound(null, start, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1.5f, .6f);
        level.playSound(null, start, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2, .5f);
    }
}
