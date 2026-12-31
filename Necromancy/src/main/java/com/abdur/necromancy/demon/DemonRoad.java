package com.abdur.necromancy.demon;

import com.abdur.necromancy.realm.Brush;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;

/** What stands along the road of Act II. Each place is drawn along the road: f runs onward, s to its right. */
final class DemonRoad {
    private final Brush brush;
    private final Direction ahead, right;
    private final int floor;

    private DemonRoad(Brush brush, int floor, Direction ahead) {
        this.brush = brush;
        this.floor = floor;
        this.ahead = ahead;
        this.right = ahead.getClockWise();
    }

    static void build(String id, Brush brush, int floor, Direction ahead, BlockPos back, BlockPos on) {
        DemonRoad road = new DemonRoad(brush, floor, ahead);
        // Where the road leaves each place, behind and ahead
        int half;
        switch (id) {
            case DemonStory.TRAIL -> {
                road.forest();
                half = 16;
            }
            case DemonStory.CAVERN -> {
                road.cavern();
                half = 46;
            }
            case DemonStory.GRAVEYARD -> {
                road.graveyard();
                half = 30;
            }
            case DemonStory.SHRINE -> {
                road.shrine();
                half = 16;
            }
            case DemonStory.BRIDGE -> {
                road.bridge();
                half = 27;
            }
            default -> {
                road.tower();
                half = 12;
            }
        }
        // The cave is long: its lamps reach a little farther than its mouths
        int reach = id.equals(DemonStory.CAVERN) ? 58 : 46;
        road.lamps(-half, back, reach);
        road.lamps(half, on, reach);
    }

    // ------------------------------------------------------------------ drawing

    private BlockPos at(int f, int s, int y) {
        return brush.at(ahead.getStepX() * f + right.getStepX() * s, y, ahead.getStepZ() * f + right.getStepZ() * s);
    }

    private void set(int f, int s, int y, BlockState state) {
        brush.set(ahead.getStepX() * f + right.getStepX() * s, y, ahead.getStepZ() * f + right.getStepZ() * s, state);
    }

    private void fill(int f1, int f2, int s1, int s2, int y1, int y2, BlockState state) {
        for (int f = f1; f <= f2; f++)
            for (int s = s1; s <= s2; s++)
                for (int y = y1; y <= y2; y++)
                    set(f, s, y, state);
    }

    private static BlockState of(Block block) {
        return block.defaultBlockState();
    }

    /** Level ground of the given stuff, cleared above and held up below. */
    private void ground(int radius, BlockState top, BlockState other) {
        for (int f = -radius; f <= radius; f++)
            for (int s = -radius; s <= radius; s++) {
                if (f * f + s * s > radius * radius)
                    continue;
                fill(f, f, s, s, floor + 1, floor + 18, of(Blocks.AIR));
                set(f, s, floor, Math.floorMod(f * 7 + s * 13 + f * s, 11) < 3 ? other : top);
                fill(f, f, s, s, floor - 4, floor - 1, of(Blocks.BLACKSTONE));
            }
    }

    /** Lantern posts from one end of a place towards the next, so that the way can be followed by eye. */
    private void lamps(int f, BlockPos to, int reach) {
        BlockPos from = at(f, 0, floor);
        double x = to.getX() - from.getX(), z = to.getZ() - from.getZ(), far = Math.hypot(x, z);
        if (far < 1)
            return;
        for (int step = 2; step < far - 10; step += 8) {
            int dx = (int) Math.round(from.getX() + x / far * step) - brush.centerX(),
                    dz = (int) Math.round(from.getZ() + z / far * step) - brush.centerZ();
            if (Math.hypot(dx, dz) > reach)
                break;
            int y = brush.surface(dx, dz);
            if (!brush.level().getFluidState(brush.at(dx, y - 1, dz)).isEmpty())
                brush.set(dx, y - 1, dz, of(Blocks.BLACKSTONE));
            brush.set(dx, y, dz, of(Blocks.NETHER_BRICK_FENCE));
            brush.set(dx, y + 1, dz, of(Blocks.NETHER_BRICK_FENCE));
            brush.set(dx, y + 2, dz, of(Blocks.LANTERN));
        }
    }

    /** A sign read by someone walking onward. */
    private void sign(int f, int s, int y, String key) {
        set(f, s, y - 1, of(Blocks.POLISHED_BLACKSTONE));
        set(f, s, y, of(Blocks.CRIMSON_SIGN).setValue(StandingSignBlock.ROTATION,
                RotationSegment.convertToSegment(ahead.getOpposite().toYRot())));
        if (brush.level().getBlockEntity(at(f, s, y)) instanceof SignBlockEntity sign) {
            SignText text = new SignText().setColor(DyeColor.WHITE).setHasGlowingText(true);
            for (int line = 0; line < 4; line++)
                text = text.setMessage(line, Component.translatable("sign.necromancy." + key + "." + line));
            sign.setText(text, true);
            sign.setWaxed(true);
        }
    }

