package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModDemon;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The Demon General's renderer; the demon creatures and samurai use the realm renderers. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class DemonClient {
    private DemonClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModDemon.DEMON_GENERAL.get(), context -> new BossRenderer<>(context, "demon_general", 3f));
    }
}
