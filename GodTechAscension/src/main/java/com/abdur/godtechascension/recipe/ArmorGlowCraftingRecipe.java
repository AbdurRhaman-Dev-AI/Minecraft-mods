package com.abdur.godtechascension.recipe;

import com.abdur.godtechascension.item.ArmorGlowColor;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.abdur.godtechascension.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.OptionalInt;

/**
 * Allows players to shapelessly recolor any Ascension Armor piece in a Crafting Table
 * using Redstone, Emerald, Gold, Diamond, Amethyst, Lapis, Copper, Quartz, or any Dye.
 */
public class ArmorGlowCraftingRecipe extends CustomRecipe {

    public ArmorGlowCraftingRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack armor = ItemStack.EMPTY;
        OptionalInt color = OptionalInt.empty();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof AscensionArmorItem) {
                if (!armor.isEmpty()) {
                    return false;
                }
                armor = stack;
            } else {
                OptionalInt candidate = ArmorGlowColor.fromIngredient(stack);
                if (candidate.isEmpty() || color.isPresent()) {
                    return false;
                }
                color = candidate;
            }
        }
        return !armor.isEmpty() && color.isPresent() && ArmorGlowColor.getRgb(armor) != color.getAsInt();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack armor = ItemStack.EMPTY;
        OptionalInt color = OptionalInt.empty();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof AscensionArmorItem) {
                armor = stack;
            } else if (color.isEmpty()) {
                color = ArmorGlowColor.fromIngredient(stack);
            }
        }
        if (armor.isEmpty() || color.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack out = armor.copyWithCount(1);
        ArmorGlowColor.setRgb(out, color.getAsInt());
        return out;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ARMOR_GLOW_CRAFTING_SERIALIZER.get();
    }
}
