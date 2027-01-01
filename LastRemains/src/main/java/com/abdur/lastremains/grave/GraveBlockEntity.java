package com.abdur.lastremains.grave;

import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.inventory.CorpseContainerAccess;
import com.abdur.lastremains.inventory.CorpseInventory;
import com.abdur.lastremains.inventory.CorpseMenu;
import com.abdur.lastremains.registry.ModRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Persistent BlockEntity holding a buried or expired player's metadata and remaining loot.
 */
public final class GraveBlockEntity extends BlockEntity implements CorpseContainerAccess, MenuProvider {
    private CorpseData data = CorpseData.createDefault();
    private final CorpseInventory inventory = new CorpseInventory();
    private int clientItemCount = 0;

    public GraveBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistries.GRAVE_BLOCK_ENTITY.get(), pos, state);
    }

    public void initializeFrom(CorpseData sourceData, CorpseInventory sourceInventory) {
        this.data = CorpseData.copyOf(sourceData);
        sourceInventory.moveAllTo(this.inventory);
        markContainerDirty();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        data.save(tag, registries);
        tag.put("Inventory", inventory.save(new CompoundTag(), registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.data = CorpseData.load(tag, registries);
        if (tag.contains("Inventory", Tag.TAG_COMPOUND)) {
            this.inventory.load(tag.getCompound("Inventory"), registries);
        }
        if (tag.contains("ItemCount", Tag.TAG_INT)) {
            this.clientItemCount = tag.getInt("ItemCount");
        }
    }

    public boolean hasStoredItems() {
        if (level != null && level.isClientSide) {
            return clientItemCount > 0;
        }
        return !inventory.isCompletelyEmpty();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        data.save(tag, registries);
        tag.putInt("ItemCount", inventory.countNonEmptySlots());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CorpseInventory getCorpseInventory() {
        return inventory;
    }

    @Override
    public CorpseData getCorpseData() {
        return data;
    }

    @Override
    public int getDecayStage() {
        return CorpseData.STAGE_SKELETON;
    }

    @Override
    public boolean isGrave() {
        return true;
    }

    @Override
    public boolean isStillValidFor(Player player) {
        if (level == null || level.getBlockEntity(worldPosition) != this) {
            return false;
        }
        return player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64.0D
                && data.canAccess(player, level.getGameTime());
    }

    @Override
    public boolean tryBury(ServerPlayer actor) {
        return false;
    }

    @Override
    public void markContainerDirty() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.lastremains.grave.named", data.getOwnerName());
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CorpseMenu(containerId, playerInventory, this);
    }
}
