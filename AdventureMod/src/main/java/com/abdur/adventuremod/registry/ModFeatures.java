package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.worldgen.DeepTrenchCarverFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers lightweight worldgen features for deep ocean trenches.
 */
public final class ModFeatures {

    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, AdventureMod.MODID);

    public static final DeferredHolder<Feature<?>, DeepTrenchCarverFeature> DEEP_TRENCH_CARVER =
            FEATURES.register("deep_trench_carver", () -> new DeepTrenchCarverFeature(NoneFeatureConfiguration.CODEC));

    private ModFeatures() {
    }
}
