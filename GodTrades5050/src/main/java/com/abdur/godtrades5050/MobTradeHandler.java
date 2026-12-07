package com.abdur.godtrades5050;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles opening the All-Mob trade screen and keeping the player safe from
 * mob attacks while actively trading (plus a 3-second grace window afterward).
 */
public final class MobTradeHandler {

    public static final int POST_TRADE_GRACE_TICKS = 60; // 3 seconds
    private static final double PACIFY_RADIUS = 32.0D;

    private static final Map<UUID, TradeSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> GRACE_UNTIL_TICK = new ConcurrentHashMap<>();

    private MobTradeHandler() {
    }

    public record TradeSession(int containerId, UUID mobUuid, ResourceKey<Level> dimension) {
    }

    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getTarget() instanceof Mob mob) || !isTradableMob(mob)) {
            return;
        }

        Player player = event.getEntity();
        if (!shouldOpenMobTrade(player, mob, event.getItemStack())) {
            return;
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));

        if (!event.getLevel().isClientSide && player instanceof ServerPlayer serverPlayer) {
            openMobTrade(serverPlayer, mob);
        }
    }

    public static boolean isTradableMob(Mob mob) {
        return mob.isAlive() && !(mob instanceof AbstractVillager) && !(mob instanceof RicardoEntity);
    }

    /**
     * Shift+Right-Click opens trades on any mob. Plain Right-Click also opens trades
     * on hostile mobs, on Cows and Sheep (unless milking/shearing/dyeing/leading/naming),
     * or on non-rideable/non-tameable mobs when empty-handed.
     */
    public static boolean shouldOpenMobTrade(Player player, Mob mob, ItemStack held) {
        if (player.isShiftKeyDown()) {
            return true;
        }
        if (mob instanceof Enemy) {
            return true;
        }
        if (mob instanceof Cow || mob instanceof Sheep) {
            return !held.is(Items.BUCKET)
                    && !held.is(Items.BOWL)
                    && !held.is(Items.SHEARS)
                    && !held.is(Items.LEAD)
                    && !held.is(Items.NAME_TAG)
                    && !(held.getItem() instanceof DyeItem);
        }
        if (held.isEmpty()
                && !(mob instanceof TamableAnimal)
                && !(mob instanceof AbstractHorse)
                && !(mob instanceof Saddleable saddleable && saddleable.isSaddled())) {
            return true;
        }
        return false;
    }

    public static boolean openMobTrade(ServerPlayer player, Mob mob) {
        for (TradeSession session : ACTIVE_SESSIONS.values()) {
            if (session.mobUuid().equals(mob.getUUID())) {
                player.displayClientMessage(
                        Component.literal("This mob is already trading with someone!").withStyle(ChatFormatting.YELLOW),
                        true
                );
                return false;
            }
        }

        MobMerchant merchant = new MobMerchant(mob);
        pacifyMob(mob, player);
        pacifyMobsAround(player);

        merchant.setTradingPlayer(player);
        Component title = mob.getDisplayName().copy().append(Component.literal(" - Mob Trades"));
        merchant.openTradingScreen(player, title, 1);

        if (player.containerMenu instanceof MerchantMenu menu) {
            beginTradeSession(player, menu.containerId, mob);
            pacifyMobsAround(player);
            player.displayClientMessage(
                    Component.literal("Peaceful Trade active — mobs won't attack while trading")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
            return true;
        }

        merchant.setTradingPlayer(null);
        return false;
    }

    public static void beginTradeSession(Player player, int containerId, Mob mob) {
        GRACE_UNTIL_TICK.remove(player.getUUID());
        ACTIVE_SESSIONS.put(
                player.getUUID(),
                new TradeSession(containerId, mob.getUUID(), mob.level().dimension())
        );
    }

    public static void endTradeSession(Player player, boolean grantGrace) {
        TradeSession removed = ACTIVE_SESSIONS.remove(player.getUUID());
        if (removed != null && grantGrace && !player.level().isClientSide) {
            GRACE_UNTIL_TICK.put(player.getUUID(), player.level().getGameTime() + POST_TRADE_GRACE_TICKS);
            player.displayClientMessage(
                    Component.literal("Trade closed — mobs resume attacking in 3s!")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
        }
    }

    public static void clearAllForTests() {
        ACTIVE_SESSIONS.clear();
        GRACE_UNTIL_TICK.clear();
    }

    public static boolean isActivelyTrading(Player player) {
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) {
            return false;
        }
        return player.containerMenu instanceof MerchantMenu menu && menu.containerId == session.containerId();
    }

    public static boolean isProtectedFromMobs(Player player) {
        if (isActivelyTrading(player)) {
            return true;
        }
        return isWithinGraceWindow(player.getUUID(), player.level().getGameTime());
    }

    public static boolean isWithinGraceWindow(UUID playerId, long gameTime) {
        Long graceUntil = GRACE_UNTIL_TICK.get(playerId);
        if (graceUntil == null) {
            return false;
        }
        if (gameTime < graceUntil) {
            return true;
        }
        GRACE_UNTIL_TICK.remove(playerId);
        return false;
    }

    public static void startGraceWindowForTest(UUID playerId, long gameTime) {
        ACTIVE_SESSIONS.remove(playerId);
        GRACE_UNTIL_TICK.put(playerId, gameTime + POST_TRADE_GRACE_TICKS);
    }

    public static void onLivingChangeTarget(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof Player player && isProtectedFromMobs(player)) {
            event.setNewAboutToBeSetTarget(null);
            event.setCanceled(true);
            if (event.getEntity() instanceof Creeper creeper && creeper.getSwellDir() > 0) {
                creeper.setSwellDir(-1);
            }
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !isProtectedFromMobs(player)) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        Entity direct = event.getSource().getDirectEntity();
        if (attacker instanceof Mob || direct instanceof Mob) {
            event.setCanceled(true);
        }
    }

    public static void onContainerClose(PlayerContainerEvent.Close event) {
        Player player = event.getEntity();
        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session != null && event.getContainer().containerId == session.containerId()) {
            endTradeSession(player, true);
        }
    }

    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ACTIVE_SESSIONS.remove(event.getEntity().getUUID());
        GRACE_UNTIL_TICK.remove(event.getEntity().getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        TradeSession session = ACTIVE_SESSIONS.get(player.getUUID());
        if (session == null) {
            return;
        }

        if (!(player.containerMenu instanceof MerchantMenu menu) || menu.containerId != session.containerId()) {
            endTradeSession(player, true);
            return;
        }

        Entity targetEntity = serverLevel.getEntity(session.mobUuid());
        if (!(targetEntity instanceof Mob mob) || !mob.isAlive() || !serverLevel.dimension().equals(session.dimension())) {
            player.closeContainer();
            return;
        }

        mob.getNavigation().stop();
        mob.getLookControl().setLookAt(player);
        pacifyMob(mob, player);

        if (serverLevel.getGameTime() % 4 == 0) {
            pacifyMobsAround(player);
        }
    }

    public static void pacifyMobsAround(Player player) {
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(PACIFY_RADIUS))) {
            pacifyMob(mob, player);
        }
    }

    private static void pacifyMob(Mob mob, Player player) {
        if (mob.getTarget() == player) {
            mob.setTarget(null);
        }
        if (mob.getLastHurtByMob() == player) {
            mob.setLastHurtByMob(null);
        }
        if (mob instanceof Creeper creeper && creeper.getSwellDir() > 0 && mob.distanceToSqr(player) <= PACIFY_RADIUS * PACIFY_RADIUS) {
            creeper.setSwellDir(-1);
        }
    }
}
