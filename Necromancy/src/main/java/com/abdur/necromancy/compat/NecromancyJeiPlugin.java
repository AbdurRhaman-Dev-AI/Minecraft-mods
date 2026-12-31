package com.abdur.necromancy.compat;

import com.abdur.necromancy.arsenal.Ability;
import com.abdur.necromancy.arsenal.NecroAnimated;
import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.client.arsenal.ArsenalClient;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModSets;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.abdur.necromancy.registry.ModRealm;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Adds info pages to JEI. The crafting recipes show up there by themselves. Only loaded when JEI is installed. */
@JeiPlugin
public class NecromancyJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ModArsenal.id("jei_plugin");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addItemStackInfo(ModItems.BLACK_BONE.toStack(), Component.translatable("jei.necromancy.black_bone"));
        registration.addItemStackInfo(ModRealm.DRAGONS_SEAL_KEY.toStack(), Component.translatable("jei.necromancy.dragons_seal_key"));
        for (var ore : List.of(ModPrep.RAW_EMBER, ModPrep.EMBER_INGOT))
            registration.addItemStackInfo(ore.toStack(), Component.translatable("jei.necromancy.ember_ore"));
        registration.addItemStackInfo(ModPrep.FROST_CRYSTAL.toStack(), Component.translatable("jei.necromancy.frost_crystal"));
        registration.addItemStackInfo(ModPrep.EMBER_PLATE.toStack(), Component.translatable("jei.necromancy.ancient_ember_plate"));
        for (var piece : ModSets.INFERNO_ARMOR)
            registration.addItemStackInfo(piece.toStack(), Component.translatable("jei.necromancy.fire_armor"));
        registration.addItemStackInfo(PotionContents.createItemStack(Items.POTION, ModPrep.WARMTH_POTION), Component.translatable("jei.necromancy.warmth_potion"));
        registration.addItemStackInfo(PotionContents.createItemStack(Items.SPLASH_POTION, ModPrep.SUNDERING_POTION),
                Component.translatable("jei.necromancy.sundering_potion"));
        ModBosses.DROPS.forEach(drop -> registration.addItemStackInfo(drop.toStack(), Component.translatable("jei.necromancy." + drop.getId().getPath())));
        ModBosses.SPAWN_EGGS.forEach(egg -> registration.addItemStackInfo(egg.toStack(), Component.translatable("jei.necromancy.boss_spawn_egg")));
        ModArsenal.ITEMS.getEntries().forEach(entry -> {
            Item item = entry.get();
            List<Component> text = item instanceof NecroAnimated necro && necro.rollsAbilities() ? abilities(necro.theme()) : new ArrayList<>();
            for (Component line : ArsenalClient.lines(item))
                if (text.isEmpty() || !line.getString().equals(Component.translatable("tooltip.necromancy.hit").getString()))
                    text.add(Component.literal(line.getString()));
            if (!text.isEmpty())
                registration.addItemStackInfo(item.getDefaultInstance(), text.toArray(Component[]::new));
        });
    }

    private static List<Component> abilities(Theme theme) {
        List<Component> text = new ArrayList<>();
        text.add(Component.translatable("jei.necromancy.abilities"));
        for (Ability ability : Ability.pool(theme))
            text.add(Component.empty().append(ability.title()).append(": ").append(Component.translatable("ability.necromancy." + ability.name().toLowerCase(Locale.ROOT) + ".desc")));
        return text;
    }
}
