package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModVoid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Where void villages lie and how they come to be. The realm is cut into wide squares; some hold a village, decided by
 * the world seed, and one is always to be found not far out. A village is built the first time somebody comes near:
 * its land is loaded in the background and the blocks go down over many ticks.
 */
public final class VoidVillage {
    private static final int CELL = 768, NEAR = 256, BUDGET = 400;
    private static final TicketType<ChunkPos> TICKET = TicketType.create("necromancy_void_village",
            Comparator.comparingLong(ChunkPos::toLong), 600);
    private static boolean hasPending = true;
    private static int ticketCooldown;

    private VoidVillage() {
    }

    /** A village the seed has decided on. */
    public record Site(int x, int z, long seed, VillageLayout.Size size, Theme theme) {
    }

    private static Site site(int x, int z, long seed) {
        Random random = new Random(seed);
        int roll = random.nextInt(10);
        return new Site(x, z, seed, roll < 4 ? VillageLayout.Size.SMALL : roll < 8 ? VillageLayout.Size.MEDIUM : VillageLayout.Size.LARGE,
                Theme.values()[random.nextInt(Theme.values().length)]);
    }

    /** The one village every world has, a good walk from the landing. */
    public static Site first(long worldSeed) {
        double angle = new Random(worldSeed ^ 0x766F6964L).nextDouble() * Math.PI * 2;
        return site((int) (Math.cos(angle) * 780), (int) (Math.sin(angle) * 780), worldSeed * 31 + 7);
    }

    /** The village of a square of the realm, if the seed gives it one. */
    @Nullable
    public static Site inCell(long worldSeed, int cellX, int cellZ) {
        long seed = worldSeed ^ (cellX * 341873128712L + cellZ * 132897987541L) ^ 0x56494CL;
        Random random = new Random(seed);
        random.nextLong();
        if (random.nextInt(100) >= 30)
            return null;
        int x = cellX * CELL + 200 + random.nextInt(CELL - 400), z = cellZ * CELL + 200 + random.nextInt(CELL - 400);
        Site first = first(worldSeed);
        // Clear of the landing, the arena and the places near the middle, and of the first village
        if ((long) x * x + (long) z * z < 1100L * 1100L || far(x, z, first.x, first.z) < 320)
            return null;
        return site(x, z, random.nextLong());
    }

    private static double far(int x, int z, int x2, int z2) {
        return Math.hypot(x - x2, z - z2);
    }

