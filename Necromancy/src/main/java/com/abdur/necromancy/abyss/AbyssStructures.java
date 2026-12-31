package com.abdur.necromancy.abyss;

import com.abdur.necromancy.realm.Brush;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;

/** The blocks of the temple, the ocean and the spire. Nothing here is worth mining for riches. */
final class AbyssStructures {
    /** The four shrines, as x and z from the head of the cavern stair. */
    static final int[][] SHRINES = {{-8, -4}, {8, -4}, {-8, 8}, {8, 8}};
    /** How far east of the sky arena the spire stands, far enough that its falls are not taken for the arena's. */
    static final int SPIRE_EAST = 64;
    /** Which step of the sky arena's stair the starlight bridge meets. */
    static final int BRIDGE_DOWN = 8;
    /** From the spire to the skiff's mooring on the near shore. */
    static final int MOORING_EAST = 95;

    private static final int PATH = 9, SHORE = 16;

    private AbyssStructures() {
    }

    private static BlockState state(Block block) {
        return block.defaultBlockState();
    }

    /** Crystals and the carvings of the coiled serpent along the walls of the way down. The brush is at the stair head. */
    static void cavernMarks(Brush brush, int head, int top) {
        for (int back = 10; back < top - 8; back += 6) {
            int y = head - back + 2;
            for (int x : new int[] {-3, 3}) {
                brush.set(x, y, -back, state(back % 12 == 4 ? Blocks.CHISELED_POLISHED_BLACKSTONE : Blocks.AMETHYST_BLOCK));
                if (back % 12 != 4)
                    brush.set(x, y + 1, -back, state(Blocks.CRYING_OBSIDIAN));
            }
        }
    }

    /**
     * A roofless cathedral about the head of the stair: a sunken fissure in its floor where the stair comes up, four
     * broken shrines about it, and crying obsidian over the walls. The brush is at the stair head.
     */
    static void temple(Brush brush, int floor) {
        BlockState tile = state(Blocks.POLISHED_BLACKSTONE_BRICKS), crack = state(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS),
                weep = state(Blocks.CRYING_OBSIDIAN), dark = state(Blocks.OBSIDIAN);
        for (int x = -13; x <= 13; x++)
            for (int z = -12; z <= 14; z++) {
                // The stair below climbs one block for each block south
                if (Math.abs(x) <= 2 && z >= -6 && z <= 0) {
                    brush.clear(x, x, floor + z + 1, floor + 9, z, z);
                    continue;
                }
                brush.set(x, floor, z, Math.floorMod(x * 7 + z * 11, 9) == 0 ? crack : tile);
                brush.clear(x, x, floor + 1, floor + 12, z, z);
                if (Math.abs(x) > 3 || z > 0)
                    for (int down = 1; down <= 2 + Math.floorMod(x * 3 + z * 5, 3); down++)
                        brush.set(x, floor - down, z, dark);
                boolean wall = Math.abs(x) == 13 || z == -12 || z == 14;
                if (!wall || z == 14 && Math.abs(x) <= 2)
                    continue;
                boolean pillar = Math.floorMod(x, 6) == 1 || Math.floorMod(x, 6) == 5 && z != 14 || Math.abs(x) == 13 && Math.floorMod(z, 6) == 0;
                int high = pillar ? 10 : 2 + Math.floorMod(x * 7 + z * 5, 4);
                brush.fill(x, x, floor + 1, floor + high, z, z, pillar ? state(Blocks.PURPUR_PILLAR) : tile);
                if (pillar || Math.floorMod(x + z * 3, 5) == 0)
                    brush.fill(x, x, floor + high - 1, floor + high + 1, z, z, weep);
            }
        // The altar's arch over the fissure
        for (int x : new int[] {-3, 3})
            brush.fill(x, x, floor + 1, floor + 5, -3, -3, dark);
        brush.fill(-3, 3, floor + 6, floor + 6, -3, -3, weep);
        // Glacial, infernal, weeping root and dragon
        BlockState[] base = {state(Blocks.PACKED_ICE), state(Blocks.NETHER_BRICKS), state(Blocks.MANGROVE_ROOTS), state(Blocks.END_STONE_BRICKS)};
        BlockState[] crown = {state(Blocks.LIGHT_BLUE_STAINED_GLASS), state(Blocks.SHROOMLIGHT), state(Blocks.VERDANT_FROGLIGHT),
                state(Blocks.PEARLESCENT_FROGLIGHT)};
        for (int i = 0; i < 4; i++) {
            int x = SHRINES[i][0], z = SHRINES[i][1];
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    brush.set(x + dx, floor, z + dz, base[i]);
            brush.fill(x, x, floor + 1, floor + 2, z, z, base[i]);
            brush.set(x, floor + 3, z, crown[i]);
            // Shattered: one corner post still stands, the other lies fallen
            int out = x < 0 ? -1 : 1;
            brush.fill(x + out, x + out, floor + 1, floor + 4, z - 1, z - 1, base[i]);
            brush.set(x + out, floor + 1, z + 1, base[i]);
        }
    }

