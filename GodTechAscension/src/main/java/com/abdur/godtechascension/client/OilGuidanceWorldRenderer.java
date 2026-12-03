package com.abdur.godtechascension.client;

import com.abdur.godtechascension.oil.OilScannerHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Lightweight wireframe GPS beacon and target outline rendered in-world when an
 * Oil Reserve target is active on the Ascension Helmet (negligible GPU cost).
 */
public final class OilGuidanceWorldRenderer {

    private static final double MAX_RENDER_DISTANCE = 192.0D;

    private OilGuidanceWorldRenderer() {
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || !OilGuidanceState.isWearingAscensionHelmet(player)) {
            return;
        }
        if (!OilGuidanceState.isTargetInCurrentDimension(level)) {
            return;
        }

        BlockPos target = OilGuidanceState.getActiveTarget();
        double hDist = OilScannerHelper.horizontalDistance(player.getX(), player.getZ(), target);
        if (hDist > MAX_RENDER_DISTANCE) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer lines = bufferSource.getBuffer(RenderType.lines());

        // Gold box around the exact target Oil Deposit block
        double x = target.getX();
        double y = target.getY();
        double z = target.getZ();
        LevelRenderer.renderLineBox(
                poseStack, lines,
                x - 0.03D, y - 0.03D, z - 0.03D,
                x + 1.03D, y + 1.03D, z + 1.03D,
                1.0F, 0.84F, 0.22F, 0.95F
        );

        // Tall cyan wireframe column rising above the deposit up past player elevation
        double topY = Math.max(y + 96.0D, player.getY() + 36.0D);
        LevelRenderer.renderLineBox(
                poseStack, lines,
                x + 0.25D, y + 1.0D, z + 0.25D,
                x + 0.75D, topY, z + 0.75D,
                0.22F, 0.82F, 0.96F, 0.75F
        );

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }
}
