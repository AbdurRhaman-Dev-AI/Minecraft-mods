package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.GodTrades5050;
import com.abdur.godtrades5050.RicardoEntity;
import com.abdur.godtrades5050.RicardoRegistry;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Registers RicardoRenderer and manages the 25-block proximity DotA music playback.
 */
@EventBusSubscriber(modid = GodTrades5050.MODID, value = Dist.CLIENT)
public final class RicardoClientEvents {

    private static final Map<Integer, RicardoSoundInstance> ACTIVE_SOUNDS = new HashMap<>();

    private RicardoClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RicardoRegistry.RICARDO_MILOS.get(), RicardoRenderer::new);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!ACTIVE_SOUNDS.isEmpty()) {
                for (RicardoSoundInstance snd : ACTIVE_SOUNDS.values()) {
                    mc.getSoundManager().stop(snd);
                }
                ACTIVE_SOUNDS.clear();
            }
            return;
        }

        // Clean up finished/stopped sound instances
        Iterator<Map.Entry<Integer, RicardoSoundInstance>> it = ACTIVE_SOUNDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, RicardoSoundInstance> entry = it.next();
            RicardoSoundInstance snd = entry.getValue();
            if (snd.isStopped() || !mc.getSoundManager().isActive(snd)) {
                it.remove();
            }
        }

        if (mc.isPaused()) {
            return;
        }

        for (RicardoEntity ricardo : mc.level.getEntitiesOfClass(
                RicardoEntity.class, mc.player.getBoundingBox().inflate(28.0D))) {
            if (!ricardo.isAlive()) {
                continue;
            }
            int id = ricardo.getId();
            if (!ACTIVE_SOUNDS.containsKey(id)) {
                RicardoSoundInstance snd = new RicardoSoundInstance(ricardo);
                ACTIVE_SOUNDS.put(id, snd);
                mc.getSoundManager().play(snd);
            }
        }
    }
}
