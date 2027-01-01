package com.abdur.necromancy.client.mixin;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.frostworld.RedShipbreaker;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Swaps Aquamirae Shipbreaker head base and emissive overlay textures to Crimson variants. */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.client.model.ModelShipbreakerHead", remap = false)
public class ModelShipbreakerHeadMixin {
    @Unique
    private static final ResourceLocation RED_HEAD =
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/red_shipbreaker_head.png");
    @Unique
    private static final ResourceLocation RED_HEAD_OVERLAY =
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/red_shipbreaker_head_overlay.png");

    @Inject(method = "getTexture", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void necromancy$swapRedHead(CallbackInfoReturnable<ResourceLocation> cir) {
        if (RedShipbreaker.isRenderingRed()) {
            cir.setReturnValue(RED_HEAD);
        }
    }

    @Inject(method = "getOverlayTexture", at = @At("RETURN"), cancellable = true, remap = false, require = 0)
    private void necromancy$swapRedHeadOverlay(CallbackInfoReturnable<ResourceLocation> cir) {
        if (RedShipbreaker.isRenderingRed()) {
            cir.setReturnValue(RED_HEAD_OVERLAY);
        }
    }
}
