package com.abdur.godtechascension.item;

import com.abdur.godtechascension.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Map;
import java.util.OptionalInt;

/**
 * Resolves and tints the glowing plasma conduit color on Ascension Armor pieces.
 * Players can recolor any piece in a Smithing Table (no template needed) or Crafting Table
 * using Redstone, Emerald, Gold, Diamond, Amethyst, Lapis, Copper, Quartz, or any Dye.
 */
public final class ArmorGlowColor {

    public static final int DEFAULT_RGB = 0x00BFFF;

    private static final Map<Item, NamedColor> ITEM_COLORS = Map.ofEntries(
            Map.entry(Items.REDSTONE, new NamedColor(0xE80A0A, "Deep Crimson")),
            Map.entry(Items.REDSTONE_BLOCK, new NamedColor(0xC80000, "Deep Crimson")),
            Map.entry(Items.EMERALD, new NamedColor(0x00D838, "Deep Emerald")),
            Map.entry(Items.EMERALD_BLOCK, new NamedColor(0x00B828, "Deep Emerald")),
            Map.entry(Items.GOLD_INGOT, new NamedColor(0xF5A800, "Deep Gold")),
            Map.entry(Items.GOLD_NUGGET, new NamedColor(0xF5A800, "Deep Gold")),
            Map.entry(Items.DIAMOND, new NamedColor(0x00D0FF, "Deep Cyan")),
            Map.entry(Items.AMETHYST_SHARD, new NamedColor(0x8E00FF, "Deep Void Purple")),
            Map.entry(Items.LAPIS_LAZULI, new NamedColor(0x1040FF, "Deep Cobalt Blue")),
            Map.entry(Items.COPPER_INGOT, new NamedColor(0xFF5500, "Deep Plasma Orange")),
            Map.entry(Items.QUARTZ, new NamedColor(0xDCEBFF, "Arctic White")),
            Map.entry(Items.GLOWSTONE_DUST, new NamedColor(0xFFB800, "Deep Amber")),
            Map.entry(Items.NETHER_STAR, new NamedColor(0xE000B8, "Deep Magenta"))
    );

    private static final Map<DyeColor, NamedColor> DYE_COLORS = Map.ofEntries(
            Map.entry(DyeColor.WHITE, new NamedColor(0xDCEBFF, "Arctic White")),
            Map.entry(DyeColor.ORANGE, new NamedColor(0xFF5500, "Deep Plasma Orange")),
            Map.entry(DyeColor.MAGENTA, new NamedColor(0xE000B8, "Deep Magenta")),
            Map.entry(DyeColor.LIGHT_BLUE, new NamedColor(0x1888FF, "Deep Sky Blue")),
            Map.entry(DyeColor.YELLOW, new NamedColor(0xFFD000, "Deep Solar Yellow")),
            Map.entry(DyeColor.LIME, new NamedColor(0x38E800, "Deep Neon Lime")),
            Map.entry(DyeColor.PINK, new NamedColor(0xFF1478, "Deep Neon Pink")),
            Map.entry(DyeColor.GRAY, new NamedColor(0x5E6A7A, "Dark Steel")),
            Map.entry(DyeColor.LIGHT_GRAY, new NamedColor(0xA4B0C0, "Brushed Silver")),
            Map.entry(DyeColor.CYAN, new NamedColor(DEFAULT_RGB, "Deep Electric Cyan")),
            Map.entry(DyeColor.PURPLE, new NamedColor(0x8E00FF, "Deep Void Purple")),
            Map.entry(DyeColor.BLUE, new NamedColor(0x1040FF, "Deep Cobalt Blue")),
            Map.entry(DyeColor.BROWN, new NamedColor(0x9E4A0A, "Deep Bronze")),
            Map.entry(DyeColor.GREEN, new NamedColor(0x00D838, "Deep Emerald")),
            Map.entry(DyeColor.RED, new NamedColor(0xE80A0A, "Deep Crimson")),
            Map.entry(DyeColor.BLACK, new NamedColor(0x2D3542, "Obsidian Shadow"))
    );

    private record NamedColor(int rgb, String displayName) {
    }

    private ArmorGlowColor() {
    }

    public static OptionalInt fromIngredient(ItemStack stack) {
        if (stack.isEmpty()) {
            return OptionalInt.empty();
        }
        NamedColor direct = ITEM_COLORS.get(stack.getItem());
        if (direct != null) {
            return OptionalInt.of(direct.rgb());
        }
        if (stack.getItem() instanceof DyeItem dyeItem) {
            NamedColor dyeColor = DYE_COLORS.get(dyeItem.getDyeColor());
            if (dyeColor != null) {
                return OptionalInt.of(dyeColor.rgb());
            }
        }
        return OptionalInt.empty();
    }

    public static int getRgb(ItemStack armorStack) {
        Integer stored = armorStack.get(ModDataComponents.ARMOR_GLOW_COLOR.get());
        return stored != null ? (stored & 0x00FFFFFF) : DEFAULT_RGB;
    }

    public static void setRgb(ItemStack armorStack, int rgb) {
        int clean = rgb & 0x00FFFFFF;
        if (clean == DEFAULT_RGB) {
            armorStack.remove(ModDataComponents.ARMOR_GLOW_COLOR.get());
        } else {
            armorStack.set(ModDataComponents.ARMOR_GLOW_COLOR.get(), clean);
        }
    }

    public static int getItemTintArgb(ItemStack armorStack) {
        return 0xFF000000 | getRgb(armorStack);
    }

    /**
     * Pure deep saturated plasma color with zero white washout so every color stays
     * rich and vibrant while glowing fullbright.
     */
    public static int getCoreArgb(ItemStack armorStack, float pulse) {
        int rgb = getRgb(armorStack);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int alpha = Mth.clamp(Math.round(pulse * 255.0F), 0, 255);
        return FastColor.ARGB32.color(alpha, r, g, b);
    }

    /**
     * Deep saturated glow halo color used in RenderType.eyes so the armor radiates
     * rich colored light in the dark without washing out to pastel/white.
     */
    public static int getAuraArgb(ItemStack armorStack, float alphaF) {
        int rgb = getRgb(armorStack);
        int r = Math.round(((rgb >> 16) & 0xFF) * 0.85F);
        int g = Math.round(((rgb >> 8) & 0xFF) * 0.85F);
        int b = Math.round((rgb & 0xFF) * 0.85F);
        int alpha = Mth.clamp(Math.round(alphaF * 255.0F), 0, 255);
        return FastColor.ARGB32.color(alpha, r, g, b);
    }

    public static String getColorName(int rgb) {
        int clean = rgb & 0x00FFFFFF;
        for (NamedColor nc : ITEM_COLORS.values()) {
            if (nc.rgb() == clean) {
                return nc.displayName();
            }
        }
        for (NamedColor nc : DYE_COLORS.values()) {
            if (nc.rgb() == clean) {
                return nc.displayName();
            }
        }
        return String.format("#%06X", clean);
    }

    public static Component getTooltipLine(ItemStack armorStack) {
        int rgb = getRgb(armorStack);
        return Component.literal("Plasma Core: " + getColorName(rgb))
                .withStyle(Style.EMPTY.withColor(rgb));
    }
}
