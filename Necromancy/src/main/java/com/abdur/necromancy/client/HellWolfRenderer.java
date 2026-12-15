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

    public HellWolfRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.95F;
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

        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
        if (moveWeight <= 0.015F) {
            drawStaticFrame(poseStack.last(), baseConsumer, mesh, mesh.indices(), mesh.triangleCount(),
                    0, packedLight, overlay, -1);
        } else {
            drawBlendedMesh(poseStack.last(), baseConsumer, mesh, mesh.indices(), mesh.triangleCount(),
                    frameA, frameB, blend, moveWeight, packedLight, overlay, -1);
        }

        if (distSq <= MAX_EMISSIVE_DIST_SQ && mesh.emissiveTriangleCount() > 0) {
            poseStack.pushPose();
            poseStack.translate(0.0F, 0.725F, 0.0F);
            poseStack.scale(1.006F, 1.006F, 1.006F);
            poseStack.translate(0.0F, -0.725F, 0.0F);
            VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(EMISSIVE_TEX, false));
            if (moveWeight <= 0.015F) {
                drawStaticFrame(poseStack.last(), emConsumer, mesh, mesh.emissiveIndices(), mesh.emissiveTriangleCount(),
                        0, LightTexture.FULL_BRIGHT, overlay, -1);
            } else {
                drawBlendedMesh(poseStack.last(), emConsumer, mesh, mesh.emissiveIndices(), mesh.emissiveTriangleCount(),
                        frameA, frameB, blend, moveWeight, LightTexture.FULL_BRIGHT, overlay, -1);
            }
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void drawStaticFrame(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            HellWolfModelData.AnimatedMesh mesh,
            int[] idx,
            int triCount,
            int frame,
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

        float[] px = mesh.posX()[frame], py = mesh.posY()[frame], pz = mesh.posZ()[frame];
        float[] nx = mesh.normX()[frame], ny = mesh.normY()[frame], nz = mesh.normZ()[frame];
        float[] uu = mesh.u();
        float[] vv = mesh.v();

        for (int tri = 0; tri < triCount; tri++) {
            int base = tri * 3;
            int i0 = idx[base];
            int i1 = idx[base + 1];
            int i2 = idx[base + 2];

            emitStaticVert(consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitStaticVert(consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitStaticVert(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitStaticVert(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
        }
    }

    private static void emitStaticVert(
            VertexConsumer consumer,
            int vi,
            float[] px, float[] py, float[] pz,
            float[] nx, float[] ny, float[] nz,
            float[] uu, float[] vv,
            int packedLight, int packedOverlay, int color,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32,
            float n00, float n10, float n20,
            float n01, float n11, float n21,
            float n02, float n12, float n22
    ) {
        float x = px[vi], y = py[vi], z = pz[vi];
        float inx = nx[vi], iny = ny[vi], inz = nz[vi];
        consumer.addVertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32)
                .setColor(color)
                .setUv(uu[vi], vv[vi])
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(
                        n00 * inx + n10 * iny + n20 * inz,
                        n01 * inx + n11 * iny + n21 * inz,
                        n02 * inx + n12 * iny + n22 * inz);
    }

    private static void drawBlendedMesh(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            HellWolfModelData.AnimatedMesh mesh,
            int[] idx,
            int triCount,
            int fA,
            int fB,
            float t,
            float moveWeight,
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

        float[] ix = mesh.posX()[0], iy = mesh.posY()[0], iz = mesh.posZ()[0];
        float[] ax = mesh.posX()[fA], ay = mesh.posY()[fA], az = mesh.posZ()[fA];
        float[] bx = mesh.posX()[fB], by = mesh.posY()[fB], bz = mesh.posZ()[fB];
        float[] inx = mesh.normX()[0], iny = mesh.normY()[0], inz = mesh.normZ()[0];
        float[] anx = mesh.normX()[fA], any = mesh.normY()[fA], anz = mesh.normZ()[fA];
        float[] bnx = mesh.normX()[fB], bny = mesh.normY()[fB], bnz = mesh.normZ()[fB];
        float[] uu = mesh.u();
        float[] vv = mesh.v();
        float invT = 1.0F - t;
        float invMove = 1.0F - moveWeight;

        for (int tri = 0; tri < triCount; tri++) {
            int base = tri * 3;
            int i0 = idx[base];
            int i1 = idx[base + 1];
            int i2 = idx[base + 2];

            emitBlendedVert(consumer, i0, ix, iy, iz, ax, ay, az, bx, by, bz, inx, iny, inz, anx, any, anz, bnx, bny, bnz,
                    uu, vv, t, invT, moveWeight, invMove, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitBlendedVert(consumer, i1, ix, iy, iz, ax, ay, az, bx, by, bz, inx, iny, inz, anx, any, anz, bnx, bny, bnz,
                    uu, vv, t, invT, moveWeight, invMove, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitBlendedVert(consumer, i2, ix, iy, iz, ax, ay, az, bx, by, bz, inx, iny, inz, anx, any, anz, bnx, bny, bnz,
                    uu, vv, t, invT, moveWeight, invMove, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitBlendedVert(consumer, i2, ix, iy, iz, ax, ay, az, bx, by, bz, inx, iny, inz, anx, any, anz, bnx, bny, bnz,
                    uu, vv, t, invT, moveWeight, invMove, packedLight, packedOverlay, color,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
        }
    }

    private static void emitBlendedVert(
            VertexConsumer consumer,
            int vi,
            float[] ix, float[] iy, float[] iz,
            float[] ax, float[] ay, float[] az,
            float[] bx, float[] by, float[] bz,
            float[] inx, float[] iny, float[] inz,
            float[] anx, float[] any, float[] anz,
            float[] bnx, float[] bny, float[] bnz,
            float[] uu, float[] vv,
            float t, float invT, float moveW, float invMoveW,
            int packedLight, int packedOverlay, int color,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32,
            float n00, float n10, float n20,
            float n01, float n11, float n21,
            float n02, float n12, float n22
    ) {
        float gx = ax[vi] * invT + bx[vi] * t;
        float gy = ay[vi] * invT + by[vi] * t;
        float gz = az[vi] * invT + bz[vi] * t;
        float x = ix[vi] * invMoveW + gx * moveW;
        float y = iy[vi] * invMoveW + gy * moveW;
        float z = iz[vi] * invMoveW + gz * moveW;

        float gnx = anx[vi] * invT + bnx[vi] * t;
        float gny = any[vi] * invT + bny[vi] * t;
        float gnz = anz[vi] * invT + bnz[vi] * t;
        float nx = inx[vi] * invMoveW + gnx * moveW;
        float ny = iny[vi] * invMoveW + gny * moveW;
        float nz = inz[vi] * invMoveW + gnz * moveW;

        consumer.addVertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32)
                .setColor(color)
                .setUv(uu[vi], vv[vi])
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(
                        n00 * nx + n10 * ny + n20 * nz,
                        n01 * nx + n11 * ny + n21 * nz,
                        n02 * nx + n12 * ny + n22 * nz);
    }
}
