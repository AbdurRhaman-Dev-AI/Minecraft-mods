package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossAmbience;
import com.abdur.necromancy.boss.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** The turning circle of runes under a boss that is casting or changing level. */
final class RuneCircle {
    private static final ResourceLocation RUNES = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/misc/rune_circle.png");
    private static final int[][] CORNERS = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};

    private RuneCircle() {
    }

    static void draw(BossEntity boss, PoseStack pose, MultiBufferSource buffers, float time, float grown) {
        if (grown <= 0)
            return;
        VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(RUNES));
        int colour = BossAmbience.colour(boss);
        float radius = (boss.getBbWidth() * .9f + 2) * grown;
        layer(pose, out, radius, time * 1.6f, .06f, colour, (int) (230 * grown));
        layer(pose, out, radius * .62f, -time * 3, .09f, 0xFFFFFF, (int) (120 * grown * (.8f + .2f * Mth.sin(time * .3f))));
    }

    private static void layer(PoseStack pose, VertexConsumer out, float radius, float turn, float height, int colour, int alpha) {
        pose.pushPose();
        pose.translate(0, height, 0);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        PoseStack.Pose at = pose.last();
        for (int[] corner : CORNERS)
            out.addVertex(at, corner[0] * radius, 0, corner[1] * radius)
                    .setColor(colour >> 16 & 255, colour >> 8 & 255, colour & 255, alpha)
                    .setUv((corner[0] + 1) / 2f, (corner[1] + 1) / 2f)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(at, 0, 1, 0);
        pose.popPose();
    }
}
