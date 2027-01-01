package com.abdur.lastremains.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persists recent player death coordinates and dimensions in overworld SavedData.
 */
public final class DeathHistorySavedData extends SavedData {
    private static final String DATA_NAME = "lastremains_death_history";
    private static final int MAX_ENTRIES_PER_PLAYER = 20;

    public record Entry(UUID corpseId, BlockPos pos, ResourceLocation dimension, long epochMillis) {
    }

    private final Map<UUID, List<Entry>> history = new HashMap<>();

    public static DeathHistorySavedData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new Factory<>(DeathHistorySavedData::new, DeathHistorySavedData::load, null),
                DATA_NAME
        );
    }

    public void record(UUID playerUuid, CorpseData data) {
        List<Entry> list = history.computeIfAbsent(playerUuid, k -> new ArrayList<>());
        list.add(0, new Entry(data.getCorpseId(), data.getDeathPos(), data.getDimensionId(), data.getDeathEpochMillis()));
        while (list.size() > MAX_ENTRIES_PER_PLAYER) {
            list.remove(list.size() - 1);
        }
        setDirty();
    }

    public List<Entry> getEntries(UUID playerUuid) {
        List<Entry> list = history.get(playerUuid);
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag playersTag = new ListTag();
        for (Map.Entry<UUID, List<Entry>> e : history.entrySet()) {
            CompoundTag pTag = new CompoundTag();
            pTag.putUUID("Player", e.getKey());
            ListTag entriesTag = new ListTag();
            for (Entry entry : e.getValue()) {
                CompoundTag et = new CompoundTag();
                et.putUUID("CorpseId", entry.corpseId());
                et.putInt("X", entry.pos().getX());
                et.putInt("Y", entry.pos().getY());
                et.putInt("Z", entry.pos().getZ());
                et.putString("Dimension", entry.dimension().toString());
                et.putLong("Epoch", entry.epochMillis());
                entriesTag.add(et);
            }
            pTag.put("Entries", entriesTag);
            playersTag.add(pTag);
        }
        tag.put("Players", playersTag);
        return tag;
    }

    public static DeathHistorySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DeathHistorySavedData data = new DeathHistorySavedData();
        ListTag playersTag = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int i = 0; i < playersTag.size(); i++) {
            CompoundTag pTag = playersTag.getCompound(i);
            if (!pTag.hasUUID("Player")) {
                continue;
            }
            UUID playerUuid = pTag.getUUID("Player");
            ListTag entriesTag = pTag.getList("Entries", Tag.TAG_COMPOUND);
            List<Entry> list = new ArrayList<>();
            for (int j = 0; j < entriesTag.size(); j++) {
                CompoundTag et = entriesTag.getCompound(j);
                UUID corpseId = et.hasUUID("CorpseId") ? et.getUUID("CorpseId") : UUID.randomUUID();
                BlockPos pos = new BlockPos(et.getInt("X"), et.getInt("Y"), et.getInt("Z"));
                ResourceLocation dim = ResourceLocation.tryParse(et.getString("Dimension"));
                if (dim == null) {
                    dim = ResourceLocation.withDefaultNamespace("overworld");
                }
                list.add(new Entry(corpseId, pos, dim, et.getLong("Epoch")));
            }
            data.history.put(playerUuid, list);
        }
        return data;
    }
}
