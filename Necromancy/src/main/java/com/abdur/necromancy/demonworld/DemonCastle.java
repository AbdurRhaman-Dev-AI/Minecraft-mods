package com.abdur.necromancy.demonworld;

import com.abdur.necromancy.realm.Brush;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The General's castle around the war court: a moat, a curtain wall with a gatehouse and great towers, a keep of four
 * floors behind the throne, barracks, a storehouse and gardens of red trees. The court itself is left as it is.
 */
public final class DemonCastle {
    /** The outer face of the curtain wall, counted from the middle. */
    public static final int HALF = 56;
    private static final int COURT = 32, WALL_HEIGHT = 14, MOAT = 6;

    private DemonCastle() {
    }

    private static BlockState of(Block block) {
        return block.defaultBlockState();
    }

    public static void build(Brush brush, int floor) {
        ground(brush, floor);
        moat(brush, floor);
        approach(brush, floor);
        walls(brush, floor);
        for (int x : new int[] {-HALF + 3, HALF - 3})
            for (int z : new int[] {-HALF + 3, HALF - 3})
                tower(brush, floor, x, z, 5, 28);
        for (int x : new int[] {-HALF + 2, HALF - 2})
            tower(brush, floor, x, 0, 4, 21);
        gatehouse(brush, floor);
        keep(brush, floor);
        hall(brush, floor, -47, -35, "armory");
        hall(brush, floor, 35, 47, "supplies");
        gardens(brush, floor);
    }

    private static void ground(Brush brush, int floor) {
        BlockState paving = of(Blocks.POLISHED_BLACKSTONE_BRICKS), road = of(Blocks.DEEPSLATE_TILES),
                grass = of(DemonWorld.MOSS.get()), rock = of(Blocks.BLACKSTONE);
        for (int x = -HALF; x <= HALF; x++)
            for (int z = -HALF; z <= HALF; z++) {
                if (x * x + z * z <= COURT * COURT)
                    continue;
                brush.clear(x, x, floor + 1, floor + 40, z, z);
                boolean walk = Math.abs(x) <= 4 && z > 0 || Math.abs(x) > HALF - 8 || Math.abs(z) > HALF - 8
                        || Math.abs(x) >= 34 && Math.abs(z) <= 32;
                brush.set(x, floor, z, Math.abs(x) <= 3 && z > 0 ? road : walk ? paving : grass);
                DemonBuild.footing(brush, x, floor, z, rock, 48);
            }
    }

    private static void moat(Brush brush, int floor) {
        BlockState rock = of(Blocks.BLACKSTONE), water = of(Blocks.WATER), silt = of(DemonWorld.SILT.get());
        int far = HALF + MOAT + 1;
        for (int x = -far; x <= far; x++)
            for (int z = -far; z <= far; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                if (ring <= HALF)
                    continue;
                brush.clear(x, x, floor + 1, floor + 20, z, z);
                if (ring == far) {
                    brush.set(x, floor, z, rock);
                    DemonBuild.footing(brush, x, floor, z, rock, 48);
                    continue;
                }
                // The bridge to the gate
                brush.set(x, floor, z, z > 0 && Math.abs(x) <= 4 ? of(Blocks.DEEPSLATE_TILES) : Blocks.AIR.defaultBlockState());
                if (z > 0 && Math.abs(x) == 4)
                    brush.set(x, floor + 1, z, of(Blocks.NETHER_BRICK_FENCE));
                brush.fill(x, x, floor - 3, floor - 1, z, z, water);
                brush.set(x, floor - 4, z, silt);
                brush.set(x, floor - 5, z, rock);
            }
    }

    /** A stepped route from the moat bridge down to the surrounding land. */
    private static void approach(Brush brush, int floor) {
        int start = HALF + MOAT + 1, length = 16;
        int end = Math.max(brush.level().getSeaLevel(), brush.surface(0, start + length) - 1);
        end = Math.max(floor - length, Math.min(floor + length, end));
        BlockState paving = of(Blocks.DEEPSLATE_TILES), rock = of(Blocks.BLACKSTONE);
        for (int step = 1; step <= length; step++) {
            int y = floor + Math.round((end - floor) * step / (float) length);
            int z = start + step;
            for (int x = -3; x <= 3; x++) {
                brush.clear(x, x, y + 1, y + 4, z, z);
                brush.set(x, y, z, paving);
                DemonBuild.footing(brush, x, y, z, rock, 48);
            }
        }
    }

