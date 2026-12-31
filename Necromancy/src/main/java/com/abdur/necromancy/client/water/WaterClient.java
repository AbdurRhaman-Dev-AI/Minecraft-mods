package com.abdur.necromancy.client.water;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.water.AbyssSwimmer;
import com.abdur.necromancy.water.AbyssalFish;
import com.abdur.necromancy.water.AbyssalLanternfish;
import com.abdur.necromancy.water.WaterLife;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws the abyssal fish: they pitch with their swimming, glow, and the lanternfish glows more at night. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class WaterClient {
    private static final double MAX_RENDER_DIST_SQ = 40.0 * 40.0;

    private WaterClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WaterLife.ABYSSAL_FISH.get(),
                context -> new Swimmer<AbyssalFish>(context, "abyssal_fish", false));
        event.registerEntityRenderer(WaterLife.LANTERNFISH.get(),
                context -> new Swimmer<AbyssalLanternfish>(context, "abyssal_lanternfish", true).withScale(.85f));
    }

    private static final class Swimmer<T extends AbyssSwimmer> extends GeoEntityRenderer<T> {
        private Swimmer(net.minecraft.client.renderer.entity.EntityRendererProvider.Context context, String id, boolean brighterAtNight) {
            super(context, new Model<>(id, brighterAtNight));
            addRenderLayer(new NearGlowLayer<>(this, 24.0));
        }

        /** The model reaches far past the hitbox. */
        @Override
        public boolean shouldRender(T entity, Frustum view, double x, double y, double z) {
            return entity.distanceToSqr(x, y, z) < MAX_RENDER_DIST_SQ
                    && entity.shouldRender(x, y, z)
                    && view.isVisible(entity.getBoundingBoxForCulling().inflate(entity.getBbWidth() * 1.5));
        }
    }

    private static final class Model<T extends AbyssSwimmer> extends DefaultedEntityGeoModel<T> {
        private final ResourceLocation night;

        private Model(String id, boolean brighterAtNight) {
            super(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, id));
            night = brighterAtNight
                    ? ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "textures/entity/" + id + "_night.png") : null;
        }

        @Override
        public ResourceLocation getTextureResource(T fish) {
            return night != null && fish.isNightTime() ? night : super.getTextureResource(fish);
        }

        @Override
        public void setCustomAnimations(T fish, long instance, AnimationState<T> state) {
            GeoBone root = getAnimationProcessor().getBone("root");
            if (root != null)
                root.setRotX(-fish.getViewXRot(state.getPartialTick()) * Mth.DEG_TO_RAD);
        }
    }
}
