package com.abdur.createmodaddons.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips enabling Veil's offscreen RGBA16F bloom framebuffer pipeline on integrated GPUs
 * where full-screen bloom passes saturate shared memory bandwidth.
 */
@Pseudo
@Mixin(targets = "foundry.veil.impl.client.render.pipeline.VeilBloomRenderer", remap = false)
public class VeilBloomGuardMixin {
    @Inject(method = "tryEnable()V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void createmodaddons$skipBloomOnBundle(CallbackInfo ci) {
        ci.cancel();
    }
}
