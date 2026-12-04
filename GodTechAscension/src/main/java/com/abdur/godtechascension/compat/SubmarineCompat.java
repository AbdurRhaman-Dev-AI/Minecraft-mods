package com.abdur.godtechascension.compat;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.registry.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.Optional;

/**
 * Configures create_submarine hull ratings for Titanium Casing (450m Base Depth,
 * ultra-low implosion chance) without requiring a compile-time dependency.
 */
public final class SubmarineCompat {

    private static final Logger LOGGER = LoggerFactory.getLogger(SubmarineCompat.class);
    private static final String SUBMARINE_MODID = "create_submarine";
    private static final String HULL_CONFIG_CLASS = "com.maxenonyme.createsubmarine.submarine.config.HullStrengthConfig";
    private static final String TITANIUM_CASING_ID = GodTechAscension.MODID + ":titanium_casing";
    public static final int TITANIUM_CASING_DEPTH = 450;
    public static final float TITANIUM_CASING_IMPLOSION_CHANCE = 0.03F;

    private SubmarineCompat() {
    }

    public static void register(IEventBus modEventBus) {
        if (!ModList.get().isLoaded(SUBMARINE_MODID)) {
            return;
        }
        modEventBus.addListener((FMLLoadCompleteEvent event) -> event.enqueueWork(SubmarineCompat::ensureTitaniumHullDepth));
        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> ensureTitaniumHullDepth());
    }

    public static void ensureTitaniumHullDepth() {
        try {
            Class<?> hullCfg = Class.forName(HULL_CONFIG_CLASS);
            Method getFor = hullCfg.getMethod("getFor", BlockState.class);
            Optional<?> current = (Optional<?>) getFor.invoke(null, ModBlocks.TITANIUM_CASING.get().defaultBlockState());
            if (current.isPresent()) {
                Object prop = current.get();
                int depth = (int) prop.getClass().getMethod("maxWaterDepth").invoke(prop);
                float implosion = (float) prop.getClass().getMethod("implosionChance").invoke(prop);
                if (depth >= TITANIUM_CASING_DEPTH && implosion <= TITANIUM_CASING_IMPLOSION_CHANCE) {
                    return;
                }
            }
            Method update = hullCfg.getMethod("update", String.class, int.class, float.class);
            Method save = hullCfg.getMethod("save");
            update.invoke(null, TITANIUM_CASING_ID, TITANIUM_CASING_DEPTH, TITANIUM_CASING_IMPLOSION_CHANCE);
            save.invoke(null);
        } catch (Throwable t) {
            LOGGER.debug("Could not apply Create Submarine hull rating for Titanium Casing", t);
        }
    }
}
