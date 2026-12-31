package com.abdur.necromancy.temple;

import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.registry.ModAncient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * The buildings of the temple road. Each is drawn "along" the road and to its "side", so that it faces the traveller
 * whichever way the road runs. Nothing here holds treasure: the crystals are glass and the runes are clay.
 */
final class TemplePlaces {
    /** How far under the land the floor of the Crystal Cavern lies. */
    static final int CAVE_DEPTH = 18;

    private TemplePlaces() {
    }

    /** A brush turned to the road. */
    private record Road(Brush brush, Direction ahead) {
        int x(int along, int side) {
            return ahead.getStepX() * along + ahead.getClockWise().getStepX() * side;
        }

        int z(int along, int side) {
            return ahead.getStepZ() * along + ahead.getClockWise().getStepZ() * side;
        }

        void set(int along, int side, int y, BlockState state) {
            brush.set(x(along, side), y, z(along, side), state);
        }

        void fill(int along1, int along2, int side1, int side2, int y1, int y2, BlockState state) {
            for (int a = along1; a <= along2; a++)
                for (int s = side1; s <= side2; s++)
                    for (int y = y1; y <= y2; y++)
                        set(a, s, y, state);
        }
    }

    static void build(String id, Brush brush, int floor, Direction ahead) {
        Road road = new Road(brush, ahead);
        if (id.equals(TempleStory.GARDEN))
            garden(road, floor);
        else if (id.equals(TempleStory.CAVERN))
            cavern(road, floor);
        else if (id.equals(TempleStory.RUINS))
            ruins(road, floor);
        else if (id.equals(TempleStory.TEMPLE))
            temple(road, floor);
        else
            isles(brush, floor);
    }

    private static BlockState of(Block block) {
        return block.defaultBlockState();
    }

