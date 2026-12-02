package com.abdur.godtechascension.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Multiplies spawn frequency by 10x for all vanilla ores (including Iron, Gold, Copper,
 * Diamond, Emerald, Redstone, Lapis, Coal, Quartz, and Ancient Debris) and all modded
 * ores/oil reservoirs (Titanium, Zinc, Uranium, Thorium, Lead, Lithium, Nickel, Nitrate,
 * and TFMG Oil Deposits/Wells) without inflating vanilla dirt/gravel/stone pockets.
 */
public final class BoostAllOresBiomeModifier implements BiomeModifier {

    public static final int ORE_MULTIPLIER = 10;
    public static final MapCodec<BoostAllOresBiomeModifier> CODEC = MapCodec.unit(BoostAllOresBiomeModifier::new);

    private static final Set<String> EXCLUDED_MINECRAFT_ORES = Set.of(
            "ore_dirt",
            "ore_gravel",
            "ore_gravel_nether",
            "ore_granite_upper",
            "ore_granite_lower",
            "ore_diorite_upper",
            "ore_diorite_lower",
            "ore_andesite_upper",
            "ore_andesite_lower",
            "ore_tuff",
            "ore_clay",
            "ore_infested",
            "ore_magma",
            "ore_soul_sand",
            "ore_blackstone"
    );

    // Instance-scoped cache so each world/datapack load gets fresh Holder<ConfiguredFeature> references
    private final Map<PlacedFeature, Holder<PlacedFeature>> boostedCache = new IdentityHashMap<>();

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.AFTER_EVERYTHING) {
            return;
        }
        boostStep(builder, GenerationStep.Decoration.UNDERGROUND_ORES);
        boostStep(builder, GenerationStep.Decoration.UNDERGROUND_DECORATION);
        boostStep(builder, GenerationStep.Decoration.FLUID_SPRINGS);
    }

    private void boostStep(ModifiableBiomeInfo.BiomeInfo.Builder builder, GenerationStep.Decoration step) {
        List<Holder<PlacedFeature>> features = builder.getGenerationSettings().getFeatures(step);
        for (int i = 0; i < features.size(); i++) {
            Holder<PlacedFeature> holder = features.get(i);
            if (shouldBoost(holder, step)) {
                PlacedFeature original = holder.value();
                Holder<PlacedFeature> boosted = boostedCache.computeIfAbsent(original, BoostAllOresBiomeModifier::createBoosted);
                features.set(i, boosted);
            }
        }
    }

    private static boolean shouldBoost(Holder<PlacedFeature> holder, GenerationStep.Decoration step) {
        Optional<ResourceKey<PlacedFeature>> keyOpt = holder.unwrapKey();
        if (keyOpt.isEmpty()) {
            return false;
        }
        ResourceLocation id = keyOpt.get().location();
        String ns = id.getNamespace();
        String path = id.getPath();

        if (step == GenerationStep.Decoration.FLUID_SPRINGS) {
            return path.contains("oil");
        }

        if ("minecraft".equals(ns)) {
            return path.startsWith("ore_") && !EXCLUDED_MINECRAFT_ORES.contains(path);
        }

        if (step == GenerationStep.Decoration.UNDERGROUND_ORES) {
            return true;
        }

        return path.contains("ore") || path.contains("oil") || path.contains("deposit")
                || path.contains("uranium") || path.contains("titanium")
                || path.contains("thorium") || path.contains("lithium")
                || path.contains("zinc") || path.contains("lead")
                || path.contains("nickel") || path.contains("nitrate");
    }

    private static Holder<PlacedFeature> createBoosted(PlacedFeature original) {
        List<PlacementModifier> boosted = new ArrayList<>(original.placement().size() + 1);
        boosted.add(CountPlacement.of(ORE_MULTIPLIER));
        boosted.addAll(original.placement());
        return Holder.direct(new PlacedFeature(original.feature(), List.copyOf(boosted)));
    }

    @Override
    public MapCodec<? extends BiomeModifier> codec() {
        return CODEC;
    }
}
