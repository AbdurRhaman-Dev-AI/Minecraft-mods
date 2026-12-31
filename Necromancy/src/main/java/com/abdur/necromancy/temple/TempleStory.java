package com.abdur.necromancy.temple;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModAncient;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * The road of Act III, from the landing to the Guardian: the Sacred Garden, the Crystal Cavern, the Ancient Ruins and
 * the Forgotten Temple with its Hidden Sanctum, with floating islands along the way. Each place is an outpost, built
 * when somebody first comes near. Their few creatures appear once, when a traveller reaches them.
 */
public final class TempleStory {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);

    public static final DeferredBlock<SanctumDoorBlock> SANCTUM_DOOR = BLOCKS.register("sanctum_door",
            () -> new SanctumDoorBlock(BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 6).pushReaction(PushReaction.BLOCK)));
    public static final DeferredBlock<MuralBlock> MURAL = BLOCKS.register("sanctum_mural",
            () -> new MuralBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND).sound(SoundType.STONE)
                    .strength(-1, 3600000).noLootTable().lightLevel(state -> 10).pushReaction(PushReaction.BLOCK)));

    private static final String PREFIX = "temple_";
    static final String GARDEN = PREFIX + "garden", CAVERN = PREFIX + "cavern", RUINS = PREFIX + "ruins",
            TEMPLE = PREFIX + "forgotten", ISLES_NEAR = PREFIX + "isles_near", ISLES_FAR = PREFIX + "isles_far";

    /** The places of the road in order, then the islands beside it, with how far out each lies and the room it takes. */
    private static final String[] ORDER = {GARDEN, CAVERN, RUINS, TEMPLE};
    private static final String[] ALL = {GARDEN, CAVERN, RUINS, TEMPLE, ISLES_NEAR, ISLES_FAR};
    private static final int[] DISTANCE = {75, 165, 265, 385, 115, 500};
    private static final int[] ROOM = {24, 34, 32, 36, 20, 20};

    /** Where one place lies in this world, and which way the road runs through it. */
    record Place(int x, int z, Direction ahead) {
    }

    private static final Map<String, Place> PLACES = new LinkedHashMap<>();
    private static BlockPos court = BlockPos.ZERO;

    private TempleStory() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> layOut(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> forget());
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 3 && !player.isSpectator()
                    && player.level() instanceof ServerLevel level && Act.in(level.dimension()) == ModAncient.ACT)
                travel(level, player);
        });
    }

    private static void forget() {
        List<Outposts.Site> sites = Outposts.of(ModAncient.ACT.id());
        if (sites.stream().anyMatch(s -> s.id().startsWith(PREFIX)))
            sites.removeIf(s -> s.id().startsWith(PREFIX));
        PLACES.clear();
    }

    /**
     * The Guardian's court lies in a direction that differs from world to world, so the road can only be laid out once
     * the world's seed is known. A place that would sit on a village, a shrine or another site is moved to the side.
     */
    private static void layOut(MinecraftServer server) {
        forget();
        if (server.overworld() == null) // the unit test server has no worlds
            return;
        long seed = server.overworld().getSeed();
        String act = ModAncient.ACT.id();
        // The same numbers that RealmSites, AncientSites and Outposts draw their directions from
        double heading = new java.util.Random(seed ^ act.hashCode()).nextDouble() * Math.PI * 2;
        double shrines = new java.util.Random(seed ^ "shrines".hashCode()).nextDouble() * Math.PI * 2;
        double base = new java.util.Random(seed ^ (act + "outposts").hashCode()).nextDouble();
        court = point(heading, RealmSites.ARENA_DISTANCE);

        // Things already spoken for: x, z, room
        List<int[]> taken = new ArrayList<>();
        taken.add(spot(BlockPos.ZERO, 14));
        taken.add(spot(court, 135));
        taken.add(spot(point(heading + .5, RealmSites.VILLAGE_DISTANCE), 62));
        taken.add(spot(point(heading + 1.7, RealmSites.CRYPT_DISTANCE), 6));
        for (int kind = 0; kind < 3; kind++)
            taken.add(spot(point(shrines + Math.PI * 2 * kind / 3, 300), 14));
        for (Outposts.Site other : Outposts.of(act))
            taken.add(other.id().startsWith("village_")
                    // Villages are wide, and may have been turned aside from the court
                    ? spot(Outposts.where(server.overworld(), ModAncient.ACT, other.id()), 62)
                    : spot(point((base + other.turn()) * Math.PI * 2, other.distance()), 30));

        Direction ahead = cardinal(Math.cos(heading), Math.sin(heading));
        List<Outposts.Site> sites = new ArrayList<>();
        for (int i = 0; i < ALL.length; i++) {
            String id = ALL[i];
            double x = Math.cos(heading) * DISTANCE[i], z = Math.sin(heading) * DISTANCE[i];
            for (int aside : new int[] {0, 45, -45, 70, -70, 100, -100, 130, -130}) {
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
            taken.add(spot(at, ROOM[i]));
            PLACES.put(id, new Place(at.getX(), at.getZ(), ahead));
            sites.add(new Outposts.Site(id, distance, turn, (brush, floor) -> construct(id, brush, floor)));
        }
        Outposts.register(act, sites.toArray(new Outposts.Site[0]));
    }

    private static BlockPos point(double angle, int distance) {
        return new BlockPos((int) (Math.cos(angle) * distance), 0, (int) (Math.sin(angle) * distance));
    }

    private static int[] spot(BlockPos at, int room) {
        return new int[] {at.getX(), at.getZ(), room};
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
        TemplePlaces.build(id, brush, floor, place.ahead());
        Data data = data(brush.level());
        data.tag.putInt("floor_" + id, floor);
        data.setDirty();
    }

    /** True inside the Sacred Garden, where nothing hostile appears by itself. */
    public static boolean inGarden(ServerLevel level, BlockPos pos) {
        Place garden = PLACES.get(GARDEN);
        if (garden == null || level.dimension() != ModAncient.ANCIENT_REALM)
            return false;
        double x = pos.getX() - garden.x(), z = pos.getZ() - garden.z();
        return x * x + z * z < 32 * 32;
    }

    @Nullable
    private static BlockPos next(int i) {
        return i == ORDER.length - 1 ? court : new BlockPos(PLACES.get(ORDER[i + 1]).x(), 0, PLACES.get(ORDER[i + 1]).z());
    }

    /** Tells a traveller what they have reached and where the road goes, and calls a place's creatures the first time. */
    private static void travel(ServerLevel level, ServerPlayer player) {
        if (PLACES.isEmpty())
            return;
        Data data = data(level);
        double px = player.getX(), pz = player.getZ();
        if (px * px + pz * pz < 24 * 24) {
            Place first = PLACES.get(GARDEN);
            tell(data, player, "arrival", new BlockPos(first.x(), 0, first.z()));
            return;
        }
        for (int i = 0; i < ORDER.length; i++) {
            String id = ORDER[i];
            Place place = PLACES.get(id);
            double away = Math.hypot(px - place.x(), pz - place.z());
            if (away > 48 || !data.tag.contains("floor_" + id))
                continue;
            int floor = data.tag.getInt("floor_" + id);
            Direction f = place.ahead(), s = f.getClockWise();
            // How far along the road and to its side the traveller stands
            double along = (px - place.x() - .5) * f.getStepX() + (pz - place.z() - .5) * f.getStepZ();
            double side = (px - place.x() - .5) * s.getStepX() + (pz - place.z() - .5) * s.getStepZ();
            if (id.equals(GARDEN)) {
                if (away < 22)
                    tell(data, player, "garden", next(i));
                if (away < 20 && Math.abs(player.getY() - floor) < 12)
                    mend(level, player);
            } else if (id.equals(CAVERN)) {
                if (away < 16 && player.getY() < floor - 8)
                    tell(data, player, "cavern", next(i));
            } else if (id.equals(RUINS)) {
                if (away < 28)
                    tell(data, player, "ruins", next(i));
            } else {
                if (away < 30)
                    tell(data, player, "temple", null);
                if (along >= 9 && along <= 27 && Math.abs(side) <= 9 && player.getY() < floor + 9)
                    tell(data, player, "sanctum", next(i));
            }
            creatures(level, player, data, id, place, floor, away);
        }
    }

    private static void tell(Data data, ServerPlayer player, String what, @Nullable BlockPos next) {
        String key = "seen_" + player.getUUID() + "_" + what;
        if (data.tag.getBoolean(key))
            return;
        data.tag.putBoolean(key, true);
        data.setDirty();
        player.sendSystemMessage(Component.translatable("dialogue.necromancy.temple." + what));
        if (next != null)
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.temple." + what + ".next", RealmSites.way(player, next)));
    }

    /** The garden's peace: while a stag is near, weariness leaves the traveller and their companion is mended. */
    private static void mend(ServerLevel level, ServerPlayer player) {
        AABB around = player.getBoundingBox().inflate(24);
        if (level.getEntitiesOfClass(RealmCreature.class, around,
                c -> c.isAlive() && c.getType() == ModAncient.BLOSSOM_STAG.get()).isEmpty())
            return;
        player.removeEffect(MobEffects.POISON);
        player.removeEffect(MobEffects.WITHER);
        player.removeEffect(MobEffects.WEAKNESS);
        player.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        player.clearFire();
        for (RealmCreature pet : level.getEntitiesOfClass(RealmCreature.class, around,
                c -> c.isAlive() && player.getUUID().equals(c.owner()) && c.getHealth() < c.getMaxHealth())) {
            pet.heal(2);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pet.getX(), pet.getY(.6), pet.getZ(), 6, .4, .4, .4, 0);
        }
        level.sendParticles(player, ParticleTypes.CHERRY_LEAVES, false, player.getX(), player.getY() + 2.5, player.getZ(), 6, 1.5, .5, 1.5, 0);
    }

    /** A few creatures, once per world. Hostile ones are not called in peaceful, so nothing is lost there. */
    private static void creatures(ServerLevel level, ServerPlayer player, Data data, String id, Place place, int floor, double away) {
        if (data.tag.getBoolean("met_" + id))
            return;
        boolean peaceful = level.getDifficulty() == Difficulty.PEACEFUL;
        Direction f = place.ahead(), s = f.getClockWise();
        BlockPos middle = new BlockPos(place.x(), floor, place.z());
        if (id.equals(GARDEN)) {
            if (away > 40)
                return;
            call(level, ModAncient.BLOSSOM_STAG.get(), middle.relative(f, 3).relative(s, -4).above(), 0);
            call(level, ModAncient.BLOSSOM_STAG.get(), middle.relative(f, -2).relative(s, 6).above(), 0);
            call(level, ModAncient.BLOSSOM_STAG.get(), middle.relative(f, 8).relative(s, 2).above(), 0);
        } else if (peaceful) {
            return;
        } else if (id.equals(CAVERN)) {
            // Only once the traveller is down in the cave
            if (away > 16 || player.getY() > floor - 8)
                return;
            BlockPos deep = middle.below(TemplePlaces.CAVE_DEPTH - 1);
            call(level, ModAncient.CRYSTAL_SHARDLING.get(), deep.relative(f, 3).relative(s, -6), 0);
            call(level, ModAncient.CRYSTAL_SHARDLING.get(), deep.relative(f, 6).relative(s, 2), 0);
            call(level, ModAncient.CRYSTAL_SHARDLING.get(), deep.relative(f, -2).relative(s, -4), 0);
            call(level, ModAncient.CRYSTAL_SHARDLING.get(), deep.relative(f, 8).relative(s, -3), 1);
            for (int[] at : new int[][] {{0, 14}, {-2, 16}, {2, 16}})
                corrupt(call(level, ModAncient.CRYSTAL_SHARDLING.get(), deep.relative(f, at[0]).relative(s, at[1]), 2));
        } else if (id.equals(RUINS)) {
            if (away > 24)
                return;
            call(level, ModAncient.THORN_STALKER.get(), middle.relative(f, -4).relative(s, -6).above(), 0);
            call(level, ModAncient.THORN_STALKER.get(), middle.relative(f, 2).relative(s, 6).above(), 0);
            call(level, ModAncient.THORN_STALKER.get(), middle.relative(f, 5).relative(s, -5).above(), 0);
            call(level, ModAncient.MOSS_SENTINEL.get(), middle.relative(f, 18).relative(s, -5).above(), 0);
            call(level, ModAncient.MOSS_SENTINEL.get(), middle.relative(f, 18).relative(s, 5).above(), 0);
        } else {
            if (away > 20 || player.getY() > floor + 9)
                return;
            call(level, ModAncient.ANCESTRAL_SPIRIT.get(), middle.relative(f, -5).above(3), 1);
            call(level, ModAncient.ANCESTRAL_SPIRIT.get(), middle.relative(f, 1).relative(s, -5).above(2), 0);
            call(level, ModAncient.ANCESTRAL_SPIRIT.get(), middle.relative(f, 1).relative(s, 5).above(2), 0);
        }
        data.tag.putBoolean("met_" + id, true);
        data.setDirty();
    }

    @Nullable
    private static RealmCreature call(ServerLevel level, EntityType<RealmCreature> type, BlockPos at, int form) {
        RealmCreature creature = type.create(level);
        if (creature == null)
            return null;
        creature.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, level.random.nextFloat() * 360, 0);
        creature.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        creature.setForm(form);
        creature.setPersistenceRequired();
        level.addFreshEntity(creature);
        return creature;
    }

    /** A Void Shardling wears the rare form's violet shell, but breaks sooner: there are three of them together. */
    private static void corrupt(@Nullable RealmCreature shardling) {
        if (shardling == null)
            return;
        shardling.setCustomName(Component.translatable("entity.necromancy.crystal_shardling.void"));
        shardling.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        shardling.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(5);
        shardling.setHealth(20);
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
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_temple_road");
    }
}
