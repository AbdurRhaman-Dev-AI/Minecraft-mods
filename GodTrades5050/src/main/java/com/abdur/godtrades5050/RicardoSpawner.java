package com.abdur.godtrades5050;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.List;

/**
 * Periodically spawns Ricardo Milos near players like a Wandering Trader
 * and ensures no mob ever targets or harms Ricardo.
 */
public final class RicardoSpawner {

    private static final int CHECK_INTERVAL_TICKS = 1200; // check every 60s
    private static final double MIN_SPAWN_DIST = 10.0D;
    private static final double MAX_SPAWN_DIST = 22.0D;
    private static final double NO_DUPLICATE_RADIUS = 96.0D;

    private static int spawnCountdown = 6000; // initial 5 min wait before first random roll

    private RicardoSpawner() {
    }

    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof RicardoEntity) {
            event.setNewAboutToBeSetTarget(null);
            event.setCanceled(true);
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof RicardoEntity)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        Entity direct = event.getSource().getDirectEntity();
        if (attacker instanceof net.minecraft.world.entity.Mob || direct instanceof net.minecraft.world.entity.Mob) {
            event.setCanceled(true);
        }
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel overworld = event.getServer().overworld();
        if (overworld == null) {
            return;
        }
        List<ServerPlayer> players = overworld.players();
        if (players.isEmpty()) {
            return;
        }
        if (--spawnCountdown > 0) {
            return;
        }
        spawnCountdown = CHECK_INTERVAL_TICKS;

        RandomSource random = overworld.random;
        // Wandering Trader-style ~10% roll per minute check when no Ricardo is nearby
        if (random.nextInt(10) != 0) {
            return;
        }

        ServerPlayer anchor = players.get(random.nextInt(players.size()));
        if (anchor.isSpectator()) {
            return;
        }

        AABB searchBox = anchor.getBoundingBox().inflate(NO_DUPLICATE_RADIUS);
        if (!overworld.getEntitiesOfClass(RicardoEntity.class, searchBox).isEmpty()) {
            return;
        }

        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dist = MIN_SPAWN_DIST + random.nextDouble() * (MAX_SPAWN_DIST - MIN_SPAWN_DIST);
            int x = (int) Math.floor(anchor.getX() + Math.cos(angle) * dist);
            int z = (int) Math.floor(anchor.getZ() + Math.sin(angle) * dist);
            BlockPos top = overworld.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
            if (top.getY() <= overworld.getMinBuildHeight() + 1) {
                continue;
            }
            if (!overworld.getBlockState(top).isAir() || !overworld.getBlockState(top.above()).isAir()) {
                continue;
            }

            RicardoEntity ricardo = RicardoRegistry.RICARDO_MILOS.get().create(
                    overworld, null, top, MobSpawnType.EVENT, true, false
            );
            if (ricardo != null) {
                overworld.addFreshEntity(ricardo);
                for (Player nearby : overworld.getEntitiesOfClass(Player.class, ricardo.getBoundingBox().inflate(32.0D))) {
                    nearby.displayClientMessage(
                            Component.literal("Ricardo Milos has arrived nearby!").withStyle(ChatFormatting.LIGHT_PURPLE),
                            true
                    );
                }
                spawnCountdown = 12000; // cool down 10 min after a successful spawn
                return;
            }
        }
    }
}
