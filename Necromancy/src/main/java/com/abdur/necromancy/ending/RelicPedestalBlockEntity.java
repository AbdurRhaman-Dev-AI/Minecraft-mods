package com.abdur.necromancy.ending;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Keeps the very stack that was laid down, enchantments and all, and who laid it there. */
public class RelicPedestalBlockEntity extends BlockEntity {
    private ItemStack relic = ItemStack.EMPTY;
    @Nullable
    private UUID owner;

    public RelicPedestalBlockEntity(BlockPos pos, BlockState state) {
        super(ModEnding.PEDESTAL_ENTITY.get(), pos, state);
    }

    public ItemStack relic() {
        return relic;
    }

    @Nullable
    UUID owner() {
        return owner;
    }

    void place(ItemStack stack, UUID by) {
        relic = stack;
        owner = by;
        changed();
    }

    ItemStack take() {
        ItemStack stack = relic;
        relic = ItemStack.EMPTY;
        owner = null;
        changed();
        return stack;
    }

    private void changed() {
        setChanged();
        if (level != null)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // Never an empty tag: the client would ignore it and keep showing a relic that has been taken
        tag.putBoolean("Full", !relic.isEmpty());
        if (!relic.isEmpty())
            tag.put("Relic", relic.save(registries));
        if (owner != null)
            tag.putUUID("Owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        relic = ItemStack.parseOptional(registries, tag.getCompound("Relic"));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
