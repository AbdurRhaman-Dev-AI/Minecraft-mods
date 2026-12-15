package com.abdur.necromancy;

import com.abdur.necromancy.event.NecromancyEvents;
import com.abdur.necromancy.registry.ModCreativeTabs;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Main entrypoint for the Necromancy mod (Minecraft 1.21.1 NeoForge).
 */
@Mod(NecromancyMod.MODID)
public class NecromancyMod {

    public static final String MODID = "necromancy";

    public NecromancyMod(IEventBus modEventBus) {
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModParticles.PARTICLE_TYPES.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        NecromancyEvents.register(modEventBus);
    }
}
