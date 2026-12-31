package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModAncient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** The temple realm's own places: three shrines with their trials, and a seam of amber. */
public final class AncientSites {
    public static final int SHRINE_DISTANCE = 300;

    private static final class Data extends SavedData {
        final BlockPos[] shrines = new BlockPos[3];

        static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data data = new Data();
            for (int i = 0; i < 3; i++)
                if (tag.contains("Shrine" + i))
                    data.shrines[i] = BlockPos.of(tag.getLong("Shrine" + i));
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            for (int i = 0; i < 3; i++)
                if (shrines[i] != null)
                    tag.putLong("Shrine" + i, shrines[i].asLong());
            return tag;
        }
    }

    private AncientSites() {
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load), "necromancy_ancient_shrines");
    }

    /** Where the shrine of a kind stands, or null while the realm has not been built. */
    @Nullable
    public static BlockPos shrine(ServerLevel level, int kind) {
        return data(level).shrines[kind];
    }

    /** Takes the places the frost realm uses for its crypt and crystal seam. */
    public static void register() {
        RealmSites.special("ancient", new RealmSites.Special() {
            @Override
            public BlockPos crypt(Brush brush, Act act) {
                Data data = data(brush.level());
                double heading = new java.util.Random(brush.level().getSeed() ^ "shrines".hashCode()).nextDouble() * Math.PI * 2;
                for (int kind = 0; kind < 3; kind++) {
                    double a = heading + Math.PI * 2 * kind / 3;
                    data.shrines[kind] = shrineAt(new Brush(brush.level(), (int) (Math.cos(a) * SHRINE_DISTANCE),
                            (int) (Math.sin(a) * SHRINE_DISTANCE)), kind);
                }
                data.setDirty();
                return data.shrines[0];
            }

            @Override
            public BlockPos deposit(Brush brush) {
                return seam(brush);
            }
        });
    }

    /** A round ruin open to the sky with the trial stone in its middle. Returns where the stone stands. */
    public static BlockPos shrineAt(Brush brush, int kind) {
        int ground = Math.max(brush.level().getMinBuildHeight() + 1, brush.surface(0, 0) - 1);
        BlockState brick = Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), plain = Blocks.STONE_BRICKS.defaultBlockState(),
                accent = (kind == 0 ? Blocks.EMERALD_BLOCK : kind == 1 ? Blocks.GOLD_BLOCK : Blocks.CRYING_OBSIDIAN).defaultBlockState();
        brush.clear(-11, 11, ground + 1, ground + 10, -11, 11);
        for (int x = -11; x <= 11; x++)
            for (int z = -11; z <= 11; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 11)
                    continue;
                brush.set(x, ground, z, Math.abs(r - 4) < .6 ? accent : (x * 5 + z * 3 & 3) == 0 ? plain : brick);
                for (int down = 1; down <= 4; down++)
                    brush.set(x, ground - down, z, plain);
            }
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            int x = (int) Math.round(Math.cos(a) * 9), z = (int) Math.round(Math.sin(a) * 9);
            int height = 3 + (i * 2 + kind) % 4;
            brush.fill(x, x, ground + 1, ground + height, z, z, brick);
            brush.set(x, ground + height + 1, z, Blocks.SHROOMLIGHT.defaultBlockState());
        }
        brush.set(0, ground + 1, 0, ModAncient.TRIAL_STONE.get().defaultBlockState().setValue(TrialStoneBlock.KIND, kind));
        return brush.at(0, ground + 1, 0);
    }

    /** A thick seam of amber a little under the ground, marked above by a leaning pillar. */
    public static BlockPos seam(Brush brush) {
        int ground = brush.surface(0, 0) - 1;
        int middle = Math.max(ground - 8, brush.level().getMinBuildHeight() + 3);
        BlockState ore = ModAncient.AMBER_ORE.get().defaultBlockState();
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++)
                for (int y = -2; y <= 1; y++)
                    if (x * x + z * z + y * y * 3 <= 11)
                        brush.set(x, middle + y, z, (x + y + z & 1) == 0 ? ore : Blocks.ROOTED_DIRT.defaultBlockState());
        for (int y = 1; y <= 5; y++)
            brush.set(y / 3, ground + y, 0, y == 5 ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        return brush.at(0, middle, 0);
    }
}
