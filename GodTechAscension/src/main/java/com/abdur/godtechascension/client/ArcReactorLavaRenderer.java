package com.abdur.godtechascension.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Renders the enclosed, animated flowing lava upper chamber and the lower
 * bioluminescent glow-squid liquid chamber inside active Arc Reactors.
 * Neither uses a world FluidState, so water never leaks in or forms obsidian.
 */
public final class ArcReactorLavaRenderer {

    private static final ResourceLocation LAVA_FLOW_SPRITE = ResourceLocation.withDefaultNamespace("block/lava_flow");
    private static final ResourceLocation LAVA_STILL_SPRITE = ResourceLocation.withDefaultNamespace("block/lava_still");
    private static final ResourceLocation WATER_FLOW_SPRITE = ResourceLocation.withDefaultNamespace("block/water_flow");

    private static final float PX = 1.0F / 16.0F;
    private static final float CHAMBER_MIN = 3.12F * PX;
    private static final float CHAMBER_MAX = 12.88F * PX;
    private static final float FLOOR_Y = 11.42F * PX;

    private static final float TUNNEL_X_MIN = 5.04F * PX;
    private static final float TUNNEL_X_MAX = 10.96F * PX;
    private static final float TUNNEL_Y_MIN = 2.04F * PX;
    private static final float TUNNEL_Y_MAX = 9.96F * PX;
    private static final float TUNNEL_Z_MIN = 1.04F * PX;
    private static final float TUNNEL_Z_MAX = 14.96F * PX;

    private ArcReactorLavaRenderer() {
    }

