package com.abdur.necromancy.client.wildlife;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.wildlife.VoidBug;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** The glowing parts, added as light whose strength the creature chooses: blinking, brighter at night. */
public class PulseGlowLayer<T extends VoidBug> extends GeoRenderLayer<T> {
    private static final double MAX_DIST_SQ = 22.0 * 22.0;
    private final RenderType light;

    public PulseGlowLayer(GeoRenderer<T> renderer, String id) {
        super(renderer);
        light = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/" + id + "_glow.png"));
    }

    @Override
    public void render(PoseStack pose, T bug, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers, VertexConsumer buffer,
            float partialTick, int packedLight, int overlay) {
        if (bug.isInvisible())
            return;
        Entity camera = Minecraft.getInstance().getCameraEntity();
        if (camera == null || camera.distanceToSqr(bug) > MAX_DIST_SQ)
            return;
        int strength = (int) (Mth.clamp(bug.glow(partialTick), 0, 1) * 255);
        if (strength <= 2)
            return;
        getRenderer().reRender(model, pose, buffers, bug, light, buffers.getBuffer(light), partialTick, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, 0xFF000000 | strength << 16 | strength << 8 | strength);
    }
}
