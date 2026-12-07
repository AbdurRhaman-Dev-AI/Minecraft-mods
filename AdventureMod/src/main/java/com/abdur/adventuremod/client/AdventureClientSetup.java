package com.abdur.adventuremod.client;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.client.model.AbyssalStalkerModel;
import com.abdur.adventuremod.client.model.ForestStagModel;
import com.abdur.adventuremod.client.model.SkyFalconModel;
import com.abdur.adventuremod.client.model.TrenchBruteModel;
import com.abdur.adventuremod.client.renderer.AbyssalStalkerRenderer;
import com.abdur.adventuremod.client.renderer.ForestStagRenderer;
import com.abdur.adventuremod.client.renderer.SkyFalconRenderer;
import com.abdur.adventuremod.client.renderer.TrenchBruteRenderer;
import com.abdur.adventuremod.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Registers client model layers and entity renderers for Adventure Mod.
 */
@EventBusSubscriber(modid = AdventureMod.MODID, value = Dist.CLIENT)
public final class AdventureClientSetup {

    private AdventureClientSetup() {
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(AbyssalStalkerModel.LAYER_LOCATION, AbyssalStalkerModel::createBodyLayer);
        event.registerLayerDefinition(TrenchBruteModel.LAYER_LOCATION, TrenchBruteModel::createBodyLayer);
        event.registerLayerDefinition(SkyFalconModel.LAYER_LOCATION, SkyFalconModel::createBodyLayer);
        event.registerLayerDefinition(ForestStagModel.LAYER_LOCATION, ForestStagModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.ABYSSAL_STALKER.get(), AbyssalStalkerRenderer::new);
        event.registerEntityRenderer(ModEntities.TRENCH_BRUTE.get(), TrenchBruteRenderer::new);
        event.registerEntityRenderer(ModEntities.SKY_FALCON.get(), SkyFalconRenderer::new);
        event.registerEntityRenderer(ModEntities.FOREST_STAG.get(), ForestStagRenderer::new);
    }
}
