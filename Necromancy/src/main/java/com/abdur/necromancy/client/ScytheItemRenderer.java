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
        drawMesh(poseStack.last(), baseConsumer, mesh, packedLight, packedOverlay, -1);

        // Fullbright pulsing violet/magenta emissive pass (cutting edge, hub halo, blade voids, runes)
        float timeSec = (Util.getMillis() % 60_000L) / 1000.0F;
        float pulse = 0.88F + 0.12F * Mth.sin(timeSec * 3.1F);
        int emAlpha = Mth.clamp(Math.round(pulse * 255.0F), 0, 255);
        int emColor = FastColor.ARGB32.color(emAlpha, 255, 255, 255);

        poseStack.pushPose();
        poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
        poseStack.scale(1.004F, 1.004F, 1.004F);
        poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(SCYTHE_EMISSIVE, false));
        drawMesh(poseStack.last(), emConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, emColor);
        poseStack.popPose();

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
            int color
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

            emitVertex(mat, normMat, consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color);
            emitVertex(mat, normMat, consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color);
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color);
            // Repeat 3rd vertex as 4th degenerate vertex for QUADS vertex format
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color);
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
            int color
    ) {
        scratchPos.set(px[vi], py[vi], pz[vi]).mulPosition(mat);
        scratchNorm.set(nx[vi], ny[vi], nz[vi]).mul(normMat).normalize();
        consumer.addVertex(scratchPos.x, scratchPos.y, scratchPos.z)
                .setColor(color)
                .setUv(uu[vi], vv[vi])
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(scratchNorm.x, scratchNorm.y, scratchNorm.z);
    }
}