    /** Whether another of the realm's places is too close. */
    private static boolean crowded(ServerLevel level, Site site) {
        Act act = ModVoid.ACT;
        for (BlockPos other : new BlockPos[] {RealmSites.arena(level, act), RealmSites.village(level, act), RealmSites.crypt(level, act),
                RealmSites.deposit(level, act)})
            if (other != null && far(site.x, site.z, other.getX(), other.getZ()) < 170)
                return true;
        for (Outposts.Site place : Outposts.of(act.id())) {
            BlockPos at = Outposts.where(level, act, place.id());
            if (at != null && far(site.x, site.z, at.getX(), at.getZ()) < 130)
                return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ saved state

    private static final class Data extends SavedData {
        /** Squares dealt with, villages still going up, and finished ones as x, y, z, reach. */
        final Set<String> done = new LinkedHashSet<>();
        final List<CompoundTag> pending = new ArrayList<>();
        final List<int[]> built = new ArrayList<>();

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (Tag id : tag.getList("Done", Tag.TAG_STRING))
                data.done.add(id.getAsString());
            for (Tag job : tag.getList("Pending", Tag.TAG_COMPOUND))
                data.pending.add((CompoundTag) job);
            ListTag built = tag.getList("Built", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < built.size(); i++)
                data.built.add(built.getIntArray(i));
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag ids = new ListTag(), jobs = new ListTag(), places = new ListTag();
            done.forEach(id -> ids.add(net.minecraft.nbt.StringTag.valueOf(id)));
            jobs.addAll(pending);
            built.forEach(b -> places.add(new net.minecraft.nbt.IntArrayTag(b)));
            tag.put("Done", ids);
            tag.put("Pending", jobs);
            tag.put("Built", places);
            return tag;
        }
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_void_villages");
    }

    /** The village now going up, redrawn from its seed after a restart. */
    @Nullable
    private static Construction work;

    public static void register(IEventBus bus) {
        VVBlocks.register(bus);
        VVEntities.register(bus);
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().location().getNamespace().equals("necromancy")) {
                VVBlocks.TAB_ITEMS.forEach(i -> event.accept(i.get()));
                VVEntities.TAB_ITEMS.forEach(i -> event.accept(i.get()));
            }
        });
        NeoForge.EVENT_BUS.addListener(VoidVillage::look);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            ServerLevel level = event.getServer().getLevel(ModVoid.VOID_REALM);
            if (level != null)
                raise(level);
        });
        NeoForge.EVENT_BUS.addListener(VoidVillage::protect);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> {
            work = null;
            hasPending = true;
            ticketCooldown = 0;
        });
    }

    /** Notes the villages a traveller has come near to, and gives the near ones their air. */
    private static void look(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 3
                || !(player.level() instanceof ServerLevel level) || level.dimension() != ModVoid.VOID_REALM)
            return;
        ambience(level, player);
        if (player.tickCount % 40 != 3)
            return;
        long seed = level.getSeed();
        Data data = data(level);
        consider(level, data, "first", first(seed), player);
        int cellX = Math.floorDiv(player.getBlockX(), CELL), cellZ = Math.floorDiv(player.getBlockZ(), CELL);
        for (int x = cellX - 1; x <= cellX + 1; x++)
            for (int z = cellZ - 1; z <= cellZ + 1; z++)
                consider(level, data, x + "," + z, inCell(seed, x, z), player);
    }

    private static void consider(ServerLevel level, Data data, String id, @Nullable Site site, ServerPlayer player) {
        if (site == null || data.done.contains(id) || far(site.x, site.z, player.getBlockX(), player.getBlockZ()) > NEAR)
            return;
        data.done.add(id);
        data.setDirty();
        if (!id.equals("first") && crowded(level, site))
            return;
        CompoundTag job = new CompoundTag();
        job.putInt("X", site.x);
        job.putInt("Z", site.z);
        job.putLong("Seed", site.seed);
        data.pending.add(job);
        hasPending = true;
    }

    /** One tick of building. */
    private static void raise(ServerLevel level) {
        if (!hasPending)
            return;
        Data data = data(level);
        if (data.pending.isEmpty()) {
            hasPending = false;
            return;
        }
        CompoundTag job = data.pending.get(0);
        int x = job.getInt("X"), z = job.getInt("Z");
        Site site = site(x, z, job.getLong("Seed"));
        // Keep all of its land loaded while it goes up, refreshing ticket well before the 600-tick expiry
        ChunkPos middle = new ChunkPos(x >> 4, z >> 4);
        int radius = (site.size == VillageLayout.Size.SMALL ? 80 : 110) / 16 + 1;
        if (ticketCooldown-- <= 0) {
            level.getChunkSource().addRegionTicket(TICKET, middle, radius + 1, middle);
            ticketCooldown = 100;
        }
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                if (level.getChunkSource().getChunkNow(middle.x + dx, middle.z + dz) == null)
                    return;
        if (work == null) {
            if (!job.contains("Y")) {
                job.putInt("Y", floor(level, x, z));
                data.setDirty();
            }
            BlockPos plaza = new BlockPos(x, job.getInt("Y"), z);
            VillageLayout.Village village = VillageLayout.design(plaza, site.seed, site.theme, site.size);
            work = new Construction(level, village);
            job.putInt("Reach", village.reach());
            return;
        }
        if (!work.step(BUDGET))
            return;
        work = null;
        ticketCooldown = 0;
        data.built.add(new int[] {x, job.getInt("Y"), z, job.getInt("Reach")});
        data.pending.remove(0);
        hasPending = !data.pending.isEmpty();
        data.setDirty();
    }

    /** A floor a little over the middle height of whatever land is there, never low enough to be lost in the void. */
    private static int floor(ServerLevel level, int x, int z) {
        List<Integer> heights = new ArrayList<>();
        for (int dx = -36; dx <= 36; dx += 12)
            for (int dz = -36; dz <= 36; dz += 12) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + dx, z + dz) - 1;
                if (h > level.getMinBuildHeight())
                    heights.add(h);
            }
        heights.sort(null);
        int middle = heights.isEmpty() ? level.getSeaLevel() : heights.get(heights.size() / 2) + 2;
        return Math.min(Math.max(middle, level.getSeaLevel()), level.getMaxBuildHeight() - 60);
    }

    /** The finished village whose ground this is, or null. */
    @Nullable
    private static int[] around(ServerLevel level, double x, double z) {
        for (int[] b : data(level).built)
            if (Math.abs(x - b[0]) <= b[3] && Math.abs(z - b[2]) <= b[3])
                return b;
        return null;
    }

    private static void protect(FinalizeSpawnEvent event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && event.getEntity().level() instanceof ServerLevel level
                && level.dimension() == ModVoid.VOID_REALM && VVEntities.hostile(event.getEntity())
                && around(level, event.getX(), event.getZ()) != null)
            event.setSpawnCancelled(true);
    }

    /** Sparse motes, a faint chime at the crystal, and its warning pulse when something hostile is about. */
    private static void ambience(ServerLevel level, ServerPlayer player) {
        int[] village = around(level, player.getX(), player.getZ());
        if (village == null)
            return;
        double x = village[0] + .5, y = village[1] + 6, z = village[2] + .5;
        level.sendParticles(player, ParticleTypes.END_ROD, false, player.getX(), player.getY() + 4, player.getZ(), 2, 9, 3, 9, .005);
        level.sendParticles(player, ParticleTypes.CHERRY_LEAVES, false, x, y, z, 1, 14, 3, 14, 0);
        if (player.tickCount % 240 == 3)
            level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 2.5f, .7f);
        if (player.tickCount % 100 == 3 && !level.getEntitiesOfClass(LivingEntity.class,
                new AABB(x - 30, y - 12, z - 30, x + 30, y + 12, z + 30), VVEntities::hostile).isEmpty()) {
            level.playSound(null, x, y, z, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2, 1.4f);
            for (int i = 0; i < 48; i++) {
                double a = Math.PI * i / 24;
                level.sendParticles(ParticleTypes.WITCH, x + Math.cos(a) * 7, y, z + Math.sin(a) * 7, 1, 0, 0, 0, 0);
            }
        }
    }
}
