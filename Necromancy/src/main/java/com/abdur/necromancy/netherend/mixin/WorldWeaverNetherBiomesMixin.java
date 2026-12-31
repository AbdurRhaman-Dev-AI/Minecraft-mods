package com.abdur.necromancy.netherend.mixin;

import com.abdur.necromancy.netherend.Companions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** BetterNether's biomes are not added to the vanilla Nether. They stay registered for use elsewhere. */
@Pseudo
@Mixin(targets = "org.betterx.wover.generator.impl.biomesource.nether.NetherBiomesHelper", remap = false)
public class WorldWeaverNetherBiomesMixin {
    @Inject(method = "addNetherBiome", at = @At("HEAD"), cancellable = true, remap = false)
    private static void necromancy$leaveTheNether(ResourceKey<Biome> biome, Climate.ParameterPoint point, CallbackInfo ci) {
        if (biome != null && biome.location().getNamespace().equals("betternether") && Companions.azazel())
            ci.cancel();
    }
}
