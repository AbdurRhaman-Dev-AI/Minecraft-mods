package com.abdur.necromancy.ending;

import com.abdur.necromancy.NecromancyMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Draws the relics on their pedestals and the hatchling. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class EndingClient {
    private EndingClient() {
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HatchlingModel.LAYER, HatchlingModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEnding.HATCHLING.get(), HatchlingRenderer::new);
        event.registerBlockEntityRenderer(ModEnding.PEDESTAL_ENTITY.get(), RelicPedestalRenderer::new);
    }
}
