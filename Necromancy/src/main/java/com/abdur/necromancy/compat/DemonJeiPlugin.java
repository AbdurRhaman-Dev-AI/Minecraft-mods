package com.abdur.necromancy.compat;

import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModSets;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** JEI pages of Act II. */
@JeiPlugin
public class DemonJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("necromancy", "demon_jei");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (var item : ModDemon.TAB_ITEMS)
            registration.addItemStackInfo(item.toStack(), Component.translatable("jei.necromancy." + item.getId().getPath()));
        for (var piece : ModSets.ARMORS.get(2))
            registration.addItemStackInfo(piece.toStack(), Component.translatable("jei.necromancy.frost_armor"));
    }
}
