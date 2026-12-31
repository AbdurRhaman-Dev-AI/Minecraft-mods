package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.Ornamental;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Leaves the plain overworld only a sliver of the map, so that the ornamental mod's regions make up most of it. */
@Pseudo
@Mixin(targets = "terrablender.api.Region", remap = false)
public class OrnamentalWeightMixin {
    @Shadow(remap = false) @Final private ResourceLocation name;

    @Inject(method = "getWeight", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$smallVanillaShare(CallbackInfoReturnable<Integer> cir) {
        if (Ornamental.shapesOverworld() && name.toString().equals("minecraft:overworld"))
            cir.setReturnValue(1);
    }
}
