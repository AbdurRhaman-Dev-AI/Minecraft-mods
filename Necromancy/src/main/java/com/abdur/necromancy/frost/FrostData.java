package com.abdur.necromancy.frost;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** What has happened in the frost story of this world. Kept with the overworld, as a companion travels between realms. */
final class FrostData extends SavedData {
    /** One player's companion. {@code gen} rises each time she is called back, so that an old body cannot return too. */
    static final class Friend {
        UUID luma;
        int gen;

        Friend(UUID luma, int gen) {
            this.luma = luma;
            this.gen = gen;
        }
    }

    /** Where the built places are (floor level), which one-off events are over, and each player's companion. */
    private CompoundTag places = new CompoundTag(), done = new CompoundTag();
    final Map<UUID, Friend> friends = new HashMap<>();

    static FrostData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(FrostData::new, FrostData::load),
                "necromancy_frost_story");
    }

    @Nullable
    BlockPos place(String id) {
        return places.contains(id) ? BlockPos.of(places.getLong(id)) : null;
    }

    void place(String id, BlockPos at) {
        places.putLong(id, at.asLong());
        setDirty();
    }

    boolean done(String id) {
        return done.getBoolean(id);
    }

    void done(String id, boolean value) {
        done.putBoolean(id, value);
        setDirty();
    }

    int number(String id) {
        return done.getInt(id);
    }

    void number(String id, int value) {
        done.putInt(id, value);
        setDirty();
    }

    private static FrostData load(CompoundTag tag, HolderLookup.Provider registries) {
        FrostData data = new FrostData();
        data.places = tag.getCompound("Places");
        data.done = tag.getCompound("Done");
        for (Tag each : tag.getList("Friends", Tag.TAG_COMPOUND)) {
            CompoundTag friend = (CompoundTag) each;
            data.friends.put(friend.getUUID("Player"), new Friend(friend.getUUID("Luma"), friend.getInt("Gen")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Places", places);
        tag.put("Done", done);
        ListTag list = new ListTag();
        friends.forEach((player, friend) -> {
            CompoundTag each = new CompoundTag();
            each.putUUID("Player", player);
            each.putUUID("Luma", friend.luma);
            each.putInt("Gen", friend.gen);
            list.add(each);
        });
        tag.put("Friends", list);
        return tag;
    }
}
