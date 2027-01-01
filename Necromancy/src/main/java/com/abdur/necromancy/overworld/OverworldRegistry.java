package com.abdur.necromancy.overworld;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class OverworldRegistry {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "necromancy");
    private static final DeferredRegister<StructureProcessorType<?>> PROCESSORS = DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, "necromancy");
    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<GardenProcessor>> GARDENS =
            PROCESSORS.register("overworld_garden", () -> () -> GardenProcessor.CODEC);
    public static final DeferredHolder<StructureProcessorType<?>, StructureProcessorType<BiomeVibeProcessor>> BIOME_VIBE =
            PROCESSORS.register("biome_vibe", () -> () -> BiomeVibeProcessor.CODEC);
    static {
        FEATURES.register("overworld_maple", () -> new FloweringTree(true));
        FEATURES.register("overworld_sakura", () -> new FloweringTree(false));
    }
    public static void register(IEventBus bus) {
        FEATURES.register(bus);
        PROCESSORS.register(bus);
        FlowerLimiter.register();
        TreeChopper.register();
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> {
            if (EarlyLowSpecConfig.isFirstRunPending()) {
                EarlyLowSpecConfig.applyCommonDefaults();
            }
        }));
    }
    private OverworldRegistry() {}
}
