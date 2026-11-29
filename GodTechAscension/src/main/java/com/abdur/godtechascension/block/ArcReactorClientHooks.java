package com.abdur.godtechascension.block;

import net.minecraft.core.BlockPos;

import java.util.function.BiConsumer;

/**
 * Common-safe client sound dispatch bridge for the Arc Reactor so dedicated servers
 * never reference or load client sound classes.
 */
public final class ArcReactorClientHooks {

    private static volatile BiConsumer<BlockPos, Boolean> soundSync = (pos, running) -> {};

    private ArcReactorClientHooks() {
    }

    public static void setSoundSyncHandler(BiConsumer<BlockPos, Boolean> handler) {
        soundSync = handler != null ? handler : (pos, running) -> {};
    }

    public static void syncSound(BlockPos pos, boolean running) {
        soundSync.accept(pos, running);
    }
}
