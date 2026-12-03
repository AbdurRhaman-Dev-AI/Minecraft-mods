package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renders the upgraded 3D rigged Winged Jetpack + Tactical Backpack model (from jetpack_pack_v1.glb)
 * on Players and Armor Stands with smooth wing deployment, speed-reactive thruster vectoring,
 * and aerodynamic flight vibration.
 */
public class JetpackBackLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation[] PART_TEXTURES = new ResourceLocation[]{
            ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "textures/models/armor/ascension_jetpack_glb_0.png"),
            ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "textures/models/armor/ascension_jetpack_glb_1.png")
    };

    // Exact bone pivots in baked GLB pose space
    private static final float THRUSTER_L_X = 0.3633F, THRUSTER_Y = 0.5874F, THRUSTER_Z = -0.1061F;
    private static final float WING_L_X = 0.6088F, WING_Y = 0.8406F, WING_Z = -0.2771F;
    private static final float MODEL_SCALE = 0.48F;

    private static final class AnimState {
        float openFactor;
        float pitchRad;
        long lastFrameNs;
    }

    private final JetpackModel fallbackModel;
    private final Map<LivingEntity, AnimState> animStates = new WeakHashMap<>();
    private final Matrix4f[] boneMats = new Matrix4f[JetpackModelData.BONE_COUNT];
    private final Matrix3f[] normMats = new Matrix3f[JetpackModelData.BONE_COUNT];
    private final Vector3f scratchPos = new Vector3f();
    private final Vector3f scratchNorm = new Vector3f();

    public JetpackBackLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
        super(parent);
        this.fallbackModel = new JetpackModel(modelSet.bakeLayer(JetpackModel.LAYER_LOCATION));
        for (int i = 0; i < JetpackModelData.BONE_COUNT; i++) {
            this.boneMats[i] = new Matrix4f();
            this.normMats[i] = new Matrix3f();
        }
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        if (!chest.is(ModItems.ASCENSION_JETPACK.get())) {
            return;
        }

        List<JetpackModelData.MeshPart> parts = JetpackModelData.getParts();
        if (parts.isEmpty()) {
            renderFallback(poseStack, bufferSource, packedLight, entity, chest);
            return;
        }

        boolean hasFuel = AscensionJetpackItem.getData(chest).fuel() > 0;
        boolean flying = entity instanceof Player player && player.getAbilities().flying;
        Vec3 vel = entity.getDeltaMovement();
        float horizSpeed = (float) Math.hypot(vel.x, vel.z);

        AnimState state = animStates.computeIfAbsent(entity, k -> new AnimState());
        long nowNs = System.nanoTime();
        float dt = state.lastFrameNs == 0L ? 0.016F : Mth.clamp((nowNs - state.lastFrameNs) / 1_000_000_000.0F, 0.001F, 0.1F);
        state.lastFrameNs = nowNs;

        float targetOpen = flying ? 1.0F : 0.0F;
        float targetPitch = flying
                ? Mth.clamp(horizSpeed * 0.65F + (vel.y > 0.05 ? 0.10F : 0.0F), 0.06F, 0.52F)
                : 0.0F;

        float blend = 1.0F - (float) Math.exp(-8.5D * dt);
        state.openFactor = Mth.lerp(blend, state.openFactor, targetOpen);
        state.pitchRad = Mth.lerp(blend, state.pitchRad, targetPitch);

        float sec = (entity.tickCount + partialTick) * 0.05F;
        updateBones(state.openFactor, state.pitchRad, flying, hasFuel, sec);

        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
        poseStack.translate(0.0F, 0.56F, 0.22F);
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));

        PoseStack.Pose pose = poseStack.last();
        int overlay = OverlayTexture.NO_OVERLAY;

        for (JetpackModelData.MeshPart part : parts) {
            ResourceLocation tex = PART_TEXTURES[Math.floorMod(part.materialIndex(), PART_TEXTURES.length)];
            VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(tex));
            float[] verts = part.vertices();
            byte[] bones = part.boneIds();
            int[] idx = part.indices();

            for (int t = 0; t + 2 < idx.length; t += 3) {
                emitVertex(vc, pose, verts, bones, idx[t], overlay, packedLight);
                emitVertex(vc, pose, verts, bones, idx[t + 1], overlay, packedLight);
                emitVertex(vc, pose, verts, bones, idx[t + 2], overlay, packedLight);
                emitVertex(vc, pose, verts, bones, idx[t + 2], overlay, packedLight);
            }
        }

        poseStack.popPose();
    }

    private void updateBones(float open, float thrusterPitchRad, boolean flying, boolean hasFuel, float sec) {
        // BONE_CORE: solid central spine & backpack with gentle idle breathing/hover pulse
        float coreBobY = hasFuel ? 0.012F * Mth.sin(sec * (flying ? 9.0F : 2.5F)) : 0.0F;
        boneMats[JetpackModelData.BONE_CORE].identity().translate(0.0F, coreBobY, 0.0F);

        // Thruster flare + micro vibration
        float flareZ = Mth.lerp(open, -0.04F, 0.14F) + (flying ? 0.025F * Mth.sin(sec * 16.0F) : 0.0F);
        float pitchJitter = flying ? 0.02F * Mth.cos(sec * 22.0F) : 0.0F;
        float pitch = thrusterPitchRad + pitchJitter;

        // Left Thruster
        boneMats[JetpackModelData.BONE_THRUSTER_L].set(boneMats[JetpackModelData.BONE_CORE])
                .translate(THRUSTER_L_X, THRUSTER_Y, THRUSTER_Z)
                .rotateX(pitch)
                .rotateZ(flareZ)
                .translate(-THRUSTER_L_X, -THRUSTER_Y, -THRUSTER_Z);

        // Right Thruster (mirrored flare)
        boneMats[JetpackModelData.BONE_THRUSTER_R].set(boneMats[JetpackModelData.BONE_CORE])
                .translate(-THRUSTER_L_X, THRUSTER_Y, THRUSTER_Z)
                .rotateX(pitch)
                .rotateZ(-flareZ)
                .translate(THRUSTER_L_X, -THRUSTER_Y, -THRUSTER_Z);

        // Wings smoothly unfold from folded ground pose (+0.32Y sweep back, -0.62Z hug) to flight spread (+flap)
        float wingFlap = flying ? 0.08F * Mth.sin(sec * 10.5F) : (hasFuel ? 0.015F * Mth.sin(sec * 2.5F) : 0.0F);
        float wingFoldZ = Mth.lerp(open, -0.62F, 0.06F) + wingFlap;
        float wingSweepY = Mth.lerp(open, 0.32F, 0.08F) + thrusterPitchRad * 0.25F;

        boneMats[JetpackModelData.BONE_WING_L].set(boneMats[JetpackModelData.BONE_THRUSTER_L])
                .translate(WING_L_X, WING_Y, WING_Z)
                .rotateY(wingSweepY)
                .rotateZ(wingFoldZ)
                .translate(-WING_L_X, -WING_Y, -WING_Z);

        boneMats[JetpackModelData.BONE_WING_R].set(boneMats[JetpackModelData.BONE_THRUSTER_R])
                .translate(-WING_L_X, WING_Y, WING_Z)
                .rotateY(-wingSweepY)
                .rotateZ(-wingFoldZ)
                .translate(WING_L_X, -WING_Y, -WING_Z);

        for (int i = 0; i < JetpackModelData.BONE_COUNT; i++) {
            normMats[i].set(boneMats[i]).invert().transpose();
        }
    }

    private void emitVertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float[] verts,
            byte[] bones,
            int vIdx,
            int overlay,
            int packedLight
    ) {
        int base = vIdx * 8;
        int bone = bones[vIdx];
        if (bone < 0 || bone >= JetpackModelData.BONE_COUNT) {
            bone = 0;
        }
        scratchPos.set(verts[base], verts[base + 1], verts[base + 2]).mulPosition(boneMats[bone]);
        scratchNorm.set(verts[base + 3], verts[base + 4], verts[base + 5]).mul(normMats[bone]).normalize();

        vc.addVertex(pose, scratchPos.x, scratchPos.y, scratchPos.z)
                .setColor(255, 255, 255, 255)
                .setUv(verts[base + 6], verts[base + 7])
                .setOverlay(overlay)
                .setLight(packedLight)
                .setNormal(pose, scratchNorm.x, scratchNorm.y, scratchNorm.z);
    }

    private void renderFallback(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            T entity,
            ItemStack chest
    ) {
        boolean hasFuel = AscensionJetpackItem.getData(chest).fuel() > 0;
        boolean flying = entity instanceof Player player && player.getAbilities().flying;
        float speed = flying ? 0.008F : (hasFuel ? 0.003F : 0.0012F);
        float angle = (Util.getMillis() * speed) % ((float) (Math.PI * 2.0D));
        this.fallbackModel.setSpinAngle(angle);

        poseStack.pushPose();
        this.getParentModel().body.translateAndRotate(poseStack);
        VertexConsumer vc = bufferSource.getBuffer(RenderType.entityCutoutNoCull(JetpackModel.TEXTURE));
        this.fallbackModel.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }
}
