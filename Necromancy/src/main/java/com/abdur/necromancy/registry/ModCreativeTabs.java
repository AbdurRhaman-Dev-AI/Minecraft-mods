package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the Necromancy creative mode tab.
 */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, NecromancyMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> NECROMANCY_TAB =
            CREATIVE_MODE_TABS.register(
                    "necromancy_tab",
                    () -> CreativeModeTab.builder()
                            .title(Component.translatable("itemGroup." + NecromancyMod.MODID))
                            .icon(() -> new ItemStack(ModItems.NECROMANCY_SCYTHE.get()))
                            .displayItems((parameters, output) -> {
                                output.accept(ModItems.NECROMANCY_SCYTHE.get());
                                output.accept(ModItems.BLACK_BONE.get());
                                output.accept(ModItems.HELL_WOLF_SPAWN_EGG.get());
                                ModArsenal.ITEMS.getEntries().forEach(item -> output.accept(item.get()));
                                ModRealm.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                ModPrep.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                com.abdur.necromancy.registry.ModDemon.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                ModAncient.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                ModBosses.DROPS.forEach(item -> output.accept(item.get()));
                                ModBosses.SPAWN_EGGS.forEach(item -> output.accept(item.get()));
                                ModFrost.SPAWN_EGGS.forEach(item -> output.accept(item.get()));
                                com.abdur.necromancy.registry.ModVoid.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                com.abdur.necromancy.demonworld.DemonWorld.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                output.accept(com.abdur.necromancy.water.WaterLife.FISH_EGG.get());
                                output.accept(com.abdur.necromancy.water.WaterLife.LANTERNFISH_EGG.get());
                                com.abdur.necromancy.wildlife.Wildlife.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                com.abdur.necromancy.giants.ModGiants.SPAWN_EGGS.forEach(item -> output.accept(item.get()));
                                com.abdur.necromancy.grove.GroveRegistry.TAB_ITEMS.forEach(item -> output.accept(item.get()));
                                output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_BONE.get());
                                output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_WOLF_ARMOR.get());
                                output.accept(com.abdur.necromancy.wolf.ModWolf.DEMON_WOLF_EGG.get());
                            })
                            .build()
            );

    private ModCreativeTabs() {
    }
}
