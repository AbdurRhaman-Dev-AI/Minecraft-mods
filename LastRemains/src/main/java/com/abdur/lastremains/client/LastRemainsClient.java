package com.abdur.lastremains.client;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.registry.ModRegistries;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = LastRemainsMod.MODID, value = Dist.CLIENT)
public final class LastRemainsClient {
    private LastRemainsClient() {
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CorpseModel.CLASSIC_LAYER, () -> CorpseModel.createBodyLayer(false));
        event.registerLayerDefinition(CorpseModel.SLIM_LAYER, () -> CorpseModel.createBodyLayer(true));
        event.registerLayerDefinition(CorpseModel.ARMOR_INNER_LAYER,
                () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.5F), 0.0F), 64, 32));
        event.registerLayerDefinition(CorpseModel.ARMOR_OUTER_LAYER,
                () -> LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(1.0F), 0.0F), 64, 32));
        event.registerLayerDefinition(CorpseModel.SKELETON_LAYER,
                () -> LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F), 64, 32));
        event.registerLayerDefinition(CorpseSoulModel.SOUL_LAYER, CorpseSoulModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModRegistries.PLAYER_CORPSE.get(), PlayerCorpseRenderer::new);
        event.registerBlockEntityRenderer(ModRegistries.GRAVE_BLOCK_ENTITY.get(), GraveBlockEntityRenderer::new);
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModRegistries.CORPSE_MENU.get(), CorpseScreen::new);
    }
}
