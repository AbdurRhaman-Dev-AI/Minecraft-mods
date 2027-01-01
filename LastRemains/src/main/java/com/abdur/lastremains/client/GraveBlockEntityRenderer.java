package com.abdur.lastremains.client;

import com.abdur.lastremains.grave.GraveBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;
import org.joml.Matrix4f;

/**
 * Displays the dead player's name floating cleanly above a persistent grave headstone.
 */
public final class GraveBlockEntityRenderer implements BlockEntityRenderer<GraveBlockEntity> {
    private static final double MAX_LABEL_DIST_SQR = 144.0D; // 12 blocks

    private final Font font;

    public GraveBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(
            GraveBlockEntity blockEntity,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            int packedOverlay
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double distSqr = mc.player.distanceToSqr(
                blockEntity.getBlockPos().getX() + 0.5D,
                blockEntity.getBlockPos().getY() + 0.5D,
                blockEntity.getBlockPos().getZ() + 0.5D
        );
        if (distSqr > MAX_LABEL_DIST_SQR) {
            return;
        }

        String ownerName = blockEntity.getCorpseData().getOwnerName();
        Component label = Component.literal("R.I.P. " + ownerName);

        poseStack.pushPose();
        poseStack.translate(0.5D, 1.15D, 0.5D);
        poseStack.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        poseStack.scale(0.022F, -0.022F, 0.022F);

        Matrix4f matrix = poseStack.last().pose();
        float bgAlpha = mc.options.getBackgroundOpacity(0.35F);
        int bgColor = ((int) (bgAlpha * 255.0F) << 24);
        float xOffset = -font.width(label) / 2.0F;

        font.drawInBatch(label, xOffset, 0.0F, 0xFFE8E2D0, false, matrix, buffer, Font.DisplayMode.NORMAL, bgColor, packedLight);
        poseStack.popPose();
    }
}
