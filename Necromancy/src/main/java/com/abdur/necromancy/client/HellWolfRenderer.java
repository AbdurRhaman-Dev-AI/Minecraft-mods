package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.entity.HellWolfEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * High-performance animated 3D renderer for the Nether Hell Wolf
 * with smooth skeletal gallop interpolation and glowing magma emissives.
 */
public class HellWolfRenderer extends EntityRenderer<HellWolfEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/entity/hell_wolf.png");
    private static final ResourceLocation EMISSIVE_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/entity/hell_wolf_emissive.png");
    private static final String MESH_PATH = "models/entity/hell_wolf_mesh.bin";
    private static final float MAX_RENDER_DIST_SQ = 64.0F * 64.0F;

    public HellWolfRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.65F;
    }

    @Override
    public ResourceLocation getTextureLocation(HellWolfEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(
            HellWolfEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        if (this.entityRenderDispatcher.distanceToSqr(entity) > MAX_RENDER_DIST_SQ) {
            return;
        }
        HellWolfModelData.AnimatedMesh mesh = HellWolfModelData.get(MESH_PATH);
        if (mesh == null) {
            return;
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float walkSpeed = entity.walkAnimation.speed(partialTick);
        float walkPos = entity.walkAnimation.position(partialTick);

        // Select idle (frame 0) or smoothly interpolate through gallop frames 1..8
        int frameA = 0;
        int frameB = 0;
        float blend = 0.0F;
        int gallopCount = mesh.frameCount() - 1;
        if (walkSpeed > 0.04F && gallopCount > 1 && !entity.isInSittingPose()) {
            float cycle = ((walkPos * 0.65F) % 1.0F + 1.0F) % 1.0F;
            float scaled = cycle * gallopCount;
            int idxA = ((int) Math.floor(scaled)) % gallopCount;
            int idxB = (idxA + 1) % gallopCount;
            frameA = 1 + idxA;
            frameB = 1 + idxB;
            blend = scaled - (float) Math.floor(scaled);
        }

        poseStack.pushPose();
        // Mesh nose already faces +Z; rotating by -bodyYaw aligns +Z with entity look direction
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        float headDelta = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -30.0F, 30.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-headDelta * 0.25F));

        if (entity.isBaby()) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
        if (entity.isInSittingPose()) {
            poseStack.translate(0.0F, -0.14F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-20.0F));
        }
        if (entity.deathTime > 0) {
            float deathFrac = Math.min(1.0F, (entity.deathTime + partialTick) / 20.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathFrac * 90.0F));
        }

        int overlay = entity.hurtTime > 0 || entity.deathTime > 0
                ? OverlayTexture.pack(0.0F, true)
                : OverlayTexture.NO_OVERLAY;

        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        drawAnimatedMesh(poseStack.last(), baseConsumer, mesh, frameA, frameB, blend, packedLight, overlay, -1);

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.525F, 0.0F);
        poseStack.scale(1.006F, 1.006F, 1.006F);
        poseStack.translate(0.0F, -0.525F, 0.0F);
        VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(EMISSIVE_TEX, false));
        drawAnimatedMesh(poseStack.last(), emConsumer, mesh, frameA, frameB, blend, LightTexture.FULL_BRIGHT, overlay, -1);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void drawAnimatedMesh(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            HellWolfModelData.AnimatedMesh mesh,
            int fA,
            int fB,
            float t,
            int packedLight,
            int packedOverlay,
            int color
    ) {
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        float m00 = mat.m00(), m10 = mat.m10(), m20 = mat.m20(), m30 = mat.m30();
        float m01 = mat.m01(), m11 = mat.m11(), m21 = mat.m21(), m31 = mat.m31();
        float m02 = mat.m02(), m12 = mat.m12(), m22 = mat.m22(), m32 = mat.m32();
        float n00 = normMat.m00(), n10 = normMat.m10(), n20 = normMat.m20();
        float n01 = normMat.m01(), n11 = normMat.m11(), n21 = normMat.m21();
        float n02 = normMat.m02(), n12 = normMat.m12(), n22 = normMat.m22();

        float[] ax = mesh.posX()[fA], ay = mesh.posY()[fA], az = mesh.posZ()[fA];
        float[] bx = mesh.posX()[fB], by = mesh.posY()[fB], bz = mesh.posZ()[fB];
        float[] anx = mesh.normX()[fA], any = mesh.normY()[fA], anz = mesh.normZ()[fA];
        float[] bnx = mesh.normX()[fB], bny = mesh.normY()[fB], bnz = mesh.normZ()[fB];
        float[] uu = mesh.u();
        float[] vv = mesh.v();
        int[] idx = mesh.indices();
        int triCount = mesh.triangleCount();
        float invT = 1.0F - t;

        for (int tri = 0; tri < triCount; tri++) {
            int base = tri * 3;
            int i0 = idx[base];
            int i1 = idx[base + 1];
            int i2 = idx[base + 2];

            emitVert(consumer, i0, ax, ay, az, bx, by, bz, anx, any, anz, bnx, bny, bnz, uu, vv, t, invT,
                    packedLight, packedOverlay, color, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVert(consumer, i1, ax, ay, az, bx, by, bz, anx, any, anz, bnx, bny, bnz, uu, vv, t, invT,
                    packedLight, packedOverlay, color, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVert(consumer, i2, ax, ay, az, bx, by, bz, anx, any, anz, bnx, bny, bnz, uu, vv, t, invT,
                    packedLight, packedOverlay, color, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVert(consumer, i2, ax, ay, az, bx, by, bz, anx, any, anz, bnx, bny, bnz, uu, vv, t, invT,
                    packedLight, packedOverlay, color, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
        }
    }

    private static void emitVert(
            VertexConsumer consumer,
            int vi,
            float[] ax, float[] ay, float[] az,
            float[] bx, float[] by, float[] bz,
            float[] anx, float[] any, float[] anz,
            float[] bnx, float[] bny, float[] bnz,
            float[] uu, float[] vv,
            float t, float invT,
            int packedLight, int packedOverlay, int color,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32,
            float n00, float n10, float n20,
            float n01, float n11, float n21,
            float n02, float n12, float n22
    ) {
        float x = ax[vi] * invT + bx[vi] * t;
        float y = ay[vi] * invT + by[vi] * t;
        float z = az[vi] * invT + bz[vi] * t;

        float tx = m00 * x + m10 * y + m20 * z + m30;
        float ty = m01 * x + m11 * y + m21 * z + m31;
        float tz = m02 * x + m12 * y + m22 * z + m32;

        float nx = anx[vi] * invT + bnx[vi] * t;
        float ny = any[vi] * invT + bny[vi] * t;
        float nz = anz[vi] * invT + bnz[vi] * t;
        float tnx = n00 * nx + n10 * ny + n20 * nz;
        float tny = n01 * nx + n11 * ny + n21 * nz;
        float tnz = n02 * nx + n12 * ny + n22 * nz;
        float len = (float) Math.sqrt(tnx * tnx + tny * tny + tnz * tnz);
        if (len > 1.0E-5F) {
            float inv = 1.0F / len;
            tnx *= inv;
            tny *= inv;
            tnz *= inv;
        }

        consumer.addVertex(tx, ty, tz)
                .setColor(color)
                .setUv(uu[vi], vv[vi])
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(tnx, tny, tnz);
    }
}
