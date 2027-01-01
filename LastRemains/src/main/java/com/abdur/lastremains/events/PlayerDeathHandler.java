package com.abdur.lastremains.events;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.data.DeathHistorySavedData;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.grave.GraveSystem;
import com.abdur.lastremains.inventory.CorpseInventory;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Intercepts player death at LOWEST priority to atomically capture the player's inventory
 * into a {@link PlayerCorpseEntity} before vanilla drops run, preventing duplicates and loss.
 */
@EventBusSubscriber(modid = LastRemainsMod.MODID)
public final class PlayerDeathHandler {
    private PlayerDeathHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !CorpseConfig.isEnabled()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }

        CorpseInventory captured = new CorpseInventory();
        int count = captured.captureFromPlayer(player);
        if (count == 0 && !CorpseConfig.isSpawnOnEmptyInventory()) {
            return;
        }

        Vec3 safePos = GraveSystem.findSafeCorpsePosition(level, player.position());
        BlockPos deathBlockPos = BlockPos.containing(safePos);
        CorpsePose pose = CorpseConfig.isRandomPosesEnabled()
                ? CorpsePose.random(level.random)
                : CorpsePose.BACK_DEATH;
        boolean slim = isSlimFromProfile(player);

        CorpseData data = new CorpseData(
                UUID.randomUUID(),
                player.getUUID(),
                player.getGameProfile().getName(),
                new ResolvableProfile(player.getGameProfile()),
                level.getGameTime(),
                System.currentTimeMillis(),
                deathBlockPos,
                level.dimension().location(),
                pose,
                player.getYRot(),
                slim
        );

        PlayerCorpseEntity corpse = PlayerCorpseEntity.create(level, data, captured);
        corpse.setPos(safePos.x, safePos.y, safePos.z);
        level.addFreshEntity(corpse);

        DeathHistorySavedData.get(level.getServer()).record(player.getUUID(), data);

        if (CorpseConfig.isNotifyCoordsOnDeath()) {
            player.sendSystemMessage(Component.translatable(
                    "message.lastremains.death_coords",
                    deathBlockPos.getX(),
                    deathBlockPos.getY(),
                    deathBlockPos.getZ(),
                    data.getDimensionId().toString()
            ).withStyle(ChatFormatting.GRAY));
        }
    }

    private static boolean isSlimFromProfile(ServerPlayer player) {
        return player.getGameProfile().getProperties().get("textures").stream()
                .map(com.mojang.authlib.properties.Property::value)
                .anyMatch(val -> {
                    try {
                        String decoded = new String(java.util.Base64.getDecoder().decode(val), java.nio.charset.StandardCharsets.UTF_8);
                        return decoded.contains("\"model\":\"slim\"") || decoded.contains("\"model\": \"slim\"");
                    } catch (IllegalArgumentException ignored) {
                        return false;
                    }
                });
    }
}
