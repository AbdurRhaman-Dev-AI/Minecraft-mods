package com.abdur.godtechascension.registry;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.worldgen.BoostAllOresBiomeModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers NeoForge BiomeModifier codecs for GodTech: Ascension.
 */
public final class ModBiomeModifiers {

    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, GodTechAscension.MODID);

    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<BoostAllOresBiomeModifier>> BOOST_ALL_ORES =
            BIOME_MODIFIER_SERIALIZERS.register("boost_all_ores", () -> BoostAllOresBiomeModifier.CODEC);

    private ModBiomeModifiers() {
    }
}
