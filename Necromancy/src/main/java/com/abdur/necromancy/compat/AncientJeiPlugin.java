package com.abdur.necromancy.compat;

import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModArsenal;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/** JEI info pages of the temple realm. Only loaded when JEI is installed. */
@JeiPlugin
public class AncientJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ModArsenal.id("jei_ancient");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (var rune : List.of(ModAncient.VERDANT_RUNE, ModAncient.SUN_RUNE, ModAncient.DUSK_RUNE))
            registration.addItemStackInfo(rune.toStack(), Component.translatable("jei.necromancy." + rune.getId().getPath()));
        registration.addItemStackInfo(ModAncient.CHARM.toStack(), Component.translatable("jei.necromancy.heartward_charm"));
        registration.addItemStackInfo(ModAncient.AMBER.toStack(), Component.translatable("jei.necromancy.ancient_amber"));
        registration.addItemStackInfo(ModAncient.HEART_OF_NATURE.toStack(), Component.translatable("jei.necromancy.heart_of_nature"));
        registration.addItemStackInfo(PotionContents.createItemStack(Items.SPLASH_POTION, ModAncient.ROOTBANE_POTION),
                Component.translatable("jei.necromancy.rootbane_potion"));
    }
}
