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
                            })
                            .build()
            );

    private ModCreativeTabs() {
    }
}
