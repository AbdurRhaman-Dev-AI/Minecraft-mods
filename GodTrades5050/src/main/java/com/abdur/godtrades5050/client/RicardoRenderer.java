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
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders Ricardo Milos with his untouched GLB geometry + 10-bone smooth Linear Blend Skinning,
 * counter-rotated walk/run biomechanics, smooth transition damping, 6-step Ricardo dance medley,
 * and a beat-synced portable Minecraft Jukebox beside him on the ground.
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

    // Scale uniformly from baked 1.85m height to exact 2.2 blocks tall (zero distortion)
    private static final float MODEL_HEIGHT_SCALE = 2.2F / 1.85F;

    // Anatomical joint pivots matching ricardo_mesh.bin coordinates
    private static final float TORSO_X = 0.0F, TORSO_Y = 0.90F, TORSO_Z = 0.01F;
    private static final float HEAD_X = 0.0F, HEAD_Y = 1.56F, HEAD_Z = 0.01F;
    private static final float SH_X = 0.22F, SH_Y = 1.43F, SH_Z = 0.00F;
    private static final float EL_X = 0.47F, EL_Y = 1.24F, EL_Z = -0.01F;
    private static final float HIP_X = 0.11F, HIP_Y = 0.86F, HIP_Z = 0.01F;
    private static final float KNEE_X = 0.13F, KNEE_Y = 0.45F, KNEE_Z = 0.03F;

    private final Matrix4f[] bones = new Matrix4f[RicardoModelData.BONE_COUNT];
    private final Matrix3f[] normBones = new Matrix3f[RicardoModelData.BONE_COUNT];
    private final Map<Integer, AnimState> animStates = new HashMap<>();
    private final RicardoDanceData.SampledPose dancePose = new RicardoDanceData.SampledPose();
    private final RicardoDanceData.SampledPose danceScratch = new RicardoDanceData.SampledPose();
    private final Quaternionf[] walkQuats = new Quaternionf[RicardoDanceData.QUAT_COUNT];
    private final Quaternionf[] blendedQuats = new Quaternionf[RicardoDanceData.QUAT_COUNT];
    private float[] skinnedPos = new float[8000 * 3];
    private float[] skinnedNorm = new float[8000 * 3];

    public RicardoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.62F;
        for (int i = 0; i < RicardoModelData.BONE_COUNT; i++) {
            this.bones[i] = new Matrix4f();
            this.normBones[i] = new Matrix3f();
        }
        for (int i = 0; i < RicardoDanceData.QUAT_COUNT; i++) {
            this.walkQuats[i] = new Quaternionf();
            this.blendedQuats[i] = new Quaternionf();
        }
    }

    @Override
    public boolean shouldRender(RicardoEntity entity, Frustum frustum, double camX, double camY, double camZ) {
        if (entity.distanceToSqr(camX, camY, camZ) > 48.0D * 48.0D) {
            return false;
        }
        return super.shouldRender(entity, frustum, camX, camY, camZ)
                || frustum.isVisible(entity.getBoundingBoxForCulling().inflate(1.5D, 0.25D, 1.5D));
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
        if (animStates.size() > 32) {
            animStates.clear();
        }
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
        poseStack.scale(MODEL_HEIGHT_SCALE, MODEL_HEIGHT_SCALE, MODEL_HEIGHT_SCALE);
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
        renderCompanionJukebox(entity, partialTick, bodyYaw, poseStack, bufferSource, packedLight);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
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
        poseStack.translate(1.22F, 0.0F, 0.12F);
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
        if (animStates.size() > 64) {
            animStates.entrySet().removeIf(e -> entity.level().getEntity(e.getKey()) == null);
        }
        AnimState state = animStates.computeIfAbsent(entity.getId(), id -> new AnimState());

        float time = entity.tickCount + partialTick;
        float dt = Mth.clamp(time - state.lastTime, 0.0F, 2.0F);
        state.lastTime = time;

        float walkPos = entity.walkAnimation.position(partialTick);
        float rawWalkSpeed = Mth.clamp(entity.walkAnimation.speed(partialTick), 0.0F, 1.0F);

        // Smooth exponential transition between walking/running and dancing (zero popping)
        float smoothAlpha = 1.0F - (float) Math.exp(-0.22F * dt);
        float targetDance = rawWalkSpeed < 0.04F ? 1.0F : Mth.clamp(1.0F - rawWalkSpeed * 2.5F, 0.0F, 1.0F);
        state.danceBlend = Mth.lerp(smoothAlpha, state.danceBlend, targetDance);
        state.walkSpeed = Mth.lerp(smoothAlpha, state.walkSpeed, rawWalkSpeed);

        float danceBlend = smootherstep01(state.danceBlend);
        float walkSpeed = state.walkSpeed;

        // --- 1. Natural Walk & Sprint Biomechanics (with counter-rotation, weight shift & elbow overlap) ---
        float freq = walkPos * 0.6662F;
        float stride = Mth.sin(freq);
        float strideLag = Mth.sin(freq - 0.35F); // forearm follow-through overlap
        float doubleStep = Mth.cos(freq * 2.0F);
        float walkMag = Mth.clamp(walkSpeed * 1.15F, 0.0F, 1.0F);
        boolean sprinting = entity.isSprinting() || walkSpeed > 0.72F;
        float swingAmp = sprinting ? 0.88F : 0.65F;

        float wHipL = stride * swingAmp * walkMag;
        float wHipR = -stride * swingAmp * walkMag;
        float wKneeL = (0.08F + Math.max(0.0F, stride) * (sprinting ? 0.88F : 0.58F)) * walkMag;
        float wKneeR = (0.08F + Math.max(0.0F, -stride) * (sprinting ? 0.88F : 0.58F)) * walkMag;

        float wPelvisX = Mth.cos(freq) * 0.025F * walkMag;
        float wPelvisY = (0.5F + 0.5F * (-doubleStep)) * (sprinting ? 0.065F : 0.038F) * walkMag;
        float wTorsoX = (sprinting ? 0.20F : 0.07F) * walkMag;
        float wTorsoY = -stride * (sprinting ? 0.16F : 0.10F) * walkMag; // natural shoulder twist
        float wTorsoZ = -Mth.cos(freq) * 0.045F * walkMag;

        // Arms relax down smoothly from A-pose and swing naturally with elbow lag
        float wLArmZ = -0.64F + 0.03F * doubleStep * walkMag;
        float wRArmZ = 0.64F - 0.03F * doubleStep * walkMag;
        float wLArmX = -stride * swingAmp * 0.82F * walkMag;
        float wRArmX = stride * swingAmp * 0.82F * walkMag;
        float wLElbY = -0.32F - (0.18F + Math.max(0.0F, -strideLag) * 0.25F) * walkMag;
        float wRElbY = 0.32F + (0.18F + Math.max(0.0F, strideLag) * 0.25F) * walkMag;

        // --- 2. Mixamo Dance Medley (Dancing_Twerk & Hip_Hop_Dancing) ---
        RicardoDanceData.sampleMedley(time / 20.0F, dancePose, danceScratch);

        // --- 3. Build Walk/Run Quaternions & SLERP Smoothly <-> Mixamo Dance Pose ---
        walkQuats[RicardoDanceData.Q_TORSO].identity().rotateY(wTorsoY).rotateZ(wTorsoZ).rotateX(wTorsoX);
        walkQuats[RicardoDanceData.Q_HEAD].identity().rotateY(-netHeadYawRad).rotateX(headPitchRad);
        walkQuats[RicardoDanceData.Q_L_ARM].identity().rotateZ(wLArmZ).rotateX(wLArmX);
        walkQuats[RicardoDanceData.Q_L_ELB].identity().rotateY(wLElbY);
        walkQuats[RicardoDanceData.Q_R_ARM].identity().rotateZ(wRArmZ).rotateX(wRArmX);
        walkQuats[RicardoDanceData.Q_R_ELB].identity().rotateY(wRElbY);
        walkQuats[RicardoDanceData.Q_L_HIP].identity().rotateX(wHipL);
        walkQuats[RicardoDanceData.Q_L_KNEE].identity().rotateX(wKneeL);
        walkQuats[RicardoDanceData.Q_R_HIP].identity().rotateX(wHipR);
        walkQuats[RicardoDanceData.Q_R_KNEE].identity().rotateX(wKneeR);
        walkQuats[RicardoDanceData.Q_HIP_ROOT].identity().rotateY(wTorsoY * 0.25F);

        for (int i = 0; i < RicardoDanceData.QUAT_COUNT; i++) {
            blendedQuats[i].set(walkQuats[i]).slerp(dancePose.quats[i], danceBlend);
        }

        // Blend subtle look-tracking into Mixamo's head groove while dancing
        if (danceBlend > 0.01F) {
            Quaternionf lookTrack = new Quaternionf()
                    .rotateY(-netHeadYawRad * 0.35F)
                    .rotateX(headPitchRad * 0.35F);
            blendedQuats[RicardoDanceData.Q_HEAD].premul(
                    new Quaternionf().slerp(lookTrack, danceBlend)
            );
        }

        float pelvisX = Mth.lerp(danceBlend, wPelvisX, dancePose.pelvisX);
        float pelvisY = Mth.lerp(danceBlend, wPelvisY, dancePose.pelvisY);
        float pelvisZ = Mth.lerp(danceBlend, 0.0F, dancePose.pelvisZ);

        // --- 4. Hierarchical Bone Transforms ---
        Matrix4f torso = bones[RicardoModelData.BONE_TORSO].identity()
                .translate(pelvisX, pelvisY + TORSO_Y, pelvisZ + TORSO_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_TORSO])
                .translate(-TORSO_X, -TORSO_Y, -TORSO_Z);

        bones[RicardoModelData.BONE_HEAD].set(torso)
                .translate(HEAD_X, HEAD_Y, HEAD_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_HEAD])
                .translate(-HEAD_X, -HEAD_Y, -HEAD_Z);

        Matrix4f lUpper = bones[RicardoModelData.BONE_L_UPPER_ARM].set(torso)
                .translate(SH_X, SH_Y, SH_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_L_ARM])
                .translate(-SH_X, -SH_Y, -SH_Z);
        bones[RicardoModelData.BONE_L_FOREARM].set(lUpper)
                .translate(EL_X, EL_Y, EL_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_L_ELB])
                .translate(-EL_X, -EL_Y, -EL_Z);

        Matrix4f rUpper = bones[RicardoModelData.BONE_R_UPPER_ARM].set(torso)
                .translate(-SH_X, SH_Y, SH_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_R_ARM])
                .translate(SH_X, -SH_Y, -SH_Z);
        bones[RicardoModelData.BONE_R_FOREARM].set(rUpper)
                .translate(-EL_X, EL_Y, EL_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_R_ELB])
                .translate(EL_X, -EL_Y, -EL_Z);

        Matrix4f hipRoot = new Matrix4f()
                .translate(pelvisX, pelvisY + TORSO_Y, pelvisZ + TORSO_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_HIP_ROOT])
                .translate(-TORSO_X, -TORSO_Y, -TORSO_Z);

        Matrix4f lThigh = bones[RicardoModelData.BONE_L_THIGH].set(hipRoot)
                .translate(HIP_X, HIP_Y, HIP_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_L_HIP])
                .translate(-HIP_X, -HIP_Y, -HIP_Z);
        bones[RicardoModelData.BONE_L_SHIN].set(lThigh)
                .translate(KNEE_X, KNEE_Y, KNEE_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_L_KNEE])
                .translate(-KNEE_X, -KNEE_Y, -KNEE_Z);

        Matrix4f rThigh = bones[RicardoModelData.BONE_R_THIGH].set(hipRoot)
                .translate(-HIP_X, HIP_Y, HIP_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_R_HIP])
                .translate(HIP_X, -HIP_Y, -HIP_Z);
        bones[RicardoModelData.BONE_R_SHIN].set(rThigh)
                .translate(-KNEE_X, KNEE_Y, KNEE_Z)
                .rotate(blendedQuats[RicardoDanceData.Q_R_KNEE])
                .translate(KNEE_X, -KNEE_Y, -KNEE_Z);

        for (int i = 0; i < RicardoModelData.BONE_COUNT; i++) {
            bones[i].normal(normBones[i]);
        }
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

    private static float smootherstep01(float x) {
        float c = Mth.clamp(x, 0.0F, 1.0F);
        return c * c * c * (c * (c * 6.0F - 15.0F) + 10.0F);
    }

    @Override
    public ResourceLocation getTextureLocation(RicardoEntity entity) {
        return PART_TEXTURES[4];
    }

    private static final class AnimState {
        float lastTime = 0.0F;
        float danceBlend = 1.0F;
        float walkSpeed = 0.0F;
    }
}
