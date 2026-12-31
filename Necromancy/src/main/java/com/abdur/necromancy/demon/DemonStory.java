package com.abdur.necromancy.demon;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModDemon;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The road of Act II, from the landing to the General's fortress: the Crimson Forest, the Demon Cavern, the Soul Bone
 * Graveyard with the Soul Prison, the Sacred Demon Shrine, the Blood Bridge and the Demon Tower. Each place is an
 * outpost, built when somebody first comes near. Their few keepers appear once, when a traveller reaches them.
 */
public final class DemonStory {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);

    public static final DeferredBlock<EdictBlock> WAR_EDICT = BLOCKS.register("war_edict",
            () -> new EdictBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 8).pushReaction(PushReaction.BLOCK)));

    private static final String PREFIX = "story_";
    static final String TRAIL = PREFIX + "crimson_forest", CAVERN = PREFIX + "demon_cavern",
            GRAVEYARD = PREFIX + "soul_graveyard", SHRINE = PREFIX + "sacred_shrine", BRIDGE = PREFIX + "blood_bridge",
            TOWER = PREFIX + "demon_tower";

    /** The places in the order of the road, with how far out each lies and how much room it takes. */
    private static final String[] ORDER = {TRAIL, CAVERN, GRAVEYARD, SHRINE, BRIDGE, TOWER};
    private static final int[] DISTANCE = {65, 150, 265, 345, 435, 540};
    private static final int[] ROOM = {28, 44, 32, 18, 38, 14};

    /** Where one place lies in this world, and which way the road runs through it. */
    record Place(int x, int z, Direction ahead) {
    }

    private static final Map<String, Place> PLACES = new LinkedHashMap<>();
    private static BlockPos fortress = BlockPos.ZERO;

    private DemonStory() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> layOut(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> forget());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 11 && !player.isSpectator()
                    && player.level() instanceof ServerLevel level && Act.in(level.dimension()) == ModDemon.ACT)
                travel(level, player);
        });
    }

    private static void forget() {
        List<Outposts.Site> sites = Outposts.of(ModDemon.ACT.id());
        if (sites.stream().anyMatch(s -> s.id().startsWith(PREFIX)))
            sites.removeIf(s -> s.id().startsWith(PREFIX));
        PLACES.clear();
    }

    /**
     * The fortress lies in a direction that differs from world to world, so the road can only be laid out once the
     * world's seed is known. A place that would sit on a village or another site is moved to the side.
     */
    private static void layOut(MinecraftServer server) {
        forget();
        if (server.overworld() == null) // the unit test server has no worlds
            return;
        long seed = server.overworld().getSeed();
        String act = ModDemon.ACT.id();
        // The same two numbers that RealmSites and Outposts draw their directions from
        double heading = new java.util.Random(seed ^ act.hashCode()).nextDouble() * Math.PI * 2;
        double base = new java.util.Random(seed ^ (act + "outposts").hashCode()).nextDouble();
        fortress = point(heading, RealmSites.ARENA_DISTANCE);

        // Things already spoken for: x, z, room
        List<int[]> taken = new ArrayList<>();
        taken.add(spot(0, 0, 8));
        taken.add(spot(fortress.getX(), fortress.getZ(), 72));
        BlockPos village = point(heading + .5, RealmSites.VILLAGE_DISTANCE), trial = point(heading - .8, RealmSites.CRYPT_DISTANCE),
                seam = point(heading + 1.7, RealmSites.CRYPT_DISTANCE);
        taken.add(spot(village.getX(), village.getZ(), 30));
        taken.add(spot(trial.getX(), trial.getZ(), 18));
        taken.add(spot(seam.getX(), seam.getZ(), 6));
        for (Outposts.Site other : Outposts.of(act)) {
            double a = (base + other.turn()) * Math.PI * 2;
            BlockPos at = point(a, other.distance());
            taken.add(spot(at.getX(), at.getZ(), 30));
        }

        Direction ahead = cardinal(Math.cos(heading), Math.sin(heading));
        List<Outposts.Site> sites = new ArrayList<>();
        for (int i = 0; i < ORDER.length; i++) {
            String id = ORDER[i];
            double x = Math.cos(heading) * DISTANCE[i], z = Math.sin(heading) * DISTANCE[i];
            for (int aside : new int[] {0, 45, -45, 80, -80, 120, -120}) {
                double tx = Math.cos(heading) * DISTANCE[i] - Math.sin(heading) * aside,
                        tz = Math.sin(heading) * DISTANCE[i] + Math.cos(heading) * aside;
                int room = ROOM[i];
                if (taken.stream().noneMatch(t -> Math.hypot(tx - t[0], tz - t[1]) < room + t[2])) {
                    x = tx;
                    z = tz;
                    break;
                }
            }
            int distance = (int) Math.round(Math.hypot(x, z));
            double turn = Math.atan2(z, x) / (Math.PI * 2) - base;
            BlockPos at = point((base + turn) * Math.PI * 2, distance);
            PLACES.put(id, new Place(at.getX(), at.getZ(), ahead));
            sites.add(new Outposts.Site(id, distance, turn, (brush, floor) -> construct(id, brush, floor)));
        }
        Outposts.register(act, sites.toArray(new Outposts.Site[0]));
    }

    private static BlockPos point(double angle, int distance) {
        return new BlockPos((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
    }

    private static int[] spot(int x, int z, int room) {
        return new int[] {x, z, room};
    }

    private static Direction cardinal(double x, double z) {
        if (Math.abs(x) > Math.abs(z))
            return x > 0 ? Direction.EAST : Direction.WEST;
        return z > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private static void construct(String id, Brush brush, int floor) {
        Place place = PLACES.get(id);
        if (place == null)
            return;
        int i = List.of(ORDER).indexOf(id);
        BlockPos back = i == 0 ? BlockPos.ZERO : new BlockPos(PLACES.get(ORDER[i - 1]).x(), 0, PLACES.get(ORDER[i - 1]).z());
        BlockPos on = i == ORDER.length - 1 ? fortress : new BlockPos(PLACES.get(ORDER[i + 1]).x(), 0, PLACES.get(ORDER[i + 1]).z());
        DemonRoad.build(id, brush, floor, place.ahead(), back, on);
        Data data = data(brush.level());
        data.tag.putInt("floor_" + id, floor);
        data.setDirty();
    }

    /** Tells a traveller what they have reached and where the road goes, and calls a place's keepers the first time. */
    private static void travel(ServerLevel level, ServerPlayer player) {
        if (PLACES.isEmpty())
            return;
        Data data = data(level);
        double px = player.getX(), pz = player.getZ();
        if (px * px + pz * pz < 24 * 24) {
            Place first = PLACES.get(TRAIL);
            tell(data, player, "arrival", new BlockPos(first.x(), 0, first.z()));
            return;
        }
        for (int i = 0; i < ORDER.length; i++) {
            String id = ORDER[i];
            Place place = PLACES.get(id);
            double away = Math.hypot(px - place.x(), pz - place.z());
            if (away > 64 || !data.tag.contains("floor_" + id))
                continue;
            int floor = data.tag.getInt("floor_" + id);
            if (id.equals(TOWER))
                vortex(level, player, place, floor);
            if (away < ROOM[i]) {
                BlockPos next = i == ORDER.length - 1 ? fortress
                        : new BlockPos(PLACES.get(ORDER[i + 1]).x(), 0, PLACES.get(ORDER[i + 1]).z());
                tell(data, player, id.substring(PREFIX.length()), next);
            }
            keepers(level, player, data, id, place, floor, away);
        }
    }

    private static void tell(Data data, ServerPlayer player, String what, BlockPos next) {
        String key = "seen_" + player.getUUID() + "_" + what;
        if (data.tag.getBoolean(key))
            return;
        data.tag.putBoolean(key, true);
        data.setDirty();
        player.sendSystemMessage(Component.translatable("dialogue.necromancy.demon_road." + what));
        player.sendSystemMessage(Component.translatable("dialogue.necromancy.demon_road.next", RealmSites.way(player, next)));
    }

    /** A handful of keepers, once per world. They are not called in peaceful, so nothing is lost there. */
    private static void keepers(ServerLevel level, ServerPlayer player, Data data, String id, Place place, int floor, double away) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || data.tag.getBoolean("met_" + id))
            return;
        Direction f = place.ahead(), s = f.getClockWise();
        BlockPos middle = new BlockPos(place.x(), floor, place.z());
        if (id.equals(CAVERN)) {
            // Only once the traveller is down in the cave
            if (away > 24 || player.getY() > floor - 2)
                return;
            call(level, ModDemon.SOLDIER.get(), middle.relative(f, 3).relative(s, -2).below(8), 0, null);
            call(level, ModDemon.SOLDIER.get(), middle.relative(f, 3).relative(s, 3).below(8), 1, null);
            call(level, ModDemon.SOLDIER.get(), middle.relative(f, 7).below(8), 1, null);
        } else if (id.equals(GRAVEYARD)) {
            if (away > 24)
                return;
            call(level, ModDemon.SPIRIT.get(), middle.relative(f, 4).above(4), 0, null);
            call(level, ModDemon.SPIRIT.get(), middle.relative(f, 7).relative(s, -5).above(5), 0, null);
            call(level, ModDemon.SPIRIT.get(), middle.relative(f, 12).relative(s, 4).above(5), 1, null);
        } else if (id.equals(BRIDGE)) {
            if (away > 34)
                return;
            call(level, ModDemon.GOLEM.get(), middle.relative(f, -4).above(), 0, "infernal_colossus");
            call(level, ModDemon.GOLEM.get(), middle.relative(f, 6).above(), 1, "flame_golem");
            call(level, ModDemon.GOLEM.get(), middle.relative(f, 16).above(), 1, "void_golem");
        } else {
            return;
        }
        data.tag.putBoolean("met_" + id, true);
        data.setDirty();
    }

    private static void call(ServerLevel level, EntityType<RealmCreature> type, BlockPos at, int form, String title) {
        RealmCreature creature = type.create(level);
        if (creature == null)
            return;
        creature.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, level.random.nextFloat() * 360, 0);
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        creature.setForm(form);
        if (title != null)
            creature.setCustomName(Component.translatable("entity.necromancy.demon_golem." + title));
        creature.setPersistenceRequired();
        level.addFreshEntity(creature);
    }

    /** The purple ribbons that turn about the tower, shown only to those near it. */
    private static void vortex(ServerLevel level, ServerPlayer player, Place place, int floor) {
        double start = level.getGameTime() / 40.0;
        for (int i = 0; i < 24; i++) {
            double a = start + i * .55;
            level.sendParticles(player, ParticleTypes.REVERSE_PORTAL, true, place.x() + .5 + Math.cos(a) * 9,
                    floor + 3 + i * 1.3, place.z() + .5 + Math.sin(a) * 9, 3, .3, .3, .3, .01);
        }
    }

    private static final class Data extends SavedData {
        CompoundTag tag = new CompoundTag();

        static Data load(CompoundTag saved, HolderLookup.Provider registries) {
            Data data = new Data();
            data.tag = saved.getCompound("Road");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag saved, HolderLookup.Provider registries) {
            saved.put("Road", tag);
            return saved;
        }
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_demon_road");
    }
}
