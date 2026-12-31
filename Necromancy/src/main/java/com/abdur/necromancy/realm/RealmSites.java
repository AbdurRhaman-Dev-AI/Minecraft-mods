package com.abdur.necromancy.realm;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Where things are in a realm. Travellers arrive at a small landing near the middle of the world; the boss's arena lies
 * far away in a direction that differs from world to world, and a village waits partly along the way. All of it is
 * built once, the first time someone comes.
 */
public final class RealmSites {
    public static final int ARENA_DISTANCE = 640, VILLAGE_DISTANCE = 230, CRYPT_DISTANCE = 330;
    private static final String NAME = "necromancy_sites";

    private RealmSites() {
    }

    /** What an act builds in place of the frost realm's crypt and crystal seam. */
    public interface Special {
        BlockPos crypt(Brush brush, Act act);

        BlockPos deposit(Brush brush);
    }

    private static final java.util.Map<String, Special> SPECIAL = new java.util.HashMap<>();

    public static void special(String act, Special places) {
        SPECIAL.put(act, places);
    }

    private static final class Data extends SavedData {
        @Nullable
        BlockPos arrival, arena, village, crypt, deposit;

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            // A save from before something was added is laid out again, rather than left half known
            if (tag.contains("Arrival") && tag.contains("Crypt") && tag.contains("Deposit")) {
                data.arrival = BlockPos.of(tag.getLong("Arrival"));
                data.arena = BlockPos.of(tag.getLong("Arena"));
                data.village = BlockPos.of(tag.getLong("Village"));
                data.crypt = BlockPos.of(tag.getLong("Crypt"));
                data.deposit = BlockPos.of(tag.getLong("Deposit"));
            }
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (arrival != null) {
                tag.putLong("Arrival", arrival.asLong());
                tag.putLong("Arena", arena.asLong());
                tag.putLong("Village", village.asLong());
                tag.putLong("Crypt", crypt.asLong());
                tag.putLong("Deposit", deposit.asLong());
            }
            return tag;
        }
    }

    private static Data data(ServerLevel level, Act act) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), NAME + "_" + act.id());
    }

    /** Builds the act's places if they are not there yet and returns where travellers arrive. */
    public static Vec3 ensure(ServerLevel level, Act act) {
        Data data = data(level, act);
        while (data.arrival == null)
            step(level, act, data);
        PENDING.remove(new Job(level, act));
        return Vec3.atBottomCenterOf(data.arrival);
    }

    /** Realms being got ready, and for how many ticks each has been waiting. */
    private static final Map<Job, Integer> PENDING = new HashMap<>();
    /** After this long the places are built whether the land has arrived or not. */
    private static final int PATIENCE = 600;

    private record Job(ServerLevel level, Act act) {
    }

    /**
     * True when the realm can be entered. Otherwise it is got ready over the next ticks, so that nobody's game
     * freezes: the land is made in the background first, then one place is built at a time.
     */
    public static boolean ready(ServerLevel level, Act act) {
        if (data(level, act).arrival != null)
            return true;
        PENDING.putIfAbsent(new Job(level, act), 0);
        return false;
    }

    public static void register() {
        RealmBuildQueue.register();
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            for (var waiting : List.copyOf(PENDING.entrySet())) {
                Job job = waiting.getKey();
                int ticks = waiting.getValue() + 1;
                waiting.setValue(ticks);
                if (ticks % 5 != 0)
                    continue;
                // Asked for every time, which also keeps the land held until it has been built on
                if (!loaded(job.level(), job.act()) && ticks < PATIENCE)
                    continue;
                Data data = data(job.level(), job.act());
                if (data.arrival == null)
                    step(job.level(), job.act(), data);
                if (data.arrival != null)
                    PENDING.remove(job);
            }
        });
        // However someone gets into a realm, its places are got ready and they are told where the village is
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && Act.in(event.getTo()) != null)
                UNTOLD.add(player.getUUID());
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0
                    || !UNTOLD.contains(player.getUUID()) || !(player.level() instanceof ServerLevel level))
                return;
            Act act = Act.in(level.dimension());
            if (act == null) {
                UNTOLD.remove(player.getUUID());
            } else if (ready(level, act)) {
                UNTOLD.remove(player.getUUID());
                tell(player, "compass.necromancy.village", village(level, act), player);
                tell(player, "compass.necromancy.arena", arena(level, act), player);
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            PENDING.clear();
            UNTOLD.clear();
        });
    }

    /** Players who have just come into a realm and have not yet heard the way. */
    private static final Set<UUID> UNTOLD = new HashSet<>();

    /** One line of chat with the way and the exact spot, so it can still be read later. */
    private static void tell(ServerPlayer player, String key, BlockPos to, Player from) {
        player.sendSystemMessage(Component.translatable(key, way(from, to))
                .append(" (x " + to.getX() + ", z " + to.getZ() + ")"));
    }

    private static double heading(ServerLevel level, Act act) {
        return new java.util.Random(level.getSeed() ^ act.id().hashCode()).nextDouble() * Math.PI * 2;
    }

    private static Brush site(ServerLevel level, double heading, int distance) {
        return new Brush(level, (int) (Math.cos(heading) * distance), (int) (Math.sin(heading) * distance));
    }

    /** Whether the land under the NEXT unbuilt place of the realm is ready (avoids loading all 5 sites / ~429 chunks at once). */
    private static boolean loaded(ServerLevel level, Act act) {
        Data data = data(level, act);
        double heading = heading(level, act);
        double[] next;
        if (data.arena == null)
            next = new double[] {0, ARENA_DISTANCE, 5};
        else if (data.village == null)
            next = new double[] {.5, VILLAGE_DISTANCE, 3};
        else if (data.crypt == null)
            next = new double[] {-.8, CRYPT_DISTANCE, 3};
        else if (data.deposit == null)
            next = new double[] {1.7, CRYPT_DISTANCE, 2};
        else
            next = new double[] {0, 0, 2};
        Brush brush = site(level, heading + next[0], (int) next[1]);
        return Preload.ready(level, brush.centerX(), brush.centerZ(), (int) next[2]);
    }

    /** Builds the next place that is still missing. The landing comes last and marks the realm as done. */
    private static void step(ServerLevel level, Act act, Data data) {
        double heading = heading(level, act);
        Special own = SPECIAL.get(act.id());
        if (data.arena == null) {
            Brush far = site(level, heading, ARENA_DISTANCE);
            int floor = act.arena().floor(far);
            act.arena().build(far, floor);
            // The castle round the court follows over the next ticks
            if (RealmCastle.has(act.id()))
                RealmCastle.queue(far, act.id(), floor);
            data.arena = far.at(0, floor, 0);
        } else if (data.village == null) {
            Brush square = site(level, heading + .5, VILLAGE_DISTANCE);
            data.village = Village.build(square, act.village().get());
            if (RealmTown.has(act.id()))
                RealmTown.queue(square, act.id(), data.village.getY() - 1);
        } else if (data.crypt == null) {
            Brush under = site(level, heading - .8, CRYPT_DISTANCE);
            data.crypt = own == null ? act.arena().trial(under, act) : own.crypt(under, act);
        } else if (data.deposit == null) {
            Brush seam = site(level, heading + 1.7, CRYPT_DISTANCE);
            data.deposit = own == null ? act.arena().seam(seam) : own.deposit(seam);
        } else {
            // Where one level hosts several acts (the test server), their landings must not share a spot
            int aside = level.dimension() == act.dimension() || act == Act.FROST ? 0
                    : 24 * Math.max(1, java.util.List.copyOf(Act.all()).indexOf(act));
            data.arrival = landing(new Brush(level, aside, 0), act);
            data.setDirty();
        }
    }

    /** A round stone landing with the portal home; returns where to stand. */
    private static BlockPos landing(Brush brush, Act act) {
        int floor = Math.max(brush.level().getSeaLevel(), brush.surface(0, 0) - 1);
        Village.Plan style = act.village().get();
        brush.clear(-6, 6, floor + 1, floor + 8, -6, 6);
        for (int x = -6; x <= 6; x++)
            for (int z = -6; z <= 6; z++)
                if (x * x + z * z <= 40) {
                    brush.set(x, floor, z, x * x + z * z > 27 ? style.path() : style.floor());
                    for (int down = 1; down <= 3; down++)
                        brush.set(x, floor - down, z, style.foundation());
                }
        for (int[] post : new int[][] {{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            brush.fill(post[0], post[0], floor + 1, floor + 2, post[1], post[1], style.fence());
            brush.set(post[0], floor + 3, post[1], style.lamp());
        }
        // The portal home, in a frame of the act's own blocks
        BlockState below = frameBlock(act, 0), side = frameBlock(act, 1), above = frameBlock(act, 2);
        for (int x = -1; x <= 0; x++) {
            brush.set(x, floor, 3, below);
            brush.set(x, floor + 4, 3, above);
        }
        for (int up = 1; up <= 3; up++) {
            brush.set(-2, floor + up, 3, side);
            brush.set(1, floor + up, 3, side);
        }
        RealmPortalBlock.fill(brush.level(), act.portal().get(), brush.at(-1, floor + 1, 3), Direction.Axis.X);
        return brush.at(0, floor + 1, -1);
    }

    /** The first ordinary block that the act's frame accepts at the bottom (0), side (1) or top (2). */
    private static BlockState frameBlock(Act act, int part) {
        var test = part == 0 ? act.bottom() : part == 1 ? act.side() : act.top();
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
            if (test.test(block.defaultBlockState()))
                return block.defaultBlockState();
        return Blocks.STONE.defaultBlockState();
    }

    /** The throne, or null while the realm has not been built. */
    @Nullable
    public static BlockPos throne(ServerLevel level, Act act) {
        Data data = data(level, act);
        return data.arena == null ? null : data.arena.offset(act.throne());
    }

    @Nullable
    public static BlockPos arena(ServerLevel level, Act act) {
        return data(level, act).arena;
    }

    @Nullable
    public static BlockPos village(ServerLevel level, Act act) {
        return data(level, act).village;
    }

    /** The seal of the crypt, under the ground. */
    @Nullable
    public static BlockPos crypt(ServerLevel level, Act act) {
        return data(level, act).crypt;
    }

    /** A rich seam of the realm's crystal. */
    @Nullable
    public static BlockPos deposit(ServerLevel level, Act act) {
        return data(level, act).deposit;
    }

    /** True close to the village or the landing, where nothing hostile should appear by itself. */
    public static boolean safeGround(ServerLevel level, BlockPos pos) {
        Act act = Act.in(level.dimension());
        if (act == null)
            return false;
        Data data = data(level, act);
        // The villages with an outer ring are wider
        int reach = RealmTown.has(act.id()) ? 66 : 48;
        if (data.arrival != null && (flat(pos, data.village) < reach * reach || flat(pos, data.arrival) < 24 * 24))
            return true;
        for (Outposts.Site site : Outposts.of(act.id()))
            if (site.id().startsWith("village_") && flat(pos, Outposts.where(level, act, site.id())) < (reach - 8) * (reach - 8))
                return true;
        return com.abdur.necromancy.temple.TempleStory.inGarden(level, pos);
    }

    private static double flat(BlockPos a, BlockPos b) {
        double x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
        return x * x + z * z;
    }

    /** "north-east, 412 blocks" from a player to a place. */
    public static Component way(Player player, BlockPos to) {
        double x = to.getX() + .5 - player.getX(), z = to.getZ() + .5 - player.getZ();
        String[] names = {"south", "south_west", "west", "north_west", "north", "north_east", "east", "south_east"};
        int eighth = Math.floorMod(Math.round((float) (Mth.atan2(-x, z) / (Math.PI / 4))), 8);
        return Component.translatable("compass.necromancy.way", Component.translatable("compass.necromancy." + names[eighth]),
                (int) Math.sqrt(x * x + z * z));
    }

    /** Tells the way to the arena or the village, with a short trail of light towards it. */
    public static void point(ServerLevel level, Act act, Player player, boolean toVillage) {
        ensure(level, act);
        BlockPos to = toVillage ? village(level, act) : arena(level, act);
        if (toVillage) {
            // The nearest village, leaving out the one the player is already standing in
            double best = flat(player.blockPosition(), to) < 40 * 40 ? Double.MAX_VALUE : flat(player.blockPosition(), to);
            for (Outposts.Site site : Outposts.of(act.id())) {
                BlockPos other = Outposts.where(level, act, site.id());
                double far = flat(player.blockPosition(), other);
                if (site.id().startsWith("village_") && far >= 40 * 40 && far < best) {
                    best = far;
                    to = other;
                }
            }
        }
        player.displayClientMessage(Component.translatable(toVillage ? "compass.necromancy.village" : "compass.necromancy.arena", way(player, to)), true);
        Vec3 from = player.getEyePosition().add(0, -.3, 0);
        Vec3 step = Vec3.atCenterOf(to).subtract(from).multiply(1, 0, 1).normalize();
        if (player instanceof ServerPlayer watcher)
            for (int i = 2; i <= 16; i++) {
                Vec3 spot = from.add(step.scale(i * .75));
                level.sendParticles(watcher, ParticleTypes.END_ROD, false, spot.x, spot.y, spot.z, 1, 0, 0, 0, 0);
            }
    }
}
