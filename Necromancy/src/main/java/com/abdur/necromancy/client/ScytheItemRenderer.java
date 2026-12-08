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
import org.joml.Vector3f;

/**
 * Custom 3D BlockEntityWithoutLevelRenderer for the 4K Necromancy Scythe
 * with pulsing purple emissive runes/edge glow and gripping first-person hand.
 */
public class ScytheItemRenderer extends BlockEntityWithoutLevelRenderer {

    private static final ResourceLocation SCYTHE_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/item/necromancy_scythe_3d.png");
    private static final ResourceLocation SCYTHE_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/item/necromancy_scythe_3d_emissive.png");
    private static final ResourceLocation ENERGY_SWIRL_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final ResourceLocation PURPLE_SMOKE_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/misc/purple_smoke_puff.png");
    private static final String SCYTHE_MESH = "models/item/necromancy_scythe_mesh.bin";

    private static ScytheItemRenderer instance;

    private final Vector3f scratchPos = new Vector3f();
    private final Vector3f scratchNorm = new Vector3f();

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
        ScytheModelData.BakedMesh mesh = ScytheModelData.get(SCYTHE_MESH);
        if (mesh == null) {
            return;
        }

        poseStack.pushPose();
        // ItemRenderer shifts (-0.5, -0.5, -0.5) before renderByItem; restore origin to (0, 0, 0)
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GUI
                || displayContext == ItemDisplayContext.GROUND
                || displayContext == ItemDisplayContext.FIXED) {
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

        // Base 4K sculpted mesh pass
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

        // Fullbright pulsing violet/magenta emissive pass (cutting edge, hub halo, blade voids, runes)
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

        // Pass 3: Animated glowing purple light energy swirl crawling over the scythe (intensifies while moving/running/swinging)
        float swirlRate = 0.28F + energyActivity * 0.72F;
        float uOff = (timeSec * swirlRate) % 1.0F;
        float vOff = (timeSec * swirlRate * 0.78F) % 1.0F;
        int swirlTint = swingProgress > 0.1F
                ? FastColor.ARGB32.color(255, 255, 168, 255)
                : (energyActivity > 0.15F
                        ? FastColor.ARGB32.color(235, 224, 118, 255)
                        : FastColor.ARGB32.color(205, 198, 76, 255));
        poseStack.pushPose();
        poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
        poseStack.scale(1.012F, 1.012F, 1.012F);
        poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        VertexConsumer swirlConsumer = bufferSource.getBuffer(RenderType.energySwirl(ENERGY_SWIRL_TEX, uOff, vOff));
        drawMesh(poseStack.last(), swirlConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, swirlTint, true);
        poseStack.popPose();

        // Pass 4: Animated 3D glowing purple smoke wisps drifting directly off the blade & hub when held
        if (heldInHand) {
            renderBladeSmokeWisps(poseStack.last(), bufferSource, timeSec, energyActivity, swingProgress);
        }

        poseStack.popPose();
    }

    private void renderBladeSmokeWisps(
            PoseStack.Pose pose,
            MultiBufferSource bufferSource,
            float timeSec,
            float energyActivity,
            float swingProgress
    ) {
        VertexConsumer smokeConsumer = bufferSource.getBuffer(RenderType.entityTranslucent(PURPLE_SMOKE_TEX));
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();

        // Anchor wisps along the crescent blade tip, middle edge, and glowing spiked hub
        final float[] baseY = {0.72F, 0.90F, 1.06F, 1.12F, 0.98F, 0.84F, 1.02F, 0.78F, 0.56F, 0.35F};
        final float[] baseZ = {-0.64F, -0.45F, -0.24F, 0.02F, 0.24F, 0.34F, -0.10F, -0.52F, -0.10F, 0.06F};

        float driftRate = 0.75F + energyActivity * 1.15F;
        for (int i = 0; i < baseY.length; i++) {
            float life = (timeSec * driftRate + i * 0.137F) % 1.0F;
            float fade = Mth.sin(life * (float) Math.PI);
            int alpha = Mth.clamp(Math.round(fade * (165.0F + energyActivity * 75.0F)), 0, 255);
            if (alpha <= 6) {
                continue;
            }
            int col = swingProgress > 0.1F
                    ? FastColor.ARGB32.color(alpha, 255, 195, 255)
                    : FastColor.ARGB32.color(alpha, 232, 130, 255);

            float px = 0.04F * Mth.sin(life * 5.0F + i * 1.9F);
            float py = baseY[i] + life * (0.34F + energyActivity * 0.22F);
            float pz = baseZ[i] + life * (0.16F + energyActivity * 0.42F);
            float r = (0.14F + life * 0.16F) * (1.0F + swingProgress * 0.55F + energyActivity * 0.25F);

            // Crossed quad 1 (XY plane) + Quad 2 (YZ plane) so puffs read volumetrically from every camera angle
            emitSmokeQuadXY(mat, normMat, smokeConsumer, px, py, pz, r, col);
            emitSmokeQuadYZ(mat, normMat, smokeConsumer, px, py, pz, r, col);
        }
    }

    private static void emitSmokeQuadXY(Matrix4f mat, Matrix3f normMat, VertexConsumer c, float cx, float cy, float cz, float r, int col) {
        c.addVertex(mat, cx - r, cy - r, cz).setColor(col).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        c.addVertex(mat, cx + r, cy - r, cz).setColor(col).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        c.addVertex(mat, cx + r, cy + r, cz).setColor(col).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
        c.addVertex(mat, cx - r, cy + r, cz).setColor(col).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);

        c.addVertex(mat, cx - r, cy + r, cz).setColor(col).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, -1.0F);
        c.addVertex(mat, cx + r, cy + r, cz).setColor(col).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, -1.0F);
        c.addVertex(mat, cx + r, cy - r, cz).setColor(col).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, -1.0F);
        c.addVertex(mat, cx - r, cy - r, cz).setColor(col).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, -1.0F);
    }

    private static void emitSmokeQuadYZ(Matrix4f mat, Matrix3f normMat, VertexConsumer c, float cx, float cy, float cz, float r, int col) {
        c.addVertex(mat, cx, cy - r, cz - r).setColor(col).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy - r, cz + r).setColor(col).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy + r, cz + r).setColor(col).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy + r, cz - r).setColor(col).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(1.0F, 0.0F, 0.0F);

        c.addVertex(mat, cx, cy + r, cz - r).setColor(col).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(-1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy + r, cz + r).setColor(col).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(-1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy - r, cz + r).setColor(col).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(-1.0F, 0.0F, 0.0F);
        c.addVertex(mat, cx, cy - r, cz - r).setColor(col).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(-1.0F, 0.0F, 0.0F);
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

            emitVertex(mat, normMat, consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            emitVertex(mat, normMat, consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            // Repeat 3rd vertex as 4th degenerate vertex for QUADS vertex format
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
        }
    }

    private void emitVertex(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            int vi,
            float[] px,
            float[] py,
            float[] pz,
            float[] nx,
            float[] ny,
            float[] nz,
            float[] uu,
            float[] vv,
            int packedLight,
            int packedOverlay,
            int color,
            boolean spatialSwirlUv
    ) {
        scratchPos.set(px[vi], py[vi], pz[vi]).mulPosition(mat);
        scratchNorm.set(nx[vi], ny[vi], nz[vi]).mul(normMat).normalize();
        float u = spatialSwirlUv ? (px[vi] + pz[vi]) * 1.4F : uu[vi];
        float v = spatialSwirlUv ? py[vi] * 0.55F : vv[vi];
        consumer.addVertex(scratchPos.x, scratchPos.y, scratchPos.z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(scratchNorm.x, scratchNorm.y, scratchNorm.z);
    }
}
