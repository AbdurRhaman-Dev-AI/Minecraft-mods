package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Custom 3D BlockEntityWithoutLevelRenderer for the Necromancy Scythe:
 * renders a 4-vertex 128x128 baked icon in GUI slots and full 3-pass animated purple runes + swirl in-hand.
 */
public class ScytheItemRenderer extends BlockEntityWithoutLevelRenderer {

    private static final ResourceLocation SCYTHE_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/item/necromancy_scythe_3d.png");
    private static final ResourceLocation SCYTHE_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/item/necromancy_scythe_3d_emissive.png");
    private static final ResourceLocation ENERGY_SWIRL_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/misc/purple_energy_swirl.png");
    private static final ResourceLocation SCYTHE_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/item/necromancy_scythe_gui.png");
    private static final String SCYTHE_MESH = "models/item/necromancy_scythe_mesh.bin";

    private static ScytheItemRenderer instance;

    private ScytheItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static ScytheItemRenderer getInstance() {
        if (instance == null) {
            instance = new ScytheItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (!stack.is(ModItems.NECROMANCY_SCYTHE.get())) {
            return;
        }

        // Fast 4-vertex baked 2D icon in GUI/hotbar slots
        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            Matrix4f mat = poseStack.last().pose();
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(SCYTHE_GUI_ICON));
            consumer.addVertex(mat, -0.5F, -0.5F, 0.0F).setColor(-1).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, 0.5F, -0.5F, 0.0F).setColor(-1).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, 0.5F, 0.5F, 0.0F).setColor(-1).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, -0.5F, 0.5F, 0.0F).setColor(-1).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            poseStack.popPose();
            return;
        }

        ScytheModelData.BakedMesh mesh = ScytheModelData.get(SCYTHE_MESH);
        if (mesh == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GROUND || displayContext == ItemDisplayContext.FIXED) {
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        } else if (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            renderFirstPersonHand(
                    displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    poseStack,
                    bufferSource,
                    packedLight
            );
        }

        // Base sculpted 3D mesh pass
        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(SCYTHE_TEX));
        drawMesh(poseStack.last(), baseConsumer, mesh, packedLight, packedOverlay, -1, false);

        Minecraft mc = Minecraft.getInstance();
        float horizSpeed = 0.0F;
        boolean sprinting = false;
        float swingProgress = 0.0F;
        boolean heldInHand = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (heldInHand && mc.player != null) {
            double posSpd = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo);
            double velSpd = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
            horizSpeed = (float) Math.max(posSpd, velSpd);
            sprinting = mc.player.isSprinting();
            if (mc.player.swinging) {
                swingProgress = Mth.sin(mc.player.getAttackAnim(0.0F) * (float) Math.PI);
            }
        }
        float moveBoost = Mth.clamp(horizSpeed * 3.8F + (sprinting ? 0.35F : 0.0F), 0.0F, 1.0F);
        float energyActivity = Math.max(moveBoost, swingProgress);

        // Fullbright pulsing violet/magenta emissive pass
        float timeSec = (Util.getMillis() % 60_000L) / 1000.0F;
        float pulseSpeed = 3.1F + energyActivity * 5.0F;
        float pulseMin = 0.86F + energyActivity * 0.08F;
        float pulse = pulseMin + (1.0F - pulseMin) * (0.5F + 0.5F * Mth.sin(timeSec * pulseSpeed));
        int emAlpha = Mth.clamp(Math.round(pulse * 255.0F), 0, 255);
        int emColor = FastColor.ARGB32.color(emAlpha, 255, 255, 255);

        poseStack.pushPose();
        poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
        poseStack.scale(1.004F, 1.004F, 1.004F);
        poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(SCYTHE_EMISSIVE, false));
        drawMesh(poseStack.last(), emConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, emColor, false);
        poseStack.popPose();

        // Pass 3: Animated glowing purple energy swirl when held in hand
        if (heldInHand) {
            float swirlRate = 0.28F + energyActivity * 0.72F;
            float uOff = (timeSec * swirlRate) % 1.0F;
            float vOff = (timeSec * swirlRate * 0.78F) % 1.0F;
            int swirlTint = swingProgress > 0.1F
                    ? FastColor.ARGB32.color(255, 255, 190, 255)
                    : (energyActivity > 0.15F
                            ? FastColor.ARGB32.color(235, 232, 130, 255)
                            : FastColor.ARGB32.color(210, 210, 96, 255));
            poseStack.pushPose();
            poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
            poseStack.scale(1.012F, 1.012F, 1.012F);
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
            VertexConsumer swirlConsumer = bufferSource.getBuffer(RenderType.energySwirl(ENERGY_SWIRL_TEX, uOff, vOff));
            drawMesh(poseStack.last(), swirlConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, swirlTint, true);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private void renderFirstPersonHand(
            boolean leftHand,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.player instanceof AbstractClientPlayer clientPlayer) || clientPlayer.isInvisible()) {
            return;
        }
        var renderer = mc.getEntityRenderDispatcher().getRenderer(clientPlayer);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float sideSign = leftHand ? -1.0F : 1.0F;
        poseStack.pushPose();
        poseStack.translate(0.0F, 0.0F, 0.04F);
        poseStack.mulPose(Axis.YP.rotationDegrees(leftHand ? -162.0F : 162.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(66.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -14.0F));
        poseStack.translate(sideSign * (6.0F / 16.0F), -10.5F / 16.0F, 0.0F);

        if (leftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, clientPlayer);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, clientPlayer);
        }
        poseStack.popPose();
    }

    private void drawMesh(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            ScytheModelData.BakedMesh mesh,
            int packedLight,
            int packedOverlay,
            int color,
            boolean spatialSwirlUv
    ) {
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        float m00 = mat.m00(), m10 = mat.m10(), m20 = mat.m20(), m30 = mat.m30();
        float m01 = mat.m01(), m11 = mat.m11(), m21 = mat.m21(), m31 = mat.m31();
        float m02 = mat.m02(), m12 = mat.m12(), m22 = mat.m22(), m32 = mat.m32();
        float n00 = normMat.m00(), n10 = normMat.m10(), n20 = normMat.m20();
        float n01 = normMat.m01(), n11 = normMat.m11(), n21 = normMat.m21();
        float n02 = normMat.m02(), n12 = normMat.m12(), n22 = normMat.m22();

        int[] idx = mesh.indices();
        int triCount = mesh.triangleCount();
        float[] px = mesh.posX();
        float[] py = mesh.posY();
        float[] pz = mesh.posZ();
        float[] nx = mesh.normX();
        float[] ny = mesh.normY();
        float[] nz = mesh.normZ();
        float[] uu = mesh.u();
        float[] vv = mesh.v();

        for (int t = 0; t < triCount; t++) {
            int base = t * 3;
            int i0 = idx[base];
            int i1 = idx[base + 1];
            int i2 = idx[base + 2];

            emitVertexFast(consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
        }
    }

    private static void emitVertexFast(
            VertexConsumer consumer,
            int vi,
            float[] px, float[] py, float[] pz,
            float[] nx, float[] ny, float[] nz,
            float[] uu, float[] vv,
            int packedLight, int packedOverlay, int color, boolean spatialSwirlUv,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32,
            float n00, float n10, float n20,
            float n01, float n11, float n21,
            float n02, float n12, float n22
    ) {
        float x = px[vi], y = py[vi], z = pz[vi];
        float inx = nx[vi], iny = ny[vi], inz = nz[vi];
        float u = spatialSwirlUv ? (x + z) * 1.4F : uu[vi];
        float v = spatialSwirlUv ? y * 0.55F : vv[vi];
        consumer.addVertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(
                        n00 * inx + n10 * iny + n20 * inz,
                        n01 * inx + n11 * iny + n21 * inz,
                        n02 * inx + n12 * iny + n22 * inz);
    }
}