    private static void walls(Brush brush, int floor) {
        BlockState black = of(Blocks.POLISHED_BLACKSTONE_BRICKS), red = of(Blocks.RED_NETHER_BRICKS), light = of(Blocks.SHROOMLIGHT);
        for (int a = -HALF; a <= HALF; a++)
            for (int depth = 0; depth < 4; depth++) {
                int in = HALF - depth;
                for (int[] at : new int[][] {{a, -in}, {a, in}, {-in, a}, {in, a}}) {
                    int x = at[0], z = at[1];
                    brush.fill(x, x, floor + 1, floor + WALL_HEIGHT, z, z, black);
                    brush.set(x, floor + WALL_HEIGHT - 3, z, red);
                    if (depth == 0 && Math.floorMod(a, 3) != 0 || depth == 3)
                        brush.set(x, floor + WALL_HEIGHT + 1, z, depth == 3 ? of(Blocks.NETHER_BRICK_FENCE) : black);
                    if (depth == 3 && Math.floorMod(a, 9) == 0)
                        brush.set(x, floor + WALL_HEIGHT + 2, z, light);
                }
            }
    }

    /** A square tower of floors, each with its windows, under a tiered roof. */
    private static void tower(Brush brush, int floor, int cx, int cz, int half, int height) {
        BlockState black = of(Blocks.POLISHED_BLACKSTONE_BRICKS), red = of(Blocks.RED_NETHER_BRICKS), plank = of(Blocks.DARK_OAK_PLANKS),
                pane = of(Blocks.RED_STAINED_GLASS), air = of(Blocks.AIR);
        int top = floor + height;
        for (int x = -half; x <= half; x++)
            for (int z = -half; z <= half; z++) {
                boolean wall = Math.abs(x) == half || Math.abs(z) == half;
                for (int y = floor + 1; y <= top; y++) {
                    int up = (y - floor) % 7;
                    BlockState state = up == 0 ? (wall ? red : plank) : !wall ? air
                            : (up == 3 || up == 4) && (x == 0 || z == 0) ? pane : black;
                    brush.set(cx + x, y, cz + z, state);
                }
            }
        roof(brush, cx - half, cx + half, cz - half, cz + half, top + 1);
        // Doors towards the middle of the castle, a ladder up, and a chest on the upper floor
        // (a little off the middle where the curtain wall would otherwise stand in the way)
        int side = -Integer.signum(cx), shift = -Integer.signum(cz) * 2;
        for (int y = 1; y <= 3; y++)
            brush.set(cx + side * half, floor + y, cz + shift, air);
        BlockState ladder = of(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH);
        brush.fill(cx + 1, cx + 1, floor + 1, floor + (height / 7) * 7, cz - half + 1, cz - half + 1, ladder);
        for (int y = 7; y <= height; y += 7)
            brush.set(cx, floor + y, cz, of(Blocks.SHROOMLIGHT));
        DemonBuild.chest(brush, cx - half + 1, floor + (height / 7 - 1) * 7 + 1, cz, Direction.EAST, height > 24 ? "armory" : "supplies");
    }

    /** Roof tiers that step inward, with red eaves. */
    private static void roof(Brush brush, int x1, int x2, int z1, int z2, int y) {
        BlockState tile = of(Blocks.DEEPSLATE_TILES), eave = of(Blocks.RED_NETHER_BRICK_SLAB);
        brush.fill(x1 - 1, x2 + 1, y, y, z1 - 1, z2 + 1, eave);
        int level = y;
        while (x1 <= x2 && z1 <= z2) {
            brush.fill(x1, x2, level, level, z1, z2, tile);
            x1 += 2;
            x2 -= 2;
            z1 += 2;
            z2 -= 2;
            level++;
        }
        brush.set((x1 + x2) / 2, level, (z1 + z2) / 2, of(Blocks.SHROOMLIGHT));
    }

