package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.GodTrades5050;
import com.abdur.godtrades5050.RicardoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * Renders Ricardo Milos using the exact untouched GLB mesh and embedded PNG textures.
 */
public class RicardoRenderer extends EntityRenderer<RicardoEntity> {

    private static final ResourceLocation[] PART_TEXTURES = new ResourceLocation[]{
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_0.png"),
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_1.png"),
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_2.png"),
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_3.png"),
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_4.png"),
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "textures/entity/ricardo_5.png")
    };

    public RicardoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.55F;
    }

    @Override
    public void render(
            RicardoEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        List<RicardoModelData.MeshPart> parts = RicardoModelData.getParts();
        if (parts.isEmpty()) {
            super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
            return;
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        int overlay = OverlayTexture.pack(
                OverlayTexture.u(0.0F),
                OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0)
        );

        poseStack.pushPose();
        // Keep exact GLB scale/geometry untouched (0 distortion), only rotate cleanly to face entity yaw
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        PoseStack.Pose pose = poseStack.last();

        for (RicardoModelData.MeshPart part : parts) {
            ResourceLocation tex = PART_TEXTURES[Math.floorMod(part.materialIndex(), PART_TEXTURES.length)];
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
            float[] verts = part.vertices();
            int[] idx = part.indices();
            for (int t = 0; t + 2 < idx.length; t += 3) {
                int i0 = idx[t] * 8;
                int i1 = idx[t + 1] * 8;
                int i2 = idx[t + 2] * 8;
                emitVertex(vc, pose, verts, i0, overlay, packedLight);
                emitVertex(vc, pose, verts, i1, overlay, packedLight);
                emitVertex(vc, pose, verts, i2, overlay, packedLight);
                // QUADS format: repeat 3rd vertex to render exact untouched triangle without distortion
                emitVertex(vc, pose, verts, i2, overlay, packedLight);
            }
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void emitVertex(
            VertexConsumer vc, PoseStack.Pose pose, float[] v, int o, int overlay, int light) {
        vc.addVertex(pose, v[o], v[o + 1], v[o + 2])
                .setColor(255, 255, 255, 255)
                .setUv(v[o + 6], v[o + 7])
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, v[o + 3], v[o + 4], v[o + 5]);
    }

    @Override
    public ResourceLocation getTextureLocation(RicardoEntity entity) {
        return PART_TEXTURES[4];
    }
}
