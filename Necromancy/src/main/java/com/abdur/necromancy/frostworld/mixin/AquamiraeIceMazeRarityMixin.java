package com.abdur.necromancy.frostworld.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps Aquamirae's Ice Maze out of {@code minecraft:deep_cold_ocean} so it only generates in the
 * rarer {@code minecraft:deep_frozen_ocean} and in the Frost Dimension ({@code frost_pastel}, {@code frost_sea}).
 */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.neoforge.common.IceMazeBiomeModifier", remap = false)
public class AquamiraeIceMazeRarityMixin {
    @Inject(method = "modify", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$skipDeepColdOcean(Holder<Biome> biome, BiomeModifier.Phase phase,
                                              ModifiableBiomeInfo.BiomeInfo.Builder builder, CallbackInfo ci) {
        if (biome.is(Biomes.DEEP_COLD_OCEAN)) {
            ci.cancel();
        }
    }
}