    private static double pool(int x, int z) {
        double a = (x - 54) / 44.0, b = z / 22.0;
        return a * a + b * b;
    }

    /** A still dark sea with the wreck in the middle and the mooring on its eastern shore. The brush is at the spire. */
    static void ocean(Brush brush, int sea) {
        BlockState bed = state(Blocks.BLACK_CONCRETE), rim = state(Blocks.OBSIDIAN), water = state(Blocks.WATER);
        for (int x = 8; x <= 100; x++)
            for (int z = -24; z <= 24; z++) {
                if (pool(x, z) <= 1) {
                    brush.set(x, sea - 5, z, Math.floorMod(x * 7 + z * 13, 41) == 0 ? state(Blocks.CRYING_OBSIDIAN) : bed);
                    brush.fill(x, x, sea - 4, sea, z, z, water);
                    brush.clear(x, x, sea + 1, sea + 14, z, z);
                } else if (pool(x - 1, z) <= 1 || pool(x + 1, z) <= 1 || pool(x, z - 1) <= 1 || pool(x, z + 1) <= 1) {
                    brush.fill(x, x, sea - 5, sea, z, z, rim);
                }
            }
        // The near shore
        for (int x = -9; x <= 9; x++)
            for (int z = -9; z <= 9; z++)
                if (x * x + z * z <= 81) {
                    int at = MOORING_EAST + 4 + x;
                    brush.fill(at, at, sea - 5, sea, z, z, state(Blocks.END_STONE));
                    brush.set(at, sea, z, state(Blocks.POLISHED_BLACKSTONE));
                    brush.clear(at, at, sea + 1, sea + 8, z, z);
                }
        brush.set(MOORING_EAST, sea + 1, 0, state(Abyss.MOORING.get()));
        for (int z : new int[] {-4, 4}) {
            brush.fill(MOORING_EAST + 2, MOORING_EAST + 2, sea + 1, sea + 2, z, z, state(Blocks.NETHER_BRICK_FENCE));
            brush.set(MOORING_EAST + 2, sea + 3, z, state(Blocks.SEA_LANTERN));
        }
        wreck(brush, sea);
    }

    /** A tilted hull run through by a spear of stone, clear of the skiff's way. */
    private static void wreck(Brush brush, int sea) {
        BlockState plank = state(Blocks.DARK_OAK_PLANKS), rib = state(Blocks.DARK_OAK_LOG), sail = state(Blocks.GRAY_WOOL);
        for (int i = -10; i <= 10; i++) {
            int x = 54 + i, y = sea + 1 + (i + 10) / 5, half = 4 - Math.abs(i) / 4;
            for (int w = -half; w <= half; w++) {
                int up = y + Math.abs(w) / 2 + (w + half) / 4;
                if (i % 4 == 0 && Math.abs(w) == half)
                    brush.fill(x, x, up, up + 3, -12 + w, -12 + w, rib);
                else if (Math.floorMod(i * 5 + w * 3, 7) != 0)
                    brush.set(x, up, -12 + w, plank);
            }
        }
        for (int mast : new int[] {50, 58}) {
            brush.fill(mast, mast, sea + 3, sea + 14, -12, -12, rib);
            for (int w = -3; w <= 3; w++)
                for (int y = sea + 9; y <= sea + 13; y++)
                    if (w != 0 && Math.floorMod(mast + w * 3 + y * 5, 4) != 0)
                        brush.set(mast, y, -12 + w, sail);
        }
        for (int i = 0; i <= 12; i++)
            brush.fill(60 - i / 2, 61 - i / 2, sea - 4 + i, sea - 4 + i, -12, -11, state(Blocks.BLACKSTONE));
    }

