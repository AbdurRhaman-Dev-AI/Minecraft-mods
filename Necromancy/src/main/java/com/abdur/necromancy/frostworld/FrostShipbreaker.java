package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModRealm;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Spawns both White-Light and Crimson (Red-Light) Aquamirae Shipbreakers randomly
 * near players in the Frost Realm ({@code necromancy:frost_realm}), day or night.
 * Uses optional reflection so the mod runs cleanly whether or not Aquamirae is installed.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class FrostShipbreaker {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String AQUAMIRAE_MOD_ID = "aquamirae";
    private static final int MAX_ACTIVE_SHIPBREAKERS = 2;
    private static final Scheduler SCHEDULER = new Scheduler();
    private static final Set<UUID> ACTIVE_EVENTS = ConcurrentHashMap.newKeySet();

    private static volatile boolean reflectionChecked;
    private static volatile boolean reflectionWarned;
    @Nullable
    private static Method triggerMethod;
    @Nullable
    private static Object networkingInstance;
    @Nullable
    private static Method sendToMethod;
    @Nullable
    private static Object earthquakePayload;
    @Nullable
    private static Object spawnEnabledConfig;
    @Nullable
    private static Method configGetMethod;

    private FrostShipbreaker() {
    }

    /** Shipbreaker is permanently restricted to the Frost Dimension ({@code necromancy:frost_realm}). */
    public static boolean isShipbreakerAllowed(@Nullable ServerLevel level) {
        return level != null && level.dimension() == ModRealm.FROST_REALM;
    }

    public static void onEventStarted(@Nullable UUID id) {
        if (id != null) {
            ACTIVE_EVENTS.add(id);
        }
    }

    public static void onEventStopped(@Nullable UUID id) {
        if (id != null) {
            ACTIVE_EVENTS.remove(id);
        }
    }

    /**
     * Tracks random Shipbreaker triggers in the Frost Realm (faster at night,
     * still active during the day so both White and Red variants can surprise players).
     */
    public static final class Scheduler {
        public static final long DAY_LENGTH = 24000L;
        public static final int NIGHT_START = 13000;
        public static final int NIGHT_END = 22500;
        public static final int ENTRY_GRACE = 300;
        public static final int NIGHT_MIN_INTERVAL = 2800;
        public static final int NIGHT_MAX_INTERVAL = 6000;
        public static final int DAY_MIN_INTERVAL = 4400;
        public static final int DAY_MAX_INTERVAL = 8000;

        private long nextTriggerGameTime = -1L;

        public boolean poll(long dayTime, RandomSource random) {
            int timeOfDay = (int) Math.floorMod(dayTime, DAY_LENGTH);
            boolean night = timeOfDay >= NIGHT_START && timeOfDay < NIGHT_END;
            if (nextTriggerGameTime < 0L) {
                int initialDelay = ENTRY_GRACE + random.nextInt(night ? 900 : 1500);
                nextTriggerGameTime = dayTime + initialDelay;
                return false;
            }
            if (dayTime < nextTriggerGameTime) {
                return false;
            }
            int min = night ? NIGHT_MIN_INTERVAL : DAY_MIN_INTERVAL;
            int max = night ? NIGHT_MAX_INTERVAL : DAY_MAX_INTERVAL;
            nextTriggerGameTime = dayTime + min + random.nextInt(max - min + 1);
            return true;
        }

        public void reset() {
            nextTriggerGameTime = -1L;
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SCHEDULER.reset();
        ACTIVE_EVENTS.clear();
        RedShipbreaker.resetServer();
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTo() == ModRealm.FROST_REALM) {
            RedShipbreaker.syncAllToPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.level().dimension() == ModRealm.FROST_REALM) {
            RedShipbreaker.syncAllToPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("frostshipbreaker")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("white").executes(ctx -> summonCommand(ctx.getSource().getPlayerOrException(), false)))
                .then(Commands.literal("red").executes(ctx -> summonCommand(ctx.getSource().getPlayerOrException(), true))));
    }

    private static int summonCommand(ServerPlayer player, boolean red) {
        ServerLevel level = player.serverLevel();
        if (level.dimension() != ModRealm.FROST_REALM) {
            player.sendSystemMessage(Component.literal("Shipbreakers can only be summoned in the Frost Realm.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        if (!ModList.get().isLoaded(AQUAMIRAE_MOD_ID)) {
            player.sendSystemMessage(Component.literal("Aquamirae is not loaded.")
                    .withStyle(ChatFormatting.RED));
            return 0;
        }
        boolean ok = triggerNearPlayer(level, player, red, 18.0D);
        if (ok) {
            player.sendSystemMessage(Component.literal(red
                    ? "Summoned a Crimson (Red-Light) Shipbreaker nearby!"
                    : "Summoned a Frost (White-Light) Shipbreaker nearby!")
                    .withStyle(red ? ChatFormatting.RED : ChatFormatting.AQUA));
            return 1;
        }
        return 0;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level))
            return;
        if (level.dimension() != ModRealm.FROST_REALM)
            return;
        if (level.getGameTime() % 20L != 0L)
            return;
        if (!ModList.get().isLoaded(AQUAMIRAE_MOD_ID))
            return;
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        if (level.players().isEmpty())
            return;
        if (ACTIVE_EVENTS.size() >= MAX_ACTIVE_SHIPBREAKERS)
            return;
        if (!isAquamiraeSpawningEnabled())
            return;
        if (!SCHEDULER.poll(level.getDayTime(), level.getRandom()))
            return;

        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer player : level.players()) {
            if (player.isAlive() && !player.isSpectator()) {
                candidates.add(player);
            }
        }
        if (candidates.isEmpty())
            return;

        ServerPlayer target = candidates.get(level.getRandom().nextInt(candidates.size()));
        boolean spawnRed = level.getRandom().nextBoolean(); // 50/50 white vs red
        double offsetDist = 25.0D + level.getRandom().nextDouble() * 25.0D;
        triggerNearPlayer(level, target, spawnRed, offsetDist);
    }

    private static boolean triggerNearPlayer(ServerLevel level, ServerPlayer player, boolean red, double offsetDist) {
        initReflection();
        Method trigger = triggerMethod;
        if (trigger == null) {
            return false;
        }
        double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
        Vec3 spawnPos = player.position().add(Math.cos(angle) * offsetDist, 0.0D, Math.sin(angle) * offsetDist);
        if (red) {
            RedShipbreaker.beginSpawningRed();
        }
        try {
            Object created = trigger.invoke(null, level, spawnPos);
            if (created != null) {
                notifyNearbyPlayers(level, spawnPos, red);
                sendEarthquake(player);
                return true;
            }
            return false;
        } catch (ReflectiveOperationException ex) {
            warnOnce("Failed to trigger Aquamirae Shipbreaker in the Frost realm", ex);
            return false;
        } finally {
            if (red) {
                RedShipbreaker.endSpawningRed();
            }
        }
    }

    private static void notifyNearbyPlayers(ServerLevel level, Vec3 origin, boolean red) {
        Component msg = Component.translatable(red
                ? "message.necromancy.red_shipbreaker_spawn"
                : "message.necromancy.white_shipbreaker_spawn")
                .withStyle(red ? ChatFormatting.RED : ChatFormatting.AQUA, ChatFormatting.BOLD);
        for (ServerPlayer sp : level.players()) {
            if (sp.position().distanceToSqr(origin) <= 256.0D * 256.0D) {
                sp.displayClientMessage(msg, true);
            }
        }
    }

    private static void sendEarthquake(ServerPlayer player) {
        Object payload = earthquakePayload;
        if (payload == null) {
            return;
        }
        try {
            Method sendTo = sendToMethod;
            if (sendTo != null) {
                sendTo.invoke(networkingInstance, player, payload);
            } else if (payload instanceof CustomPacketPayload customPayload) {
                PacketDistributor.sendToPlayer(player, customPayload);
            }
        } catch (ReflectiveOperationException ex) {
            warnOnce("Failed to send Aquamirae earthquake payload", ex);
        }
    }

    private static void initReflection() {
        if (reflectionChecked)
            return;
        reflectionChecked = true;
        try {
            Class<?> eventClass = Class.forName("dev.obscuria.aquamirae.server.event.ShipbreakerEvent");
            triggerMethod = eventClass.getMethod("trigger", ServerLevel.class, Vec3.class);

            Class<?> configClass = Class.forName("dev.obscuria.aquamirae.config.CommonConfig");
            Field enabledField = configClass.getField("ENABLE_SHIPBREAKER_SPAWNING");
            spawnEnabledConfig = enabledField.get(null);
            if (spawnEnabledConfig != null)
                configGetMethod = spawnEnabledConfig.getClass().getMethod("get");

            Class<?> payloadClass = Class.forName("dev.obscuria.aquamirae.network.ClientboundTestPayload");
            Field earthquakeField = payloadClass.getField("EARTHQUAKE");
            earthquakePayload = earthquakeField.get(null);

            try {
                Class<?> netClass = Class.forName("dev.obscuria.fragmentum.api.network.FragmentumNetworking");
                Class<?> payloadIface = Class.forName("dev.obscuria.fragmentum.api.network.PacketPayload");
                networkingInstance = netClass.getField("INSTANCE").get(null);
                sendToMethod = netClass.getMethod("sendTo", ServerPlayer.class, payloadIface);
            } catch (ReflectiveOperationException ignored) {
                networkingInstance = null;
                try {
                    Class<?> netClass = Class.forName("dev.obscuria.fragmentum.content.network.FragmentumNetworking");
                    sendToMethod = netClass.getMethod("sendTo", ServerPlayer.class, CustomPacketPayload.class);
                } catch (ReflectiveOperationException ignoredFallback) {
                    sendToMethod = null;
                }
            }
        } catch (ReflectiveOperationException ex) {
            triggerMethod = null;
            warnOnce("Could not hook Aquamirae ShipbreakerEvent; random Frost spawns disabled", ex);
        }
    }

    private static boolean isAquamiraeSpawningEnabled() {
        initReflection();
        if (triggerMethod == null)
            return false;
        if (spawnEnabledConfig == null || configGetMethod == null)
            return true;
        try {
            Object value = configGetMethod.invoke(spawnEnabledConfig);
            return !(value instanceof Boolean enabled) || enabled;
        } catch (ReflectiveOperationException ex) {
            warnOnce("Could not read Aquamirae ENABLE_SHIPBREAKER_SPAWNING config", ex);
            return true;
        }
    }

    private static void warnOnce(String message, Throwable error) {
        if (reflectionWarned)
            return;
        reflectionWarned = true;
        LOGGER.warn("{}: {}", message, error.toString());
    }
}
