package com.abdur.necromancy.demon;

import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.registry.ModDemon;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** The General's war banner. He answers only a challenger who carries the Oni Heart from the shrine trial. */
public class WarBannerBlock extends ThroneBlock {
    public WarBannerBlock(Supplier<Act> act, Properties properties) {
        super(act, properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Component refusal = challenge(server, pos, player);
            if (refusal != null)
                player.displayClientMessage(refusal, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Offers the heart and calls him; returns why not, or null when he came. */
    public Component challenge(ServerLevel level, BlockPos pos, Player player) {
        ItemStack heart = new ItemStack(ModDemon.ONI_HEART.get());
        if (!player.isCreative() && !player.getInventory().contains(heart))
            return Component.translatable("block.necromancy.war_banner.needs");
        Component refusal = ThroneBlock.wake(level, pos, act());
        if (refusal == null && !player.isCreative())
            player.getInventory().clearOrCountMatchingItems(stack -> stack.is(ModDemon.ONI_HEART.get()), 1, player.inventoryMenu.getCraftSlots());
        return refusal;
    }
}
