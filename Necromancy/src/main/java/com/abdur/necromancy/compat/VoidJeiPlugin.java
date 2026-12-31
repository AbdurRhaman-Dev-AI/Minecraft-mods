package com.abdur.necromancy.compat;

import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModVoid;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

/** JEI info pages of the void realm. Only loaded when JEI is installed. */
@JeiPlugin
public class VoidJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ModArsenal.id("jei_void");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        for (var item : List.of(ModVoid.VOID_CRYSTAL, ModVoid.SEAL_SHARD, ModVoid.ANCHOR_SEAL, ModVoid.GOLDEN_CHARM, ModVoid.RED_SCALE,
                ModVoid.GOLDEN_SCALE, ModVoid.BLOOD_ESSENCE, ModVoid.GOLDEN_ESSENCE, ModVoid.VOID_CORE))
            registration.addItemStackInfo(item.toStack(), Component.translatable("jei.necromancy." + item.getId().getPath()));
        registration.addItemStackInfo(PotionContents.createItemStack(Items.SPLASH_POTION, ModVoid.STILLNESS_POTION),
                Component.translatable("jei.necromancy.stillness_potion"));
    }
}
