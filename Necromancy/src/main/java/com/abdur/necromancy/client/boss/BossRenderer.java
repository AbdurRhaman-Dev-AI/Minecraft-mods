package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.client.NearGlowLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

/**
 * Draws a boss model with its glowing parts. Each level has its own model: {@code <id>_basic}, {@code <id>_medium}
 * and {@code <id>_hard}.
 */
public class BossRenderer<T extends BossEntity> extends GeoEntityRenderer<T> {
    private static final double MAX_RENDER_DIST_SQ = 96.0 * 96.0;
    private final Model<T> look;
    private final float baseShadow;
    /** The look each boss was last drawn with, to restart its animations when it changes. */
    private final Map<T, String> drawn = new WeakHashMap<>();

    public BossRenderer(EntityRendererProvider.Context context, String id, float shadow) {
        super(context, new Model<>(id));
        this.look = (Model<T>) getGeoModel();
        this.baseShadow = Math.min(shadow, 2.2f);
        addRenderLayer(new NearGlowLayer<>(this, 48.0, boss -> !boss.isEcho()));
        addRenderLayer(new BossAuraLayer<>(this));
        shadowRadius = baseShadow;
    }

    /** When each boss's rune circle began to open. */
    private final Map<T, Float> opened = new WeakHashMap<>();

    @Override
    public boolean shouldRender(T boss, Frustum view, double x, double y, double z) {
        return boss.distanceToSqr(x, y, z) < MAX_RENDER_DIST_SQ && super.shouldRender(boss, view, x, y, z);
    }

    @Override
    public void render(T boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        shadowRadius = boss.isEcho() ? 0f : baseShadow;
        float time = boss.tickCount + partialTick;
        if (boss.isAlive() && !boss.isEcho() && boss.flag(BossEntity.CASTING | BossEntity.TRANSFORMING))
            RuneCircle.draw(boss, pose, buffer, time, Math.min(1, (time - opened.computeIfAbsent(boss, b -> time)) / 10));
        else
            opened.remove(boss);
        super.render(boss, yaw, partialTick, pose, buffer, light);
    }

    @Override
    protected float getDeathMaxRotation(T boss) {
        return 0; // the death animation does the falling
    }

    @Override
    public void preRender(PoseStack pose, T boss, BakedGeoModel model, MultiBufferSource buffer, VertexConsumer vertices, boolean again, float partialTick,
            int light, int overlay, int colour) {
        if (!again) {
            String tier = look.tierName(boss);
            String before = drawn.put(boss, tier);
            if (before != null && !before.equals(tier))
                boss.getAnimatableInstanceCache().getManagerForId(getInstanceId(boss)).getAnimationControllers().values()
                        .forEach(controller -> controller.forceAnimationReset());
        }
        super.preRender(pose, boss, model, buffer, vertices, again, partialTick, light, overlay, colour);
    }

    /** Echoes of earlier levels are see-through. */
    @Override
    public Color getRenderColor(T boss, float partialTick, int light) {
        return boss.isEcho() ? Color.ofRGBA(235, 235, 250, 105) : super.getRenderColor(boss, partialTick, light);
    }

    @Override
    public RenderType getRenderType(T boss, ResourceLocation texture, MultiBufferSource buffer, float partialTick) {
        return boss.isEcho() ? RenderType.entityTranslucent(texture) : super.getRenderType(boss, texture, buffer, partialTick);
    }

    private static final class Model<T extends BossEntity> extends DefaultedEntityGeoModel<T> {
        private static final String[] TIERS = {"basic", "medium", "hard"};

        private final String basePrefix;
        private final String[] tierNames = new String[TIERS.length];
        private final String[] tierPrefixes = new String[TIERS.length];
        private final ResourceLocation[] models = new ResourceLocation[TIERS.length];
        private final ResourceLocation[] textures = new ResourceLocation[TIERS.length];
        private final ResourceLocation[] animations = new ResourceLocation[TIERS.length];

        private Model(String id) {
            super(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, id));
            this.basePrefix = "animation." + id + ".";
            for (int i = 0; i < TIERS.length; i++) {
                String tier = id + "_" + TIERS[i];
                tierNames[i] = tier;
                tierPrefixes[i] = "animation." + tier + ".";
                models[i] = file("geo/entity/" + tier + ".geo.json");
                textures[i] = file("textures/entity/" + tier + ".png");
                animations[i] = file("animations/entity/" + tier + ".animation.json");
            }
        }

        private static ResourceLocation file(String path) {
            return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, path);
        }

        private int tierIndex(T boss) {
            return Mth.clamp(boss.phase(), 1, TIERS.length) - 1;
        }

        /** The model name of the boss's level. */
        private String tierName(T boss) {
            return tierNames[tierIndex(boss)];
        }

        @Override
        public ResourceLocation getModelResource(T boss) {
            return models[tierIndex(boss)];
        }

        @Override
        public ResourceLocation getTextureResource(T boss) {
            return textures[tierIndex(boss)];
        }

        @Override
        public ResourceLocation getAnimationResource(T boss) {
            return animations[tierIndex(boss)];
        }

        /** The server only names animations as {@code animation.<id>.<name>}; a level's file uses its own id. */
        @Override
        @Nullable
        public Animation getAnimation(T boss, String name) {
            int idx = tierIndex(boss);
            BakedAnimations own = GeckoLibCache.getBakedAnimations().get(animations[idx]);
            return own == null ? null : own.getAnimation(name.replace(basePrefix, tierPrefixes[idx]));
        }
    }
}
