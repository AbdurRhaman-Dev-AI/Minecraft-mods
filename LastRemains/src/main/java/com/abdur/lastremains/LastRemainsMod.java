package com.abdur.lastremains;

import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.network.CorpsePayloads;
import com.abdur.lastremains.registry.ModRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(LastRemainsMod.MODID)
public final class LastRemainsMod {
    public static final String MODID = "lastremains";
    public static final Logger LOGGER = LogManager.getLogger("LastRemains");

    public LastRemainsMod(IEventBus modBus, ModContainer container) {
        ModRegistries.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, CorpseConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CorpseConfig.CLIENT_SPEC);
        modBus.addListener(this::registerPayloads);
        LOGGER.info("Last Remains loaded (Player Death Body & Grave System)");
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                CorpsePayloads.TakeAllPayload.TYPE,
                CorpsePayloads.TakeAllPayload.STREAM_CODEC,
                CorpsePayloads.TakeAllPayload::handle
        );
        registrar.playToServer(
                CorpsePayloads.BuryCorpsePayload.TYPE,
                CorpsePayloads.BuryCorpsePayload.STREAM_CODEC,
                CorpsePayloads.BuryCorpsePayload::handle
        );
    }
}
