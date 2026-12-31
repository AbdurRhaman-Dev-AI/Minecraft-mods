package com.abdur.necromancy.client.voidvillage;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.voidvillage.VVEntities;
import com.abdur.necromancy.voidvillage.VillageDefender;
import net.minecraft.client.renderer.culling.Frustum;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Renderers of the void village's people and defenders. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class VoidVillageClient {
    private static final double MAX_DIST_SQ = 44.0 * 44.0;

    private VoidVillageClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var villager : VVEntities.FOLK)
            event.registerEntityRenderer(villager.get(), context -> {
                var renderer = new GeoEntityRenderer<RealmVillager>(context, new DefaultedEntityGeoModel<>(villager.getId())) {
                    @Override
                    public boolean shouldRender(RealmVillager entity, Frustum view, double x, double y, double z) {
                        return entity.distanceToSqr(x, y, z) < MAX_DIST_SQ && super.shouldRender(entity, view, x, y, z);
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
                return renderer;
            });
        for (var defender : java.util.List.of(VVEntities.GUARD, VVEntities.GOLEM))
            event.registerEntityRenderer(defender.get(), context -> {
                var renderer = new GeoEntityRenderer<VillageDefender>(context, new DefaultedEntityGeoModel<>(defender.getId())) {
                    @Override
                    public boolean shouldRender(VillageDefender entity, Frustum view, double x, double y, double z) {
                        return entity.distanceToSqr(x, y, z) < MAX_DIST_SQ && super.shouldRender(entity, view, x, y, z);
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
                return renderer;
            });
    }
}
