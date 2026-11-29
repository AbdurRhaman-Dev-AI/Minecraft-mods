package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.GodTrades5050;
import com.abdur.godtrades5050.RicardoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Renders Ricardo Milos with his untouched GLB geometry + 10-bone smooth Linear Blend Skinning:
 * natural walking/sprinting strides when moving, and signature Ricardo Milos dance moves when stopped.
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

    // Anatomical joint pivots matching ricardo_mesh.bin coordinates
    private static final float TORSO_X = 0.0F, TORSO_Y = 0.90F, TORSO_Z = 0.01F;
    private static final float HEAD_X = 0.0F, HEAD_Y = 1.56F, HEAD_Z = 0.01F;
    private static final float SH_X = 0.22F, SH_Y = 1.43F, SH_Z = 0.00F;
    private static final float EL_X = 0.47F, EL_Y = 1.24F, EL_Z = -0.01F;
    private static final float HIP_X = 0.11F, HIP_Y = 0.86F, HIP_Z = 0.01F;
    private static final float KNEE_X = 0.13F, KNEE_Y = 0.45F, KNEE_Z = 0.03F;

    private final Matrix4f[] bones = new Matrix4f[RicardoModelData.BONE_COUNT];
    private final Matrix3f[] normBones = new Matrix3f[RicardoModelData.BONE_COUNT];
    private float[] skinnedPos = new float[8000 * 3];
    private float[] skinnedNorm = new float[8000 * 3];

    public RicardoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.55F;
        for (int i = 0; i < RicardoModelData.BONE_COUNT; i++) {
            this.bones[i] = new Matrix4f();
            this.normBones[i] = new Matrix3f();
        }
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
        float headYaw = Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot);
        float netHeadYawRad = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -65.0F, 65.0F) * Mth.DEG_TO_RAD;
        float headPitchRad = Mth.clamp(entity.getViewXRot(partialTick), -40.0F, 40.0F) * Mth.DEG_TO_RAD;

        computeBonePoseMatrices(entity, partialTick, netHeadYawRad, headPitchRad);

        int overlay = OverlayTexture.pack(
                OverlayTexture.u(0.0F),
                OverlayTexture.v(entity.hurtTime > 0 || entity.deathTime > 0)
        );

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        PoseStack.Pose pose = poseStack.last();

        for (RicardoModelData.MeshPart part : parts) {
            int vcCount = part.vertexCount();
            ensureScratchCapacity(vcCount);
            skinVertices(part, vcCount);

            ResourceLocation tex = PART_TEXTURES[Math.floorMod(part.materialIndex(), PART_TEXTURES.length)];
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
            float[] rawVerts = part.vertices();
            int[] idx = part.indices();
            for (int t = 0; t + 2 < idx.length; t += 3) {
                int v0 = idx[t];
                int v1 = idx[t + 1];
                int v2 = idx[t + 2];
                emitSkinnedVertex(vc, pose, rawVerts, v0, overlay, packedLight);
                emitSkinnedVertex(vc, pose, rawVerts, v1, overlay, packedLight);
                emitSkinnedVertex(vc, pose, rawVerts, v2, overlay, packedLight);
                emitSkinnedVertex(vc, pose, rawVerts, v2, overlay, packedLight);
            }
        }

        poseStack.popPose();

        // Render portable Minecraft Jukebox on the ground following right beside Ricardo
        renderCompanionJukebox(entity, partialTick, bodyYaw, poseStack, bufferSource, packedLight);

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(RicardoEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        return super.shouldRender(entity, frustum, camX, camY, camZ)
                || frustum.isVisible(entity.getBoundingBoxForCulling().inflate(1.5D, 0.25D, 1.5D));
    }

    private void renderCompanionJukebox(
            RicardoEntity entity,
            float partialTick,
            float bodyYaw,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        if (!entity.isAlive()) {
            return;
        }
        float beat = (entity.tickCount + partialTick) * 0.36F;
        float pulse = 0.84F + 0.045F * Math.abs(Mth.sin(beat));

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        poseStack.translate(0.95F, 0.0F, 0.10F);
        poseStack.scale(pulse, pulse, pulse);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                Blocks.JUKEBOX.defaultBlockState(),
                poseStack,
                bufferSource,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                ModelData.EMPTY,
                null
        );
        poseStack.popPose();
    }

    private void computeBonePoseMatrices(
            RicardoEntity entity, float partialTick, float netHeadYawRad, float headPitchRad) {
        float walkPos = entity.walkAnimation.position(partialTick);
        float walkSpeed = Mth.clamp(entity.walkAnimation.speed(partialTick), 0.0F, 1.0F);
        float moveBlend = Mth.clamp(walkSpeed * 3.0F, 0.0F, 1.0F);
        float danceBlend = 1.0F - moveBlend;

        // --- 1. Walk & Run Pose (legs stride + knees bend, arms relax down from A-pose & swing) ---
        float stride = Mth.sin(walkPos * 0.6662F);
        float walkMag = Mth.clamp(walkSpeed * 1.15F, 0.0F, 1.0F);
        boolean sprinting = entity.isSprinting();
        float swingAmp = sprinting ? 0.85F : 0.65F;

        float wHipL = stride * swingAmp * walkMag;
        float wHipR = -stride * swingAmp * walkMag;
        float wKneeL = Math.max(0.0F, stride) * (sprinting ? 0.82F : 0.55F) * walkMag;
        float wKneeR = Math.max(0.0F, -stride) * (sprinting ? 0.82F : 0.55F) * walkMag;

        float wTorsoX = (sprinting ? 0.22F : 0.08F) * walkMag;
        float wBounceY = Math.abs(Mth.cos(walkPos * 0.6662F)) * (sprinting ? 0.075F : 0.045F) * walkMag;

        // Rest arm down -0.62 rad from A-pose; swing opposite to legs
        float wLArmZ = -0.62F;
        float wRArmZ = 0.62F;
        float wLArmX = -stride * swingAmp * 0.85F * walkMag;
        float wRArmX = stride * swingAmp * 0.85F * walkMag;
        float wLElbY = -0.35F - 0.15F * walkMag;
        float wRElbY = 0.35F + 0.15F * walkMag;

        // --- 2. Accurate Ricardo Milos Dance Medley (cycles smoothly across 4 signature moves) ---
        float t = entity.tickCount + partialTick;
        float beat = t * 0.36F; // ~145 BPM DotA beat
        float half = beat * 0.5F;
        float cycle = (t / 70.0F) % 4.0F;
        int m0 = ((int) cycle) % 4;
        int m1 = (m0 + 1) % 4;
        float frac = cycle - (int) cycle;
        float cross = frac > 0.78F ? smoothstep01((frac - 0.78F) / 0.22F) : 0.0F;

        PoseAngles a0 = sampleDanceMove(m0, beat, half);
        PoseAngles a1 = sampleDanceMove(m1, beat, half);
        PoseAngles d = PoseAngles.lerp(a0, a1, cross);

        // --- 3. Blend Walk/Run Pose <-> Dance Pose smoothly ---
        float pelvisX = Mth.lerp(danceBlend, 0.0F, d.pelvisX);
        float pelvisY = Mth.lerp(danceBlend, wBounceY, d.pelvisY);
        float pelvisZ = Mth.lerp(danceBlend, 0.0F, d.pelvisZ);

        float torsoX = Mth.lerp(danceBlend, wTorsoX, d.torsoX);
        float torsoY = Mth.lerp(danceBlend, 0.0F, d.torsoY);
        float torsoZ = Mth.lerp(danceBlend, 0.0F, d.torsoZ);

        float headY = -netHeadYawRad + Mth.lerp(danceBlend, 0.0F, d.headY);
        float headX = headPitchRad + Mth.lerp(danceBlend, 0.0F, d.headX);
        float headZ = Mth.lerp(danceBlend, 0.0F, d.headZ);

        float lArmZ = Mth.lerp(danceBlend, wLArmZ, d.lArmZ);
        float lArmX = Mth.lerp(danceBlend, wLArmX, d.lArmX);
        float lArmY = Mth.lerp(danceBlend, 0.0F, d.lArmY);
        float lElbY = Mth.lerp(danceBlend, wLElbY, d.lElbY);
        float lElbZ = Mth.lerp(danceBlend, 0.0F, d.lElbZ);

        float rArmZ = Mth.lerp(danceBlend, wRArmZ, d.rArmZ);
        float rArmX = Mth.lerp(danceBlend, wRArmX, d.rArmX);
        float rArmY = Mth.lerp(danceBlend, 0.0F, d.rArmY);
        float rElbY = Mth.lerp(danceBlend, wRElbY, d.rElbY);
        float rElbZ = Mth.lerp(danceBlend, 0.0F, d.rElbZ);

        float lHipX = Mth.lerp(danceBlend, wHipL, d.lHipX);
        float lHipZ = Mth.lerp(danceBlend, 0.0F, d.lHipZ);
        float lKneeX = Mth.lerp(danceBlend, wKneeL, d.lKneeX);

        float rHipX = Mth.lerp(danceBlend, wHipR, d.rHipX);
        float rHipZ = Mth.lerp(danceBlend, 0.0F, d.rHipZ);
        float rKneeX = Mth.lerp(danceBlend, wKneeR, d.rKneeX);

        // --- 4. Build Hierarchical Transform Matrices ---
        Matrix4f torso = bones[RicardoModelData.BONE_TORSO].identity()
                .translate(pelvisX, pelvisY + TORSO_Y, pelvisZ + TORSO_Z)
                .rotateY(torsoY)
                .rotateZ(torsoZ)
                .rotateX(torsoX)
                .translate(-TORSO_X, -TORSO_Y, -TORSO_Z);

        // Head child of torso
        bones[RicardoModelData.BONE_HEAD].set(torso)
                .translate(HEAD_X, HEAD_Y, HEAD_Z)
                .rotateY(headY)
                .rotateZ(headZ)
                .rotateX(headX)
                .translate(-HEAD_X, -HEAD_Y, -HEAD_Z);

        // Left Arm + Forearm
        Matrix4f lUpper = bones[RicardoModelData.BONE_L_UPPER_ARM].set(torso)
                .translate(SH_X, SH_Y, SH_Z)
                .rotateZ(lArmZ)
                .rotateY(lArmY)
                .rotateX(lArmX)
                .translate(-SH_X, -SH_Y, -SH_Z);
        bones[RicardoModelData.BONE_L_FOREARM].set(lUpper)
                .translate(EL_X, EL_Y, EL_Z)
                .rotateZ(lElbZ)
                .rotateY(lElbY)
                .translate(-EL_X, -EL_Y, -EL_Z);

        // Right Arm + Forearm
        Matrix4f rUpper = bones[RicardoModelData.BONE_R_UPPER_ARM].set(torso)
                .translate(-SH_X, SH_Y, SH_Z)
                .rotateZ(rArmZ)
                .rotateY(rArmY)
                .rotateX(rArmX)
                .translate(SH_X, -SH_Y, -SH_Z);
        bones[RicardoModelData.BONE_R_FOREARM].set(rUpper)
                .translate(-EL_X, EL_Y, EL_Z)
                .rotateZ(rElbZ)
                .rotateY(rElbY)
                .translate(EL_X, -EL_Y, -EL_Z);

        // Legs share pelvis bounce/sway cleanly without chest forward-lean pitching legs upside-down
        Matrix4f hipRoot = new Matrix4f()
                .translate(pelvisX, pelvisY, pelvisZ);

        Matrix4f lThigh = bones[RicardoModelData.BONE_L_THIGH].set(hipRoot)
                .translate(HIP_X, HIP_Y, HIP_Z)
                .rotateZ(lHipZ)
                .rotateX(lHipX)
                .translate(-HIP_X, -HIP_Y, -HIP_Z);
        bones[RicardoModelData.BONE_L_SHIN].set(lThigh)
                .translate(KNEE_X, KNEE_Y, KNEE_Z)
                .rotateX(lKneeX)
                .translate(-KNEE_X, -KNEE_Y, -KNEE_Z);

        Matrix4f rThigh = bones[RicardoModelData.BONE_R_THIGH].set(hipRoot)
                .translate(-HIP_X, HIP_Y, HIP_Z)
                .rotateZ(rHipZ)
                .rotateX(rHipX)
                .translate(HIP_X, -HIP_Y, -HIP_Z);
        bones[RicardoModelData.BONE_R_SHIN].set(rThigh)
                .translate(-KNEE_X, KNEE_Y, KNEE_Z)
                .rotateX(rKneeX)
                .translate(KNEE_X, -KNEE_Y, -KNEE_Z);

        for (int i = 0; i < RicardoModelData.BONE_COUNT; i++) {
            bones[i].normal(normBones[i]);
        }
    }

    private static PoseAngles sampleDanceMove(int move, float beat, float half) {
        PoseAngles p = new PoseAngles();
        float bSin = Mth.sin(beat);
        float bCos = Mth.cos(beat);
        float bounce = Math.abs(bSin);

        // Signature Ricardo squat groove across all moves
        p.pelvisY = -0.055F * bounce;
        p.lKneeX = 0.28F + 0.24F * bounce;
        p.rKneeX = 0.28F + 0.24F * bounce;
        p.lHipX = -0.16F - 0.14F * bounce;
        p.rHipX = -0.16F - 0.14F * bounce;

        switch (move) {
            case 0 -> {
                // Move 0: Iconic Ricardo Side-Glance Smirk & Rhythmic Pelvic Thrust
                float sideAngle = 0.44F * Mth.sin(half * 0.5F + 0.6F);
                p.torsoY = sideAngle;
                p.torsoX = 0.13F * bSin;
                p.pelvisZ = 0.045F * Math.max(0.0F, bSin);
                p.headY = -sideAngle * 0.75F; // Keep eyes locked playfully on viewer
                p.headX = -0.10F + 0.10F * bCos;
                p.headZ = 0.12F * Mth.sin(half);
                // Left hand low by waist, Right hand reaches behind bandana
                p.lArmZ = -0.58F;
                p.lArmX = 0.12F * bSin;
                p.lElbY = -0.55F;
                p.rArmZ = -0.35F + 0.10F * bSin;
                p.rArmX = -0.25F;
                p.rElbY = 1.25F;
                p.rElbZ = -0.35F;
            }
            case 1 -> {
                // Move 1: Behind-the-Head Double Bicep Flex & Hip Sway
                float sway = Mth.sin(half);
                p.pelvisX = 0.055F * sway;
                p.torsoZ = 0.14F * sway;
                p.torsoX = 0.10F * bSin;
                p.headX = -0.08F + 0.08F * bCos;
                p.headZ = -0.10F * sway;
                p.lArmZ = 0.40F + 0.10F * bSin;
                p.rArmZ = -0.40F - 0.10F * bSin;
                p.lArmX = -0.22F;
                p.rArmX = -0.22F;
                p.lElbY = -1.25F;
                p.rElbY = 1.25F;
                p.lElbZ = 0.35F;
                p.rElbZ = -0.35F;
                p.lHipZ = 0.08F * sway;
                p.rHipZ = 0.08F * sway;
            }
            case 2 -> {
                // Move 2: Alternating Shoulder Shimmy & Chest Roll
                p.torsoZ = 0.14F * bSin;
                p.torsoY = 0.24F * bCos;
                p.torsoX = 0.11F * Mth.sin(beat * 2.0F);
                p.headZ = -0.14F * bSin;
                p.headX = 0.08F * bSin;
                p.lArmZ = -0.50F + 0.20F * bSin;
                p.rArmZ = 0.50F + 0.20F * bSin;
                p.lArmX = -0.25F + 0.20F * bCos;
                p.rArmX = -0.25F - 0.20F * bCos;
                p.lElbY = -0.95F;
                p.rElbY = 0.95F;
            }
            default -> {
                // Move 3: Beat Fist Pump & Squat Bounce
                float alt = Mth.sin(half);
                p.pelvisY = -0.075F * bounce;
                p.lKneeX = 0.34F + 0.28F * bounce;
                p.rKneeX = 0.34F + 0.28F * bounce;
                p.lHipX = -0.20F - 0.16F * bounce;
                p.rHipX = -0.20F - 0.16F * bounce;
                p.torsoY = 0.20F * alt;
                p.torsoX = 0.15F * bSin;
                p.headY = -0.18F * alt;
                p.headX = 0.12F * bSin;
                // Left up / Right hip, alternating
                p.lArmZ = alt >= 0 ? (0.48F + 0.14F * bSin) : -0.58F;
                p.rArmZ = alt < 0 ? (-0.48F - 0.14F * bSin) : 0.58F;
                p.lElbY = alt >= 0 ? -0.95F : -0.45F;
                p.rElbY = alt < 0 ? 0.95F : 0.45F;
            }
        }
        return p;
    }

    private void ensureScratchCapacity(int vertexCount) {
        int needed = vertexCount * 3;
        if (skinnedPos.length < needed) {
            skinnedPos = new float[needed];
            skinnedNorm = new float[needed];
        }
    }

    private void skinVertices(RicardoModelData.MeshPart part, int count) {
        float[] v = part.vertices();
        byte[] b0Arr = part.bone0();
        byte[] b1Arr = part.bone1();
        float[] w0Arr = part.weight0();

        for (int i = 0; i < count; i++) {
            int vo = i * 8;
            int so = i * 3;
            float px = v[vo];
            float py = v[vo + 1];
            float pz = v[vo + 2];
            float nx = v[vo + 3];
            float ny = v[vo + 4];
            float nz = v[vo + 5];

            int b0 = b0Arr[i];
            float w0 = w0Arr[i];
            Matrix4f m0 = bones[b0];
            Matrix3f nm0 = normBones[b0];

            float x0 = m0.m00() * px + m0.m10() * py + m0.m20() * pz + m0.m30();
            float y0 = m0.m01() * px + m0.m11() * py + m0.m21() * pz + m0.m31();
            float z0 = m0.m02() * px + m0.m12() * py + m0.m22() * pz + m0.m32();
            float nx0 = nm0.m00() * nx + nm0.m10() * ny + nm0.m20() * nz;
            float ny0 = nm0.m01() * nx + nm0.m11() * ny + nm0.m21() * nz;
            float nz0 = nm0.m02() * nx + nm0.m12() * ny + nm0.m22() * nz;

            if (w0 >= 0.999F) {
                skinnedPos[so] = x0;
                skinnedPos[so + 1] = y0;
                skinnedPos[so + 2] = z0;
                skinnedNorm[so] = nx0;
                skinnedNorm[so + 1] = ny0;
                skinnedNorm[so + 2] = nz0;
            } else {
                float w1 = 1.0F - w0;
                int b1 = b1Arr[i];
                Matrix4f m1 = bones[b1];
                Matrix3f nm1 = normBones[b1];

                float x1 = m1.m00() * px + m1.m10() * py + m1.m20() * pz + m1.m30();
                float y1 = m1.m01() * px + m1.m11() * py + m1.m21() * pz + m1.m31();
                float z1 = m1.m02() * px + m1.m12() * py + m1.m22() * pz + m1.m32();
                float nx1 = nm1.m00() * nx + nm1.m10() * ny + nm1.m20() * nz;
                float ny1 = nm1.m01() * nx + nm1.m11() * ny + nm1.m21() * nz;
                float nz1 = nm1.m02() * nx + nm1.m12() * ny + nm1.m22() * nz;

                skinnedPos[so] = x0 * w0 + x1 * w1;
                skinnedPos[so + 1] = y0 * w0 + y1 * w1;
                skinnedPos[so + 2] = z0 * w0 + z1 * w1;

                float snx = nx0 * w0 + nx1 * w1;
                float sny = ny0 * w0 + ny1 * w1;
                float snz = nz0 * w0 + nz1 * w1;
                float len = Mth.sqrt(snx * snx + sny * sny + snz * snz);
                if (len > 1.0E-5F) {
                    snx /= len;
                    sny /= len;
                    snz /= len;
                }
                skinnedNorm[so] = snx;
                skinnedNorm[so + 1] = sny;
                skinnedNorm[so + 2] = snz;
            }
        }
    }

    private void emitSkinnedVertex(
            VertexConsumer vc, PoseStack.Pose pose, float[] rawVerts, int vertIdx, int overlay, int light) {
        int so = vertIdx * 3;
        int uvo = vertIdx * 8 + 6;
        vc.addVertex(pose, skinnedPos[so], skinnedPos[so + 1], skinnedPos[so + 2])
                .setColor(255, 255, 255, 255)
                .setUv(rawVerts[uvo], rawVerts[uvo + 1])
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, skinnedNorm[so], skinnedNorm[so + 1], skinnedNorm[so + 2]);
    }

    private static float smoothstep01(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    @Override
    public ResourceLocation getTextureLocation(RicardoEntity entity) {
        return PART_TEXTURES[4];
    }

    private static final class PoseAngles {
        float pelvisX, pelvisY, pelvisZ;
        float torsoX, torsoY, torsoZ;
        float headX, headY, headZ;
        float lArmX, lArmY, lArmZ, lElbY, lElbZ;
        float rArmX, rArmY, rArmZ, rElbY, rElbZ;
        float lHipX, lHipZ, lKneeX;
        float rHipX, rHipZ, rKneeX;

        static PoseAngles lerp(PoseAngles a, PoseAngles b, float t) {
            if (t <= 0.001F) return a;
            if (t >= 0.999F) return b;
            PoseAngles r = new PoseAngles();
            r.pelvisX = Mth.lerp(t, a.pelvisX, b.pelvisX);
            r.pelvisY = Mth.lerp(t, a.pelvisY, b.pelvisY);
            r.pelvisZ = Mth.lerp(t, a.pelvisZ, b.pelvisZ);
            r.torsoX = Mth.lerp(t, a.torsoX, b.torsoX);
            r.torsoY = Mth.lerp(t, a.torsoY, b.torsoY);
            r.torsoZ = Mth.lerp(t, a.torsoZ, b.torsoZ);
            r.headX = Mth.lerp(t, a.headX, b.headX);
            r.headY = Mth.lerp(t, a.headY, b.headY);
            r.headZ = Mth.lerp(t, a.headZ, b.headZ);
            r.lArmX = Mth.lerp(t, a.lArmX, b.lArmX);
            r.lArmY = Mth.lerp(t, a.lArmY, b.lArmY);
            r.lArmZ = Mth.lerp(t, a.lArmZ, b.lArmZ);
            r.lElbY = Mth.lerp(t, a.lElbY, b.lElbY);
            r.lElbZ = Mth.lerp(t, a.lElbZ, b.lElbZ);
            r.rArmX = Mth.lerp(t, a.rArmX, b.rArmX);
            r.rArmY = Mth.lerp(t, a.rArmY, b.rArmY);
            r.rArmZ = Mth.lerp(t, a.rArmZ, b.rArmZ);
            r.rElbY = Mth.lerp(t, a.rElbY, b.rElbY);
            r.rElbZ = Mth.lerp(t, a.rElbZ, b.rElbZ);
            r.lHipX = Mth.lerp(t, a.lHipX, b.lHipX);
            r.lHipZ = Mth.lerp(t, a.lHipZ, b.lHipZ);
            r.lKneeX = Mth.lerp(t, a.lKneeX, b.lKneeX);
            r.rHipX = Mth.lerp(t, a.rHipX, b.rHipX);
            r.rHipZ = Mth.lerp(t, a.rHipZ, b.rHipZ);
            r.rKneeX = Mth.lerp(t, a.rKneeX, b.rKneeX);
            return r;
        }
    }
}
