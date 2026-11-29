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

        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));

        float time = level != null
                ? (level.getGameTime() + partialTicks)
                : (Util.getMillis() / 50.0F);

        float topY = (14.12F + 0.18F * Mth.sin(time * 0.14F)) * PX;
        float downScroll = (time * 0.032F) % 1.0F;
        float horizScroll = (time * 0.014F) % 1.0F;

        PoseStack.Pose mainPose = poseStack.last();

        // 4 enclosing cascading lava walls just behind the 4 armored cutout glass panes
        // North wall (facing -Z)
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MAX, topY, CHAMBER_MIN,
                0.0F, 0.0F, -1.0F, downScroll, false);
        // South wall (facing +Z)
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MAX,
                CHAMBER_MAX, topY, CHAMBER_MAX,
                0.0F, 0.0F, 1.0F, downScroll, true);
        // West wall (facing -X)
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MIN, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MIN, topY, CHAMBER_MAX,
                -1.0F, 0.0F, 0.0F, downScroll, true);
        // East wall (facing +X)
        drawScrollingVerticalWall(vc, mainPose, flowSprite,
                CHAMBER_MAX, FLOOR_Y, CHAMBER_MIN,
                CHAMBER_MAX, topY, CHAMBER_MAX,
                1.0F, 0.0F, 0.0F, downScroll, false);

        // Undulating top bubbling molten surface using animated lava_still + seamless horizontal drift
        drawScrollingHorizontalTop(vc, mainPose, stillSprite,
                CHAMBER_MIN, CHAMBER_MAX, CHAMBER_MIN, CHAMBER_MAX, topY, horizScroll);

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
                0.0F, 0.0F, -1.0F, upScroll, false);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                -vortexRadius, FLOOR_Y, vortexRadius,
                vortexRadius, vortexTopY, vortexRadius,
                0.0F, 0.0F, 1.0F, upScroll, true);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                -vortexRadius, FLOOR_Y, -vortexRadius,
                -vortexRadius, vortexTopY, vortexRadius,
                -1.0F, 0.0F, 0.0F, upScroll, true);
        drawScrollingVerticalWall(vc, vortexPose, flowSprite,
                vortexRadius, FLOOR_Y, -vortexRadius,
                vortexRadius, vortexTopY, vortexRadius,
                1.0F, 0.0F, 0.0F, upScroll, false);
        drawScrollingHorizontalTop(vc, vortexPose, stillSprite,
                -vortexRadius, vortexRadius, -vortexRadius, vortexRadius, vortexTopY, 1.0F - horizScroll);

        poseStack.popPose();
    }

    /**
     * Renders glowing bioluminescent glow-squid liquid flowing inside the lower square shaft tunnel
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
        float pulse = 0.5F + 0.5F * Mth.sin(time * 0.11F);
        int r = Math.round(Mth.lerp(pulse, 44.0F, 122.0F));
        int g = Math.round(Mth.lerp(pulse, 240.0F, 255.0F));
        int b = Math.round(Mth.lerp(pulse, 255.0F, 226.0F));

        float wallScroll = (time * 0.040F) % 1.0F;
        float streamScroll = (time * 0.036F) % 1.0F;
        float veilScroll = (time * 0.048F) % 1.0F;

        poseStack.pushPose();
        if (shaftAxis == Direction.Axis.X) {
            poseStack.translate(0.5F, 0.0F, 0.5F);
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.translate(-0.5F, 0.0F, -0.5F);
        }
        PoseStack.Pose tunnelPose = poseStack.last();

        // 1. Bright glowing glow-squid liquid lining all 4 inner tunnel surfaces around the shaft
        VertexConsumer solidVc = buffer.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        drawScrollingVerticalWall(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, TUNNEL_Z_MIN,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, TUNNEL_Z_MAX,
                1.0F, 0.0F, 0.0F, wallScroll, false, r, g, b, 255);
        drawScrollingVerticalWall(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, TUNNEL_Z_MIN,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, TUNNEL_Z_MAX,
                -1.0F, 0.0F, 0.0F, wallScroll, true, r, g, b, 255);
        drawScrollingHorizontalAlongZ(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_X_MAX, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MIN,
                1.0F, streamScroll, r, g, b, 255);
        drawScrollingHorizontalAlongZ(solidVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_X_MAX, TUNNEL_Z_MIN, TUNNEL_Z_MAX, TUNNEL_Y_MAX,
                -1.0F, 1.0F - streamScroll, r, g, b, 255);

        // 2. Translucent flowing glow-squid liquid sheets across the open square tunnel so liquid visually fills the space
        VertexConsumer transVc = buffer.getBuffer(RenderType.entityTranslucent(InventoryMenu.BLOCK_ATLAS));
        // North front pane (CCW outward -Z)
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, 1.25F * PX,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, 1.25F * PX,
                0.0F, 0.0F, -1.0F, veilScroll, true, r, g, b, 92);
        // Mid-tunnel swirling flow sheets (separated slightly along Z so neither culls nor z-fights)
        float midScroll = (veilScroll + 0.35F) % 1.0F;
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MAX, TUNNEL_Y_MIN, 7.95F * PX,
                TUNNEL_X_MIN, TUNNEL_Y_MAX, 7.95F * PX,
                0.0F, 0.0F, -1.0F, midScroll, false, r, g, b, 58);
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, 8.05F * PX,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, 8.05F * PX,
                0.0F, 0.0F, 1.0F, midScroll, true, r, g, b, 58);
        // South back pane (CCW outward +Z)
        drawScrollingVerticalWall(transVc, tunnelPose, waterFlow,
                TUNNEL_X_MIN, TUNNEL_Y_MIN, 14.75F * PX,
                TUNNEL_X_MAX, TUNNEL_Y_MAX, 14.75F * PX,
                0.0F, 0.0F, 1.0F, veilScroll, false, r, g, b, 92);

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
            boolean reverseH
    ) {
        drawScrollingVerticalWall(vc, pose, sprite, x0, y0, z0, x1, y1, z1, nx, ny, nz, vScroll, reverseH, 255, 255, 255, 255);
    }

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
            float uScroll
    ) {
        float wrap = Mth.clamp(uScroll, 0.001F, 0.999F);
        float splitRatio = 1.0F - wrap;
        float midX = Mth.lerp(splitRatio, minX, maxX);

        float uStart = sprite.getU0();
        float uEnd = sprite.getU1();
        float uWrap = Mth.lerp(wrap, uStart, uEnd);
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        emitHorizontalQuad(vc, pose, minX, midX, minZ, maxZ, y, uWrap, uEnd, v0, v1, 1.0F, 255, 255, 255, 255);
        emitHorizontalQuad(vc, pose, midX, maxX, minZ, maxZ, y, uStart, uWrap, v0, v1, 1.0F, 255, 255, 255, 255);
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
