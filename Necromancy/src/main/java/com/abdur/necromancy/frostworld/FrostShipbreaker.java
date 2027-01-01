package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModRealm;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Triggers Aquamirae's Shipbreaker event 1 to 2 times per night in the Frost realm.
 * Uses optional reflection so the mod runs cleanly whether or not Aquamirae is installed.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class FrostShipbreaker {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String AQUAMIRAE_MOD_ID = "aquamirae";
    private static final Scheduler SCHEDULER = new Scheduler();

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

    /** Tracks planned nightly Shipbreaker triggers (1 or 2 per night) without spawning during daytime. */
    public static final class Scheduler {
        public static final long DAY_LENGTH = 24000L;
        public static final int NIGHT_START = 13000;
        public static final int NIGHT_END = 22500;
        public static final int MIN_GAP = 1200;
        public static final int ENTRY_GRACE = 200;

        private long plannedNight = Long.MIN_VALUE;
        private int lastTimeOfDay = -1;
        private final int[] plannedTicks = new int[2];
        private int plannedCount;
        private int nextIndex;

        public boolean poll(long dayTime, RandomSource random) {
            long dayIndex = Math.floorDiv(dayTime, DAY_LENGTH);
            int timeOfDay = (int) Math.floorMod(dayTime, DAY_LENGTH);
            if (timeOfDay < NIGHT_START || timeOfDay >= NIGHT_END) {
                lastTimeOfDay = timeOfDay;
                return false;
            }
            if (dayIndex != plannedNight || timeOfDay < lastTimeOfDay) {
                plannedNight = dayIndex;
                nextIndex = 0;
                int start = Math.max(NIGHT_START, timeOfDay + ENTRY_GRACE);
                if (start >= NIGHT_END) {
                    plannedCount = 0;
                    lastTimeOfDay = timeOfDay;
                    return false;
                }
                int count = 1 + random.nextInt(2);
                int window = NIGHT_END - start;
                if (count == 2 && window >= 3000) {
                    int mid = start + window / 2;
                    int firstEnd = Math.max(start, mid - MIN_GAP / 2);
                    int secondStart = Math.min(NIGHT_END - 400, mid + MIN_GAP / 2);
                    int secondEnd = Math.max(secondStart, NIGHT_END - 400);
                    plannedTicks[0] = start + random.nextInt(Math.max(1, firstEnd - start + 1));
                    plannedTicks[1] = secondStart + random.nextInt(Math.max(1, secondEnd - secondStart + 1));
                    plannedCount = 2;
                } else {
                    int end = Math.max(start, NIGHT_END - 400);
                    plannedTicks[0] = start + random.nextInt(Math.max(1, end - start + 1));
                    plannedCount = 1;
                }
            }
            lastTimeOfDay = timeOfDay;
            if (nextIndex < plannedCount && timeOfDay >= plannedTicks[nextIndex]) {
                nextIndex++;
                return true;
            }
            return false;
        }

        public void reset() {
            plannedNight = Long.MIN_VALUE;
            lastTimeOfDay = -1;
            plannedCount = 0;
            nextIndex = 0;
            plannedTicks[0] = 0;
            plannedTicks[1] = 0;
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SCHEDULER.reset();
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
        if (!isAquamiraeSpawningEnabled())
            return;
        if (!SCHEDULER.poll(level.getDayTime(), level.getRandom()))
            return;

        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer player : level.players())
            if (player.isAlive() && !player.isSpectator())
                candidates.add(player);
        if (candidates.isEmpty())
            return;

        ServerPlayer target = candidates.get(level.getRandom().nextInt(candidates.size()));
        triggerShipbreaker(level, target);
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
            warnOnce("Could not hook Aquamirae ShipbreakerEvent; nightly Frost spawns disabled", ex);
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

    private static void triggerShipbreaker(ServerLevel level, ServerPlayer player) {
        initReflection();
        Method trigger = triggerMethod;
        if (trigger == null)
            return;
        try {
            trigger.invoke(null, level, player.position());
            Object payload = earthquakePayload;
            if (payload != null) {
                Method sendTo = sendToMethod;
                if (sendTo != null) {
                    sendTo.invoke(networkingInstance, player, payload);
                } else if (payload instanceof CustomPacketPayload customPayload) {
                    PacketDistributor.sendToPlayer(player, customPayload);
                }
            }
        } catch (ReflectiveOperationException ex) {
            warnOnce("Failed to trigger Aquamirae Shipbreaker in the Frost realm", ex);
        }
    }

    private static void warnOnce(String message, Throwable error) {
        if (reflectionWarned)
            return;
        reflectionWarned = true;
        LOGGER.warn("{}: {}", message, error.toString());
    }
}
