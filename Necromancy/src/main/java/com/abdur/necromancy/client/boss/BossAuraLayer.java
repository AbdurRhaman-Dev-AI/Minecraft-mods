package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossAmbience;
import com.abdur.necromancy.boss.BossEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * Wisps of light flowing over the whole body in the boss's colour: faint while it walks, strong while it casts, changes
 * level or rages. Plain additive light, so it shows without any shader pack.
 */
public class BossAuraLayer<T extends BossEntity> extends GeoRenderLayer<T> {
    private static final ResourceLocation WISPS = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/misc/boss_aura.png");
    private static final double MAX_DIST_SQ = 48.0 * 48.0;

    public BossAuraLayer(GeoRenderer<T> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack pose, T boss, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers, VertexConsumer buffer,
            float partialTick, int light, int overlay) {
        if (boss.isEcho() || !boss.isAlive() || boss.isInvisible())
            return;
        if (!boss.flag(BossEntity.CASTING | BossEntity.TRANSFORMING | BossEntity.ENRAGED))
            return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.graphicsMode().get() == GraphicsStatus.FAST
                || mc.options.particles().get() != ParticleStatus.ALL)
            return;
        Entity camera = mc.getCameraEntity();
        if (camera == null || camera.distanceToSqr(boss) > MAX_DIST_SQ)
            return;
        float time = boss.tickCount + partialTick;
        float strength = boss.flag(BossEntity.CASTING | BossEntity.TRANSFORMING) ? .85f : .7f;
        strength *= .85f + .15f * Mth.sin(time * .2f);
        int colour = BossAmbience.colour(boss);
        int tint = 0xFF000000 | (int) ((colour >> 16 & 255) * strength) << 16 | (int) ((colour >> 8 & 255) * strength) << 8
                | (int) ((colour & 255) * strength);
        RenderType wisps = RenderType.energySwirl(WISPS, time * .004f % 1, time * .011f % 1);
        getRenderer().reRender(model, pose, buffers, boss, wisps, buffers.getBuffer(wisps), partialTick, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, tint);
    }
}
