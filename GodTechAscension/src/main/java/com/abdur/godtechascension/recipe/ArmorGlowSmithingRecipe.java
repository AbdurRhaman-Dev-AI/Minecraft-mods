package com.abdur.godtechascension.recipe;

import com.abdur.godtechascension.item.ArmorGlowColor;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.abdur.godtechascension.registry.ModItems;
import com.abdur.godtechascension.registry.ModRecipes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.Level;

import java.util.OptionalInt;

/**
 * Allows players to recolor any Ascension Armor piece in a Smithing Table
 * (no template required!) using Redstone, Emerald, Gold, Diamond, Amethyst,
 * Lapis, Copper, Quartz, or any Vanilla Dye.
 */
public class ArmorGlowSmithingRecipe implements SmithingRecipe {

    public static final ArmorGlowSmithingRecipe INSTANCE = new ArmorGlowSmithingRecipe();

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        if (!input.template().isEmpty() || !isBaseIngredient(input.base())) {
            return false;
        }
        OptionalInt color = ArmorGlowColor.fromIngredient(input.addition());
        return color.isPresent() && ArmorGlowColor.getRgb(input.base()) != color.getAsInt();
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input, HolderLookup.Provider registries) {
        OptionalInt color = ArmorGlowColor.fromIngredient(input.addition());
        if (color.isEmpty() || !isBaseIngredient(input.base())) {
            return ItemStack.EMPTY;
        }
        ItemStack out = input.base().copyWithCount(1);
        ArmorGlowColor.setRgb(out, color.getAsInt());
        return out;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return new ItemStack(ModItems.ASCENSION_CHESTPLATE.get());
    }

    @Override
    public boolean isTemplateIngredient(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBaseIngredient(ItemStack stack) {
        return stack.getItem() instanceof AscensionArmorItem;
    }

    @Override
    public boolean isAdditionIngredient(ItemStack stack) {
        return ArmorGlowColor.fromIngredient(stack).isPresent();
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.ARMOR_GLOW_SMITHING_SERIALIZER.get();
    }

    public static final class Serializer implements RecipeSerializer<ArmorGlowSmithingRecipe> {
        private static final MapCodec<ArmorGlowSmithingRecipe> CODEC =
                MapCodec.unit(ArmorGlowSmithingRecipe.INSTANCE);
        private static final StreamCodec<RegistryFriendlyByteBuf, ArmorGlowSmithingRecipe> STREAM_CODEC =
                StreamCodec.unit(ArmorGlowSmithingRecipe.INSTANCE);

        @Override
        public MapCodec<ArmorGlowSmithingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ArmorGlowSmithingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
