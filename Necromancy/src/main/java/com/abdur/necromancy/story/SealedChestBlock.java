package com.abdur.necromancy.story;

import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The chained chest of the Grand Archive. It gives a bearer of the Seal Key the Codex, and nothing else. */
public class SealedChestBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public SealedChestBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server)
            player.displayClientMessage(open(server, pos, player), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private Component open(ServerLevel level, BlockPos pos, Player player) {
        if (!player.isCreative() && !player.getInventory().hasAnyMatching(stack -> stack.is(ModRealm.DRAGONS_SEAL_KEY.get())))
            return Component.translatable("block.necromancy.sealed_chest.locked");
        Vault.shelve(level, pos);
        if (player.getInventory().hasAnyMatching(stack -> stack.is(ModStory.CODEX.get())))
            return Component.translatable("block.necromancy.sealed_chest.empty");
        ItemStack codex = new ItemStack(ModStory.CODEX.get());
        if (!player.getInventory().add(codex))
            player.drop(codex, false);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.5f, .7f);
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, 30, .3, .3, .3, .04);
        return Component.translatable("block.necromancy.sealed_chest.opened");
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
