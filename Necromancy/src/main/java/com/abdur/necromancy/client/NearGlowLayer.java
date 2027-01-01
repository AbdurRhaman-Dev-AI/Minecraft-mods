package com.abdur.necromancy.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.function.Predicate;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Distance-culled glowing layer so distant mobs, villagers, and crates skip the duplicate full-model pass. */
public class NearGlowLayer<T extends GeoAnimatable> extends AutoGlowingGeoLayer<T> {
    private final double maxDistSq;
    private final Predicate<T> predicate;

    public NearGlowLayer(GeoRenderer<T> renderer, double maxDist) {
        this(renderer, maxDist, animatable -> true);
    }

    public NearGlowLayer(GeoRenderer<T> renderer, double maxDist, Predicate<T> predicate) {
        super(renderer);
        this.maxDistSq = maxDist * maxDist;
        this.predicate = predicate;
    }

    @Override
    public void render(PoseStack pose, T animatable, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, float partialTick, int light, int overlay) {
        if (!predicate.test(animatable))
            return;
        Minecraft mc = Minecraft.getInstance();
        Entity camera = mc.getCameraEntity();
        if (camera == null)
            return;
        double limitSq = mc.options.graphicsMode().get() == GraphicsStatus.FAST
                ? Math.min(maxDistSq, 28.0 * 28.0) : maxDistSq;
        if (animatable instanceof Entity entity) {
            if (camera.distanceToSqr(entity) > limitSq)
                return;
        } else if (animatable instanceof BlockEntity be) {
            Vec3 center = Vec3.atCenterOf(be.getBlockPos());
            if (center.distanceToSqr(camera.position()) > limitSq)
                return;
        }
        super.render(pose, animatable, model, type, buffers, buffer, partialTick, light, overlay);
    }
}
