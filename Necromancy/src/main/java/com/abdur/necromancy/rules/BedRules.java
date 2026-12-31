package com.abdur.necromancy.rules;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A bed sets the spawn point in every dimension and never blows up. Where a night can be slept through the game is left
 * alone; everywhere else using a bed only sets the spawn point.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class BedRules {
    private BedRules() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void use(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock) || player.isSpectator() || event.getUseBlock() == TriState.FALSE
                || sleepsHere(level) || sneakingPast(player, level, pos))
            return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (!(player instanceof ServerPlayer server))
            return;
        if (state.getValue(BedBlock.PART) != BedPart.HEAD) {
            pos = pos.relative(state.getValue(BedBlock.FACING));
            if (!level.getBlockState(pos).is(state.getBlock()))
                return;
        }
        server.setRespawnPosition(level.dimension(), pos, server.getYRot(), false, true);
    }

    /** Where the game itself takes a player to bed, setting the spawn point on the way. */
    static boolean sleepsHere(Level level) {
        return level.dimensionType().bedWorks() && level.dimensionType().natural();
    }

    /** Sneaking with something in hand places or uses that instead of the bed. */
    private static boolean sneakingPast(Player player, Level level, BlockPos pos) {
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        return player.isSecondaryUseActive() && !(main.isEmpty() && off.isEmpty())
                && !(main.doesSneakBypassUse(level, pos, player) && off.doesSneakBypassUse(level, pos, player));
    }
}
