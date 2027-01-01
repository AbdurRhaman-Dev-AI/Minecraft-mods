package com.abdur.lastremains.inventory;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Persistent 41-slot container backing both {@code PlayerCorpseEntity} and {@code GraveBlockEntity}.
 * Slot layout:
 * <ul>
 *   <li>0..35: Player main inventory & hotbar (0..8 hotbar, 9..35 main)</li>
 *   <li>36..39: Armor (36=feet, 37=legs, 38=chest, 39=head)</li>
 *   <li>40: Offhand</li>
 * </ul>
 */
public final class CorpseInventory extends SimpleContainer {
    public static final int MAIN_START = 0;
    public static final int MAIN_COUNT = 36;
    public static final int ARMOR_START = 36; // 36=feet, 37=legs, 38=chest, 39=head
    public static final int ARMOR_COUNT = 4;
    public static final int OFFHAND_SLOT = 40;
    public static final int SLOT_COUNT = 41;

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.FEET,
            EquipmentSlot.LEGS,
            EquipmentSlot.CHEST,
            EquipmentSlot.HEAD
    };

    public CorpseInventory() {
        super(SLOT_COUNT);
    }

    /**
     * Atomically captures recoverable items from the dying player and clears those slots
     * so vanilla death drops produce zero duplicates. Respects Curse of Vanishing.
     */
    public synchronized int captureFromPlayer(ServerPlayer player) {
        Inventory inv = player.getInventory();
        int captured = 0;

        for (int i = 0; i < MAIN_COUNT; i++) {
            ItemStack stack = inv.items.get(i);
            if (!stack.isEmpty()) {
                if (!EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    setItem(MAIN_START + i, stack.copy());
                    captured++;
                }
                inv.items.set(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < ARMOR_COUNT; i++) {
            ItemStack stack = inv.armor.get(i);
            if (!stack.isEmpty()) {
                if (!EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    setItem(ARMOR_START + i, stack.copy());
                    captured++;
                }
                inv.armor.set(i, ItemStack.EMPTY);
            }
        }
        ItemStack offhand = inv.offhand.get(0);
        if (!offhand.isEmpty()) {
            if (!EnchantmentHelper.has(offhand, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                setItem(OFFHAND_SLOT, offhand.copy());
                captured++;
            }
            inv.offhand.set(0, ItemStack.EMPTY);
        }

        // Also capture any item held on the player's GUI cursor at the moment of death
        if (player.containerMenu != null) {
            ItemStack carried = player.containerMenu.getCarried();
            if (!carried.isEmpty()) {
                if (!EnchantmentHelper.has(carried, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    ItemStack leftover = addItem(carried.copy());
                    if (leftover.isEmpty()) {
                        captured++;
                    } else {
                        // Try placing into first completely empty main slot if stacking failed
                        for (int i = MAIN_START; i < MAIN_START + MAIN_COUNT; i++) {
                            if (getItem(i).isEmpty()) {
                                setItem(i, leftover);
                                captured++;
                                break;
                            }
                        }
                    }
                }
                player.containerMenu.setCarried(ItemStack.EMPTY);
            }
        }

        if (captured > 0) {
            inv.setChanged();
            setChanged();
        }
        return captured;
    }

    /**
     * Copies all stored stacks into {@code target} and clears this container atomically
     * (used when converting a corpse into a grave).
     */
    public synchronized void moveAllTo(CorpseInventory target) {
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = getItem(i);
            if (!stack.isEmpty()) {
                target.setItem(i, stack.copy());
                setItem(i, ItemStack.EMPTY);
            }
        }
        setChanged();
        target.setChanged();
    }

    /**
     * Transfers as many items as possible into {@code player}'s inventory.
     * Auto-equips armor/offhand into empty equipment slots first; any overflow stays safely here.
     * Returns the number of slots moved or partially reduced.
     */
    public synchronized int transferAllTo(Player player) {
        Inventory inv = player.getInventory();
        int moved = 0;

        // 1. Auto-equip armor into empty slots first
        for (int i = 0; i < ARMOR_COUNT; i++) {
            int slot = ARMOR_START + i;
            ItemStack stack = getItem(slot);
            if (!stack.isEmpty() && inv.armor.get(i).isEmpty()) {
                inv.armor.set(i, stack.copy());
                setItem(slot, ItemStack.EMPTY);
                moved++;
            }
        }

        // 2. Auto-equip offhand if empty
        ItemStack offhand = getItem(OFFHAND_SLOT);
        if (!offhand.isEmpty() && inv.offhand.get(0).isEmpty()) {
            inv.offhand.set(0, offhand.copy());
            setItem(OFFHAND_SLOT, ItemStack.EMPTY);
            moved++;
        }

        // 3. Move everything else into main inventory/hotbar
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            ItemStack working = stack.copy();
            boolean anyAdded = inv.add(working);
            if (anyAdded || working.getCount() != stack.getCount()) {
                setItem(i, working.isEmpty() ? ItemStack.EMPTY : working);
                moved++;
            }
        }

        if (moved > 0) {
            inv.setChanged();
            setChanged();
        }
        return moved;
    }

    public synchronized boolean isCompletelyEmpty() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public synchronized int countNonEmptySlots() {
        int count = 0;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (!getItem(i).isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < SLOT_COUNT; i++) {
            items.set(i, getItem(i));
        }
        ContainerHelper.saveAllItems(tag, items, registries);
        return tag;
    }

    public synchronized void load(CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        for (int i = 0; i < SLOT_COUNT; i++) {
            setItem(i, items.get(i));
        }
        setChanged();
    }

    /**
     * Compact NBT tag containing the 4 equipped armor slots for client visual sync.
     */
    public synchronized CompoundTag saveEquipmentSnapshot(HolderLookup.Provider registries) {
        NonNullList<ItemStack> eq = NonNullList.withSize(ARMOR_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < ARMOR_COUNT; i++) {
            eq.set(i, getItem(ARMOR_START + i));
        }
        CompoundTag tag = new CompoundTag();
        ContainerHelper.saveAllItems(tag, eq, registries);
        return tag;
    }

    public static ItemStack[] loadEquipmentSnapshot(CompoundTag tag, HolderLookup.Provider registries) {
        NonNullList<ItemStack> eq = NonNullList.withSize(ARMOR_COUNT, ItemStack.EMPTY);
        if (tag != null && !tag.isEmpty()) {
            ContainerHelper.loadAllItems(tag, eq, registries);
        }
        ItemStack[] arr = new ItemStack[ARMOR_COUNT];
        for (int i = 0; i < ARMOR_COUNT; i++) {
            arr[i] = eq.get(i);
        }
        return arr;
    }

    public static EquipmentSlot armorSlotForIndex(int index) {
        return ARMOR_SLOTS[index];
    }
}
