package com.abdur.createmodaddons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Client-only listener isolating Minecraft client class references away from dedicated servers.
 */
final class ClientOptionsTuner {
    private ClientOptionsTuner() {
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(ClientOptionsTuner::onClientSetup);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        if (!LitePerformanceHelper.isFirstRunPending()) {
            return;
        }
        event.enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            var opts = mc.options;
            if (opts != null) {
                if (opts.framerateLimit().get() > 60) {
                    opts.framerateLimit().set(60);
                }
                if (opts.enableVsync().get()) {
                    opts.enableVsync().set(false);
                }
                if (opts.renderDistance().get() > 8) {
                    opts.renderDistance().set(8);
                }
                if (opts.simulationDistance().get() > 6) {
                    opts.simulationDistance().set(6);
                }
                if (opts.mipmapLevels().get() > 1) {
                    opts.mipmapLevels().set(1);
                }
                if (opts.biomeBlendRadius().get() > 1) {
                    opts.biomeBlendRadius().set(1);
                }
                if (opts.entityDistanceScaling().get() > 0.75D) {
                    opts.entityDistanceScaling().set(0.75D);
                }
                opts.particles().set(ParticleStatus.DECREASED);
                opts.save();
            }
            LitePerformanceHelper.markFirstRunApplied();
        });
    }
}
