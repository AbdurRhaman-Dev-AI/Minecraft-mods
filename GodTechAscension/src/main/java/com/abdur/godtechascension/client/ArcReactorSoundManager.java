package com.abdur.godtechascension.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Map;

/**
 * Manages client-side looping Arc Reactor sound instances for instant start and zero-delay shutoff.
 */
public final class ArcReactorSoundManager {

    private static final Map<BlockPos, ArcReactorSoundInstance> ACTIVE = new HashMap<>();

    private ArcReactorSoundManager() {
    }

    public static void sync(BlockPos pos, boolean running) {
        Minecraft mc = Minecraft.getInstance();
        SoundManager soundManager = mc.getSoundManager();
        if (running) {
            ArcReactorSoundInstance existing = ACTIVE.get(pos);
            if (existing != null) {
                existing.heartbeat();
                if (existing.isManagedActive(soundManager.isActive(existing))) {
                    return;
                }
                existing.forceStop();
                soundManager.stop(existing);
            }
            ArcReactorSoundInstance next = new ArcReactorSoundInstance(pos);
            ACTIVE.put(pos.immutable(), next);
            soundManager.play(next);
        } else {
            stop(pos);
        }
    }

    public static void stop(BlockPos pos) {
        ArcReactorSoundInstance existing = ACTIVE.remove(pos);
        if (existing != null) {
            existing.forceStop();
            Minecraft.getInstance().getSoundManager().stop(existing);
        }
    }

    public static void remove(BlockPos pos, ArcReactorSoundInstance inst) {
        ACTIVE.remove(pos, inst);
    }

    public static void stopAll() {
        SoundManager soundManager = Minecraft.getInstance().getSoundManager();
        for (ArcReactorSoundInstance inst : ACTIVE.values()) {
            inst.forceStop();
            soundManager.stop(inst);
        }
        ACTIVE.clear();
    }
}
