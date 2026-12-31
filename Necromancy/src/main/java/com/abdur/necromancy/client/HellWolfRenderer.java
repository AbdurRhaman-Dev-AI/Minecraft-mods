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
 * Low-end-friendly animated 3D renderer for the Hoglin-sized Nether Hell Wolf
 * with smooth Idle<->Walk<->Gallop speed blending and emissive-only magma pass.
 */
public class HellWolfRenderer extends EntityRenderer<HellWolfEntity> {

    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/entity/hell_wolf.png");
    private static final ResourceLocation EMISSIVE_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/entity/hell_wolf_emissive.png");
    private static final String MESH_PATH = "models/entity/hell_wolf_mesh.bin";
    private static final float MAX_RENDER_DIST_SQ = 48.0F * 48.0F;
    private static final float MAX_EMISSIVE_DIST_SQ = 24.0F * 24.0F;
    private float[] tx = new float[0], ty = new float[0], tz = new float[0];
    private float[] tnx = new float[0], tny = new float[0], tnz = new float[0];
    private float[] bx = new float[0], by = new float[0], bz = new float[0];

    public HellWolfRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.95F;
    }

    private void ensureScratch(int vCount) {
        if (tx.length < vCount) {
            tx = new float[vCount];
            ty = new float[vCount];
            tz = new float[vCount];
            tnx = new float[vCount];
            tny = new float[vCount];
            tnz = new float[vCount];
            bx = new float[vCount];
            by = new float[vCount];
            bz = new float[vCount];
        }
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
        double distSq = this.entityRenderDispatcher.distanceToSqr(entity);
        if (distSq > MAX_RENDER_DIST_SQ) {
            return;
        }
        HellWolfModelData.AnimatedMesh mesh = HellWolfModelData.get(MESH_PATH);
        if (mesh == null) {
            return;
        }

        float bodyYaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot);
        float walkSpeed = entity.walkAnimation.speed(partialTick);
        float walkPos = entity.walkAnimation.position(partialTick);

        float moveWeight = entity.isInSittingPose() ? 0.0F : Mth.clamp(walkSpeed * 1.45F, 0.0F, 1.0F);
        int gallopCount = mesh.frameCount() - 1;
        int frameA = 0;
        int frameB = 0;
        float blend = 0.0F;
        if (moveWeight > 0.015F && gallopCount > 1) {
            float cycle = ((walkPos * 0.085F) % 1.0F + 1.0F) % 1.0F;
            float scaled = cycle * gallopCount;
            int idxA = ((int) Math.floor(scaled)) % gallopCount;
            int idxB = (idxA + 1) % gallopCount;
            frameA = 1 + idxA;
            frameB = 1 + idxB;
            blend = scaled - (float) Math.floor(scaled);
        }

        poseStack.pushPose();
        // Mesh nose faces +Z; rotating by -bodyYaw aligns +Z cleanly with entity facing
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        if (entity.isBaby()) {
            poseStack.scale(0.55F, 0.55F, 0.55F);
        }
        if (entity.isInSittingPose()) {
            poseStack.translate(0.0F, -0.18F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-18.0F));
        }
        if (entity.deathTime > 0) {
            float deathFrac = Math.min(1.0F, (entity.deathTime + partialTick) / 20.0F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(deathFrac * 90.0F));
        }

        int overlay = entity.hurtTime > 0 || entity.deathTime > 0
                ? OverlayTexture.pack(0.0F, true)
                : OverlayTexture.NO_OVERLAY;

        int vCount = mesh.vertexCount();
        ensureScratch(vCount);
        float[] uu = mesh.u();
        float[] vv = mesh.v();

        // Blend model-space vertices once per unique vertex (2,811 vs 18,520)
        if (moveWeight <= 0.015F) {
            System.arraycopy(mesh.posX()[0], 0, bx, 0, vCount);
            System.arraycopy(mesh.posY()[0], 0, by, 0, vCount);
            System.arraycopy(mesh.posZ()[0], 0, bz, 0, vCount);
            transformPass(poseStack.last(), mesh.normX()[0], mesh.normY()[0], mesh.normZ()[0], vCount);
        } else {
            blendAndTransformPass(poseStack.last(), mesh, frameA, frameB, blend, moveWeight, vCount);
        }

        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        emitTriangles(baseConsumer, mesh.indices(), mesh.triangleCount(), uu, vv, packedLight, overlay, -1,
                tx, ty, tz, tnx, tny, tnz);

        if (distSq <= MAX_EMISSIVE_DIST_SQ && mesh.emissiveTriangleCount() > 0) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.725F, 0.0F);
            poseStack.scale(1.006F, 1.006F, 1.006F);
            poseStack.translate(0.0F, -0.725F, 0.0F);
            Matrix4f emMat = poseStack.last().pose();
            float m00 = emMat.m00(), m10 = emMat.m10(), m20 = emMat.m20(), m30 = emMat.m30();
            float m01 = emMat.m01(), m11 = emMat.m11(), m21 = emMat.m21(), m31 = emMat.m31();
            float m02 = emMat.m02(), m12 = emMat.m12(), m22 = emMat.m22(), m32 = emMat.m32();
            // Transform only the positions needed by emissive triangles (skip normal blending for fullbright)
            VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(EMISSIVE_TEX, false));
            int[] emIdx = mesh.emissiveIndices();
            int emTris = mesh.emissiveTriangleCount();
            for (int tri = 0; tri < emTris; tri++) {
                int base = tri * 3;
                int i0 = emIdx[base], i1 = emIdx[base + 1], i2 = emIdx[base + 2];
                emitEmissiveVert(emConsumer, i0, uu, vv, overlay, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32);
                emitEmissiveVert(emConsumer, i1, uu, vv, overlay, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32);
                emitEmissiveVert(emConsumer, i2, uu, vv, overlay, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32);
                emitEmissiveVert(emConsumer, i2, uu, vv, overlay, m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32);
            }
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private void transformPass(PoseStack.Pose pose, float[] inx, float[] iny, float[] inz, int vCount) {
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        float m00 = mat.m00(), m10 = mat.m10(), m20 = mat.m20(), m30 = mat.m30();
        float m01 = mat.m01(), m11 = mat.m11(), m21 = mat.m21(), m31 = mat.m31();
        float m02 = mat.m02(), m12 = mat.m12(), m22 = mat.m22(), m32 = mat.m32();
        float n00 = normMat.m00(), n10 = normMat.m10(), n20 = normMat.m20();
        float n01 = normMat.m01(), n11 = normMat.m11(), n21 = normMat.m21();
        float n02 = normMat.m02(), n12 = normMat.m12(), n22 = normMat.m22();
        for (int i = 0; i < vCount; i++) {
            float x = bx[i], y = by[i], z = bz[i];
            float nx = inx[i], ny = iny[i], nz = inz[i];
            tx[i] = m00 * x + m10 * y + m20 * z + m30;
            ty[i] = m01 * x + m11 * y + m21 * z + m31;
            tz[i] = m02 * x + m12 * y + m22 * z + m32;
            tnx[i] = n00 * nx + n10 * ny + n20 * nz;
            tny[i] = n01 * nx + n11 * ny + n21 * nz;
            tnz[i] = n02 * nx + n12 * ny + n22 * nz;
        }
    }

    private void blendAndTransformPass(PoseStack.Pose pose, HellWolfModelData.AnimatedMesh mesh,
            int fA, int fB, float t, float moveWeight, int vCount) {
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        float m00 = mat.m00(), m10 = mat.m10(), m20 = mat.m20(), m30 = mat.m30();
        float m01 = mat.m01(), m11 = mat.m11(), m21 = mat.m21(), m31 = mat.m31();
        float m02 = mat.m02(), m12 = mat.m12(), m22 = mat.m22(), m32 = mat.m32();
        float n00 = normMat.m00(), n10 = normMat.m10(), n20 = normMat.m20();
        float n01 = normMat.m01(), n11 = normMat.m11(), n21 = normMat.m21();
        float n02 = normMat.m02(), n12 = normMat.m12(), n22 = normMat.m22();

        float[] ix = mesh.posX()[0], iy = mesh.posY()[0], iz = mesh.posZ()[0];
        float[] ax = mesh.posX()[fA], ay = mesh.posY()[fA], az = mesh.posZ()[fA];
        float[] pxB = mesh.posX()[fB], pyB = mesh.posY()[fB], pzB = mesh.posZ()[fB];
        float[] inx = mesh.normX()[0], iny = mesh.normY()[0], inz = mesh.normZ()[0];
        float[] anx = mesh.normX()[fA], any = mesh.normY()[fA], anz = mesh.normZ()[fA];
        float[] bnx = mesh.normX()[fB], bny = mesh.normY()[fB], bnz = mesh.normZ()[fB];
        float invT = 1.0F - t;
        float invMove = 1.0F - moveWeight;

        for (int i = 0; i < vCount; i++) {
            float x = ix[i] * invMove + (ax[i] * invT + pxB[i] * t) * moveWeight;
            float y = iy[i] * invMove + (ay[i] * invT + pyB[i] * t) * moveWeight;
            float z = iz[i] * invMove + (az[i] * invT + pzB[i] * t) * moveWeight;
            bx[i] = x;
            by[i] = y;
            bz[i] = z;
            tx[i] = m00 * x + m10 * y + m20 * z + m30;
            ty[i] = m01 * x + m11 * y + m21 * z + m31;
            tz[i] = m02 * x + m12 * y + m22 * z + m32;

            float nx = inx[i] * invMove + (anx[i] * invT + bnx[i] * t) * moveWeight;
            float ny = iny[i] * invMove + (any[i] * invT + bny[i] * t) * moveWeight;
            float nz = inz[i] * invMove + (anz[i] * invT + bnz[i] * t) * moveWeight;
            tnx[i] = n00 * nx + n10 * ny + n20 * nz;
            tny[i] = n01 * nx + n11 * ny + n21 * nz;
            tnz[i] = n02 * nx + n12 * ny + n22 * nz;
        }
    }

    private static void emitTriangles(VertexConsumer consumer, int[] idx, int triCount,
            float[] uu, float[] vv, int packedLight, int packedOverlay, int color,
            float[] px, float[] py, float[] pz, float[] nx, float[] ny, float[] nz) {
        for (int tri = 0; tri < triCount; tri++) {
            int base = tri * 3;
            int i0 = idx[base], i1 = idx[base + 1], i2 = idx[base + 2];
            consumer.addVertex(px[i0], py[i0], pz[i0]).setColor(color).setUv(uu[i0], vv[i0])
                    .setOverlay(packedOverlay).setLight(packedLight).setNormal(nx[i0], ny[i0], nz[i0]);
            consumer.addVertex(px[i1], py[i1], pz[i1]).setColor(color).setUv(uu[i1], vv[i1])
                    .setOverlay(packedOverlay).setLight(packedLight).setNormal(nx[i1], ny[i1], nz[i1]);
            consumer.addVertex(px[i2], py[i2], pz[i2]).setColor(color).setUv(uu[i2], vv[i2])
                    .setOverlay(packedOverlay).setLight(packedLight).setNormal(nx[i2], ny[i2], nz[i2]);
            consumer.addVertex(px[i2], py[i2], pz[i2]).setColor(color).setUv(uu[i2], vv[i2])
                    .setOverlay(packedOverlay).setLight(packedLight).setNormal(nx[i2], ny[i2], nz[i2]);
        }
    }

    private void emitEmissiveVert(VertexConsumer consumer, int vi, float[] uu, float[] vv, int overlay,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32) {
        float x = bx[vi], y = by[vi], z = bz[vi];
        consumer.addVertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32)
                .setColor(-1)
                .setUv(uu[vi], vv[vi])
                .setOverlay(overlay)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(tnx[vi], tny[vi], tnz[vi]);
    }
}
