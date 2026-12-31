package com.abdur.necromancy.client.realm;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.registry.ModFrost;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Renderers of the realm creatures and village people. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class RealmClient {
    private static final double VILLAGER_DIST_SQ = 44.0 * 44.0;

    private RealmClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var creature : ModFrost.CREATURES)
            event.registerEntityRenderer(creature.get(), context -> {
                var renderer = new GeoEntityRenderer<RealmCreature>(context, new Forms(creature.getId().getPath())) {
                    /** The models have thousands of faces, so far ones are not drawn at all. */
                    @Override
                    public boolean shouldRender(RealmCreature entity, Frustum view, double x, double y, double z) {
                        double range = 40 + entity.getBbHeight() * 6;
                        return entity.distanceToSqr(x, y, z) < range * range && super.shouldRender(entity, view, x, y, z);
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
                return renderer;
            });
        for (var villager : ModFrost.VILLAGERS)
            event.registerEntityRenderer(villager.get(), context -> new GeoEntityRenderer<RealmVillager>(context,
                    new DefaultedEntityGeoModel<>(villager.getId())) {
                @Override
                public boolean shouldRender(RealmVillager entity, Frustum view, double x, double y, double z) {
                    return entity.distanceToSqr(x, y, z) < VILLAGER_DIST_SQ && super.shouldRender(entity, view, x, y, z);
                }
            });
    }

    /** Each of a creature's three forms has its own model: {@code <id>_basic}, {@code <id>_medium}, {@code <id>_hard}. */
    private static final class Forms extends DefaultedEntityGeoModel<RealmCreature> {
        private static final String[] TIERS = {"basic", "medium", "hard"};
        private final String basePrefix;
        private final String[] tierPrefixes = new String[TIERS.length];
        private final ResourceLocation[] models = new ResourceLocation[TIERS.length];
        private final ResourceLocation[] textures = new ResourceLocation[TIERS.length];
        private final ResourceLocation[] animations = new ResourceLocation[TIERS.length];

        private Forms(String id) {
            super(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, id));
            this.basePrefix = "animation." + id + ".";
            for (int i = 0; i < TIERS.length; i++) {
                String tier = id + "_" + TIERS[i];
                tierPrefixes[i] = "animation." + tier + ".";
                models[i] = file("geo/entity/" + tier + ".geo.json");
                textures[i] = file("textures/entity/" + tier + ".png");
                animations[i] = file("animations/entity/" + tier + ".animation.json");
            }
        }

        private static ResourceLocation file(String path) {
            return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, path);
        }

        @Override
        public ResourceLocation getModelResource(RealmCreature creature) {
            return models[creature.form()];
        }

        @Override
        public ResourceLocation getTextureResource(RealmCreature creature) {
            return textures[creature.form()];
        }

        @Override
        public ResourceLocation getAnimationResource(RealmCreature creature) {
            return animations[creature.form()];
        }

        /** Animations are asked for by the creature's name; each form's file uses its own. */
        @Override
        @Nullable
        public Animation getAnimation(RealmCreature creature, String name) {
            int form = creature.form();
            BakedAnimations own = GeckoLibCache.getBakedAnimations().get(animations[form]);
            return own == null ? null : own.getAnimation(name.replace(basePrefix, tierPrefixes[form]));
        }
    }
}
