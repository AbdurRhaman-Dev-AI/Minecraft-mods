package com.abdur.adventuremod;

import com.abdur.adventuremod.registry.ModBiomeModifiers;
import com.abdur.adventuremod.registry.ModBlocks;
import com.abdur.adventuremod.registry.ModCreativeTabs;
import com.abdur.adventuremod.registry.ModEntities;
import com.abdur.adventuremod.registry.ModFeatures;
import com.abdur.adventuremod.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

/**
 * Main entrypoint for Adventure Mod (lightweight exploration, deep ocean trenches,
 * deep-sea monsters, and low-CPU wildlife).
 */
@Mod(AdventureMod.MODID)
public class AdventureMod {

    public static final String MODID = "adventuremod";

    public AdventureMod(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModFeatures.FEATURES.register(modEventBus);
        ModBiomeModifiers.BIOME_MODIFIER_SERIALIZERS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
    }
}
