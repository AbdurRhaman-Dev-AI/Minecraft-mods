package com.abdur.necromancy.frost;

import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The places of the first act: the Frozen Lake with the Crystal Cave under its northern rim, and the Mystic Grove with
 * the Frost Shrine at its edge. Everything is in coordinates relative to the place's own middle; north is -z.
 */
final class FrostPlaces {
    /** Floors of the three chambers of the cave, counted down from the lake's level, and their middles (x, z). */
    static final int HALL_DEPTH = 14, HOLLOW_DEPTH = 17, HEART_DEPTH = 18;
    static final int[] HALL = {0, -41}, HOLLOW = {-18, -40}, HEART = {18, -40};
    /** The shrine stands this far east of the middle of the grove. */
    static final int SHRINE = 27;

    private FrostPlaces() {
    }

    static void lake(Brush brush, int floor) {
        lakeBed(brush, floor);
        cave(brush, floor);
        FrostData.of(brush.level().getServer()).place("lake", brush.at(0, floor, 0));
    }

    static void grove(Brush brush, int floor) {
        clearing(brush, floor);
        shrine(brush, floor);
        FrostData.of(brush.level().getServer()).place("grove", brush.at(0, floor, 0));
    }

    // ------------------------------------------------------------------ the Frozen Lake

    private static void lakeBed(Brush brush, int floor) {
        BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), snow = Blocks.SNOW_BLOCK.defaultBlockState();
        for (int x = -25; x <= 25; x++)
            for (int z = -25; z <= 25; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 25)
                    continue;
                brush.clear(x, x, floor + 1, floor + 18, z, z);
                if (r <= 18) {
                    // Clear ice over deep water, so that what lies below can be seen
                    brush.set(x, floor, z, Blocks.ICE.defaultBlockState());
                    brush.fill(x, x, floor - 4, floor - 1, z, z, Blocks.WATER.defaultBlockState());
                    brush.fill(x, x, floor - 6, floor - 5, z, z, packed);
                } else {
                    brush.set(x, floor, z, r <= 20 ? packed : snow);
                    brush.fill(x, x, floor - 6, floor - 1, z, z, packed);
                }
            }
        // Crystal spires under the ice
        for (int[] at : new int[][] {{-9, -6, 3}, {7, -10, 2}, {11, 4, 3}, {-5, 9, 2}, {2, 1, 3}, {-12, 3, 2}, {6, 12, 3}}) {
            brush.fill(at[0], at[0], floor - 5, floor - 6 + at[2], at[1], at[1], Blocks.AMETHYST_BLOCK.defaultBlockState());
            brush.set(at[0], floor - 5 + at[2], at[1], cluster(Direction.UP));
            brush.set(at[0] + 1, floor - 5, at[1], Blocks.SEA_LANTERN.defaultBlockState());
        }
        for (int[] at : new int[][] {{-17, -17}, {17, -17}, {-17, 17}, {17, 17}}) {
            brush.fill(at[0], at[0], floor + 1, floor + 3, at[1], at[1], Blocks.SPRUCE_FENCE.defaultBlockState());
            brush.set(at[0], floor + 4, at[1], Blocks.SEA_LANTERN.defaultBlockState());
        }
        // A tall crystal needle to find the lake by
        brush.fill(-23, -23, floor + 1, floor + 22, 0, 0, packed);
        brush.fill(-23, -23, floor + 23, floor + 26, 0, 0, Blocks.AMETHYST_BLOCK.defaultBlockState());
        brush.set(-23, floor + 27, 0, Blocks.SEA_LANTERN.defaultBlockState());
        tree(brush, 21, floor, 9);
        tree(brush, -19, floor, 13);
        tree(brush, 14, floor, 20);
    }

    // ------------------------------------------------------------------ the Crystal Cave

    private static void cave(Brush brush, int floor) {
        RandomSource random = RandomSource.create(brush.level().getSeed() ^ 0x1CEC4FEL);
        // Rock round everything first and then the hollows, so the cave is closed whatever the land is like here
        for (int x = -28; x <= 28; x++)
            for (int z = -52; z <= -22; z++)
                for (int y = -22; y <= 7; y++) {
                    if (hollow(x, y, z, 0))
                        brush.set(x, floor + y, z, Blocks.AIR.defaultBlockState());
                    else if (hollow(x, y, z, 2))
                        brush.set(x, floor + y, z, rock(random, hollow(x, y, z, 1), z < -32));
                }
        // Steps down from the mouth
        BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int z = -36; z <= -22; z++)
            for (int x = -1; x <= 1; x++) {
                brush.set(x, floor + z + 22, z, step);
                brush.set(x, floor + z + 21, z, Blocks.STONE_BRICKS.defaultBlockState());
            }
        // The mouth, on the northern rim of the lake
        for (int x : new int[] {-2, 2})
            brush.fill(x, x, floor + 1, floor + 5, -21, -21, Blocks.BLUE_ICE.defaultBlockState());
        brush.fill(-2, 2, floor + 6, floor + 6, -21, -21, Blocks.AMETHYST_BLOCK.defaultBlockState());
        brush.set(0, floor + 7, -21, Blocks.SEA_LANTERN.defaultBlockState());

        chamber(brush, random, HALL[0], floor - HALL_DEPTH, HALL[1], 8, 6);
        chamber(brush, random, HOLLOW[0], floor - HOLLOW_DEPTH, HOLLOW[1], 7, 7);
        chamber(brush, random, HEART[0], floor - HEART_DEPTH, HEART[1], 7, 7);
    }

    /** Whether a spot is inside the cave's open space, grown outwards by {@code pad} blocks. */
    private static boolean hollow(int x, int y, int z, int pad) {
        // The way down: one block lower for every block northwards, open to the south
        int under = z + 22;
        if (z <= -22 && z >= -36 - pad && Math.abs(x) <= 1 + pad && y >= under + 1 - pad && y <= under + 4 + pad)
            return true;
        return dome(x, y, z, HALL, -HALL_DEPTH, 9, 7, 7, pad) || dome(x, y, z, HOLLOW, -HOLLOW_DEPTH, 8, 8, 8, pad)
                || dome(x, y, z, HEART, -HEART_DEPTH, 8, 8, 9, pad)
                || passage(x, y, z, HALL, -HALL_DEPTH, HOLLOW, -HOLLOW_DEPTH, pad)
                || passage(x, y, z, HALL, -HALL_DEPTH, HEART, -HEART_DEPTH, pad);
    }

    private static boolean dome(int x, int y, int z, int[] mid, int ground, int wide, int deep, int high, int pad) {
        if (y <= ground - pad)
            return false;
        double a = (x - mid[0]) / (double) (wide + pad), b = (z - mid[1]) / (double) (deep + pad),
                c = Math.max(0, y - ground - 1) / (double) (high + pad);
        return a * a + b * b + c * c <= 1;
    }

    private static boolean passage(int x, int y, int z, int[] from, int low, int[] to, int high, int pad) {
        double dx = to[0] - from[0], dz = to[1] - from[1];
        double t = Math.max(0, Math.min(1, ((x - from[0]) * dx + (z - from[1]) * dz) / (dx * dx + dz * dz)));
        double px = x - from[0] - dx * t, pz = z - from[1] - dz * t;
        // The floor only slopes over the middle stretch, between the two chambers
        int ground = (int) Math.round(low + (high - low) * Math.max(0, Math.min(1, (t - .3) * 2.5)));
        return px * px + pz * pz <= (1.6 + pad) * (1.6 + pad) && y >= ground + 1 - pad && y <= ground + 3 + pad;
    }

    /** What the cave is made of; only the face that can be seen holds ore. */
    private static BlockState rock(RandomSource random, boolean face, boolean deep) {
        int roll = random.nextInt(100);
        if (face) {
            if (deep && roll < 4)
                return ModPrep.FROST_CRYSTAL_ORE.get().defaultBlockState();
            if (roll < 7)
                return Blocks.IRON_ORE.defaultBlockState();
            if (roll < 10)
                return Blocks.COAL_ORE.defaultBlockState();
            if (deep && roll < 11)
                return Blocks.LAPIS_ORE.defaultBlockState();
        }
        Block block = roll > 88 ? Blocks.PACKED_ICE : roll > 78 ? Blocks.CALCITE : Blocks.STONE;
        return block.defaultBlockState();
    }

    /** Crystals on the floor and ice pillars with a light in them. */
    private static void chamber(Brush brush, RandomSource random, int cx, int ground, int cz, int wide, int deep) {
        for (int x = -wide + 1; x < wide; x++)
            for (int z = -deep + 1; z < deep; z++) {
                double r = x * x / (double) (wide * wide) + z * z / (double) (deep * deep);
                // The ways in and out stay clear
                if (r > .8 || r < .25 || Math.abs(x) <= 1 || Math.abs(z) <= 1)
                    continue;
                int roll = random.nextInt(100);
                if (roll < 7)
                    brush.set(cx + x, ground + 1, cz + z, cluster(Direction.UP));
                else if (roll < 10) {
                    brush.set(cx + x, ground + 1, cz + z, Blocks.AMETHYST_BLOCK.defaultBlockState());
                    brush.set(cx + x, ground + 2, cz + z, cluster(Direction.UP));
                }
            }
        for (int side : new int[] {-1, 1}) {
            int x = cx + side * (wide - 3), z = cz - side * (deep - 3);
            brush.fill(x, x, ground + 1, ground + 2, z, z, Blocks.BLUE_ICE.defaultBlockState());
            brush.set(x, ground + 3, z, Blocks.SEA_LANTERN.defaultBlockState());
            brush.set(x, ground + 4, z, cluster(Direction.UP));
        }
    }

    private static BlockState cluster(Direction facing) {
        return Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(BlockStateProperties.FACING, facing);
    }

    // ------------------------------------------------------------------ the Mystic Grove

    private static void clearing(Brush brush, int floor) {
        RandomSource random = RandomSource.create(brush.level().getSeed() ^ 0x1074AL);
        for (int x = -22; x <= 22; x++)
            for (int z = -22; z <= 22; z++) {
                if (x * x + z * z > 22 * 22)
                    continue;
                brush.clear(x, x, floor + 1, floor + 18, z, z);
                int roll = random.nextInt(100);
                brush.set(x, floor, z, (roll < 3 ? Blocks.PEARLESCENT_FROGLIGHT : roll < 55 ? Blocks.MOSS_BLOCK : Blocks.SNOW_BLOCK)
                        .defaultBlockState());
                brush.fill(x, x, floor - 5, floor - 1, z, z, Blocks.PACKED_ICE.defaultBlockState());
            }
        for (int i = 0; i < 14; i++) {
            double a = Math.PI * 2 * i / 14;
            // A gap to the east, towards the shrine
            if (i != 0)
                tree(brush, (int) Math.round(Math.cos(a) * 19), floor, (int) Math.round(Math.sin(a) * 19));
        }
        // The boulder behind the cornered one
        for (int x = -3; x <= 3; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = 0; y <= 3; y++)
                    if (x * x / 10.0 + z * z / 5.0 + y * y / 10.0 <= 1)
                        brush.set(x, floor + 1 + y, -7 + z, (y == 3 ? Blocks.SNOW_BLOCK : Blocks.CALCITE).defaultBlockState());
        // Where the corruption has taken hold
        for (int i = 0; i < 18; i++)
            brush.set(random.nextInt(9) - 4, floor, 5 + random.nextInt(8), Blocks.CRYING_OBSIDIAN.defaultBlockState());
    }

    private static void shrine(Brush brush, int floor) {
        BlockState calcite = Blocks.CALCITE.defaultBlockState();
        for (int x = SHRINE - 4; x <= SHRINE + 4; x++)
            for (int z = -4; z <= 4; z++) {
                brush.clear(x, x, floor + 1, floor + 10, z, z);
                brush.set(x, floor, z, Blocks.POLISHED_DIORITE.defaultBlockState());
                brush.fill(x, x, floor - 5, floor - 1, z, z, Blocks.PACKED_ICE.defaultBlockState());
            }
        for (int x : new int[] {SHRINE - 3, SHRINE + 3})
            for (int z : new int[] {-3, 3}) {
                brush.fill(x, x, floor + 1, floor + 4, z, z, calcite);
                brush.set(x, floor + 6, z, Blocks.SEA_LANTERN.defaultBlockState());
            }
        brush.fill(SHRINE - 3, SHRINE + 3, floor + 5, floor + 5, -3, 3, Blocks.PURPUR_BLOCK.defaultBlockState());
        brush.fill(SHRINE - 1, SHRINE + 1, floor + 5, floor + 5, -1, 1, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        brush.set(SHRINE, floor + 1, 0, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState());
        brush.set(SHRINE, floor + 2, 0, FrostStory.PLAQUE.get().defaultBlockState());
        // The needle of crystal that looms over the shrine
        brush.fill(SHRINE + 6, SHRINE + 6, floor, floor + 24, 0, 0, Blocks.BLUE_ICE.defaultBlockState());
        brush.fill(SHRINE + 6, SHRINE + 6, floor + 25, floor + 28, 0, 0, Blocks.AMETHYST_BLOCK.defaultBlockState());
        brush.set(SHRINE + 6, floor + 29, 0, Blocks.SEA_LANTERN.defaultBlockState());
    }

    /** A runic frost or blossom shrine tree with flared roots, arching boughs, and hanging willow vines. */
    private static void tree(Brush brush, int x, int floor, int z) {
        boolean blue = (x + z & 1) != 0;
        BlockState log = (blue ? ModRealm.FROST_RUNIC_LOG : ModRealm.BLOSSOM_RUNIC_LOG).get().defaultBlockState();
        BlockState leaves = (blue ? ModRealm.PASTEL_LEAVES_BLUE : ModRealm.PASTEL_LEAVES_PURPLE).get()
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int top = floor + 9;
        // Layered arching crown
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    int rSq = (dy == 2 ? 7 : (dy == 1 ? 12 : 16));
                    if (dx * dx + dz * dz <= rSq) {
                        brush.set(x + dx, top + dy, z + dz, leaves);
                    }
                }
            }
        }
        // Hanging frost willow vines on blue shrine trees
        if (blue) {
            BlockState vine = ModRealm.FROST_WILLOW_VINE.get().defaultBlockState();
            for (int[] off : new int[][] {{-3, -1}, {3, 1}, {-1, 3}, {2, -3}}) {
                brush.fill(x + off[0], x + off[0], top - 5, top - 3, z + off[1], z + off[1], vine);
            }
        }
        // Flared roots & 4 short arching boughs
        brush.set(x - 1, floor + 1, z, log);
        brush.set(x + 1, floor + 1, z, log);
        brush.set(x, floor + 1, z - 1, log);
        brush.set(x, floor + 1, z + 1, log);
        brush.set(x - 1, floor + 7, z, log);
        brush.set(x - 2, floor + 8, z, log);
        brush.set(x + 1, floor + 7, z, log);
        brush.set(x + 2, floor + 8, z, log);
        brush.set(x, floor + 7, z - 1, log);
        brush.set(x, floor + 8, z - 2, log);
        brush.set(x, floor + 7, z + 1, log);
        brush.set(x, floor + 8, z + 2, log);
        brush.fill(x, x, floor + 1, top, z, z, log);
    }
}
