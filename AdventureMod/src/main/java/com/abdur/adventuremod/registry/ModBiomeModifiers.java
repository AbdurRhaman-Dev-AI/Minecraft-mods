package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.worldgen.AdventureSpawnsBiomeModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Registers Adventure Mod BiomeModifier codecs.
 */
public final class ModBiomeModifiers {

    public static final DeferredRegister<MapCodec<? extends BiomeModifier>> BIOME_MODIFIER_SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, AdventureMod.MODID);

    public static final DeferredHolder<MapCodec<? extends BiomeModifier>, MapCodec<AdventureSpawnsBiomeModifier>> ADVENTURE_SPAWNS =
            BIOME_MODIFIER_SERIALIZERS.register("adventure_spawns", () -> AdventureSpawnsBiomeModifier.CODEC);

    private ModBiomeModifiers() {
    }
}
