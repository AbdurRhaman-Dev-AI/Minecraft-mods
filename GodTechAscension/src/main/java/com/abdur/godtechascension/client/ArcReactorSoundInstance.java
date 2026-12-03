package com.abdur.godtechascension.client;

import com.abdur.godtechascension.block.ArcReactorClientHooks;
import com.abdur.godtechascension.registry.ModBlocks;
import com.abdur.godtechascension.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Seamlessly looping Arc Reactor sound that monitors the block every client tick
 * and stops immediately with zero delay as soon as the reactor turns off or is removed.
 */
public class ArcReactorSoundInstance extends AbstractTickableSoundInstance {

    private final BlockPos pos;
    private final long createdAtMs;
    private volatile long lastHeartbeatMs;
    private volatile long lastEngineTickMs;

    public ArcReactorSoundInstance(BlockPos pos) {
        this(pos, System.currentTimeMillis());
    }

    ArcReactorSoundInstance(BlockPos pos, long nowMs) {
        super(ModSounds.ARC_REACTOR_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.pos = pos.immutable();
        this.createdAtMs = nowMs;
        this.lastHeartbeatMs = nowMs;
        this.lastEngineTickMs = 0L;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.45F;
        this.pitch = 1.0F;
        this.x = pos.getX() + 0.5D;
        this.y = pos.getY() + 0.5D;
        this.z = pos.getZ() + 0.5D;
    }

    public void heartbeat() {
        heartbeat(System.currentTimeMillis());
    }

    void heartbeat(long nowMs) {
        this.lastHeartbeatMs = nowMs;
    }

    public boolean isManagedActive(boolean engineReportsActive) {
        return isManagedActive(engineReportsActive, System.currentTimeMillis());
    }

    /**
     * Checks whether this sound instance is still alive, including when wrapped by Sable's
     * MovingSoundInstanceDelegate where SoundManager.isActive(this) returns false even though
     * the wrapper is actively driving this.tick() every client tick.
     */
    boolean isManagedActive(boolean engineReportsActive, long nowMs) {
        return ArcReactorClientHooks.isManagedSoundAlive(
                isStopped(),
                engineReportsActive,
                nowMs,
                createdAtMs,
                lastHeartbeatMs,
                lastEngineTickMs
        );
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        long now = System.currentTimeMillis();
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) {
            this.lastHeartbeatMs = now;
            this.lastEngineTickMs = now;
            return;
        }
        if ((now - lastHeartbeatMs) > ArcReactorClientHooks.SOUND_HEARTBEAT_TIMEOUT_MS) {
            forceStop();
            ArcReactorSoundManager.remove(pos, this);
            return;
        }
        Level level = mc.level;
        if (level == null || !level.isLoaded(pos)) {
            forceStop();
            ArcReactorSoundManager.remove(pos, this);
            return;
        }
        BlockState state = level.getBlockState(pos);
        boolean active = state.is(ModBlocks.ARC_REACTOR.get())
                && state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
        if (!active) {
            forceStop();
            ArcReactorSoundManager.remove(pos, this);
            return;
        }
        this.lastEngineTickMs = now;
    }

    public void forceStop() {
        this.stop();
    }
}
