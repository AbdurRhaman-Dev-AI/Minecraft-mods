package com.abdur.necromancy.client.voidworld;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VoidSky extends DimensionSpecialEffects {
    private static final ResourceLocation[] FACES = new ResourceLocation[6];
    private static final ResourceLocation MOON = texture("moon");
    private static final ResourceLocation ECLIPSE = texture("eclipse");

    static {
        for (int i = 0; i < FACES.length; i++)
            FACES[i] = texture("sky_" + i);
    }

    public VoidSky() {
        super(Float.NaN, false, SkyType.END, false, false);
    }

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "voidworld"), new VoidSky());
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/voidworld/" + name + ".png");
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
        return color.scale(.65);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f view, Camera camera,
            Matrix4f projection, boolean foggy, Runnable setupFog) {
        setupFog.run();
        if (foggy || camera.getFluidInCamera() != FogType.NONE
                || camera.getEntity() instanceof LivingEntity living
                && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS)))
            return true;

        PoseStack pose = new PoseStack();
        pose.mulPose(view);
        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        for (int i = 0; i < FACES.length; i++) {
            pose.pushPose();
            switch (i) {
                case 1 -> pose.mulPose(Axis.XP.rotationDegrees(90));
                case 2 -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                case 3 -> pose.mulPose(Axis.XP.rotationDegrees(180));
                case 4 -> pose.mulPose(Axis.ZP.rotationDegrees(90));
                case 5 -> pose.mulPose(Axis.ZP.rotationDegrees(-90));
            }
            quad(pose.last().pose(), FACES[i], 100, -100);
            pose.popPose();
        }

        // One short eclipse every eight game days, using game time even under a fixed night sky.
        long cycle = Math.floorMod(level.getGameTime(), 192000L);
        pose.mulPose(Axis.YP.rotationDegrees(35));
        pose.mulPose(Axis.XP.rotationDegrees(145));
        quad(pose.last().pose(), cycle >= 190000 ? ECLIPSE : MOON, 24, -85);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        setupFog.run();
        return true;
    }

    private static void quad(Matrix4f matrix, ResourceLocation texture, float size, float y) {
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, -size, y, -size).setUv(0, 0);
        buffer.addVertex(matrix, -size, y, size).setUv(0, 1);
        buffer.addVertex(matrix, size, y, size).setUv(1, 1);
        buffer.addVertex(matrix, size, y, -size).setUv(1, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