    private static BlockState leaves(Block block) {
        return block.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private static int noise(int x, int z, int of) {
        return Math.floorMod(x * 31 + z * 17 + x * z * 7, of);
    }

    // ------------------------------------------------------------------ the Sacred Garden

    private static void garden(Road road, int floor) {
        for (int a = -20; a <= 20; a++)
            for (int s = -20; s <= 20; s++) {
                int d = a * a + s * s;
                if (d > 400)
                    continue;
                road.fill(a, a, s, s, floor + 1, floor + 11, of(Blocks.AIR));
                road.fill(a, a, s, s, floor - 3, floor - 1, of(Blocks.DIRT));
                road.set(a, s, floor, of(noise(a, s, 4) == 0 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK));
                if (d > 9 && noise(a, s, 9) == 0)
                    road.set(a, s, floor + 1, of(Blocks.PINK_PETALS));
                else if (d > 225 && noise(a, s, 17) == 3)
                    road.set(a, s, floor + 1, of(Blocks.FLOWERING_AZALEA));
            }
        // Three clear springs
        for (int[] pool : new int[][] {{5, -8, 4}, {-7, 5, 3}, {10, 9, 3}}) {
            int r = pool[2];
            for (int a = -r - 1; a <= r + 1; a++)
                for (int s = -r - 1; s <= r + 1; s++) {
                    int d = a * a + s * s;
                    if (d > (r + 1) * (r + 1))
                        continue;
                    road.set(pool[0] + a, pool[1] + s, floor + 1, of(Blocks.AIR));
                    road.set(pool[0] + a, pool[1] + s, floor - 2, of(Blocks.STONE));
                    road.set(pool[0] + a, pool[1] + s, floor - 1, of(d <= r * r ? Blocks.WATER : Blocks.MOSSY_COBBLESTONE));
                    road.set(pool[0] + a, pool[1] + s, floor, of(d <= r * r ? Blocks.WATER : Blocks.MOSSY_COBBLESTONE));
                }
        }
        for (int[] tree : new int[][] {{-13, -7}, {-2, -14}, {13, -6}, {-12, 11}, {3, 15}, {15, 4}})
            cherry(road, tree[0], tree[1], floor);
        // A fallen arch for the young stags to leap
        for (int s = -3; s <= 3; s++)
            road.set(-3, s - 1, floor + (Math.abs(s) == 3 ? 1 : 2), of(Blocks.MOSSY_STONE_BRICKS));
        for (int s : new int[] {-4, 2})
            road.set(-3, s, floor + 1, of(Blocks.MOSSY_STONE_BRICKS));
        for (int[] lamp : new int[][] {{-17, -3}, {-17, 3}, {17, -3}, {17, 3}}) {
            road.fill(lamp[0], lamp[0], lamp[1], lamp[1], floor + 1, floor + 3, of(Blocks.MOSSY_COBBLESTONE_WALL));
            road.set(lamp[0], lamp[1], floor + 4, of(Blocks.SHROOMLIGHT));
        }
    }

    private static void cherry(Road road, int along, int side, int floor) {
        for (int a = -4; a <= 4; a++)
            for (int s = -4; s <= 4; s++)
                for (int y = -2; y <= 2; y++)
                    if (a * a + s * s + y * y * 4 <= 18)
                        road.set(along + a, side + s, floor + 6 + y, leaves(Blocks.CHERRY_LEAVES));
        road.fill(along, along, side, side, floor + 1, floor + 6, of(Blocks.CHERRY_LOG));
    }

    // ------------------------------------------------------------------ the Crystal Cavern

    private static void cavern(Road road, int floor) {
        int deep = floor - CAVE_DEPTH;
        chamber(road, 0, 0, deep, 14, 8, false);
        // The rot: a side pocket the Void has got into
        chamber(road, 0, 15, deep, 7, 5, true);
        // The way from the pocket into the great cave
        road.fill(-2, 2, 5, 13, deep + 1, deep + 4, of(Blocks.AIR));
        for (int a = -2; a <= 2; a++)
            for (int s = 5; s <= 13; s++)
                road.set(a, s, deep, of(noise(a, s, 3) == 0 ? Blocks.PURPLE_CONCRETE : Blocks.DEEPSLATE));
        // Clusters of crystal: emerald, sapphire and amethyst
        Block[] crystals = {Blocks.LIME_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS, Blocks.AMETHYST_BLOCK};
        int n = 0;
        for (int[] at : new int[][] {{-8, -7}, {-3, -11}, {6, -9}, {10, -3}, {8, 7}, {-9, 5}, {-2, 8}, {2, -3}}) {
            BlockState crystal = of(crystals[n++ % 3]);
            road.set(at[0], at[1], deep, of(Blocks.VERDANT_FROGLIGHT));
            road.fill(at[0], at[0], at[1], at[1], deep + 1, deep + 3 + n % 3, crystal);
            road.set(at[0] + 1, at[1], deep + 1, crystal);
            road.fill(at[0], at[0], at[1] + 1, at[1] + 1, deep + 1, deep + 2, crystal);
        }
        // Glassy pools
        for (int a = -5; a <= -1; a++)
            for (int s = -6; s <= -3; s++)
                road.set(a, s, deep, of(Blocks.WATER));
        stairway(road, -30, -12, floor, 1);
        stairway(road, 30, 12, floor, -1);
    }

    private static void chamber(Road road, int along, int side, int deep, int radius, int height, boolean rot) {
        for (int a = -radius - 2; a <= radius + 2; a++)
            for (int s = -radius - 2; s <= radius + 2; s++)
                for (int y = -2; y <= height + 2; y++) {
                    double flat = a * a + s * s, up = Math.max(0, y);
                    double inside = flat / (radius * radius) + up * up / (height * height);
                    double shell = flat / ((radius + 2) * (radius + 2)) + up * up / ((height + 2) * (height + 2));
                    if (shell > 1)
                        continue;
                    BlockState state;
                    if (inside <= 1 && y > 0)
                        state = of(Blocks.AIR);
                    else if (rot)
                        state = of(noise(a + y, s, 5) == 0 ? Blocks.PURPLE_CONCRETE : noise(a, s + y, 3) == 0 ? Blocks.BLACK_CONCRETE : Blocks.BLACKSTONE);
                    else
                        state = of(noise(a + y, s - y, 29) == 0 ? Blocks.OCHRE_FROGLIGHT : noise(a, s + y, 4) == 0 ? Blocks.TUFF : Blocks.DEEPSLATE);
                    road.set(along + a, side + s, deep + y, state);
                }
        if (rot)
            for (int[] at : new int[][] {{-3, 3}, {4, 2}, {0, 5}}) {
                road.fill(along + at[0], along + at[0], side + at[1], side + at[1], deep + 1, deep + 3, of(Blocks.PURPLE_STAINED_GLASS));
                road.set(along + at[0], side + at[1], deep, of(Blocks.PEARLESCENT_FROGLIGHT));
            }
    }

    /** A walled stair from the land down to the cave floor; {@code forward} is the way along the road it descends. */
    private static void stairway(Road road, int top, int bottom, int floor, int forward) {
        Direction up = forward > 0 ? road.ahead().getOpposite() : road.ahead();
        BlockState stair = of(Blocks.MOSSY_STONE_BRICK_STAIRS).setValue(StairBlock.FACING, up);
        for (int step = 0; step <= Math.abs(top - bottom); step++) {
            int a = top + step * forward, y = floor - step;
            for (int s = -2; s <= 2; s++) {
                road.set(a, s, y - 1, of(Blocks.CRACKED_STONE_BRICKS));
                if (Math.abs(s) == 2) {
                    road.fill(a, a, s, s, y, Math.min(floor + 1, y + 5), of(Blocks.MOSSY_STONE_BRICKS));
                } else {
                    road.set(a, s, y, stair);
                    road.fill(a, a, s, s, y + 1, y + 5, of(Blocks.AIR));
                }
            }
            if (step % 6 == 3)
                road.set(a, 2, y + 3, of(Blocks.SHROOMLIGHT));
        }
    }

    // ------------------------------------------------------------------ the Ancient Ruins

    private static void ruins(Road road, int floor) {
        for (int a = -24; a <= 26; a++)
            for (int s = -18; s <= 18; s++) {
                road.fill(a, a, s, s, floor + 1, floor + 14, of(Blocks.AIR));
                road.fill(a, a, s, s, floor - 3, floor - 1, of(Blocks.STONE));
                int pick = noise(a, s, 9);
                road.set(a, s, floor, of(pick == 0 ? Blocks.MOSS_BLOCK : pick < 3 ? Blocks.MOSSY_COBBLESTONE
                        : pick == 3 ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE));
            }
        // Sandstone colonnades along the road, some of them broken and hung with ivy
        for (int a = -22; a <= 6; a += 7)
            for (int s : new int[] {-9, 9}) {
                int height = 4 + noise(a, s, 6);
                road.fill(a, a, s, s, floor + 1, floor + height, of(Blocks.CUT_SANDSTONE));
                road.set(a, s, floor + height + 1, of(Blocks.CHISELED_SANDSTONE));
                for (Direction face : Direction.Plane.HORIZONTAL)
                    ivy(road, a, s, face, floor + height, floor + 1 + noise(a, s, 2));
            }
        // Two leaning watchtowers with a bridge between them
        for (int s : new int[] {-14, 14}) {
            for (int up = 1; up <= 12; up++)
                road.fill(-6 + up / 5, -3 + up / 5, s - 1, s + 1, floor + up, floor + up,
                        of(noise(up, s, 4) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.SANDSTONE));
            road.set(-4, s, floor + 13, of(Blocks.SHROOMLIGHT));
        }
        for (int s = -12; s <= 12; s++)
            road.fill(-4, -3, s, s, floor + 9, floor + 9, of(Blocks.JUNGLE_PLANKS));
        // Elder boughs over the courtyard
        for (int[] tree : new int[][] {{-18, -15}, {-16, 15}, {5, -15}, {7, 15}}) {
            for (int a = -3; a <= 3; a++)
                for (int s = -3; s <= 3; s++)
                    for (int y = -1; y <= 2; y++)
                        if (a * a + s * s + y * y * 3 <= 12)
                            road.set(tree[0] + a, tree[1] + s, floor + 9 + y, leaves(ModAncient.ELDER_LEAVES.get()));
            road.fill(tree[0], tree[0], tree[1], tree[1], floor + 1, floor + 9, of(Blocks.JUNGLE_LOG));
        }
        // The terraced plaza of the sentinels, before the way to the inner keep
        for (int a = 12; a <= 24; a++)
            for (int s = -11; s <= 11; s++) {
                boolean rim = a == 12 || a == 24 || Math.abs(s) == 11;
                road.set(a, s, floor, of(rim ? Blocks.CHISELED_STONE_BRICKS : noise(a, s, 4) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS));
            }
        for (int s : new int[] {-4, 4}) {
            road.fill(26, 26, s, s, floor + 1, floor + 7, of(Blocks.MOSSY_STONE_BRICKS));
            road.set(26, s, floor + 8, of(Blocks.SHROOMLIGHT));
        }
        road.fill(26, 26, -4, 4, floor + 7, floor + 7, of(Blocks.MOSSY_STONE_BRICKS));
    }

    /** Vines on one face of a column, from {@code top} down to {@code bottom}. */
    private static void ivy(Road road, int along, int side, Direction face, int top, int bottom) {
        Brush brush = road.brush();
        BlockState vine = of(Blocks.VINE).setValue(VineBlock.getPropertyForFace(face.getOpposite()), true);
        for (int y = bottom; y <= top; y++)
            brush.set(road.x(along, side) + face.getStepX(), y, road.z(along, side) + face.getStepZ(), vine);
    }

    // ------------------------------------------------------------------ the Forgotten Temple and the Hidden Sanctum

    private static void temple(Road road, int floor) {
        for (int a = -27; a <= 33; a++)
            for (int s = -13; s <= 13; s++) {
                road.fill(a, a, s, s, floor + 1, floor + 15, of(Blocks.AIR));
                road.fill(a, a, s, s, floor - 3, floor - 1, of(Blocks.STONE));
                road.set(a, s, floor, of(noise(a, s, 5) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS));
            }
        nave(road, floor);
        sanctum(road, floor);
    }

    private static void nave(Road road, int floor) {
        for (int a = -22; a <= 6; a++)
            for (int s = -9; s <= 9; s++) {
                if (Math.abs(s) == 9) {
                    boolean window = Math.floorMod(a, 7) == 3;
                    for (int y = 1; y <= 10; y++)
                        road.set(a, s, floor + y, of(window && y >= 5 && y <= 8 ? Blocks.LIME_STAINED_GLASS
                                : y == 4 ? Blocks.CHISELED_STONE_BRICKS : noise(a, y, 4) == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS));
                }
                // The vault, with slits that let the light in
                road.set(a, s, floor + 11, of(Math.floorMod(a, 7) == 3 && Math.abs(s) <= 2 ? Blocks.LIME_STAINED_GLASS : Blocks.STONE_BRICKS));
            }
        for (int a = -18; a <= 3; a += 7)
            for (int s : new int[] {-5, 5}) {
                road.fill(a, a, s, s, floor + 1, floor + 10, of(Blocks.STONE_BRICKS));
                road.set(a, s, floor + 1, of(Blocks.CHISELED_STONE_BRICKS));
                road.set(a, s, floor + 6, of(Blocks.VERDANT_FROGLIGHT));
            }
        // The open front
        for (int s = -9; s <= 9; s++)
            for (int y = 1; y <= 10; y++)
                if (Math.abs(s) > 3 || y > 7)
                    road.set(-23, s, floor + y, of(Math.abs(s) == 4 || y == 8 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS));
    }

    /** The murals, seven wide and six high, told from the top row down. */
    private static final String[][] MURALS = {
            // The Builders raise bookshelves under the oaks
            {"ggggggg", "gggwggg", "kkkgkkk", "rybgbyr", "kkkgkkk", "gbrgybg"},
            // They carve an emerald warrior to keep the roots
            {"wwwlwww", "wwlllww", "lwlylwl", "lllllll", "wwlwlww", "bbbbbbb"},
            // The Pact: the black winged serpent and the masked Builders pour a cage about the maw
            {"kwwkwwk", "kkwkwkk", "wkkkkkw", "wyppypw", "wypkpyw", "bybbbyb"},
            // The sun devoured, and the Leviathan rising
            {"wkkkkkw", "kkyyykk", "kkykykk", "wkkpkkw", "wwwwppw", "bpppppb"}};

    private static BlockState paint(char c) {
        return of(switch (c) {
            case 'g' -> Blocks.GREEN_TERRACOTTA;
            case 'l' -> Blocks.LIME_TERRACOTTA;
            case 'k' -> Blocks.BLACK_TERRACOTTA;
            case 'p' -> Blocks.PURPLE_TERRACOTTA;
            case 'y' -> Blocks.YELLOW_TERRACOTTA;
            case 'r' -> Blocks.RED_TERRACOTTA;
            case 'b' -> Blocks.BROWN_TERRACOTTA;
            default -> Blocks.WHITE_TERRACOTTA;
        });
    }

    private static void sanctum(Road road, int floor) {
        // Three skins of wall: dressed stone outside, a heart that cannot be broken, pale limestone within
        for (int a = 7; a <= 29; a++)
            for (int s = -12; s <= 12; s++) {
                BlockState wall = null;
                if (a == 7 || a == 29 || Math.abs(s) == 12)
                    wall = of(Blocks.MOSSY_STONE_BRICKS);
                else if (a == 8 || a == 28 || Math.abs(s) == 11)
                    wall = of(Blocks.REINFORCED_DEEPSLATE);
                else if (Math.abs(s) == 10)
                    wall = of(Blocks.CALCITE);
                if (wall != null)
                    road.fill(a, a, s, s, floor + 1, floor + 10, wall);
                else
                    road.set(a, s, floor, of(Blocks.SMOOTH_SANDSTONE));
                // The roof, cracked open in the middle
                if ((a - 18) * (a - 18) + s * s > 10)
                    road.set(a, s, floor + 11, of(Blocks.CALCITE));
            }
        // The round door, and the one that leads on to open air
        for (int s = -2; s <= 2; s++)
            for (int y = 1; y <= 5; y++) {
                if (Math.abs(s) == 2 && (y == 1 || y == 5))
                    continue;
                road.set(7, s, floor + y, of(Blocks.AIR));
                road.set(8, s, floor + y, TempleStory.SANCTUM_DOOR.get().defaultBlockState());
                road.set(28, s, floor + y, TempleStory.SANCTUM_DOOR.get().defaultBlockState());
                road.set(29, s, floor + y, of(Blocks.AIR));
            }
        for (int s : new int[] {-4, 4}) {
            road.set(7, s, floor + 4, of(Blocks.VERDANT_FROGLIGHT));
            road.set(29, s, floor + 4, of(Blocks.VERDANT_FROGLIGHT));
        }
        // Murals: one on each side wall, two on the far wall
        for (int panel = 0; panel < 4; panel++) {
            for (int row = 0; row < 6; row++)
                for (int col = 0; col < 7; col++) {
                    BlockState tile = paint(MURALS[panel][row].charAt(col));
                    int y = floor + 8 - row;
                    switch (panel) {
                        case 0 -> road.set(15 + col, -10, y, tile);
                        case 1 -> road.set(21 - col, 10, y, tile);
                        case 2 -> road.set(28, -9 + col, y, tile);
                        default -> road.set(28, 3 + col, y, tile);
                    }
                }
            int along = panel < 2 ? 18 : 27, side = panel == 0 ? -9 : panel == 1 ? 9 : panel == 2 ? -6 : 6;
            road.set(along, side, floor + 1, TempleStory.MURAL.get().defaultBlockState().setValue(MuralBlock.PANEL, panel));
        }
        for (int[] corner : new int[][] {{10, -8}, {10, 8}, {26, -8}, {26, 8}}) {
            road.fill(corner[0], corner[0], corner[1], corner[1], floor + 1, floor + 3, of(Blocks.CHISELED_SANDSTONE));
            road.set(corner[0], corner[1], floor + 4, of(Blocks.PEARLESCENT_FROGLIGHT));
        }
    }

    // ------------------------------------------------------------------ the floating islands

    /** A great island with a way up to it, two lesser ones and a drifting monolith. */
    private static void isles(Brush brush, int floor) {
        for (int step = 0; step < 15; step++) {
            double a = step * .45;
            int x = (int) Math.round(Math.cos(a) * 9), z = (int) Math.round(Math.sin(a) * 9);
            brush.fill(x, x + 1, floor + 1 + step, floor + 1 + step, z, z + 1, of(Blocks.MOSSY_COBBLESTONE));
        }
        island(brush, 0, floor + 16, 0, 7);
        cherry(new Road(brush, Direction.EAST), -2, -2, floor + 16);
        island(brush, 14, floor + 24, -9, 4);
        island(brush, -13, floor + 21, 10, 5);
        for (int y = 14; y <= 22; y++)
            brush.fill(-14, -13, floor + y, floor + y, -12, -11,
                    of(y == 17 || y == 20 ? Blocks.VERDANT_FROGLIGHT : Blocks.POLISHED_GRANITE));
    }

    private static void island(Brush brush, int cx, int y, int cz, int radius) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > radius)
                    continue;
                brush.set(cx + x, y, cz + z, of(noise(x, z, 3) == 0 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK));
                int depth = 1 + (int) ((radius - d) * .8);
                for (int down = 1; down <= depth; down++)
                    brush.set(cx + x, y - down, cz + z, of(down == 1 ? Blocks.DIRT : Blocks.STONE));
            }
        // A fall of water off the rim, into the air
        BlockPos spring = brush.at(cx, y, cz + radius);
        brush.set(cx, y, cz + radius, of(Blocks.WATER));
        brush.level().scheduleTick(spring, Fluids.WATER, 5);
        // Trailing vines on the west and east edges
        for (int side : new int[] {-1, 1}) {
            BlockState vine = of(Blocks.VINE).setValue(VineBlock.getPropertyForFace(side < 0 ? Direction.EAST : Direction.WEST), true);
            for (int down = 0; down <= 4; down++)
                brush.set(cx + side * (radius + 1), y - down, cz, vine);
        }
    }
}
