package com.abdur.adventuremod.worldgen;

import com.abdur.adventuremod.registry.ModEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

/**
 * Lightweight biome spawn injector for deep ocean monsters (Abyssal Stalker, Trench Brute)
 * and low-CPU wildlife (Sky Falcon, Forest Stag) without heavy external worldgen libraries.
 */
public final class AdventureSpawnsBiomeModifier implements BiomeModifier {

    public static final AdventureSpawnsBiomeModifier INSTANCE = new AdventureSpawnsBiomeModifier();
    public static final MapCodec<AdventureSpawnsBiomeModifier> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD) {
            return;
        }
        if (biome.is(BiomeTags.IS_DEEP_OCEAN)) {
            builder.getMobSpawnSettings().addSpawn(
                    MobCategory.WATER_CREATURE,
                    new MobSpawnSettings.SpawnerData(ModEntities.ABYSSAL_STALKER.get(), 14, 1, 2)
            );
            builder.getMobSpawnSettings().addSpawn(
                    MobCategory.WATER_CREATURE,
                    new MobSpawnSettings.SpawnerData(ModEntities.TRENCH_BRUTE.get(), 6, 1, 1)
            );
        } else if (biome.is(BiomeTags.IS_OCEAN)) {
            builder.getMobSpawnSettings().addSpawn(
                    MobCategory.WATER_CREATURE,
                    new MobSpawnSettings.SpawnerData(ModEntities.ABYSSAL_STALKER.get(), 8, 1, 2)
            );
        } else if (biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_MOUNTAIN)) {
            builder.getMobSpawnSettings().addSpawn(
                    MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(ModEntities.FOREST_STAG.get(), 8, 1, 2)
            );
            builder.getMobSpawnSettings().addSpawn(
                    MobCategory.CREATURE,
                    new MobSpawnSettings.SpawnerData(ModEntities.SKY_FALCON.get(), 6, 1, 2)
            );
        }
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
