package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.boss.BossRenderer;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.client.renderer.culling.Frustum;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Renderers of the void realm. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class VoidClient {
    /** The serpent models are built at half the size they stand in the world. */
    private static final float SERPENT_SCALE = 2;
    private static final double VILLAGER_DIST_SQ = 44.0 * 44.0;

    private VoidClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModVoid.LEVIATHAN.get(), context -> new BossRenderer<>(context, "void_leviathan", 5f));
        for (var creature : ModVoid.CREATURES)
            event.registerEntityRenderer(creature.get(), context -> {
                boolean serpent = creature.getId().getPath().endsWith("_leviathan");
                var renderer = new GeoEntityRenderer<RealmCreature>(context, new DefaultedEntityGeoModel<>(creature.getId())) {
                    /** Far creatures are not drawn at all; every one costs a lot. */
                    @Override
                    public boolean shouldRender(RealmCreature entity, Frustum view, double x, double y, double z) {
                        double range = 40 + entity.getBbHeight() * 6;
                        return entity.distanceToSqr(x, y, z) < range * range && super.shouldRender(entity, view, x, y, z);
                    }

                    @Override
                    protected float getDeathMaxRotation(RealmCreature dying) {
                        return 0; // the death animation does the falling
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, serpent ? 40.0 : 24.0));
                return serpent ? renderer.withScale(SERPENT_SCALE) : renderer;
            });
        for (var villager : ModVoid.VILLAGERS)
            event.registerEntityRenderer(villager.get(), context -> {
                var renderer = new GeoEntityRenderer<RealmVillager>(context, new DefaultedEntityGeoModel<>(villager.getId())) {
                    @Override
                    public boolean shouldRender(RealmVillager entity, Frustum view, double x, double y, double z) {
                        return entity.distanceToSqr(x, y, z) < VILLAGER_DIST_SQ && super.shouldRender(entity, view, x, y, z);
                    }
                };
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
                return renderer;
            });
    }
}
