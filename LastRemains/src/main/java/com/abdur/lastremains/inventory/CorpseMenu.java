package com.abdur.lastremains.inventory;

import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Server-authoritative recovery GUI menu for both player corpses and graves.
 * Corpse slots are withdrawal-only to prevent accidentally depositing items inside a body.
 */
public final class CorpseMenu extends AbstractContainerMenu {
    public static final int IMAGE_WIDTH = 176;
    public static final int IMAGE_HEIGHT = 222;

    private final CorpseInventory container;
    private final CorpseContainerAccess access; // null on client
    private final UUID ownerUuid;
    private final String ownerName;
    private final ResolvableProfile ownerProfile;
    private final BlockPos deathPos;
    private final int decayStage;
    private final boolean isGrave;
    private final boolean canBury;
    private final long remainingProtectionSeconds;

    /** Server-side constructor. */
    public CorpseMenu(int containerId, Inventory playerInventory, CorpseContainerAccess access) {
        super(ModRegistries.CORPSE_MENU.get(), containerId);
        this.access = access;
        this.container = access.getCorpseInventory();
        CorpseData data = access.getCorpseData();
        this.ownerUuid = data.getOwnerUuid();
        this.ownerName = data.getOwnerName();
        this.ownerProfile = data.getProfile();
        this.deathPos = data.getDeathPos();
        this.decayStage = access.getDecayStage();
        this.isGrave = access.isGrave();
        this.canBury = !access.isGrave() && CorpseConfig.isBurialEnabled();
        this.remainingProtectionSeconds = data.remainingProtectionSeconds(playerInventory.player.level().getGameTime());
        addSlots(playerInventory);
    }

    /** Client-side factory constructor invoked by {@code IMenuTypeExtension}. */
    public static CorpseMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        UUID ownerUuid = buf.readUUID();
        String ownerName = buf.readUtf(64);
        CompoundTag profileTag = buf.readNbt();
        BlockPos deathPos = buf.readBlockPos();
        int decayStage = buf.readVarInt();
        boolean isGrave = buf.readBoolean();
        boolean canBury = buf.readBoolean();
        long remainingProtection = buf.readVarLong();
        ResolvableProfile profile = CorpseData.decodeProfile(profileTag, ownerUuid, ownerName);
        return new CorpseMenu(containerId, playerInventory, ownerUuid, ownerName, profile, deathPos, decayStage, isGrave, canBury, remainingProtection);
    }

    private CorpseMenu(
            int containerId,
            Inventory playerInventory,
            UUID ownerUuid,
            String ownerName,
            ResolvableProfile ownerProfile,
            BlockPos deathPos,
            int decayStage,
            boolean isGrave,
            boolean canBury,
            long remainingProtectionSeconds
    ) {
        super(ModRegistries.CORPSE_MENU.get(), containerId);
        this.access = null;
        this.container = new CorpseInventory();
        this.ownerUuid = ownerUuid;
        this.ownerName = ownerName;
        this.ownerProfile = ownerProfile;
        this.deathPos = deathPos;
        this.decayStage = decayStage;
        this.isGrave = isGrave;
        this.canBury = canBury;
        this.remainingProtectionSeconds = remainingProtectionSeconds;
        addSlots(playerInventory);
    }

    public static void writeOpenData(RegistryFriendlyByteBuf buf, CorpseContainerAccess access, long gameTime) {
        CorpseData data = access.getCorpseData();
        buf.writeUUID(data.getOwnerUuid());
        buf.writeUtf(data.getOwnerName(), 64);
        buf.writeNbt(CorpseData.encodeProfile(data.getProfile()));
        buf.writeBlockPos(data.getDeathPos());
        buf.writeVarInt(access.getDecayStage());
        buf.writeBoolean(access.isGrave());
        buf.writeBoolean(!access.isGrave() && CorpseConfig.isBurialEnabled());
        buf.writeVarLong(data.remainingProtectionSeconds(gameTime));
    }

    private void addSlots(Inventory playerInventory) {
        // Row 0 (y=40): 4 Armor (head, chest, legs, feet) + Offhand at x=80
        // Mapping from CorpseInventory: 39=head, 38=chest, 37=legs, 36=feet, 40=offhand
        addSlot(new WithdrawalSlot(container, 39, 8, 40));
        addSlot(new WithdrawalSlot(container, 38, 26, 40));
        addSlot(new WithdrawalSlot(container, 37, 44, 40));
        addSlot(new WithdrawalSlot(container, 36, 62, 40));
        addSlot(new WithdrawalSlot(container, 40, 86, 40));

        // Rows 1..3 (y=62, 80, 98): main inventory 9..35
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int idx = 9 + row * 9 + col;
                addSlot(new WithdrawalSlot(container, idx, 8 + col * 18, 62 + row * 18));
            }
        }

        // Row 4 (y=118): corpse hotbar 0..8
        for (int col = 0; col < 9; col++) {
            addSlot(new WithdrawalSlot(container, col, 8 + col * 18, 118));
        }

        // Player inventory (3 rows + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, 8 + col * 18, 140 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 198));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (access == null) {
            return true;
        }
        return access.isStillValidFor(player);
    }

    public void handleTakeAll(ServerPlayer player) {
        if (access == null || !access.isStillValidFor(player)) {
            return;
        }
        int moved = container.transferAllTo(player);
        if (moved > 0) {
            access.markContainerDirty();
            broadcastChanges();
            player.inventoryMenu.broadcastChanges();
        }
    }

    public void handleBury(ServerPlayer player) {
        if (access == null || !access.isStillValidFor(player) || !CorpseConfig.isBurialEnabled() || access.isGrave()) {
            return;
        }
        boolean buried = access.tryBury(player);
        if (buried) {
            player.closeContainer();
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        // Only allow shift-clicking FROM corpse slots (0..40) TO player slots (41..76)
        if (index >= CorpseInventory.SLOT_COUNT) {
            return ItemStack.EMPTY;
        }
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();
        if (!moveItemStackTo(source, CorpseInventory.SLOT_COUNT, slots.size(), true)) {
            return ItemStack.EMPTY;
        }
        if (source.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (access != null) {
            access.markContainerDirty();
        }
        return copy;
    }

    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public ResolvableProfile getOwnerProfile() {
        return ownerProfile != null ? ownerProfile : new ResolvableProfile(new GameProfile(ownerUuid, ownerName));
    }

    public BlockPos getDeathPos() {
        return deathPos;
    }

    public int getDecayStage() {
        return decayStage;
    }

    public boolean isGrave() {
        return isGrave;
    }

    public boolean canBury() {
        return canBury;
    }

    public long getRemainingProtectionSeconds() {
        return remainingProtectionSeconds;
    }

    private final class WithdrawalSlot extends Slot {
        private WithdrawalSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (access != null) {
                access.markContainerDirty();
            }
        }
    }
}
