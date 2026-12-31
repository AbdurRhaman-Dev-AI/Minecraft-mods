package com.abdur.necromancy.realm;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Raises large works a piece at a time, a few milliseconds of each tick, so that the server never stands still. How far
 * each one has come is saved with the world, so that a restart carries on where it stopped.
 */
public final class RealmBuildQueue {
    public static final String TOWN = "town", CASTLE = "castle";
    private static final long BUDGET_NANOS = 4_000_000L;
    private static final int MAX_FOOTING_DEPTH = 48;
    private static final java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>> ACTIVE = new java.util.HashSet<>();
    private static boolean initialized;

    /** One piece of a work: where it lies (from the middle of the work) and what it does. */
    record Step(int x, int z, Consumer<Brush> action) {
    }

    private static final class Job {
        final String kind, act;
        final int x, z, floor;
        int next;
        List<Step> steps;

        Job(String kind, String act, int x, int z, int floor, int next) {
            this.kind = kind;
            this.act = act;
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.next = next;
        }
    }

    private static final class Data extends SavedData {
        final List<Job> jobs = new ArrayList<>();

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (Tag entry : tag.getList("Jobs", Tag.TAG_COMPOUND)) {
                CompoundTag job = (CompoundTag) entry;
                data.jobs.add(new Job(job.getString("Kind"), job.getString("Act"), job.getInt("X"), job.getInt("Z"),
                        job.getInt("Floor"), job.getInt("Next")));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (Job job : jobs) {
                CompoundTag entry = new CompoundTag();
                entry.putString("Kind", job.kind);
                entry.putString("Act", job.act);
                entry.putInt("X", job.x);
                entry.putInt("Z", job.z);
                entry.putInt("Floor", job.floor);
                entry.putInt("Next", job.next);
                list.add(entry);
            }
            tag.put("Jobs", list);
            return tag;
        }
    }

    private RealmBuildQueue() {
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_build_queue");
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> {
            ACTIVE.clear();
            initialized = false;
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (initialized && ACTIVE.isEmpty())
                return;
            long end = System.nanoTime() + BUDGET_NANOS;
            if (!initialized) {
                for (ServerLevel level : event.getServer().getAllLevels()) {
                    if (!data(level).jobs.isEmpty())
                        ACTIVE.add(level.dimension());
                }
                initialized = true;
                if (ACTIVE.isEmpty())
                    return;
            }
            for (var dim : List.copyOf(ACTIVE)) {
                ServerLevel level = event.getServer().getLevel(dim);
                if (level == null) {
                    ACTIVE.remove(dim);
                    continue;
                }
                Data data = data(level);
                if (data.jobs.isEmpty()) {
                    ACTIVE.remove(dim);
                    continue;
                }
                work(level, data, end);
                if (data.jobs.isEmpty())
                    ACTIVE.remove(dim);
                if (System.nanoTime() >= end)
                    return;
            }
        });
    }

    static void add(Brush brush, String kind, String act, int floor) {
        Data data = data(brush.level());
        data.jobs.add(new Job(kind, act, brush.centerX(), brush.centerZ(), floor, 0));
        data.setDirty();
        ACTIVE.add(brush.level().dimension());
    }

    private static void work(ServerLevel level, Data data, long end) {
        Job job = data.jobs.get(0);
        if (job.steps == null)
            job.steps = job.kind.equals(TOWN) ? RealmTown.steps(level, job.act, job.x, job.z, job.floor)
                    : RealmCastle.steps(job.act, job.floor);
        Brush brush = new Brush(level, job.x, job.z);
        while (job.next < job.steps.size() && System.nanoTime() < end) {
            Step step = job.steps.get(job.next);
            // The land is made in the background first; making it under the builders is what stalls a server
            if (!Preload.ready(level, job.x + step.x(), job.z + step.z(), 1))
                return;
            step.action().accept(brush);
            job.next++;
            data.setDirty();
        }
        if (job.next >= job.steps.size()) {
            data.jobs.remove(0);
            data.setDirty();
        }
    }

    static BlockState of(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState();
    }

    static void chest(Brush brush, int x, int y, int z, net.minecraft.core.Direction facing, String table) {
        brush.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        RandomizableContainer.setBlockEntityLootTable(brush.level(), brush.level().getRandom(), brush.at(x, y, z),
                ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("necromancy", "chests/" + table)));
    }

    /** Fills downward from just under the floor until firm land (capped at MAX_FOOTING_DEPTH), so that nothing hangs in the air. */
    static void footing(Brush brush, int x, int floor, int z, BlockState stone) {
        int lowest = Math.max(brush.level().getMinBuildHeight(), floor - MAX_FOOTING_DEPTH);
        for (int y = floor - 1; y >= lowest; y--) {
            BlockState there = brush.level().getBlockState(brush.at(x, y, z));
            if (y < floor - 2 && !there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced())
                return;
            brush.set(x, y, z, stone);
        }
    }
}
