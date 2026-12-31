package com.abdur.necromancy.client.wildlife;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.wildlife.VoidBug;
import com.abdur.necromancy.wildlife.Wildlife;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Renderers and particles of the void wildlife. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class WildlifeClient {
    private WildlifeClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        register(event, Wildlife.BUTTERFLY.get(), "void_butterfly", .5f, .2f);
        register(event, Wildlife.FIREFLY.get(), "void_firefly", .5f, .12f);
        register(event, Wildlife.BEETLE.get(), "void_beetle", .65f, .4f);
    }

    private static final double MAX_RENDER_DIST_SQ = 36.0 * 36.0;

    private static <T extends VoidBug> void register(EntityRenderersEvent.RegisterRenderers event, EntityType<T> type, String id,
            float scale, float shadow) {
        event.registerEntityRenderer(type, context -> {
            GeoEntityRenderer<T> renderer = new GeoEntityRenderer<>(context, new DefaultedEntityGeoModel<T>(
                    ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, id))) {
                {
                    shadowRadius = shadow;
                }

                @Override
                public boolean shouldRender(T entity, net.minecraft.client.renderer.culling.Frustum view, double x, double y, double z) {
                    return entity.distanceToSqr(x, y, z) < MAX_RENDER_DIST_SQ && super.shouldRender(entity, view, x, y, z);
                }
            };
            renderer.addRenderLayer(new PulseGlowLayer<>(renderer, id));
            return renderer.withScale(scale);
        });
    }

    @SubscribeEvent
    public static void onParticles(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(Wildlife.VOID_DUST.get(), sprites -> new GlowParticle.Provider(sprites, .06f, 30));
        event.registerSpriteSet(Wildlife.VOID_GLIMMER.get(), sprites -> new GlowParticle.Provider(sprites, .055f, 26));
        event.registerSpriteSet(Wildlife.FIREFLY_SPARK.get(), sprites -> new GlowParticle.Provider(sprites, .05f, 22));
        event.registerSpriteSet(Wildlife.BEETLE_MOTE.get(), sprites -> new GlowParticle.Provider(sprites, .05f, 26));
        event.registerSpriteSet(Wildlife.AMBER_FLASH.get(), sprites -> new GlowParticle.Provider(sprites, 1.3f, 9));
        event.registerSpriteSet(Wildlife.GREEN_FLASH.get(), sprites -> new GlowParticle.Provider(sprites, 1.8f, 10));
    }
}