    /** Lets bars and walls join up once all of them are in place. */
    private void connect(int f1, int f2, int s1, int s2, int y1, int y2) {
        for (int f = f1; f <= f2; f++)
            for (int s = s1; s <= s2; s++)
                for (int y = y1; y <= y2; y++) {
                    BlockPos pos = at(f, s, y);
                    BlockState state = brush.level().getBlockState(pos);
                    if (state.is(Blocks.IRON_BARS) || state.is(Blocks.RED_NETHER_BRICK_WALL))
                        brush.level().setBlock(pos, Block.updateFromNeighbourShapes(state, brush.level(), pos), Block.UPDATE_CLIENTS);
                }
    }

    private void gate(int f, int half, int height) {
        BlockState post = of(Blocks.STRIPPED_MANGROVE_LOG);
        for (int s : new int[] {-half, half})
            fill(f, f, s, s, floor + 1, floor + height, post);
        fill(f, f, -half - 1, half + 1, floor + height - 1, floor + height - 1, of(Blocks.RED_NETHER_BRICKS));
        fill(f, f, -half - 2, half + 2, floor + height + 1, floor + height + 1, of(Blocks.POLISHED_BLACKSTONE));
    }

    // ------------------------------------------------------------------ the Crimson Forest

    private void forest() {
        ground(22, of(Blocks.CRIMSON_NYLIUM), of(Blocks.NETHERRACK));
        fill(-16, 16, -2, 2, floor, floor, of(Blocks.COARSE_DIRT));
        gate(-10, 4, 7);
        sign(-8, 3, floor + 1, "crimson_forest");
        int[][] trees = {{-12, -10}, {-13, 9}, {-4, -11}, {-3, 12}, {5, -9}, {6, 9}, {12, -8}, {11, 11}, {0, -15}, {15, 6},
                {-7, -18}, {9, -19}, {-6, 19}, {13, 18}, {19, -12}, {-19, 12}};
        for (int i = 0; i < trees.length; i++)
            tree(trees[i][0], trees[i][1], 6 + i % 4);
        // An island torn loose, held by chains
        int top = floor + 20;
        for (int f = -5; f <= 5; f++)
            for (int s = -5; s <= 5; s++)
                for (int down = 0; down < 5; down++)
                    if (f * f + s * s <= (5 - down) * (5 - down))
                        set(4 + f, 14 + s, top - down, of(down == 0 ? Blocks.CRIMSON_NYLIUM : Blocks.BLACKSTONE));
        fill(3, 5, 13, 15, top + 1, top + 5, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
        fill(4, 4, 14, 14, top + 6, top + 6, of(Blocks.SHROOMLIGHT));
        for (int[] chain : new int[][] {{0, 14}, {8, 14}, {4, 10}, {4, 18}})
            fill(chain[0], chain[0], chain[1], chain[1], floor + 9, top - 2, of(Blocks.CHAIN));
    }

    private void tree(int f, int s, int height) {
        fill(f, f, s, s, floor - 1, floor + height, of(Blocks.CRIMSON_STEM));
        for (int a = -3; a <= 3; a++)
            for (int b = -3; b <= 3; b++)
                for (int y = -2; y <= 2; y++)
                    if (a * a + b * b + y * y * 3 <= 11 && !(a == 0 && b == 0 && y <= 0))
                        set(f + a, s + b, floor + height + y, of(Math.floorMod(a * 5 + b * 3 + y, 9) == 0
                                ? Blocks.SHROOMLIGHT : Blocks.NETHER_WART_BLOCK));
    }

    // ------------------------------------------------------------------ the Demon Cavern

    /** How far the passage swings aside at f. */
    private static int bend(int f) {
        return (int) Math.round(5 * Math.sin(Math.max(-38, Math.min(38, f)) * Math.PI / 38));
    }

    /** The height of the cave's floor at f: down to nine below in the middle. */
    private int depth(int f) {
        return floor - (int) Math.round(9 * Math.max(0, Math.cos(f * Math.PI / 76)));
    }

    /** Half the width of the passage at f: a great hall in the middle and two lesser ones. */
    private static double width(int f) {
        return 4 + 5 * Math.max(0, 1 - Math.abs(f) / 14.0) + 3 * Math.max(0, 1 - Math.abs(Math.abs(f) - 22) / 8.0);
    }

    private void cavern() {
        BlockState air = of(Blocks.AIR);
        for (int f = -37; f <= 37; f++) {
            int mid = bend(f), base = depth(f);
            double w = width(f), h = w * .75 + 1;
            for (int s = -13; s <= 13; s++)
                for (int up = -2; up <= (int) (h + 4); up++) {
                    double side = s / w, high = Math.max(0, up - 1) / h;
                    double wide = s / (w + 2.5), tall = Math.max(0, up - 1) / (h + 2.5);
                    if (wide * wide + tall * tall > 1)
                        continue;
                    if (up >= 1 && side * side + high * high <= 1)
                        set(f, mid + s, base + up, air);
                    else
                        set(f, mid + s, base + up, of(Math.floorMod(f * 3 + s * 5 + up * 7, 13) < 2 ? Blocks.NETHERRACK
                                : Math.floorMod(f + s * 3 + up, 17) == 0 ? Blocks.MAGMA_BLOCK : Blocks.BLACKSTONE));
                }
            // The dirt path of the story, never of magma
            fill(f, f, mid - 2, mid + 2, base, base, of(Blocks.COARSE_DIRT));
        }
        // Open cuttings at both mouths
        for (int end : new int[] {-1, 1})
            for (int d = 36; d <= 46; d++) {
                int f = end * d;
                fill(f, f, -4, 4, floor + 1, floor + 9, air);
                fill(f, f, -4, 4, floor - 4, floor - 1, of(Blocks.BLACKSTONE));
                fill(f, f, -4, 4, floor, floor, of(Blocks.COARSE_DIRT));
            }
        for (int f : new int[] {-30, -22, -13, -5, 5, 13, 22, 30}) {
            int reach = (int) width(f) - 1;
            crystal(f, bend(f) - reach, depth(f));
            crystal(f + 2, bend(f + 2) + (int) width(f + 2) - 1, depth(f + 2));
        }
        sign(-43, 3, floor + 1, "demon_cavern");
        gate(-39, 5, 7);
    }

    /** Blood-red crystals round a glowing heart. */
    private void crystal(int f, int s, int base) {
        set(f, s, base, of(Blocks.SHROOMLIGHT));
        fill(f, f, s, s, base + 1, base + 3, of(Blocks.RED_STAINED_GLASS));
        set(f + 1, s, base + 1, of(Blocks.RED_STAINED_GLASS));
        set(f - 1, s, base + 1, of(Blocks.REDSTONE_BLOCK));
    }

    // ------------------------------------------------------------------ the Soul Bone Graveyard and Soul Prison

    private void graveyard() {
        ground(30, of(Blocks.SOUL_SOIL), of(Blocks.BASALT));
        fill(-29, 29, -1, 1, floor, floor, of(Blocks.SOUL_SAND));
        sign(-27, 3, floor + 1, "soul_graveyard");
        BlockState bone = of(Blocks.BONE_BLOCK);
        for (int f = -18; f <= 18; f += 9)
            for (int i = 0; i <= 40; i++) {
                double a = Math.PI * i / 40;
                set(f, (int) Math.round(Math.cos(a) * 8), floor + 1 + (int) Math.round(Math.sin(a) * 9), bone);
            }
        // The spine over the ribs
        fill(-20, 20, 0, 0, floor + 10, floor + 10, bone);
        skull(-22, -13);
        skull(-10, 16);
        // The black cliff of the prison, with cages hanging before it over a trench of soul fire
        fill(-16, 16, -25, -22, floor + 1, floor + 14, of(Blocks.BLACKSTONE));
        for (int f = -16; f <= 16; f++)
            if (Math.floorMod(f, 5) == 0)
                fill(f, f, -25, -22, floor + 15, floor + 16, of(Blocks.BLACKSTONE));
        for (int f = -15; f <= 15; f++) {
            set(f, -19, floor, of(Blocks.SOUL_SOIL));
            set(f, -19, floor + 1, of(Blocks.SOUL_FIRE));
        }
        for (int f = -10; f <= 10; f += 10) {
            fill(f, f, -21, -18, floor + 12, floor + 12, of(Blocks.POLISHED_BLACKSTONE));
            fill(f, f, -19, -19, floor + 9, floor + 11, of(Blocks.CHAIN));
            fill(f - 1, f + 1, -20, -18, floor + 4, floor + 4, of(Blocks.POLISHED_BLACKSTONE));
            fill(f - 1, f + 1, -20, -18, floor + 8, floor + 8, of(Blocks.POLISHED_BLACKSTONE));
            for (int a = -1; a <= 1; a++)
                for (int b = -1; b <= 1; b++)
                    if (a != 0 || b != 0)
                        fill(f + a, f + a, -19 + b, -19 + b, floor + 5, floor + 7, of(Blocks.IRON_BARS));
            set(f, -19, floor + 7, of(Blocks.SOUL_LANTERN).setValue(LanternBlock.HANGING, true));
            connect(f - 1, f + 1, -20, -18, floor + 5, floor + 7);
        }
    }

    /** A giant's skull, hollow, with soul light behind its eyes. */
    private void skull(int f, int s) {
        BlockState bone = of(Blocks.BONE_BLOCK), air = of(Blocks.AIR);
        fill(f - 3, f + 3, s - 3, s + 3, floor + 1, floor + 6, bone);
        fill(f - 2, f + 2, s - 2, s + 2, floor + 1, floor + 5, air);
        // The face looks back along the road
        for (int eye : new int[] {-2, 1})
            fill(f - 3, f - 3, s + eye, s + eye + 1, floor + 3, floor + 4, air);
        fill(f - 3, f - 3, s - 1, s + 1, floor + 1, floor + 1, air);
        set(f, s, floor, of(Blocks.SOUL_SOIL));
        set(f, s, floor + 1, of(Blocks.SOUL_FIRE));
    }

    // ------------------------------------------------------------------ the Sacred Demon Shrine

    private void shrine() {
        ground(16, of(Blocks.BASALT), of(Blocks.BLACKSTONE));
        BlockState stone = of(Blocks.POLISHED_BLACKSTONE_BRICKS);
        // Three steps up to the platform
        for (int step = 0; step < 3; step++)
            fill(-9 + step, -9 + step, -3, 3, floor + 1, floor + 1 + step, stone);
        fill(-6, 8, -7, 7, floor + 1, floor + 3, stone);
        for (int f : new int[] {-4, 6})
            for (int s : new int[] {-5, 5})
                fill(f, f, s, s, floor + 4, floor + 8, of(Blocks.STRIPPED_MANGROVE_LOG));
        fill(-6, 8, -7, 7, floor + 9, floor + 9, of(Blocks.DEEPSLATE_TILES));
        fill(-4, 6, -5, 5, floor + 10, floor + 10, of(Blocks.DEEPSLATE_TILES));
        fill(-2, 4, -3, 3, floor + 11, floor + 11, of(Blocks.RED_NETHER_BRICKS));
        fill(1, 1, 0, 0, floor + 12, floor + 13, of(Blocks.SHROOMLIGHT));
        // The altar, its two torches and the edict
        fill(3, 3, -1, 1, floor + 4, floor + 4, of(Blocks.CHISELED_POLISHED_BLACKSTONE));
        for (int s : new int[] {-3, 3}) {
            set(3, s, floor + 4, of(Blocks.CHISELED_POLISHED_BLACKSTONE));
            set(3, s, floor + 5, of(Blocks.SOUL_TORCH));
        }
        set(3, 0, floor + 5, of(DemonStory.WAR_EDICT.get()));
        set(-4, 0, floor + 8, of(Blocks.SHROOMLIGHT));
        sign(-12, 4, floor + 1, "sacred_shrine");
    }

    // ------------------------------------------------------------------ the Blood Bridge

    private void bridge() {
        BlockState air = of(Blocks.AIR), rock = of(Blocks.BLACKSTONE), red = of(Blocks.RED_NETHER_BRICKS);
        for (int f = -23; f <= 23; f++)
            for (int s = -31; s <= 31; s++) {
                boolean wall = Math.abs(f) == 23 || Math.abs(s) == 31;
                fill(f, f, s, s, floor + 1, floor + 16, air);
                if (wall) {
                    for (int y = floor - 14; y <= floor; y++)
                        set(f, s, y, Math.floorMod(f * 5 + s + y * 3, 9) == 0 ? of(Blocks.MAGMA_BLOCK) : rock);
                } else {
                    set(f, s, floor - 14, rock);
                    set(f, s, floor - 13, of(Blocks.LAVA));
                    fill(f, f, s, s, floor - 12, floor, air);
                }
            }
        // The road in and out
        for (int end : new int[] {-1, 1})
            for (int d = 23; d <= 27; d++) {
                fill(end * d, end * d, -5, 5, floor, floor, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
                fill(end * d, end * d, -5, 5, floor + 1, floor + 10, air);
            }
        // Ledges and ladders, so that a fall is not the end of it
        for (int end : new int[] {-1, 1}) {
            fill(end * 21, end * 21, -15, 15, floor - 13, floor - 12, rock);
            fill(end * 22, end * 22, -15, 15, floor - 13, floor - 12, rock);
            Direction out = end < 0 ? ahead : ahead.getOpposite();
            for (int s : new int[] {-9, 9})
                for (int y = floor - 11; y <= floor; y++) {
                    set(end * 23, s, y, rock);
                    set(end * 22, s, y, of(Blocks.LADDER).setValue(LadderBlock.FACING, out));
                }
        }
        // Deck, arches and parapets
        for (int f = -22; f <= 22; f++) {
            fill(f, f, -5, 5, floor, floor, red);
            int arch = (int) Math.round(6 * Math.abs(Math.sin(f * Math.PI / 15)));
            for (int s : new int[] {-5, 5}) {
                fill(f, f, s, s, floor - 7 + arch, floor - 1, red);
                if (Math.floorMod(f, 15) == 0)
                    fill(f, f, s, s, floor - 13, floor - 1, of(Blocks.POLISHED_BLACKSTONE_BRICKS));
                set(f, s, floor + 1, of(Blocks.RED_NETHER_BRICK_WALL));
                if (Math.floorMod(f, 7) == 0) {
                    set(f, s, floor + 1, of(Blocks.POLISHED_BLACKSTONE));
                    set(f, s, floor + 2, of(Blocks.LANTERN));
                }
            }
        }
        connect(-22, 22, -5, 5, floor + 1, floor + 1);
        // War banners over the gulf
        for (int f : new int[] {-14, 0, 14})
            for (int s : new int[] {-7, 7}) {
                fill(f, f, s, s, floor - 2, floor + 9, of(Blocks.STRIPPED_MANGROVE_LOG));
                fill(f, f, s, s, floor - 1, floor - 1, rock);
                fill(f, f, s - Integer.signum(s), s - Integer.signum(s), floor - 1, floor - 1, rock);
                fill(f + 1, f + 3, s, s, floor + 6, floor + 9, of(Blocks.RED_WOOL));
                set(f, s, floor + 10, of(Blocks.SHROOMLIGHT));
            }
        sign(-26, 4, floor + 1, "blood_bridge");
    }

    // ------------------------------------------------------------------ the Demon Tower

    private void tower() {
        ground(12, of(Blocks.POLISHED_BLACKSTONE_BRICKS), of(Blocks.BLACKSTONE));
        BlockState wall = of(Blocks.POLISHED_BLACKSTONE_BRICKS), air = of(Blocks.AIR);
        int top = floor + 30;
        fill(-4, 4, -4, 4, floor + 1, top, wall);
        fill(-3, 3, -3, 3, floor + 1, top - 1, air);
        // Doors behind and ahead: the road runs through
        for (int f : new int[] {-4, 4})
            fill(f, f, -1, 1, floor + 1, floor + 4, air);
        BlockState ladder = of(Blocks.LADDER).setValue(LadderBlock.FACING, right.getOpposite());
        fill(0, 0, 3, 3, floor + 1, top, ladder);
        for (int y = floor + 6; y < top; y += 8) {
            set(-3, -3, y, of(Blocks.SHROOMLIGHT));
            set(3, -3, y, of(Blocks.SHROOMLIGHT));
        }
        // The turning ribbon
        for (int i = 0; i < 112; i++) {
            double a = i * Math.PI / 14;
            set((int) Math.round(Math.cos(a) * 7), (int) Math.round(Math.sin(a) * 7), floor + 6 + i / 4,
                    of(i % 7 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.PURPLE_STAINED_GLASS));
        }
        // The lookout and the spire
        for (int f = -5; f <= 5; f++)
            for (int s = -5; s <= 5; s++)
                if (Math.abs(f) == 5 || Math.abs(s) == 5) {
                    set(f, s, top, wall);
                    set(f, s, top + 1, of(Blocks.RED_NETHER_BRICK_WALL));
                }
        for (int f : new int[] {-4, 4})
            for (int s : new int[] {-4, 4})
                fill(f, f, s, s, top + 1, top + 4, of(Blocks.STRIPPED_MANGROVE_LOG));
        for (int step = 0; step < 6; step++)
            fill(-5 + step, 5 - step, -5 + step, 5 - step, top + 5 + step, top + 5 + step, of(Blocks.DEEPSLATE_TILES));
        fill(0, 0, 0, 0, top + 11, top + 14, of(Blocks.CRYING_OBSIDIAN));
        set(0, 0, top + 4, of(Blocks.SHROOMLIGHT));
        sign(-9, 3, floor + 1, "demon_tower");
        sign(2, 0, top + 1, "fortress");
    }
}
