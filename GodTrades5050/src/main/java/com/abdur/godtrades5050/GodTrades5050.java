package com.abdur.godtrades5050;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Main entrypoint for the GodTrades5050 mod.
 */
@Mod(GodTrades5050.MODID)
public class GodTrades5050 {

    public static final String MODID = "godtrades5050";

    public GodTrades5050(IEventBus modEventBus) {
        RicardoRegistry.register(modEventBus);

        NeoForge.EVENT_BUS.addListener(VillagerTradeHandler::onVillagerTrades);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onLivingChangeTarget);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onContainerClose);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onPlayerLogout);
        NeoForge.EVENT_BUS.addListener(MobTradeHandler::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(RicardoSpawner::onLivingChangeTarget);
        NeoForge.EVENT_BUS.addListener(RicardoSpawner::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(RicardoSpawner::onServerTick);
    }
}