    /**
     * A silver needle on the far shore, with a broken stair of marble winding up round it and a bridge of starlight to
     * the stair of the sky arena. The brush is at the needle.
     */
    static void spire(Brush brush, int sea, int top) {
        BlockState marble = state(Blocks.SMOOTH_QUARTZ), silver = state(Blocks.CALCITE);
        for (int x = -SHORE; x <= SHORE; x++)
            for (int z = -SHORE; z <= SHORE; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > SHORE)
                    continue;
                brush.set(x, sea, z, marble);
                for (int down = 1; down <= 6; down++)
                    brush.set(x, sea - down, z, state(Blocks.END_STONE));
                brush.clear(x, x, sea + 1, sea + 8, z, z);
            }
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                if (x * x + z * z <= 5)
                    brush.fill(x, x, sea + 1, top + 14 - (x * x + z * z) * 2, z, z, silver);
        brush.fill(0, 0, top + 15, top + 18, 0, 0, state(Blocks.CHISELED_SANDSTONE));
        brush.set(0, top + 19, 0, state(Blocks.OCHRE_FROGLIGHT));
        brush.set(1, top + 17, 0, state(Blocks.OCHRE_FROGLIGHT));

        // The climb rises half a block for each block of its arc and ends facing west
        int halves = (top - sea) * 2;
        int length = 0;
        for (int h = 0; h <= halves; length++)
            if (!gap(length))
                h++;
        double start = Math.PI - (length - 1) / (double) PATH;
        for (int u = 0, h = 0; u < length; u++) {
            // Every so often a gap to leap; the climb does not rise across it
            if (gap(u))
                continue;
            int y = sea + 1 + h / 2;
            BlockState step = state(Blocks.SMOOTH_QUARTZ_SLAB).setValue(SlabBlock.TYPE, h % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
            for (double a = start + u / (double) PATH; a < start + (u + 1.0) / PATH; a += .03)
                for (double r = PATH - 1; r <= PATH + 1; r += .5) {
                    int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
                    brush.set(x, y, z, step);
                    brush.clear(x, x, y + 1, y + 3, z, z);
                }
            if (u % 30 == 10)
                arch(brush, start + u / (double) PATH, y);
            h++;
        }
        // The landing at the head of the climb, and the starlight west to the arena's stair
        brush.fill(-PATH - 2, -PATH + 2, top, top, -2, 2, marble);
        brush.clear(-PATH - 2, -PATH + 2, top + 1, top + 4, -2, 2);
        for (int x = -PATH - 3; x >= -SPIRE_EAST + 3; x--)
            for (int z = -1; z <= 1; z++)
                brush.set(x, top, z, state(z == 0 && x % 8 == 0 ? Blocks.OCHRE_FROGLIGHT : Blocks.YELLOW_STAINED_GLASS));
        // A way through the stair's glass rail
        for (int z = -1; z <= 1; z++)
            brush.clear(-SPIRE_EAST + 3, -SPIRE_EAST + 3, top + 1, top + 3, z, z);
    }

    private static boolean gap(int u) {
        return u % 30 == 20 || u % 30 == 21;
    }

    private static void arch(Brush brush, double a, int y) {
        BlockState post = state(Blocks.CUT_SANDSTONE);
        for (double r : new double[] {PATH - 2, PATH + 2}) {
            int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r);
            brush.fill(x, x, y, y + 4, z, z, post);
        }
        for (double r = PATH - 2; r <= PATH + 2; r += .5)
            brush.set((int) Math.round(Math.cos(a) * r), y + 5, (int) Math.round(Math.sin(a) * r), post);
        brush.set((int) Math.round(Math.cos(a) * PATH), y + 5, (int) Math.round(Math.sin(a) * PATH), state(Blocks.OCHRE_FROGLIGHT));
    }
}
