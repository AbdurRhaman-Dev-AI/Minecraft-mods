package com.abdur.necromancy.client.mixin;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.frostworld.RedShipbreaker;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Swaps Aquamirae Shipbreaker body, crest, and emissive overlay textures to Crimson variants. */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.client.renderer.spline.SplineBodyRenderer", remap = false)
public class SplineBodyRendererMixin {
    @Unique
    private static final ResourceLocation RED_BODY =
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/red_shipbreaker.png");
    @Unique
    private static final ResourceLocation RED_OVERLAY =
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/red_shipbreaker_overlay.png");
    @Unique
    private static final ResourceLocation RED_CREST =
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/red_shipbreaker_crest.png");

    @ModifyArg(
            method = "renderSegment",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/RenderType;entitySolid(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"),
            index = 0,
            remap = false,
            require = 0
    )
    private ResourceLocation necromancy$swapRedBody(ResourceLocation orig) {
        if (RedShipbreaker.isRenderingRed() && orig.getPath().endsWith("shipbreaker.png")) {
            return RED_BODY;
        }
        return orig;
    }

    @ModifyArg(
            method = "renderSegment",
            at = @At(value = "INVOKE",
                    target = "Ldev/obscuria/aquamirae/client/renderer/spline/SplineBodyRenderer$BodyRenderLayer;getRenderType(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"),
            index = 0,
            remap = false,
            require = 0
    )
    private ResourceLocation necromancy$swapRedOverlay(ResourceLocation orig) {
        if (RedShipbreaker.isRenderingRed() && orig.getPath().endsWith("shipbreaker_overlay.png")) {
            return RED_OVERLAY;
        }
        return orig;
    }

    @ModifyArg(
            method = "renderCrestPass",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/RenderType;entityCutoutNoCull(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/client/renderer/RenderType;"),
            index = 0,
            remap = false,
            require = 0
    )
    private ResourceLocation necromancy$swapRedCrest(ResourceLocation orig) {
        if (RedShipbreaker.isRenderingRed() && orig.getPath().endsWith("shipbreaker_crest.png")) {
            return RED_CREST;
        }
        return orig;
    }
}
