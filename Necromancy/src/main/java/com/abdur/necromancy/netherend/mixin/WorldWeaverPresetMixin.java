package com.abdur.necromancy.netherend.mixin;

import com.abdur.necromancy.netherend.Companions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the normal world type as the default, on servers too, so the datapack dimensions are what gets made. */
@Pseudo
@Mixin(targets = "org.betterx.wover.preset.impl.WorldPresetsManagerImpl", remap = false)
public class WorldWeaverPresetMixin {
    @Inject(method = "suggestDefault", at = @At("HEAD"), cancellable = true, remap = false)
    private static void necromancy$normalStaysDefault(ResourceKey<WorldPreset> preset, int priority, CallbackInfo ci) {
        if (preset.location().getNamespace().equals("wover") && (Companions.stellarity() || Companions.azazel()))
            ci.cancel();
    }
}
