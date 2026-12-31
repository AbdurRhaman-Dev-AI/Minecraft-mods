package com.abdur.necromancy.realm;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Any number of further villages and points of interest for a realm. An act registers its places once; where each one
 * lies follows from the world seed, and it is built only when somebody first comes near, so a realm full of places
 * costs nothing until it is explored.
 *
 * <p>For another act: {@code Outposts.register(act, new Outposts.Site("name", distance, turns, builder))}.
 */
public final class Outposts {
    /** How near (on the map) a player has to come before a place is built. */
    public static final int BUILD_RANGE = 208;

    /**
     * One place.
     *
     * @param distance from the middle of the realm, in blocks
     * @param turn     direction, in turns of the circle from the realm's own first direction
     * @param builder  builds around the brush centre at the given floor height
     */
    public record Site(String id, int distance, double turn, BiConsumer<Brush, Integer> builder) {
    }

    private static final Map<String, List<Site>> SITES = new HashMap<>();
    private static final Map<String, BlockPos> WHERE_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean listening;

    private Outposts() {
    }

    public static void register(String act, Site... sites) {
        SITES.computeIfAbsent(act, k -> new ArrayList<>()).addAll(List.of(sites));
        WHERE_CACHE.clear();
        if (listening)
            return;
        listening = true;
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent event) -> WHERE_CACHE.clear());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 40 == 7
                    && player.level() instanceof ServerLevel level) {
                Act here = Act.in(level.dimension());
                if (here != null)
                    near(level, here, player.blockPosition());
            }
        });
    }

    public static List<Site> of(String act) {
        return SITES.getOrDefault(act, List.of());
    }

    /** Where a place lies; the height is only known once it is built. */
    @Nullable
    public static BlockPos where(ServerLevel level, Act act, String id) {
        String key = level.getSeed() + "|" + act.id() + "|" + id;
        BlockPos cached = WHERE_CACHE.get(key);
        if (cached != null)
            return cached;
        for (Site site : of(act.id()))
            if (site.id().equals(id)) {
                double heading = new java.util.Random(level.getSeed() ^ (act.id() + "outposts").hashCode()).nextDouble() + site.turn();
                double a = heading * Math.PI * 2;
                if (id.startsWith("village_") && RealmCastle.has(act.id()))
                    a = clearOfCastle(level, act, site.distance(), a);
                BlockPos pos = new BlockPos((int) (Math.cos(a) * site.distance()), level.getSeaLevel(), (int) (Math.sin(a) * site.distance()));
                WHERE_CACHE.put(key, pos);
                return pos;
            }
        return null;
    }

    /** Turns a village aside, along its own circle, when it would otherwise stand against the boss's castle. */
    private static double clearOfCastle(ServerLevel level, Act act, int distance, double angle) {
        // The direction RealmSites puts the court in
        double court = new java.util.Random(level.getSeed() ^ act.id().hashCode()).nextDouble() * Math.PI * 2;
        double far = RealmSites.ARENA_DISTANCE, room = 230;
        double cos = (distance * (double) distance + far * far - room * room) / (2 * distance * far);
        double least = Math.acos(Math.max(-1, Math.min(1, cos)));
        double off = Math.IEEEremainder(angle - court, Math.PI * 2);
        return Math.abs(off) >= least ? angle : court + Math.copySign(least, off);
    }

    /** Builds, one at a time, whatever a traveller at this spot has come near to. */
    public static void near(ServerLevel level, Act act, BlockPos here) {
        Data data = data(level, act);
        for (Site site : of(act.id())) {
            if (data.built.contains(site.id()))
                continue;
            BlockPos at = where(level, act, site.id());
            double x = at.getX() - here.getX(), z = at.getZ() - here.getZ();
            if (x * x + z * z > (double) BUILD_RANGE * BUILD_RANGE)
                continue;
            // Wait for the land to be made in the background; the next look, two seconds on, tries again
            if (!Preload.ready(level, at.getX(), at.getZ(), site.id().startsWith("village_") ? 4 : 3))
                return;
            data.built.putBoolean(site.id(), true);
            data.setDirty();
            build(new Brush(level, at.getX(), at.getZ()), site);
            return;
        }
    }

    /** Builds one place around a brush, on a floor that suits the land there. Returns the floor height. */
    public static int build(Brush brush, Site site) {
        int[] heights = new int[25];
        int n = 0;
        for (int x = -16; x <= 16; x += 8)
            for (int z = -16; z <= 16; z += 8)
                heights[n++] = brush.surface(x, z) - 1;
        java.util.Arrays.sort(heights);
        int floor = Math.min(Math.max(brush.level().getSeaLevel(), heights[12]), brush.level().getMaxBuildHeight() - 40);
        site.builder().accept(brush, floor);
        return floor;
    }

    private static final class Data extends SavedData {
        CompoundTag built = new CompoundTag();

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            data.built = tag.getCompound("Built");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.put("Built", built);
            return tag;
        }
    }

    private static Data data(ServerLevel level, Act act) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_outposts_" + act.id());
    }
}
