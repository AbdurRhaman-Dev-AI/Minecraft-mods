package com.abdur.godtechascension.menu;

import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.registry.ModItems;
import com.abdur.godtechascension.registry.ModMenus;
import net.minecraft.core.NonNullList;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 64-slot (8x8) Backpack storage menu stored directly inside the Ascension Jetpack.
 */
public class JetpackStorageMenu extends AbstractContainerMenu {

    public static final int STORAGE_COLS = 8;
    public static final int STORAGE_ROWS = 8;
    public static final int STORAGE_SLOTS = AscensionJetpackItem.STORAGE_SLOTS; // 64

    private final Inventory playerInventory;
    private final int lockedPlayerSlot;
    private final SimpleContainer backpackContainer;

    public JetpackStorageMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, extraData.readVarInt());
    }

    public JetpackStorageMenu(int containerId, Inventory playerInventory, int lockedPlayerSlot) {
        super(ModMenus.JETPACK_STORAGE.get(), containerId);
        this.playerInventory = playerInventory;
        this.lockedPlayerSlot = lockedPlayerSlot;
        this.backpackContainer = new SimpleContainer(STORAGE_SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                saveToJetpack();
            }
        };

        loadFromJetpack();

        // 64 backpack slots (8 columns x 8 rows)
        for (int row = 0; row < STORAGE_ROWS; row++) {
            for (int col = 0; col < STORAGE_COLS; col++) {
                int idx = row * STORAGE_COLS + col;
                addSlot(new Slot(backpackContainer, idx, 16 + col * 18, 18 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return !stack.is(ModItems.ASCENSION_JETPACK.get());
                    }
                });
            }
        }

        // Player main inventory (27 slots)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int invIdx = col + row * 9 + 9;
                addSlot(new Slot(playerInventory, invIdx, 8 + col * 18, 172 + row * 18));
            }
        }

        // Player hotbar (9 slots)
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 230));
        }
    }

    public int getLockedPlayerSlot() {
        return lockedPlayerSlot;
    }

    private ItemStack resolveJetpackStack() {
        if (lockedPlayerSlot < 0 || lockedPlayerSlot >= playerInventory.getContainerSize()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = playerInventory.getItem(lockedPlayerSlot);
        return stack.is(ModItems.ASCENSION_JETPACK.get()) ? stack : ItemStack.EMPTY;
    }

    private void loadFromJetpack() {
        ItemStack jetpack = resolveJetpackStack();
        if (jetpack.isEmpty()) {
            return;
        }
        NonNullList<ItemStack> stored = AscensionJetpackItem.getStorageItems(jetpack);
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            backpackContainer.setItem(i, stored.get(i));
        }
    }

    private void saveToJetpack() {
        if (playerInventory.player != null && playerInventory.player.level().isClientSide) {
            return;
        }
        ItemStack jetpack = resolveJetpackStack();
        if (jetpack.isEmpty()) {
            return;
        }
        NonNullList<ItemStack> items = NonNullList.withSize(STORAGE_SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < STORAGE_SLOTS; i++) {
            items.set(i, backpackContainer.getItem(i));
        }
        AscensionJetpackItem.setStorageItems(jetpack, items);
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= STORAGE_SLOTS && slotId < this.slots.size()) {
            Slot clicked = this.slots.get(slotId);
            if (clicked.container == playerInventory && clicked.getContainerSlot() == lockedPlayerSlot) {
                return;
            }
        }
        if (clickType == ClickType.SWAP && button == lockedPlayerSlot) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        if (slot.container == playerInventory && slot.getContainerSlot() == lockedPlayerSlot) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < STORAGE_SLOTS) {
            if (!moveItemStackTo(stack, STORAGE_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (stack.is(ModItems.ASCENSION_JETPACK.get())
                    || !moveItemStackTo(stack, 0, STORAGE_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copy;
    }

    @Override
    public void removed(Player player) {
        saveToJetpack();
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive() && !resolveJetpackStack().isEmpty();
    }
}
