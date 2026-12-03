package com.abdur.godtechascension.block;

import net.minecraft.core.BlockPos;

import java.util.function.BiConsumer;

/**
 * Common-safe client sound dispatch bridge for the Arc Reactor so dedicated servers
 * never reference or load client sound classes.
 */
public final class ArcReactorClientHooks {

    public static final long SOUND_STARTUP_GRACE_MS = 1000L;
    public static final long SOUND_ENGINE_TICK_GRACE_MS = 500L;
    public static final long SOUND_HEARTBEAT_TIMEOUT_MS = 750L;

    private static volatile BiConsumer<BlockPos, Boolean> soundSync = (pos, running) -> {};

    private ArcReactorClientHooks() {
    }

    public static void setSoundSyncHandler(BiConsumer<BlockPos, Boolean> handler) {
        soundSync = handler != null ? handler : (pos, running) -> {};
    }

    public static void syncSound(BlockPos pos, boolean running) {
        soundSync.accept(pos, running);
    }

    /**
     * Determines whether an Arc Reactor loop sound is still active, including inside Sable physics
     * ships where SoundEngineMixin wraps the instance in MovingSoundInstanceDelegate so
     * SoundManager.isActive(rawInstance) returns false even while tick() is actively running.
     */
    public static boolean isManagedSoundAlive(
            boolean stopped,
            boolean engineReportsActive,
            long nowMs,
            long createdAtMs,
            long lastHeartbeatMs,
            long lastEngineTickMs) {
        if (stopped || (nowMs - lastHeartbeatMs) > SOUND_HEARTBEAT_TIMEOUT_MS) {
            return false;
        }
        if (engineReportsActive) {
            return true;
        }
        boolean tickedRecently = lastEngineTickMs > 0L && (nowMs - lastEngineTickMs) < SOUND_ENGINE_TICK_GRACE_MS;
        boolean startingUp = (nowMs - createdAtMs) < SOUND_STARTUP_GRACE_MS;
        return tickedRecently || startingUp;
    }
}
