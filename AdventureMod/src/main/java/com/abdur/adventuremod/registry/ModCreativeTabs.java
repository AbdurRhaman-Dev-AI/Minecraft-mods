package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the Adventure Mod creative tab.
 */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AdventureMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ADVENTURE_TAB =
            CREATIVE_MODE_TABS.register("adventure_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.adventuremod"))
                    .icon(() -> new ItemStack(ModItems.ABYSSAL_SPEAR.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.ABYSSAL_SPEAR.get());
                        output.accept(ModItems.ABYSSAL_SCALE.get());
                        output.accept(ModItems.ABYSSAL_CORE.get());
                        output.accept(ModItems.ABYSSAL_STONE.get());
                        output.accept(ModItems.ABYSSAL_VENT_CRYSTAL.get());
                        output.accept(ModItems.EXPLORER_LANTERN.get());
                        output.accept(ModItems.CLIMBING_ROPE.get());
                        output.accept(ModItems.ADVENTURE_CRATE.get());
                        output.accept(ModItems.ABYSSAL_STALKER_SPAWN_EGG.get());
                        output.accept(ModItems.TRENCH_BRUTE_SPAWN_EGG.get());
                        output.accept(ModItems.SKY_FALCON_SPAWN_EGG.get());
                        output.accept(ModItems.FOREST_STAG_SPAWN_EGG.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}
