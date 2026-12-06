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

    public static final int DEFAULT_RGB = 0x38D4FF;

    private static final Map<Item, NamedColor> ITEM_COLORS = Map.ofEntries(
            Map.entry(Items.REDSTONE, new NamedColor(0xFF3636, "Crimson Red")),
            Map.entry(Items.REDSTONE_BLOCK, new NamedColor(0xFF2222, "Crimson Red")),
            Map.entry(Items.EMERALD, new NamedColor(0x24FF6A, "Emerald Green")),
            Map.entry(Items.EMERALD_BLOCK, new NamedColor(0x18FF5E, "Emerald Green")),
            Map.entry(Items.GOLD_INGOT, new NamedColor(0xFFD22A, "Solar Gold")),
            Map.entry(Items.GOLD_NUGGET, new NamedColor(0xFFD22A, "Solar Gold")),
            Map.entry(Items.DIAMOND, new NamedColor(0x38F2FF, "Diamond Cyan")),
            Map.entry(Items.AMETHYST_SHARD, new NamedColor(0xC248FF, "Void Purple")),
            Map.entry(Items.LAPIS_LAZULI, new NamedColor(0x3668FF, "Cobalt Blue")),
            Map.entry(Items.COPPER_INGOT, new NamedColor(0xFF7B24, "Plasma Orange")),
            Map.entry(Items.QUARTZ, new NamedColor(0xF2F9FF, "Arctic White")),
            Map.entry(Items.GLOWSTONE_DUST, new NamedColor(0xFFE95C, "Radiant Amber")),
            Map.entry(Items.NETHER_STAR, new NamedColor(0xFF66EE, "Astral Magenta"))
    );

    private static final Map<DyeColor, NamedColor> DYE_COLORS = Map.ofEntries(
            Map.entry(DyeColor.WHITE, new NamedColor(0xF2F9FF, "Arctic White")),
            Map.entry(DyeColor.ORANGE, new NamedColor(0xFF7B24, "Plasma Orange")),
            Map.entry(DyeColor.MAGENTA, new NamedColor(0xFF4CE0, "Neon Magenta")),
            Map.entry(DyeColor.LIGHT_BLUE, new NamedColor(0x52C8FF, "Sky Plasma")),
            Map.entry(DyeColor.YELLOW, new NamedColor(0xFFE636, "Solar Yellow")),
            Map.entry(DyeColor.LIME, new NamedColor(0x6BFF30, "Neon Lime")),
            Map.entry(DyeColor.PINK, new NamedColor(0xFF6BB5, "Plasma Pink")),
            Map.entry(DyeColor.GRAY, new NamedColor(0x8894A4, "Titanium Silver")),
            Map.entry(DyeColor.LIGHT_GRAY, new NamedColor(0xC4CED8, "Brushed Silver")),
            Map.entry(DyeColor.CYAN, new NamedColor(DEFAULT_RGB, "Electric Cyan")),
            Map.entry(DyeColor.PURPLE, new NamedColor(0xB442FF, "Void Purple")),
            Map.entry(DyeColor.BLUE, new NamedColor(0x3464FF, "Cobalt Blue")),
            Map.entry(DyeColor.BROWN, new NamedColor(0xC47434, "Bronze Amber")),
            Map.entry(DyeColor.GREEN, new NamedColor(0x22FF66, "Emerald Green")),
            Map.entry(DyeColor.RED, new NamedColor(0xFF3636, "Crimson Red")),
            Map.entry(DyeColor.BLACK, new NamedColor(0x465264, "Obsidian Shadow"))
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
     * Slightly brightens the core plasma color toward white (24%) so conduit lines
     * look hot and luminous, matching the intensity of the original electric cyan.
     */
    public static int getCoreArgb(ItemStack armorStack, float pulse) {
        int rgb = getRgb(armorStack);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int cr = Mth.clamp(Math.round(r + (255 - r) * 0.24F), 0, 255);
        int cg = Mth.clamp(Math.round(g + (255 - g) * 0.24F), 0, 255);
        int cb = Mth.clamp(Math.round(b + (255 - b) * 0.24F), 0, 255);
        int alpha = Mth.clamp(Math.round(pulse * 255.0F), 0, 255);
        return FastColor.ARGB32.color(alpha, cr, cg, cb);
    }

    /**
     * Full saturated glow halo color used in RenderType.eyes so the armor radiates
     * colored light in the dark matching the chosen color.
     */
    public static int getAuraArgb(ItemStack armorStack, float alphaF) {
        int rgb = getRgb(armorStack);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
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