    public static void renderEnclosedLava(
            @Nullable Level level,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource buffer
    ) {
        TextureAtlasSprite flowSprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(LAVA_FLOW_SPRITE);
        TextureAtlasSprite stillSprite = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(LAVA_STILL_SPRITE);
        TextureAtlasSprite waterFlow = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(WATER_FLOW_SPRITE);

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        float time = getAnimationTime(level, partialTicks);
        float topY = (14.12F + 0.18F * Mth.sin(time * 0.14F)) * PX;
        float downScroll = (time * 0.032F) % 1.0F;
        float horizScroll = (time * 0.014F) % 1.0F;
        float orangeGlowScroll = (time * 0.044F) % 1.0F;

        PoseStack.Pose mainPose = poseStack.last();

        // Pass 1: Bright warm-tinted animated lava (upward normal removes directional face darkening)
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MAX, topY, CHAMBER_MIN,
                0.0F, 1.0F, 0.0F, downScroll, false, 255, 225, 110, 255);
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MAX,
                CHAMBER_MAX, topY, CHAMBER_MAX,
                0.0F, 1.0F, 0.0F, downScroll, true, 255, 225, 110, 255);
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MIN, topY, CHAMBER_MAX,
                0.0F, 1.0F, 0.0F, downScroll, true, 255, 225, 110, 255);
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MAX, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MAX, topY, CHAMBER_MAX,
                0.0F, 1.0F, 0.0F, downScroll, false, 255, 225, 110, 255);

        drawScrollingHorizontalTop(vc, mainPose, stillSprite,
                CHAMBER_MIN, CHAMBER_MAX, CHAMBER_MIN, CHAMBER_MAX, topY, horizScroll, 255, 230, 125, 255);

        // Swirling upward magma vortex rising gently around the central plasma stabilizer rod
        float vortexRadius = 2.15F * PX;
        float vortexTopY = (14.48F + 0.18F * Mth.cos(time * 0.19F)) * PX;
        float upScroll = 1.0F - ((time * 0.055F) % 1.0F);

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees((time * 2.4F) % 360.0F));
        PoseStack.Pose vortexPose = poseStack.last();

        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                -vortexRadius, FLOOR_Y, -vortexRadius,
                vortexRadius, vortexTopY, -vortexRadius,
                0.0F, 1.0F, 0.0F, upScroll, false, 255, 232, 120, 255);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                -vortexRadius, FLOOR_Y, vortexRadius,
                vortexRadius, vortexTopY, vortexRadius,
                0.0F, 1.0F, 0.0F, upScroll, true, 255, 232, 120, 255);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                -vortexRadius, FLOOR_Y, -vortexRadius,
                -vortexRadius, vortexTopY, vortexRadius,
                0.0F, 1.0F, 0.0F, upScroll, true, 255, 232, 120, 255);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                vortexRadius, FLOOR_Y, -vortexRadius,
                vortexRadius, vortexTopY, vortexRadius,
                0.0F, 1.0F, 0.0F, upScroll, false, 255, 232, 120, 255);
        drawScrollingHorizontalTop(vc, vortexPose, stillSprite,
                -vortexRadius, vortexRadius, -vortexRadius, vortexRadius, vortexTopY, 1.0F - horizScroll,
                255, 236, 130, 255);

        poseStack.popPose();

        // Pass 2: Additive molten-orange radiance bloom so dark magma channels glow vivid bright orange
        VertexConsumer glowVc = buffer.getBuffer(RenderType.eyes(InventoryMenu.BLOCK_ATLAS));
        float gMin = CHAMBER_MIN - 0.015F * PX;
        float gMax = CHAMBER_MAX + 0.015F * PX;
        float gTopY = topY + 0.015F * PX;
        drawScrollingVerticalWall(glowVc, mainPose, waterFlow,
                gMin, FLOOR_Y, gMin, gMax, gTopY, gMin,
                0.0F, 1.0F, 0.0F, orangeGlowScroll, false, 225, 112, 8, 255);
        drawScrollingVerticalWall(glowVc, mainPose, waterFlow,
                gMin, FLOOR_Y, gMax, gMax, gTopY, gMax,
                0.0F, 1.0F, 0.0F, orangeGlowScroll, true, 225, 112, 8, 255);
        drawScrollingVerticalWall(glowVc, mainPose, waterFlow,
                gMin, FLOOR_Y, gMin, gMin, gTopY, gMax,
                0.0F, 1.0F, 0.0F, orangeGlowScroll, true, 225, 112, 8, 255);
        drawScrollingVerticalWall(glowVc, mainPose, waterFlow,
                gMax, FLOOR_Y, gMin, gMax, gTopY, gMax,
                0.0F, 1.0F, 0.0F, orangeGlowScroll, false, 225, 112, 8, 255);
        drawScrollingHorizontalTop(glowVc, mainPose, waterFlow,
                gMin, gMax, gMin, gMax, gTopY, (horizScroll + 0.2F) % 1.0F, 240, 130, 12, 255);

        float gVortex = vortexRadius + 0.015F * PX;
        float gVortexTop = vortexTopY + 0.015F * PX;
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.0F, 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees((time * 2.4F) % 360.0F));
        PoseStack.Pose glowVortexPose = poseStack.last();
        drawScrollingVerticalWall(glowVc, glowVortexPose, waterFlow,
                -gVortex, FLOOR_Y, -gVortex, gVortex, gVortexTop, -gVortex,
                0.0F, 1.0F, 0.0F, 1.0F - orangeGlowScroll, false, 245, 135, 14, 255);
        drawScrollingVerticalWall(glowVc, glowVortexPose, waterFlow,
                -gVortex, FLOOR_Y, gVortex, gVortex, gVortexTop, gVortex,
                0.0F, 1.0F, 0.0F, 1.0F - orangeGlowScroll, true, 245, 135, 14, 255);
        drawScrollingVerticalWall(glowVc, glowVortexPose, waterFlow,
                -gVortex, FLOOR_Y, -gVortex, -gVortex, gVortexTop, gVortex,
                0.0F, 1.0F, 0.0F, 1.0F - orangeGlowScroll, true, 245, 135, 14, 255);
        drawScrollingVerticalWall(glowVc, glowVortexPose, waterFlow,
                gVortex, FLOOR_Y, -gVortex, gVortex, gVortexTop, gVortex,
                0.0F, 1.0F, 0.0F, 1.0F - orangeGlowScroll, false, 245, 135, 14, 255);
        poseStack.popPose();
    }

    /**
     * Renders thick, luminous bioluminescent glow-squid liquid flowing inside the lower square shaft tunnel
     * along the reactor's rotation axis when active.
     */
    public static void renderGlowSquidTunnel(
            @Nullable Level level,
            float partialTicks,
            Direction.Axis shaftAxis,
            PoseStack poseStack,
            MultiBufferSource buffer
    ) {
        TextureAtlasSprite waterFlow = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(WATER_FLOW_SPRITE);

        float time = getAnimationTime(level, partialTicks);
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.12F);
        int r = Math.round(Mth.lerp(pulse, 12.0F, 54.0F));
        int g = Math.round(Mth.lerp(pulse, 205.0F, 248.0F));
        int b = 255;

        float wallScroll = (time * 0.040F) % 1.0F;
        float streamScroll = (time * 0.036F) % 1.0F;
        float veilScroll = (time * 0.050F) % 1.0F;

        poseStack.pushPose();
        if (shaftAxis == Direction.Axis.X) {
            poseStack.translate(0.5F, 0.0F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.translate(-0.5F, 0.0F, -0.5F);
        }
        PoseStack.Pose tunnelPose = poseStack.last();

        // 1. Vivid unshaded glow-squid liquid lining all 4 inner tunnel surfaces around the shaft
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        drawScrollingVerticalWall(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, TUNNEL_Z_MIN,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, TUNNEL_Z_MAX,
                0.0F, 1.0F, 0.0F, wallScroll, false, r, g, b, 255);
        drawScrollingVerticalWall(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, TUNNEL_Z_MIN,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, TUNNEL_Z_MAX,
                0.0F, 1.0F, 0.0F, wallScroll, true, r, g, b, 255);
        drawScrollingHorizontalAlongZ(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_X_MAX, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MIN,
                1.0F, streamScroll, r, g, b, 255);
        drawScrollingHorizontalAlongZ(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_X_MAX, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MAX,
                1.0F, 1.0F - streamScroll, r, g, b, 255);

        // 2. Thick dense multi-layer flowing translucent blue liquid filling the square cavity around the shaft
        VertexConsumer transVc = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        // North front seal
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, 1.25F * PX,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, 1.25F * PX,
                0.0F, 1.0F, 0.0F, veilScroll, true, r, g, b, 152);
        // Three thick interior flowing liquid curtains across the shaft tunnel
        float[] zSlices = { 4.25F * PX, 7.95F * PX, 11.75F * PX };
        for (int i = 0; i < zSlices.length; i++) {
            float sliceScroll = (veilScroll + i * 0.28F) % 1.0F;
            boolean flip = (i % 2) == 1;
            drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                    TUNNEL_X_MAX, TUNNEL_Y_MIN, zSlices[i],
                    TUNNEL_X_MIN, TUNNEL_Y_MAX, zSlices[i],
                    0.0F, 1.0F, 0.0F, sliceScroll, flip, r, g, b, 108);
            drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                    TUNNEL_X_MIN, TUNNEL_Y_MIN, zSlices[i] + 0.06F * PX,
                    TUNNEL_X_MAX, TUNNEL_Y_MAX, zSlices[i] + 0.06F * PX,
                    0.0F, 1.0F, 0.0F, sliceScroll, !flip, r, g, b, 108);
        }
        // South back seal
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, 14.75F * PX,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, 14.75F * PX,
                0.0F, 1.0F, 0.0F, veilScroll, false, r, g, b, 152);

        // 3. Additive electric-blue glow bloom across the tunnel walls and liquid seals
        VertexConsumer glowVc = buffer.getBuffer(RenderType.eyes(InventoryMenu.BLOCK_ATLAS));
        float wallIn = 0.02F * PX;
        drawScrollingVerticalWall(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN + wallIn, TUNNEL_Y_MIN + wallIn, TUNNEL_Z_MIN,
                TUNNEL_X_MIN + wallIn, TUNNEL_Y_MAX - wallIn, TUNNEL_Z_MAX,
                0.0F, 1.0F, 0.0F, (wallScroll + 0.25F) % 1.0F, false, 12, 175, 240, 255);
        drawScrollingVerticalWall(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX - wallIn, TUNNEL_Y_MIN + wallIn, TUNNEL_Z_MIN,
                TUNNEL_X_MAX - wallIn, TUNNEL_Y_MAX - wallIn, TUNNEL_Z_MAX,
                0.0F, 1.0F, 0.0F, (wallScroll + 0.25F) % 1.0F, true, 12, 175, 240, 255);
        drawScrollingHorizontalAlongZ(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN + wallIn, TUNNEL_X_MAX - wallIn, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MIN + wallIn,
                1.0F, (streamScroll + 0.25F) % 1.0F, 12, 175, 240, 255);
        drawScrollingHorizontalAlongZ(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN + wallIn, TUNNEL_X_MAX - wallIn, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MAX - wallIn,
                1.0F, 1.0F - ((streamScroll + 0.25F) % 1.0F), 12, 175, 240, 255);
        drawScrollingVerticalWall(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, 1.23F * PX,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, 1.23F * PX,
                0.0F, 1.0F, 0.0F, (veilScroll + 0.5F) % 1.0F, false, 16, 155, 235, 255);
        drawScrollingVerticalWall(glowVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, 14.77F * PX,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, 14.77F * PX,
                0.0F, 1.0F, 0.0F, (veilScroll + 0.5F) % 1.0F, true, 16, 155, 235, 255);

        poseStack.popPose();
    }

    private static float getAnimationTime(@Nullable Level level, float partialTicks) {
        return level != null ? (level.getGameTime() + partialTicks) : (Util.getMillis() / 50.0F);
    }

    /**
     * Draws a vertical wall sliced across the sprite V seam so UV scrolling wraps smoothly inside [v0, v1].
     */
    private static void drawScrollingVerticalWall(
            VertexConsumer vc,
            PoseStack.Pose pose,
            TextureAtlasSprite sprite,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float nx, float ny, float nz,
            float vScroll,
            boolean reverseH,
            int r, int g, int b, int a
    ) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        if (reverseH) {
            float tmp = u0;
            u0 = u1;
            u1 = tmp;
        }

        float wrap = Mth.clamp(vScroll, 0.001F, 0.999F);
        float splitRatio = 1.0F - wrap;
        float yMid = Mth.lerp(splitRatio, y0, y1);

        float vBase = sprite.getV0();
        float vTop = sprite.getV1();
        float vWrap = Mth.lerp(wrap, vBase, vTop);

        // Lower segment: samples [vWrap .. vTop]
        emitVerticalQuad(vc, pose, x0, y0, z0, x1, yMid, z1, u0, u1, vWrap, vTop, nx, ny, nz, r, g, b, a);
        // Upper segment: samples [vBase .. vWrap]
        emitVerticalQuad(vc, pose, x0, yMid, z0, x1, y1, z1, u0, u1, vBase, vWrap, nx, ny, nz, r, g, b, a);
    }

    private static void emitVerticalQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float u0, float u1,
            float vBot, float vTop,
            float nx, float ny, float nz,
            int r, int g, int b, int a
    ) {
        if (y1 <= y0 + 1.0E-5F) {
            return;
        }
        // Bottom-left, bottom-right, top-right, top-left
        addVertex(vc, pose, x0, y0, z0, u0, vTop, nx, ny, nz, r, g, b, a);
        addVertex(vc, pose, x1, y0, z1, u1, vTop, nx, ny, nz, r, g, b, a);
        addVertex(vc, pose, x1, y1, z1, u1, vBot, nx, ny, nz, r, g, b, a);
        addVertex(vc, pose, x0, y1, z0, u0, vBot, nx, ny, nz, r, g, b, a);
    }

    private static void drawScrollingHorizontalTop(
            VertexConsumer vc,
            PoseStack.Pose pose,
            TextureAtlasSprite sprite,
            float minX, float maxX,
            float minZ, float maxZ,
            float y,
            float uScroll,
            int r, int g, int b, int a
    ) {
        float wrap = Mth.clamp(uScroll, 0.001F, 0.999F);
        float splitRatio = 1.0F - wrap;
        float midX = Mth.lerp(splitRatio, minX, maxX);

        float uStart = sprite.getU0();
        float uEnd = sprite.getU1();
        float uWrap = Mth.lerp(wrap, uStart, uEnd);
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        emitHorizontalQuad(vc, pose, minX, midX, minZ, maxZ, y, uWrap, uEnd, v0, v1, 1.0F, r, g, b, a);
        emitHorizontalQuad(vc, pose, midX, maxX, minZ, maxZ, y, uStart, uWrap, v0, v1, 1.0F, r, g, b, a);
    }

    private static void drawScrollingHorizontalAlongZ(
            VertexConsumer vc,
            PoseStack.Pose pose,
            TextureAtlasSprite sprite,
            float minX, float maxX,
            float minZ, float maxZ,
            float y,
            float ny,
            float vScroll,
            int r, int g, int b, int a
    ) {
        float wrap = Mth.clamp(vScroll, 0.001F, 0.999F);
        float splitRatio = 1.0F - wrap;
        float midZ = Mth.lerp(splitRatio, minZ, maxZ);

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float vStart = sprite.getV0();
        float vEnd = sprite.getV1();
        float vWrap = Mth.lerp(wrap, vStart, vEnd);

        emitHorizontalQuad(vc, pose, minX, maxX, minZ, midZ, y, u0, u1, vWrap, vEnd, ny, r, g, b, a);
        emitHorizontalQuad(vc, pose, minX, maxX, midZ, maxZ, y, u0, u1, vStart, vWrap, ny, r, g, b, a);
    }

    private static void emitHorizontalQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x0, float x1,
            float z0, float z1,
            float y,
            float u0, float u1,
            float v0, float v1,
            float ny,
            int r, int g, int b, int a
    ) {
        if (x1 <= x0 + 1.0E-5F || z1 <= z0 + 1.0E-5F) {
            return;
        }
        addVertex(vc, pose, x0, y, z0, u0, v0, 0.0F, ny, 0.0F, r, g, b, a);
        addVertex(vc, pose, x0, y, z1, u0, v1, 0.0F, ny, 0.0F, r, g, b, a);
        addVertex(vc, pose, x1, y, z1, u1, v1, 0.0F, ny, 0.0F, r, g, b, a);
        addVertex(vc, pose, x1, y, z0, u1, v0, 0.0F, ny, 0.0F, r, g, b, a);
    }

    private static void addVertex(
            VertexConsumer vc,
            PoseStack.Pose pose,
            float x, float y, float z,
            float u, float v,
            float nx, float ny, float nz,
            int r, int g, int b, int a
    ) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }
}
