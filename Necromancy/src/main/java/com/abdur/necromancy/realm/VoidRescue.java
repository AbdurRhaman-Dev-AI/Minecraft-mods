package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Falling is not the end here: out of the sky arena a player is set back on it unhurt, and a fall through the broken
 * land throws them back, bruised, with their belongings.
 */
public final class VoidRescue {
    private static final String SAFE = "necromancy_void_safe";

    private VoidRescue() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel level
                    && level.dimension() == ModVoid.VOID_REALM && !player.isSpectator())
                watch(level, player);
        });
    }

    private static void watch(ServerLevel level, ServerPlayer player) {
        CompoundTag kept = player.getPersistentData();
        if (player.getDeltaMovement().y < -.5) {
            BlockPos sky = VoidSites.serpentArena(level, 1);
            if (sky != null) {
                double x = player.getX() - sky.getX(), z = player.getZ() - (sky.getZ() + VoidArena.SERPENT_RADIUS - 6);
                int floor = sky.getY() - 1;
                // Over the wall or through it; the stair to the south is left alone
                boolean beside = z < VoidArena.SERPENT_RADIUS - 2 || Math.abs(x) > 5;
                if (beside && x * x + z * z < 48 * 48 && player.getY() < floor - 8) {
                    back(player, sky.above(), 0);
                    return;
                }
            }
        }
        if (player.onGround() && player.getY() > 10 && player.tickCount % 20 == 0)
            kept.putLong(SAFE, player.blockPosition().asLong());
        if (player.getY() < 0)
            back(player, kept.contains(SAFE) ? BlockPos.of(kept.getLong(SAFE))
                    : BlockPos.containing(RealmSites.ensure(level, ModVoid.ACT)), 6);
    }

    private static void back(ServerPlayer player, BlockPos to, int bruise) {
        player.stopRiding();
        player.teleportTo(to.getX() + .5, to.getY() + .5, to.getZ() + .5);
        player.setDeltaMovement(0, 0, 0);
        player.hurtMarked = true;
        player.fallDistance = 0;
        if (bruise > 0)
            player.hurt(player.damageSources().magic(), bruise);
        player.displayClientMessage(Component.translatable("dialogue.necromancy.void_rescue"), true);
    }
}
