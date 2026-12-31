package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/**
 * The void realm's beacons, seam and serpent arenas, and how far the world has come through its three arenas. The
 * progress is saved with the world: a beaten arena stays beaten through death, leaving and restarts.
 */
public final class VoidSites {
    public static final int BEACON_DISTANCE = 300, SERPENT_DISTANCE = 420;

    private static final class Data extends SavedData {
        final BlockPos[] beacons = new BlockPos[3], serpents = new BlockPos[2];
        /** How many arenas in order have been won, and which locked ones a key has opened. */
        int won, opened;

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (int i = 0; i < 3; i++)
                if (tag.contains("Beacon" + i))
                    data.beacons[i] = BlockPos.of(tag.getLong("Beacon" + i));
            for (int i = 0; i < 2; i++)
                if (tag.contains("Serpent" + i))
                    data.serpents[i] = BlockPos.of(tag.getLong("Serpent" + i));
            data.won = tag.getInt("Won");
            data.opened = tag.getInt("Opened");
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            for (int i = 0; i < 3; i++)
                if (beacons[i] != null)
                    tag.putLong("Beacon" + i, beacons[i].asLong());
            for (int i = 0; i < 2; i++)
                if (serpents[i] != null)
                    tag.putLong("Serpent" + i, serpents[i].asLong());
            tag.putInt("Won", won);
            tag.putInt("Opened", opened);
            return tag;
        }
    }

    private VoidSites() {
    }

    /** Kept with the overworld, so that it holds even if the void realm is made anew. */
    private static Data data(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load),
                "necromancy_void_progress");
    }

    /** Where a beacon stands, or null while the realm has not been built. */
    @Nullable
    public static BlockPos beacon(ServerLevel level, int which) {
        return data(level).beacons[which];
    }

    /** The altar of the underground (0) or sky (1) arena, or null while the realm has not been built. */
    @Nullable
    public static BlockPos serpentArena(ServerLevel level, int which) {
        return data(level).serpents[which];
    }

    /** Arenas won so far: 0, 1 after the Red Leviathan, 2 after the Golden one. */
    public static int won(ServerLevel level) {
        return data(level).won;
    }

    /** Records a win of arena 1 or 2. Only the next one in order counts; true when it did. */
    public static boolean beaten(ServerLevel level, int arena) {
        Data data = data(level);
        if (arena != data.won + 1)
            return false;
        data.won = arena;
        data.setDirty();
        return true;
    }

    /**
     * Whether the arena after {@code needed} wins is open: it needs those wins, and its key the first time. Returns why
     * not, or null when it is open.
     */
    @Nullable
    public static Component unlock(ServerLevel level, int needed, boolean holdsKey) {
        Data data = data(level);
        if (data.won < needed)
            return Component.translatable("block.necromancy.arena.sealed." + data.won);
        if ((data.opened & 1 << needed) == 0) {
            if (!holdsKey)
                return Component.translatable("block.necromancy.arena.key." + needed);
            data.opened |= 1 << needed;
            data.setDirty();
        }
        return null;
    }

    /** What the progress looks like on disk and read back, for tests. */
    public static int[] reload(ServerLevel level) {
        Data read = Data.load(data(level).save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        return new int[] {read.won, read.opened};
    }

    /** For tests: the story as if nobody had begun it. */
    public static void forget(ServerLevel level) {
        Data data = data(level);
        data.won = 0;
        data.opened = 0;
        data.setDirty();
    }

    /** Takes the places the frost realm uses for its crypt and crystal seam. */
    public static void register() {
        RealmSites.special("void", new RealmSites.Special() {
            @Override
            public BlockPos crypt(Brush brush, Act act) {
                ServerLevel level = brush.level();
                Data data = data(level);
                double heading = new java.util.Random(level.getSeed() ^ "beacons".hashCode()).nextDouble() * Math.PI * 2;
                for (int i = 0; i < 3; i++) {
                    double a = heading + Math.PI * 2 * i / 3;
                    data.beacons[i] = beaconAt(at(level, a, BEACON_DISTANCE));
                }
                for (int i = 0; i < 2; i++) {
                    Brush site = at(level, heading + Math.PI / 3 + Math.PI * i, SERPENT_DISTANCE);
                    data.serpents[i] = i == 0 ? VoidArena.cavern(site) : VoidArena.terrace(site);
                }
                data.setDirty();
                return data.beacons[0];
            }

            @Override
            public BlockPos deposit(Brush brush) {
                return seam(brush);
            }
        });
    }

    private static Brush at(ServerLevel level, double angle, int distance) {
        return new Brush(level, (int) (Math.cos(angle) * distance), (int) (Math.sin(angle) * distance));
    }

    private static int ground(Brush brush) {
        return Math.max(brush.level().getSeaLevel(), brush.surface(0, 0) - 1);
    }

    /** A round platform with four broken arches and the beacon in the middle. Returns where the beacon stands. */
    public static BlockPos beaconAt(Brush brush) {
        int ground = Math.min(ground(brush), brush.level().getMaxBuildHeight() - 16);
        BlockState brick = Blocks.END_STONE_BRICKS.defaultBlockState(), dark = Blocks.OBSIDIAN.defaultBlockState();
        brush.clear(-12, 12, ground + 1, ground + 10, -12, 12);
        for (int x = -12; x <= 12; x++)
            for (int z = -12; z <= 12; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 12)
                    continue;
                brush.set(x, ground, z, Math.abs(r - 5) < .6 ? Blocks.CRYING_OBSIDIAN.defaultBlockState() : brick);
                for (int down = 1; down <= 2 + (int) (12 - r) / 3; down++)
                    brush.set(x, ground - down, z, Blocks.END_STONE.defaultBlockState());
            }
        for (int[] side : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            for (int off : new int[] {-3, 3}) {
                int x = side[0] * 10 + side[1] * off, z = side[1] * 10 + side[0] * off;
                brush.fill(x, x, ground + 1, ground + (off > 0 ? 6 : 4), z, z, dark);
                brush.set(x, ground + (off > 0 ? 7 : 5), z, Blocks.SEA_LANTERN.defaultBlockState());
            }
        brush.set(0, ground + 1, 0, ModVoid.BEACON.get().defaultBlockState());
        return brush.at(0, ground + 1, 0);
    }

    /** A thick seam of void crystal under a crystal marker. */
    public static BlockPos seam(Brush brush) {
        int ground = ground(brush);
        int middle = Math.max(ground - 5, brush.level().getMinBuildHeight() + 3);
        BlockState ore = ModVoid.VOID_ORE.get().defaultBlockState();
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) {
                if (x * x + z * z <= 20)
                    brush.set(x, ground, z, Blocks.BLACKSTONE.defaultBlockState());
                for (int y = -2; y <= 1; y++)
                    if (x * x + z * z + y * y * 3 <= 14)
                        brush.set(x, middle + y, z, (x + y + z & 1) == 0 ? ore : Blocks.DEEPSLATE.defaultBlockState());
            }
        for (int y = 1; y <= 6; y++)
            brush.set(y / 3, ground + y, 0, ModVoid.CRYSTAL_BLOCK.get().defaultBlockState());
        return brush.at(0, middle, 0);
    }
}