    private static void gatehouse(Brush brush, int floor) {
        for (int x : new int[] {-10, 10})
            tower(brush, floor, x, HALF - 3, 4, 21);
        BlockState black = of(Blocks.POLISHED_BLACKSTONE_BRICKS);
        brush.fill(-5, 5, floor + 1, floor + 18, HALF - 6, HALF, black);
        brush.clear(-3, 3, floor + 1, floor + 9, HALF - 6, HALF);
        roof(brush, -5, 5, HALF - 6, HALF, floor + 19);
        for (int x : new int[] {-4, 4}) {
            brush.fill(x, x, floor + 9, floor + 15, HALF + 1, HALF + 1, of(Blocks.RED_WOOL));
            brush.set(x, floor + 5, HALF - 3, of(Blocks.SHROOMLIGHT));
        }
        // The raised portcullis
        brush.fill(-3, 3, floor + 8, floor + 9, HALF - 1, HALF - 1, of(Blocks.IRON_BARS));
    }

    /** Four floors behind the throne: a hall, an armoury, sleeping rooms and the treasury at the top. */
    private static void keep(Brush brush, int floor) {
        int x1 = -26, x2 = 26, z1 = -50, z2 = -34, floors = 4, storey = 7;
        int top = floor + floors * storey;
        BlockState black = of(Blocks.POLISHED_BLACKSTONE_BRICKS), red = of(Blocks.RED_NETHER_BRICKS), plank = of(Blocks.DARK_OAK_PLANKS),
                pane = of(Blocks.RED_STAINED_GLASS), carpet = of(Blocks.RED_CARPET), light = of(Blocks.SHROOMLIGHT), air = of(Blocks.AIR);
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) {
                boolean wall = x == x1 || x == x2 || z == z1 || z == z2;
                boolean post = Math.floorMod(x - x1, 13) == 0;
                for (int y = floor + 1; y <= top; y++) {
                    int up = (y - floor) % storey;
                    BlockState state = up == 0 ? (wall ? red : post && z % 4 == 0 ? light : plank)
                            : !wall ? air : post ? red : (up >= 3 && up <= 4) && (x + z & 3) < 2 ? pane : black;
                    brush.set(x, y, z, state);
                }
            }
        roof(brush, x1, x2, z1, z2, top + 1);
        // The great door and the ladders
        brush.clear(-2, 2, floor + 1, floor + 5, z2, z2);
        BlockState ladder = of(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH);
        for (int x : new int[] {x1 + 6, x2 - 6})
            brush.fill(x, x, floor + 1, floor + (floors - 1) * storey, z1 + 1, z1 + 1, ladder);
        for (int level = 0; level < floors; level++) {
            int y = floor + level * storey + 1;
            for (int x : new int[] {-13, 0, 13})
                brush.set(x, y + storey - 2, -42, of(Blocks.SOUL_LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            brush.fill(-2, 2, y, y, -47, z2 - 1, carpet);
            switch (level) {
                case 0 -> {
                    for (int x : new int[] {-20, -12, 12, 20}) {
                        brush.fill(x, x, y, y + 5, -42, -42, of(Blocks.STRIPPED_MANGROVE_LOG));
                        brush.fill(x, x, y, y, -38, -38, of(Blocks.BARREL));
                    }
                    DemonBuild.chest(brush, -24, y, -36, Direction.EAST, "supplies");
                    DemonBuild.chest(brush, 24, y, -36, Direction.WEST, "supplies");
                }
                case 1 -> {
                    for (int x = -22; x <= 22; x += 4)
                        brush.set(x, y, -36, x % 8 == 2 || x % 8 == -2 ? of(Blocks.ANVIL) : of(Blocks.SMITHING_TABLE));
                    for (int x : new int[] {-18, -9, 9, 18})
                        DemonBuild.chest(brush, x, y, z1 + 1, Direction.SOUTH, "armory");
                }
                case 2 -> {
                    for (int x = -20; x <= 20; x += 5)
                        if (Math.abs(x) > 3) {
                            brush.fill(x, x + 1, y, y, -46, -44, of(Blocks.RED_WOOL));
                            brush.fill(x, x + 1, y, y, -47, -47, of(Blocks.DARK_OAK_SLAB));
                            brush.fill(x, x, y, y + 1, -38, -38, of(Blocks.BOOKSHELF));
                        }
                    DemonBuild.chest(brush, -23, y, -40, Direction.EAST, "house");
                    DemonBuild.chest(brush, 23, y, -40, Direction.WEST, "house");
                }
                default -> {
                    for (int x : new int[] {-16, -12, -8, 8, 12, 16}) {
                        DemonBuild.chest(brush, x, y, z1 + 1, Direction.SOUTH, "treasury");
                        brush.set(x, y, -36, of(Blocks.GILDED_BLACKSTONE));
                    }
                    brush.fill(-3, 3, y, y, z1 + 1, z1 + 2, of(Blocks.GOLD_BLOCK));
                }
            }
        }
        // Two high turrets at the back corners of the keep
        for (int x : new int[] {x1, x2})
            tower(brush, floor, x, z1 + 3, 4, 35);
    }

    /** A long hall along the side of the court, door towards it. */
    private static void hall(Brush brush, int floor, int x1, int x2, String table) {
        BlockState black = of(Blocks.POLISHED_BLACKSTONE_BRICKS), beam = of(Blocks.STRIPPED_MANGROVE_LOG),
                wall = of(Blocks.RED_TERRACOTTA), air = of(Blocks.AIR);
        for (int x = x1; x <= x2; x++)
            for (int z = -22; z <= 22; z++) {
                boolean edge = x == x1 || x == x2 || Math.abs(z) == 22;
                brush.set(x, floor, z, of(Blocks.DARK_OAK_PLANKS));
                for (int up = 1; up <= 6; up++)
                    brush.set(x, floor + up, z, !edge ? air : (x == x1 || x == x2) && z % 6 == 0 ? beam : up == 1 ? black : wall);
            }
        roof(brush, x1, x2, -22, 22, floor + 7);
        int front = x1 < 0 ? x2 : x1, back = x1 < 0 ? x1 + 1 : x2 - 1;
        brush.clear(front, front, floor + 1, floor + 4, -2, 2);
        Direction face = x1 < 0 ? Direction.EAST : Direction.WEST;
        for (int z = -18; z <= 18; z += 6) {
            if (table.equals("armory")) {
                brush.set(back + face.getStepX(), floor + 1, z + 2, of(Blocks.RED_WOOL));
                brush.set(back, floor + 1, z + 2, of(Blocks.DARK_OAK_SLAB));
            } else {
                brush.fill(back, back, floor + 1, floor + 2, z + 1, z + 2, of(Blocks.BARREL));
                brush.set(back + face.getStepX(), floor + 1, z + 2, of(Blocks.HAY_BLOCK));
            }
            DemonBuild.chest(brush, back, floor + 1, z, face, table);
            brush.set((x1 + x2) / 2, floor + 6, z, of(Blocks.SHROOMLIGHT));
        }
    }

    private static void gardens(Brush brush, int floor) {
        var random = brush.level().getRandom();
        for (int[] at : new int[][] {{-38, 36}, {38, 36}, {-22, 42}, {22, 42}, {-40, -40}, {40, -40}}) {
            brush.fill(at[0], at[0] + 1, floor, floor, at[1], at[1] + 1, of(DemonWorld.MOSS.get()));
            DemonworldTreeFeature.grow(brush.level(), brush.at(at[0], floor + 1, at[1]), random);
        }
        for (int x = -30; x <= 30; x += 4)
            for (int z = 36; z <= 46; z += 5)
                if (Math.abs(x) > 5 && brush.level().getBlockState(brush.at(x, floor + 1, z)).isAir())
                    brush.set(x, floor + 1, z, of(DemonWorld.LANTERN.get()));
    }
}
