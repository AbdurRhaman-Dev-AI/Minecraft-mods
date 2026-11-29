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
    private float[] skinnedPos = new float[8000 * 3];
    private float[] skinnedNorm = new float[8000 * 3];

    public RicardoRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.62F;
        for (int i = 0; i < RicardoModelData.BONE_COUNT; i++) {
            this.bones[i] = new Matrix4f();
            this.normBones[i] = new Matrix3f();
        }
    }

    @Override
    public boolean shouldRender(RicardoEntity entity, Frustum frustum, double camX, double camY, double camZ) {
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

        // --- 2. Smooth 6-Step Ricardo Milos Dance Medley (~145 BPM) ---
        float beat = time * 0.35F;
        float half = beat * 0.5F;
        float quarter = beat * 0.25F;
        float cycle = (time / 72.0F) % 6.0F;
        int m0 = ((int) cycle) % 6;
        int m1 = (m0 + 1) % 6;
        float frac = cycle - (int) cycle;
        // Generous 40% smootherstep transition window so moves flow seamlessly
        float cross = frac > 0.60F ? smootherstep01((frac - 0.60F) / 0.40F) : 0.0F;

        PoseAngles a0 = sampleDanceMove(m0, beat, half, quarter);
        PoseAngles a1 = sampleDanceMove(m1, beat, half, quarter);
        PoseAngles d = PoseAngles.lerp(a0, a1, cross);

        // --- 3. Blend Walk/Run Pose <-> Dance Pose ---
        float pelvisX = Mth.lerp(danceBlend, wPelvisX, d.pelvisX);
        float pelvisY = Mth.lerp(danceBlend, wPelvisY, d.pelvisY);
        float pelvisZ = Mth.lerp(danceBlend, 0.0F, d.pelvisZ);

        float torsoX = Mth.lerp(danceBlend, wTorsoX, d.torsoX);
        float torsoY = Mth.lerp(danceBlend, wTorsoY, d.torsoY);
        float torsoZ = Mth.lerp(danceBlend, wTorsoZ, d.torsoZ);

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

        // --- 4. Hierarchical Bone Transforms ---
        Matrix4f torso = bones[RicardoModelData.BONE_TORSO].identity()
                .translate(pelvisX, pelvisY + TORSO_Y, pelvisZ + TORSO_Z)
                .rotateY(torsoY)
                .rotateZ(torsoZ)
                .rotateX(torsoX)
                .translate(-TORSO_X, -TORSO_Y, -TORSO_Z);

        bones[RicardoModelData.BONE_HEAD].set(torso)
                .translate(HEAD_X, HEAD_Y, HEAD_Z)
                .rotateY(headY)
                .rotateZ(headZ)
                .rotateX(headX)
                .translate(-HEAD_X, -HEAD_Y, -HEAD_Z);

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

        Matrix4f hipRoot = new Matrix4f()
                .translate(pelvisX, pelvisY, pelvisZ)
                .rotateY(torsoY * 0.25F);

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

    private static PoseAngles sampleDanceMove(int move, float beat, float half, float quarter) {
        PoseAngles p = new PoseAngles();
        float bSin = Mth.sin(beat);
        float bCos = Mth.cos(beat);
        float bLag = Mth.sin(beat - 0.5F); // fluid overlap lag on elbows/head
        float hSin = Mth.sin(half);
        float bounce = 0.5F - 0.5F * bCos; // smooth [0..1] curved beat pulse

        // Natural continuous athletic knee-bounce groove
        p.pelvisY = -0.052F * bounce;
        p.lKneeX = 0.22F + 0.24F * bounce;
        p.rKneeX = 0.22F + 0.24F * bounce;
        p.lHipX = -0.13F - 0.14F * bounce;
        p.rHipX = -0.13F - 0.14F * bounce;

        switch (move) {
            case 0 -> {
                // Step 1: Iconic Bandana Smirk & Side Glance
                float sideAngle = 0.42F * Mth.sin(quarter + 0.5F);
                p.torsoY = sideAngle;
                p.torsoX = 0.11F * bSin;
                p.torsoZ = 0.06F * hSin;
                p.pelvisZ = 0.04F * bounce;
                p.headY = -sideAngle * 0.78F;
                p.headX = -0.09F + 0.09F * bLag;
                p.headZ = 0.10F * hSin;
                p.lArmZ = -0.60F;
                p.lArmX = 0.12F * bSin;
                p.lElbY = -0.60F - 0.15F * bLag;
                p.rArmZ = -0.28F + 0.10F * bSin;
                p.rArmX = -0.22F;
                p.rElbY = 1.25F + 0.12F * bLag;
                p.rElbZ = -0.32F;
            }
            case 1 -> {
                // Step 2: Signature Hip Thrust & Weight-Shift Step Groove
                float step = hSin;
                p.pelvisX = 0.05F * step;
                p.pelvisZ = 0.065F * bounce;
                p.torsoX = -0.14F * bSin;
                p.torsoY = 0.16F * step;
                p.torsoZ = -0.10F * step;
                p.headX = 0.12F * bLag;
                p.lArmZ = -0.58F + 0.10F * bSin;
                p.rArmZ = 0.58F - 0.10F * bSin;
                p.lArmX = 0.20F + 0.18F * step;
                p.rArmX = 0.20F - 0.18F * step;
                p.lElbY = -0.75F;
                p.rElbY = 0.75F;
                p.lHipX += 0.18F * Math.max(0.0F, step);
                p.rHipX += 0.18F * Math.max(0.0F, -step);
            }
            case 2 -> {
                // Step 3: Behind-the-Head Double Bicep Flex & Hip Sway
                p.pelvisX = 0.06F * hSin;
                p.torsoZ = 0.14F * hSin;
                p.torsoX = 0.10F * bSin;
                p.headX = -0.07F + 0.08F * bLag;
                p.headZ = -0.10F * hSin;
                p.lArmZ = 0.36F + 0.10F * bSin;
                p.rArmZ = -0.36F - 0.10F * bSin;
                p.lArmX = -0.22F;
                p.rArmX = -0.22F;
                p.lElbY = -1.25F;
                p.rElbY = 1.25F;
                p.lElbZ = 0.32F;
                p.rElbZ = -0.32F;
                p.lHipZ = 0.08F * hSin;
                p.rHipZ = 0.08F * hSin;
            }
            case 3 -> {
                // Step 4: Smooth Alternating Shoulder Shimmy & Fluid Arm Roll
                p.torsoZ = 0.13F * bSin;
                p.torsoY = 0.22F * bCos;
                p.torsoX = 0.10F * bSin;
                p.headZ = -0.12F * bLag;
                p.headX = 0.07F * bLag;
                p.lArmZ = -0.50F + 0.18F * bSin;
                p.rArmZ = 0.50F + 0.18F * bSin;
                p.lArmX = -0.24F + 0.22F * bCos;
                p.rArmX = -0.24F - 0.22F * bCos;
                p.lElbY = -0.95F - 0.18F * bLag;
                p.rElbY = 0.95F - 0.18F * bLag;
            }
            case 4 -> {
                // Step 5: Two-Step Side Shuffle & Cross-Chest Arm Vibe
                float step = hSin;
                p.pelvisX = 0.085F * step;
                p.torsoY = -0.26F * step;
                p.torsoZ = 0.08F * step;
                p.headY = 0.20F * step;
                p.lHipZ = 0.14F * Math.max(0.0F, step);
                p.rHipZ = -0.14F * Math.max(0.0F, -step);
                p.lKneeX += 0.16F * Math.abs(step);
                p.rKneeX += 0.16F * Math.abs(step);
                p.lArmZ = -0.52F + 0.16F * step;
                p.rArmZ = 0.52F + 0.16F * step;
                p.lArmX = -0.35F - 0.18F * step;
                p.rArmX = -0.35F + 0.18F * step;
                p.lElbY = -1.15F;
                p.rElbY = 1.15F;
            }
            default -> {
                // Step 6: Celebration Arm Pump & Deep Groove Squat
                float alt = hSin;
                p.pelvisY = -0.072F * bounce;
                p.lKneeX = 0.30F + 0.28F * bounce;
                p.rKneeX = 0.30F + 0.28F * bounce;
                p.lHipX = -0.18F - 0.16F * bounce;
                p.rHipX = -0.18F - 0.16F * bounce;
                p.torsoY = 0.20F * alt;
                p.torsoX = 0.12F * bSin;
                p.headY = -0.18F * alt;
                p.headX = 0.10F * bLag;
                float blendArm = smoothstep01((alt + 1.0F) * 0.5F);
                p.lArmZ = Mth.lerp(blendArm, -0.58F, 0.42F + 0.12F * bSin);
                p.rArmZ = Mth.lerp(blendArm, -0.42F - 0.12F * bSin, 0.58F);
                p.lElbY = Mth.lerp(blendArm, -0.45F, -0.95F);
                p.rElbY = Mth.lerp(blendArm, 0.95F, 0.45F);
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
