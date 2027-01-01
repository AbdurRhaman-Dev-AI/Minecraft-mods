package com.abdur.necromancy.client;

import com.abdur.necromancy.overworld.EarlyLowSpecConfig;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Applies adaptive first-run Minecraft video options for PCs with 8 GB RAM and integrated GPUs,
 * and re-runs {@link EarlyLowSpecConfig} once mods have generated their default TOML files.
 */
public final class LowSpecTuner {
    private static final Logger LOGGER = LogManager.getLogger("BrokenSeal/LowSpecTuner");

    private LowSpecTuner() {
    }

    public static void applyClientOptionsIfFirstRun() {
        if (!EarlyLowSpecConfig.isFirstRunPending()) {
            return;
        }
        try {
            boolean lowRam = EarlyLowSpecConfig.isLowRamJvm();
            // Re-run file config tuning now that mods have created their default TOML/JSON/INI files
            EarlyLowSpecConfig.applyCommonDefaults();
            EarlyLowSpecConfig.applyClientConfigDefaults(lowRam);

            Minecraft mc = Minecraft.getInstance();
            Options opts = mc.options;
            if (opts != null) {
                boolean changed = false;
                int maxRd = lowRam ? 6 : 8;
                int maxSim = lowRam ? 5 : 6;
                double maxEnt = lowRam ? 0.65D : 0.75D;
                int maxMip = lowRam ? 0 : 1;
                int maxBlend = lowRam ? 0 : 1;
                CloudStatus targetClouds = lowRam ? CloudStatus.OFF : CloudStatus.FAST;

                if (opts.renderDistance().get() > maxRd) { opts.renderDistance().set(maxRd); changed = true; }
                if (opts.simulationDistance().get() > maxSim) { opts.simulationDistance().set(maxSim); changed = true; }
                if (opts.entityDistanceScaling().get() > maxEnt) { opts.entityDistanceScaling().set(maxEnt); changed = true; }
                if (opts.mipmapLevels().get() > maxMip) { opts.mipmapLevels().set(maxMip); changed = true; }
                if (opts.biomeBlendRadius().get() > maxBlend) { opts.biomeBlendRadius().set(maxBlend); changed = true; }
                if (opts.graphicsMode().get() != GraphicsStatus.FAST) { opts.graphicsMode().set(GraphicsStatus.FAST); changed = true; }
                if (opts.cloudStatus().get() != targetClouds && (lowRam || opts.cloudStatus().get() == CloudStatus.FANCY)) {
                    opts.cloudStatus().set(targetClouds);
                    changed = true;
                }
                if (opts.particles().get() == ParticleStatus.ALL) { opts.particles().set(ParticleStatus.DECREASED); changed = true; }
                if (Boolean.TRUE.equals(opts.entityShadows().get())) { opts.entityShadows().set(false); changed = true; }
                if (opts.framerateLimit().get() > 60) { opts.framerateLimit().set(60); changed = true; }
                if (Boolean.TRUE.equals(opts.enableVsync().get())) { opts.enableVsync().set(false); changed = true; }
                if (lowRam && opts.menuBackgroundBlurriness().get() > 0) {
                    opts.menuBackgroundBlurriness().set(0);
                    changed = true;
                }
                if (!opts.resourcePacks.contains(EarlyLowSpecConfig.BUSHY_TREES_PACK_ID)) {
                    opts.resourcePacks.add(EarlyLowSpecConfig.BUSHY_TREES_PACK_ID);
                    changed = true;
                }
                if (changed) {
                    opts.save();
                }
            }
            EarlyLowSpecConfig.writeMarker();
            LOGGER.info("Applied Broken Seal low-spec profile v6 (lowRamMode={})", lowRam);
        } catch (Throwable t) {
            LOGGER.warn("Could not apply client low-spec options", t);
        }
    }
}
