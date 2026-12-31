package com.abdur.necromancy.ending;

import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** The one choice of this world, kept with the overworld. */
public final class EndingData extends SavedData {
    public static final int NONE = 0, PURIFIED = 1, KEPT = 2;

    int chosen;
    /** Who made the choice: the hatchling's friend, or the Keeper of the Dimensions. */
    @Nullable
    UUID chooser;
    @Nullable
    UUID hatchling;
    /** Raised when the hatchling is called anew, so an older one left in an unloaded chunk goes away. */
    int generation;

    public static EndingData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(EndingData::new, EndingData::load),
                "necromancy_ending");
    }

    public int chosen() {
        return chosen;
    }

    private static EndingData load(CompoundTag tag, HolderLookup.Provider registries) {
        EndingData data = new EndingData();
        data.chosen = tag.getInt("Chosen");
        if (tag.hasUUID("Chooser"))
            data.chooser = tag.getUUID("Chooser");
        if (tag.hasUUID("Hatchling"))
            data.hatchling = tag.getUUID("Hatchling");
        data.generation = tag.getInt("Generation");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Chosen", chosen);
        if (chooser != null)
            tag.putUUID("Chooser", chooser);
        if (hatchling != null)
            tag.putUUID("Hatchling", hatchling);
        tag.putInt("Generation", generation);
        return tag;
    }
}
