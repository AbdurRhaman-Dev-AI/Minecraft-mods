package com.abdur.necromancy.client.giants;

import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.giants.GiantCreature;
import com.abdur.necromancy.giants.ModGiants;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@EventBusSubscriber(modid = "necromancy", value = Dist.CLIENT)
public final class GiantsClient {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var creature : ModGiants.CREATURES) {
            boolean jelly = creature == ModGiants.JELLY;
            double maxDistSq = jelly ? 40.0 * 40.0 : 72.0 * 72.0;
            double glowDist = jelly ? 20.0 : 40.0;
            String base = "textures/entity/" + creature.getId().getPath();
            ResourceLocation[] textures = new ResourceLocation[6];
            for (int variant = 0; variant < 3; variant++) {
                String colour = variant == 1 ? "_red" : variant == 2 ? "_blue" : "";
                textures[variant * 2] = ResourceLocation.fromNamespaceAndPath("necromancy", base + colour + ".png");
                textures[variant * 2 + 1] = ResourceLocation.fromNamespaceAndPath("necromancy", base + colour + "_night.png");
            }
            event.registerEntityRenderer(creature.get(), context -> {
                var renderer = new GeoEntityRenderer<GiantCreature>(context, new DefaultedEntityGeoModel<GiantCreature>(creature.getId()) {
                    @Override
                    public ResourceLocation getTextureResource(GiantCreature entity) {
                        int idx = entity.variant() * 2 + (entity.isNight() ? 1 : 0);
                        return textures[idx];
                    }
                }) {
                    @Override
                    public boolean shouldRender(GiantCreature entity, Frustum view, double x, double y, double z) {
                        return entity.distanceToSqr(x, y, z) < maxDistSq && super.shouldRender(entity, view, x, y, z);
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, glowDist));
                return renderer;
            });
        }
    }
}
