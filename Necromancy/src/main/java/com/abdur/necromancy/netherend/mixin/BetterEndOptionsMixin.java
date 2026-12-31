package com.abdur.necromancy.netherend.mixin;

import com.abdur.necromancy.netherend.Companions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Switches off BetterEnd's changes to the vanilla End: its terrain, exit portal, pillars, chorus and spawn. */
@Pseudo
@Mixin(targets = "org.betterx.betterend.world.generator.GeneratorOptions", remap = false)
public class BetterEndOptionsMixin {
    @Inject(method = {"useNewGenerator", "replacePortal", "replacePillars", "changeChorusPlant", "changeSpawn"},
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void necromancy$leaveTheEnd(CallbackInfoReturnable<Boolean> cir) {
        if (Companions.stellarity())
            cir.setReturnValue(false);
    }
}
