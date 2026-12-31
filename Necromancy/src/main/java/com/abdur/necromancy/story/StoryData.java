package com.abdur.necromancy.story;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** How far this world's story has come, kept with the overworld. */
final class StoryData extends SavedData {
    /** The highest corruption stage reached: 0 while the dragon lives, then 1 to 4. */
    int stage;
    /** True once the Void Leviathan has fallen and the Overworld is quiet again. */
    boolean restored;
    /** The middle of the Grand Archive (only x and z matter); null until the dragon has fallen. */
    @Nullable
    BlockPos vault;
    boolean built;
    /** True once the hall has its relic pedestals and nest. */
    boolean relics;

    static StoryData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(StoryData::new, StoryData::load),
                "necromancy_story");
    }

    private static StoryData load(CompoundTag tag, HolderLookup.Provider registries) {
        StoryData data = new StoryData();
        data.stage = tag.getInt("Stage");
        data.restored = tag.getBoolean("Restored");
        if (tag.contains("Vault"))
            data.vault = BlockPos.of(tag.getLong("Vault"));
        data.built = tag.getBoolean("Built");
        data.relics = tag.getBoolean("Relics");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Stage", stage);
        tag.putBoolean("Restored", restored);
        if (vault != null)
            tag.putLong("Vault", vault.asLong());
        tag.putBoolean("Built", built);
        tag.putBoolean("Relics", relics);
        return tag;
    }
}
