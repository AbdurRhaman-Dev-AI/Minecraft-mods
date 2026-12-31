package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.boss.BossRenderer;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.registry.ModAncient;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Renderers of the temple realm. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class AncientClient {
    private static final double VILLAGER_DIST_SQ = 44.0 * 44.0;

    private AncientClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModAncient.GUARDIAN.get(), context -> new BossRenderer<>(context, "ancient_guardian", 4f));
        for (var creature : ModAncient.CREATURES)
            event.registerEntityRenderer(creature.get(), context -> {
                var renderer = new GeoEntityRenderer<RealmCreature>(context, new CreatureModel(creature.getId())) {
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
                renderer.addRenderLayer(new NearGlowLayer<>(renderer, 20.0));
                return renderer;
            });
        for (var villager : ModAncient.VILLAGERS)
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

    /** One model for all three forms; the rare shardling wears the void colours. */
    private static final class CreatureModel extends DefaultedEntityGeoModel<RealmCreature> {
        private static final ResourceLocation VOID = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID,
                "textures/entity/crystal_shardling_void.png");
        private final boolean shardling;

        private CreatureModel(ResourceLocation id) {
            super(id);
            shardling = id.getPath().equals("crystal_shardling");
        }

        @Override
        public ResourceLocation getTextureResource(RealmCreature creature) {
            return shardling && creature.form() == 2 ? VOID : super.getTextureResource(creature);
        }
    }
}
