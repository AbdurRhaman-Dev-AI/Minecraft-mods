package com.abdur.godtechascension.item;

import com.abdur.godtechascension.registry.ModDataComponents;
import com.abdur.godtechascension.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Shared base class for Titanium-repairable 3D Godtech battle-axes with built-in
 * Efficiency V, Silk Touch, and Unbreaking III and 2x Diamond Axe attack speed.
 */
public abstract class GodTechAxeItem extends AxeItem {

    public static final int DEFAULT_EFFICIENCY_LEVEL = 5;
    public static final int DEFAULT_SILK_TOUCH_LEVEL = 1;
    public static final int DEFAULT_UNBREAKING_LEVEL = 3;

    protected GodTechAxeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    /**
     * Builds a fresh stack with Efficiency V, Silk Touch I, and Unbreaking III pre-applied.
     */
    public static ItemStack createDefaultEnchantedStack(Item item, HolderLookup.Provider registries) {
        ItemStack stack = new ItemStack(item);
        ensureDefaultEnchantments(stack, registries);
        return stack;
    }

    /**
     * Applies Efficiency V, Silk Touch I, and Unbreaking III once per axe instance
     * (guarded by {@link ModDataComponents#AXE_DEFAULTS_APPLIED} so Grindstone removal still works).
     */
    public static boolean ensureDefaultEnchantments(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty() || registries == null) {
            return false;
        }
        if (Boolean.TRUE.equals(stack.get(ModDataComponents.AXE_DEFAULTS_APPLIED.get()))) {
            return false;
        }
        var enchOpt = registries.lookup(Registries.ENCHANTMENT);
        if (enchOpt.isEmpty()) {
            return false;
        }
        HolderLookup<Enchantment> enchLookup = enchOpt.get();
        applyMinEnchantment(stack, enchLookup, Enchantments.EFFICIENCY, DEFAULT_EFFICIENCY_LEVEL);
        applyMinEnchantment(stack, enchLookup, Enchantments.SILK_TOUCH, DEFAULT_SILK_TOUCH_LEVEL);
        applyMinEnchantment(stack, enchLookup, Enchantments.UNBREAKING, DEFAULT_UNBREAKING_LEVEL);
        stack.set(ModDataComponents.AXE_DEFAULTS_APPLIED.get(), Boolean.TRUE);
        return true;
    }

    private static void applyMinEnchantment(
            ItemStack stack,
            HolderLookup<Enchantment> lookup,
            net.minecraft.resources.ResourceKey<Enchantment> key,
            int level
    ) {
        lookup.get(key).ifPresent((Holder.Reference<Enchantment> holder) -> {
            if (stack.getEnchantmentLevel(holder) < level) {
                stack.enchant(holder, level);
            }
        });
    }

    @Override
    public void onCraftedBy(ItemStack stack, Level level, Player player) {
        super.onCraftedBy(stack, level, player);
        if (level != null && !level.isClientSide) {
            ensureDefaultEnchantments(stack, level.registryAccess());
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
        if (level != null && !level.isClientSide && !Boolean.TRUE.equals(stack.get(ModDataComponents.AXE_DEFAULTS_APPLIED.get()))) {
            ensureDefaultEnchantments(stack, level.registryAccess());
        }
    }

    @Override
    public boolean isValidRepairItem(ItemStack toRepair, ItemStack repair) {
        return repair.is(ModItems.TITANIUM_INGOT.get())
                || repair.is(ModItems.TITANIUM_ALLOY.get())
                || super.isValidRepairItem(toRepair, repair);
    }
}
