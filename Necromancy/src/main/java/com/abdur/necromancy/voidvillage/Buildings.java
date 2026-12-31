package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.voidvillage.Canvas.Frame;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;

/** The structure catalogue. Every building stands on the frame's floor with its door in the front wall. */
final class Buildings {
    private final Theme theme;
    private final Random random;

    Buildings(Theme theme, Random random) {
        this.theme = theme;
        this.random = random;
    }

    // ------------------------------------------------------------------ shared pieces

    private BlockState wall() {
        if (theme == Theme.ANCIENT && random.nextInt(5) == 0)
            return VVBlocks.CRACKED.get().defaultBlockState();
        return VVBlocks.BRICKS.state();
    }

    private static BlockState beam(Direction.Axis axis) {
        return VVBlocks.BEAM.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
    }

    private static BlockState hedge() {
        return ModVoid.VOID_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    private BlockState shutter(Direction facing) {
        return Blocks.WARPED_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, facing).setValue(TrapDoorBlock.OPEN, true);
    }

    /**
     * Layered walls: a dark foundation course, a floor, brick or plank infill, corner posts, a beam course under the
     * eaves and air inside.
     */
    private void shell(Frame f, int w, int d, int from, int h, boolean timber) {
        for (int a = -w; a <= w; a++)
            for (int b = -d; b <= d; b++) {
                boolean wa = Math.abs(a) == w, wb = Math.abs(b) == d;
                f.set(a, from, b, wa || wb ? VVBlocks.DARK.state() : VVBlocks.PLANKS.state());
                for (int up = from + 1; up <= from + h; up++) {
                    BlockState state = Blocks.AIR.defaultBlockState();
                    if (wa && wb)
                        state = beam(Direction.Axis.Y);
                    else if (wa || wb) {
                        if (up == from + h)
                            state = beam(wa ? f.front().getAxis() : f.right().getAxis());
                        else if (up == from + 1)
                            state = theme == Theme.ANCIENT ? VVBlocks.COBBLE.state() : VVBlocks.DARK.state();
                        else
                            state = timber ? VVBlocks.PLANKS.state() : wall();
                    }
                    f.set(a, up, b, state);
                }
            }
    }

    /** A two high window with a sill, shutters and sometimes a planter. {@code out} is the way the wall faces. */
    private void window(Frame f, int a, int up, int b, Direction out) {
        boolean alongA = out.getAxis() == f.front().getAxis();
        for (int i = 0; i < 2; i++)
            f.set(a, up + i, b, VVBlocks.PANE.get().defaultBlockState());
        BlockPos outside = f.pos(a, up, b).relative(out);
        Canvas canvas = f.canvas();
        canvas.set(outside.below(), Canvas.upsideDown(VVBlocks.DARK, out.getOpposite()));
        Direction side = alongA ? f.right() : f.front();
        for (Direction s : new Direction[] {side, side.getOpposite()}) {
            BlockPos beside = outside.relative(s);
            canvas.set(beside, shutter(out));
            canvas.set(beside.above(), shutter(out));
        }
        if (random.nextInt(3) == 0)
            canvas.set(outside, Blocks.POTTED_ALLIUM.defaultBlockState());
    }

    /** A gable roof over a wing of half width {@code w}: stepped eaves, coloured verges, filled gable ends. */
    private void gable(Frame f, int w, int d, int base) {
        for (int a = -w - 1; a <= w + 1; a++) {
            int y = base + w - Math.abs(a);
            for (int b = -d - 1; b <= d + 1; b++) {
                VVBlocks.Family family = Math.abs(b) == d + 1 || Math.abs(a) == w + 1 ? theme.trim() : VVBlocks.ROOF;
                if (theme == Theme.ANCIENT && Math.abs(b) < d && random.nextInt(14) == 0)
                    family = VVBlocks.COBBLE;
                f.set(a, y, b, a == 0 ? family.state() : Canvas.stair(family, a < 0 ? f.right() : f.left()));
                if (a == 0)
                    f.set(a, y + 1, b, Canvas.slab(theme.trim(), false));
            }
            if (Math.abs(a) < w)
                for (int up = base; up < y; up++)
                    for (int b : new int[] {-d, d})
                        f.set(a, up, b, up == base ? beam(f.right().getAxis()) : VVBlocks.PLANKS.state());
        }
        // A tie beam across the eaves, for the room's lamp to hang from
        if (w >= 3)
            f.fill(-w + 1, w - 1, base, base, 0, 0, beam(f.right().getAxis()));
        for (int b : new int[] {-d, d})
            if (w >= 3)
                f.set(0, base + 2, b, VVBlocks.PANE.get().defaultBlockState());
    }

    /** A pointed roof on a square of half width {@code r}. */
    private void spire(Frame f, int r, int base, BlockState tip) {
        for (int k = 0; k <= r + 1; k++) {
            int s = r + 1 - k;
            VVBlocks.Family family = k == 0 ? theme.trim() : VVBlocks.ROOF;
            for (int a = -s; a <= s; a++)
                for (int b = -s; b <= s; b++) {
                    if (Math.max(Math.abs(a), Math.abs(b)) != s)
                        continue;
                    Direction up = Math.abs(a) == s ? (a < 0 ? f.right() : f.left()) : (b < 0 ? f.front() : f.back());
                    f.set(a, base + k - 1, b, s == 0 ? family.state() : Canvas.stair(family, up));
                }
        }
        f.set(0, base + r + 1, 0, VVBlocks.FENCE.get().defaultBlockState());
        f.set(0, base + r + 2, 0, tip);
    }

    /** The door with its porch roof, step and lanterns. */
    private void entrance(Frame f, int a, int d) {
        f.canvas().door(f.pos(a, 1, d), f.back());
        f.set(a, 0, d + 1, VVBlocks.DARK.state());
        f.set(a, 3, d, beam(f.right().getAxis()));
        for (int i = -1; i <= 1; i++)
            f.set(a + i, 4, d + 1, Canvas.slab(theme.trim(), false));
        f.set(a - 1, 3, d + 1, VVBlocks.LANTERN_WARM.get().defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
        for (int up = 1; up <= 3; up++)
            f.set(a, up, d + 1, Blocks.AIR.defaultBlockState());
    }

    private void banner(Frame f, int a, int up, int wallB) {
        f.set(a, up, wallB + 1, theme.banner().defaultBlockState().setValue(WallBannerBlock.FACING, f.front()));
    }

    /** Table, chair, shelves, rug and lamp: what makes a room lived in. {@code w} and {@code d} are inner half widths. */
    private void furnish(Frame f, int w, int d, int floor, int ceiling) {
        for (int a = -1; a <= 0; a++)
            for (int b = -1; b <= 0; b++)
                f.set(a, floor + 1, b, theme.carpet().defaultBlockState());
        f.set(w, floor + 1, 0, VVBlocks.FENCE.get().defaultBlockState());
        f.set(w, floor + 2, 0, Blocks.WARPED_PRESSURE_PLATE.defaultBlockState());
        f.set(w, floor + 1, -1, Canvas.stair(VVBlocks.PLANKS, f.back()));
        f.set(w, floor + 1, -d, random.nextBoolean() ? Blocks.BOOKSHELF.defaultBlockState() : Blocks.CRAFTING_TABLE.defaultBlockState());
        f.set(w, floor + 2, -d, random.nextBoolean() ? Blocks.FLOWER_POT.defaultBlockState() : VVBlocks.LANTERN_PURPLE.get().defaultBlockState());
        f.canvas().hanging(f.pos(0, ceiling, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A bed against the back wall with its head to the back, at column {@code a}. */
    private void bed(Frame f, int a, int floor, int d) {
        f.canvas().bed(theme, f.pos(a, floor + 1, -d + 1), f.back());
    }

    private void chimney(Frame f, int a, int b, int from, int to) {
        f.fill(a, a, from, to, b, b, VVBlocks.COBBLE.state());
        f.set(a, to + 1, b, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.SIGNAL_FIRE, false));
    }

    // ------------------------------------------------------------------ houses

    /** One storey, gable roof; the plainest home, in several widths. */
    void cottage(Frame f, int w, int d) {
        boolean timber = random.nextBoolean();
        shell(f, w, d, 0, 4, timber);
        gable(f, w, d, 5);
        entrance(f, 0, d);
        window(f, -w + 1, 2, d, f.front());
        for (int side : new int[] {-1, 1})
            window(f, side * w, 2, 0, side < 0 ? f.left() : f.right());
        bed(f, -w + 1, 0, d - 1);
        f.canvas().chest(f.pos(w - 1, 1, d - 1), f.left(), "vv_house");
        furnish(f, w - 1, d - 1, 0, 4);
        if (random.nextBoolean())
            chimney(f, w - 1, -d, 1, 5 + w);
    }

    /** Two storeys: a stone ground floor and a timber upper floor with the beds. */
    void townhouse(Frame f, int w, int d) {
        shell(f, w, d, 0, 4, false);
        shell(f, w, d, 4, 4, true);
        // Jetty course between the storeys
        for (int a = -w; a <= w; a++) {
            f.set(a, 4, d + 1, Canvas.upsideDown(VVBlocks.DARK, f.back()));
            f.set(a, 4, -d - 1, Canvas.upsideDown(VVBlocks.DARK, f.front()));
        }
        gable(f, w, d, 9);
        entrance(f, 0, d);
        window(f, -w + 1, 2, d, f.front());
        window(f, -w + 1, 6, d, f.front());
        window(f, w - 1, 6, d, f.front());
        for (int side : new int[] {-1, 1}) {
            window(f, side * w, 6, 0, side < 0 ? f.left() : f.right());
            window(f, side * w, 2, 0, side < 0 ? f.left() : f.right());
        }
        banner(f, 0, 7, d);
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right());
        f.fill(-w + 1, -w + 1, 1, 5, d - 1, d - 1, ladder);
        bed(f, -w + 1, 4, d - 1);
        bed(f, w - 1, 4, d - 1);
        f.canvas().chest(f.pos(w - 1, 5, d - 1), f.left(), "vv_house");
        f.canvas().chest(f.pos(w - 1, 1, d - 1), f.left(), "vv_house");
        furnish(f, w - 1, d - 1, 0, 3);
        f.canvas().hanging(f.pos(0, 8, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A main room with a lower wing to one side and a little herb court in the angle. */
    void ell(Frame f, int w, int d) {
        // The main block takes the left part of the plot, the wing the back right
        Frame main = new Frame(f.canvas(), f.pos(-2, 0, 0).getX(), f.y(), f.pos(-2, 0, 0).getZ(), f.front(), f.right());
        int mw = w - 2;
        shell(main, mw, d, 0, 5, false);
        gable(main, mw, d, 6);
        entrance(main, 0, d);
        window(main, -mw, 2, 0, f.left());
        window(main, -mw + 1, 2, d, f.front());
        for (int a = mw; a <= w + 2; a++)
            for (int b = -d; b <= 0; b++) {
                boolean edge = a == w + 2 || b == -d || b == 0;
                main.set(a, 0, b, edge ? VVBlocks.DARK.state() : VVBlocks.PLANKS.state());
                for (int up = 1; up <= 3; up++)
                    main.set(a, up, b, edge ? (a == w + 2 && (b == 0 || b == -d) ? beam(Direction.Axis.Y) : VVBlocks.PLANKS.state())
                            : Blocks.AIR.defaultBlockState());
                main.set(a, 4, b, Canvas.slab(theme.trim(), false));
            }
        main.fill(mw, mw, 1, 2, -d / 2 - 1, -d / 2, Blocks.AIR.defaultBlockState());
        window(main, mw + 2, 2, 0, f.front());
        bed(main, -mw + 1, 0, d - 1);
        bed(main, w + 1, 0, d - 1);
        main.canvas().chest(main.pos(mw - 1, 1, d - 1), f.left(), "vv_house");
        furnish(main, mw - 1, d - 1, 0, 5);
        for (int a = mw + 2; a <= w + 1; a++) {
            main.set(a, 0, 2, ModVoid.TURF.get().defaultBlockState());
            main.set(a, 1, 2, ModVoid.VOID_BLOOM.get().defaultBlockState());
            main.set(a, 1, d, hedge());
        }
        chimney(main, -mw + 1, -d, 1, 7 + mw);
    }

    /** A slim tower home with cut corners and a pointed roof. */
    void towerHouse(Frame f) {
        int r = 3;
        for (int up = 0; up <= 9; up++)
            for (int a = -r; a <= r; a++)
                for (int b = -r; b <= r; b++) {
                    int m = Math.abs(a) + Math.abs(b);
                    if (m > 5)
                        continue;
                    boolean edge = Math.abs(a) == r || Math.abs(b) == r || m == 5;
                    BlockState state = up == 0 || up == 5 ? VVBlocks.PLANKS.state() : Blocks.AIR.defaultBlockState();
                    if (edge)
                        state = m == 5 ? beam(Direction.Axis.Y) : up == 5 || up == 9 ? VVBlocks.DARK.state() : wall();
                    f.set(a, up, b, state);
                }
        spire(f, r, 10, theme.glow().crystal());
        f.fill(-2, 2, 10, 10, 0, 0, beam(f.right().getAxis()));
        entrance(f, 0, r);
        for (Direction out : new Direction[] {f.left(), f.right(), f.back(), f.front()}) {
            int a = out == f.left() ? -r : out == f.right() ? r : 0, b = out == f.back() ? -r : out == f.front() ? r : 0;
            window(f, a, 7, b, out);
        }
        f.fill(-2, -2, 1, 5, 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right()));
        f.canvas().bed(theme, f.pos(0, 6, -1), f.back());
        f.canvas().chest(f.pos(2, 6, 0), f.left(), "vv_house");
        f.canvas().chest(f.pos(2, 1, 0), f.left(), "vv_house");
        f.set(0, 1, 0, theme.carpet().defaultBlockState());
        f.set(1, 1, -2, Blocks.CRAFTING_TABLE.defaultBlockState());
        f.canvas().hanging(f.pos(0, 4, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        f.canvas().hanging(f.pos(0, 9, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A long low hall-house shared by a family of three. */
    void longhouse(Frame f, int w, int d) {
        // Turned roof: the ridge runs along the front
        shell(f, w, d, 0, 4, true);
        for (int b = -d - 1; b <= d + 1; b++) {
            int y = 5 + d - Math.abs(b);
            for (int a = -w - 1; a <= w + 1; a++) {
                VVBlocks.Family family = Math.abs(a) == w + 1 || Math.abs(b) == d + 1 ? theme.trim() : VVBlocks.ROOF;
                f.set(a, y, b, b == 0 ? family.state() : Canvas.stair(family, b < 0 ? f.front() : f.back()));
            }
            if (Math.abs(b) < d)
                for (int up = 5; up < y; up++) {
                    f.set(-w, up, b, VVBlocks.PLANKS.state());
                    f.set(w, up, b, VVBlocks.PLANKS.state());
                }
        }
        f.fill(-w + 1, w - 1, 5, 5, 0, 0, beam(f.right().getAxis()));
        entrance(f, 0, d);
        for (int a : new int[] {-w + 2, w - 2}) {
            window(f, a, 2, d, f.front());
            window(f, a, 2, -d, f.back());
        }
        for (int a : new int[] {-2, 2})
            f.fill(a, a, 1, 3, -d, -d, beam(Direction.Axis.Y));
        bed(f, -w + 1, 0, d - 1);
        bed(f, -w + 3, 0, d - 1);
        bed(f, w - 1, 0, d - 1);
        f.canvas().chest(f.pos(w - 1, 1, d - 1), f.left(), "vv_house");
        f.canvas().barrel(f.pos(w - 2, 1, d - 1), "vv_house");
        furnish(f, w - 1, d - 1, 0, 4);
        chimney(f, -w, 0, 1, 6 + d);
    }

    // ------------------------------------------------------------------ community

    /** The meeting hall, 15 by 11, with a lantern tower carrying the crystal beacon. */
    void hall(Frame f) {
        int w = 7, d = 5;
        shell(f, w, d, 0, 7, false);
        gable(f, w, d, 8);
        entrance(f, 0, d);
        f.canvas().door(f.pos(1, 1, d), f.back());
        f.set(1, 0, d + 1, VVBlocks.DARK.state());
        for (int a : new int[] {-5, -3, 3, 5}) {
            window(f, a, 3, d, f.front());
            window(f, a, 3, -d, f.back());
        }
        for (int side : new int[] {-1, 1})
            for (int b : new int[] {-2, 2})
                window(f, side * w, 3, b, side < 0 ? f.left() : f.right());
        for (int a : new int[] {-4, 4}) {
            f.fill(a, a, 1, 5, d + 1, d + 1, beam(Direction.Axis.Y));
            f.set(a, 6, d + 1, theme.glow().lantern());
            banner(f, a / 2, 6, d);
        }
        for (int b : new int[] {-2, 2})
            f.fill(-w + 1, w - 1, 8, 8, b, b, beam(f.right().getAxis()));
        // Meeting room: a long table with benches, shelves and stores
        for (int a = -3; a <= 3; a++) {
            f.set(a, 1, -1, Canvas.slab(VVBlocks.PLANKS, true));
            f.set(a, 1, -2, Canvas.stair(VVBlocks.PLANKS, f.back()));
            f.set(a, 1, 0, Canvas.stair(VVBlocks.PLANKS, f.front()));
        }
        for (int b = 1; b <= d - 1; b++)
            f.set(0, 1, b, theme.carpet().defaultBlockState());
        for (int b = -4; b <= -1; b++)
            f.fill(-w + 1, -w + 1, 1, 3, b, b, Blocks.BOOKSHELF.defaultBlockState());
        f.canvas().chest(f.pos(w - 1, 1, -d + 1), f.left(), "vv_storage");
        f.canvas().barrel(f.pos(w - 1, 1, -d + 2), "vv_storage");
        for (int a : new int[] {-4, 4})
            for (int b : new int[] {-2, 2})
                f.canvas().hanging(f.pos(a, 7, b), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        // Beacon tower through the ridge
        int ridge = 8 + w;
        for (int up = ridge - 2; up <= ridge + 3; up++)
            for (int a = -2; a <= 2; a++)
                for (int b = -2; b <= 2; b++)
                    if (Math.abs(a) == 2 && Math.abs(b) == 2)
                        f.set(a, up, b, beam(Direction.Axis.Y));
                    else if (Math.max(Math.abs(a), Math.abs(b)) == 2)
                        f.set(a, up, b, up <= ridge ? wall() : up == ridge + 2 ? VVBlocks.PANE.get().defaultBlockState()
                                : Blocks.AIR.defaultBlockState());
        f.fill(-1, 1, ridge, ridge, -1, 1, VVBlocks.DARK.state());
        f.fill(0, 0, ridge + 1, ridge + 3, 0, 0, Theme.purple());
        spire(f, 2, ridge + 4, Theme.purple());
    }

    /** The other landmark: a tall round-cornered void tower with galleries and a crystal crown. */
    void voidTower(Frame f) {
        int r = 5, top = 24;
        for (int up = 0; up <= top; up++) {
            int s = up <= 8 ? r : up <= 17 ? r - 1 : r - 2;
            for (int a = -r - 1; a <= r + 1; a++)
                for (int b = -r - 1; b <= r + 1; b++) {
                    int c = Math.max(Math.abs(a), Math.abs(b)), m = Math.abs(a) + Math.abs(b);
                    if (c > s || m > s * 2 - 2)
                        continue;
                    boolean edge = c == s || m == s * 2 - 2;
                    BlockState state = up % 8 == 0 ? VVBlocks.PLANKS.state() : Blocks.AIR.defaultBlockState();
                    if (edge)
                        state = m == s * 2 - 2 ? beam(Direction.Axis.Y) : up % 8 == 0 ? VVBlocks.DARK.state() : wall();
                    f.set(a, up, b, state);
                }
            if (up % 8 == 0 && up > 0 && up < top)
                for (int a = -s - 2; a <= s + 2; a++)
                    for (int b = -s - 2; b <= s + 2; b++)
                        if (Math.max(Math.abs(a), Math.abs(b)) == s + 1 && Math.abs(a) + Math.abs(b) <= s * 2)
                            f.set(a, up, b, Canvas.slab(theme.trim(), true));
        }
        entrance(f, 0, r);
        for (int level : new int[] {3, 11, 19}) {
            int s = level <= 8 ? r : level <= 17 ? r - 1 : r - 2;
            window(f, -s, level, 0, f.left());
            window(f, s, level, 0, f.right());
            window(f, 0, level, -s, f.back());
            if (level > 3)
                window(f, 0, level, s, f.front());
        }
        banner(f, -2, 6, r);
        banner(f, 2, 6, r);
        f.fill(-2, -2, 1, 16, 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right()));
        f.fill(-1, -1, 17, 20, 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right()));
        f.fill(-3, -3, 1, 16, 1, 1, VVBlocks.DARK.state());
        f.fill(-2, -2, 17, 20, 1, 1, VVBlocks.DARK.state());
        for (int a = -2; a <= 2; a++)
            f.set(a, 1, -1, Canvas.slab(VVBlocks.PLANKS, true));
        f.canvas().chest(f.pos(3, 1, -3), f.front(), "vv_storage");
        f.canvas().chest(f.pos(2, 9, -2), f.front(), "vv_library");
        for (int up : new int[] {7, 15, 23})
            f.canvas().hanging(f.pos(0, up, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        for (int[] at : new int[][] {{-3, 0}, {3, 0}, {0, -3}, {0, 3}}) {
            f.set(at[0], top + 1, at[1], VVBlocks.FENCE.get().defaultBlockState());
            f.set(at[0], top + 2, at[1], theme.glow().crystal());
        }
        f.fill(0, 0, top + 1, top + 5, 0, 0, Theme.purple());
        f.fill(-1, 1, top + 3, top + 3, 0, 0, Theme.purple());
        f.fill(0, 0, top + 3, top + 3, -1, 1, Theme.purple());
    }

    /** Three covered stalls of different goods and a back store. Half widths 6 by 4. */
    void market(Frame f) {
        for (int a = -6; a <= 6; a++)
            for (int b = -4; b <= 4; b++)
                f.set(a, 0, b, (a + b & 1) == 0 ? VVBlocks.PLANKS.state() : VVBlocks.DARK.state());
        Block[][] goods = {{Blocks.HAY_BLOCK, Blocks.MELON}, {Blocks.AMETHYST_BLOCK, Blocks.AMETHYST_BLOCK}, {Blocks.PUMPKIN, Blocks.BARREL}};
        Theme.Glow[] glows = Theme.Glow.values();
        for (int i = 0; i < 3; i++) {
            int a = -4 + i * 4;
            for (int x : new int[] {a - 1, a + 1})
                for (int b : new int[] {-1, 2})
                    f.fill(x, x, 1, 3, b, b, VVBlocks.FENCE.get().defaultBlockState());
            VVBlocks.Family cloth = i == 1 ? theme.trim() : VVBlocks.ROOF;
            for (int x = a - 1; x <= a + 1; x++) {
                f.set(x, 4, -1, Canvas.slab(cloth, false));
                f.set(x, 4, 0, cloth.state());
                f.set(x, 4, 1, Canvas.slab(cloth, true));
                f.set(x, 3, 2, Canvas.slab(cloth, true));
                f.set(x, 1, 2, x == a ? Canvas.slab(VVBlocks.PLANKS, true) : Canvas.upsideDown(VVBlocks.PLANKS, f.back()));
            }
            f.set(a - 1, 2, 2, goods[i][0].defaultBlockState());
            f.set(a + 1, 2, 2, i == 1 ? glows[random.nextInt(4)].lantern() : Blocks.FLOWER_POT.defaultBlockState());
            f.canvas().barrel(f.pos(a, 1, -1), "vv_market");
            f.set(a + 1, 1, -1, goods[i][1].defaultBlockState());
            f.canvas().hanging(f.pos(a, 3, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        }
        for (int a : new int[] {-5, -4, 4, 5})
            f.set(a, 1, -4, random.nextBoolean() ? Blocks.BARREL.defaultBlockState() : Blocks.HAY_BLOCK.defaultBlockState());
        f.canvas().chest(f.pos(0, 1, -4), f.front(), "vv_market");
        if (theme == Theme.ECLIPSE)
            for (int a : new int[] {-6, 6}) {
                f.fill(a, a, 1, 2, 4, 4, Blocks.GOLD_BLOCK.defaultBlockState());
                f.set(a, 3, 4, VVBlocks.LANTERN_WARM.get().defaultBlockState());
            }
    }

    /** An open forge under a roof, with anvil, chimney, racks and crates. Half widths 4 by 4. */
    void blacksmith(Frame f) {
        for (int a = -4; a <= 4; a++)
            for (int b = -4; b <= 4; b++)
                f.set(a, 0, b, VVBlocks.COBBLE.state());
        f.fill(-4, 4, 1, 4, -4, -4, wall());
        f.fill(-4, -4, 1, 4, -4, 0, wall());
        f.fill(4, 4, 1, 1, -3, 0, VVBlocks.WALL.get().defaultBlockState());
        for (int[] post : new int[][] {{-4, 3}, {4, 3}, {4, -4}, {-4, -4}, {4, 0}, {-4, 0}})
            f.fill(post[0], post[0], 1, 4, post[1], post[1], beam(Direction.Axis.Y));
        gable(f, 4, 4, 5);
        f.fill(-3, 3, 5, 5, 3, 3, beam(f.right().getAxis()));
        // Forge and chimney in the back left corner
        f.set(-3, 1, -3, Blocks.BLAST_FURNACE.defaultBlockState());
        f.set(-2, 1, -3, Blocks.MAGMA_BLOCK.defaultBlockState());
        f.set(-1, 1, -3, Blocks.BLAST_FURNACE.defaultBlockState());
        f.set(-3, 1, -2, Blocks.LAVA_CAULDRON.defaultBlockState());
        chimney(f, -2, -4, 2, 12);
        f.set(0, 1, 0, Blocks.ANVIL.defaultBlockState().setValue(net.minecraft.world.level.block.AnvilBlock.FACING, f.right()));
        f.set(-3, 1, 1, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        f.set(3, 1, -3, Blocks.SMITHING_TABLE.defaultBlockState());
        f.set(2, 1, -3, Blocks.GRINDSTONE.defaultBlockState());
        f.fill(0, 1, 2, 2, -3, -3, Blocks.IRON_BARS.defaultBlockState());
        f.canvas().chest(f.pos(3, 1, -1), f.left(), "vv_blacksmith");
        f.canvas().barrel(f.pos(3, 1, -2), "vv_blacksmith");
        f.canvas().hanging(f.pos(0, 4, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        f.canvas().hanging(f.pos(-4 + 1, 4, 3), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A tapering mill with four sails on its front and a work room below. Needs 8 clear on each side of the hub. */
    void windmill(Frame f) {
        for (int up = 0; up <= 13; up++) {
            int r = up <= 5 ? 3 : 2;
            for (int a = -r; a <= r; a++)
                for (int b = -r; b <= r; b++) {
                    boolean edge = Math.abs(a) == r || Math.abs(b) == r, corner = Math.abs(a) == r && Math.abs(b) == r;
                    BlockState state = up == 0 || up == 5 ? VVBlocks.PLANKS.state() : Blocks.AIR.defaultBlockState();
                    if (edge)
                        state = corner ? beam(Direction.Axis.Y) : up <= 2 ? VVBlocks.COBBLE.state() : up > 5 ? VVBlocks.PLANKS.state() : wall();
                    f.set(a, up, b, state);
                }
        }
        spire(f, 2, 14, theme.glow().crystal());
        f.fill(-1, 1, 14, 14, 0, 0, beam(f.right().getAxis()));
        entrance(f, 0, 3);
        window(f, -3, 2, 0, f.left());
        window(f, 3, 2, 0, f.right());
        window(f, 0, 9, -2, f.back());
        // Sails: a hub out from the front wall and four arms with cloth on one side
        int hub = 11;
        f.fill(0, 0, hub, hub, 2, 4, beam(f.front().getAxis()));
        BlockState cloth = (theme == Theme.ECLIPSE ? Blocks.ORANGE_WOOL : Blocks.WHITE_WOOL).defaultBlockState();
        for (int k = 1; k <= 7; k++)
            for (int[] arm : new int[][] {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}}) {
                f.set(arm[0] * k, hub + arm[1] * k, 4, VVBlocks.PLANKS.state());
                if (k >= 3) {
                    f.set(arm[0] * (k - 1), hub + arm[1] * k, 4, cloth);
                    if (k >= 4)
                        f.set(arm[0] * (k - 2), hub + arm[1] * k, 4, cloth);
                }
            }
        f.set(-2, 1, -2, Blocks.HAY_BLOCK.defaultBlockState());
        f.set(-2, 2, -2, Blocks.HAY_BLOCK.defaultBlockState());
        f.set(-1, 1, -2, Blocks.HAY_BLOCK.defaultBlockState());
        f.set(2, 1, -2, Blocks.GRINDSTONE.defaultBlockState());
        f.canvas().barrel(f.pos(2, 1, -1), "vv_windmill");
        f.canvas().chest(f.pos(2, 1, 0), f.left(), "vv_windmill");
        f.fill(-2, -2, 1, 5, 1, 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right()));
        f.canvas().barrel(f.pos(1, 6, -1), "vv_windmill");
        f.canvas().hanging(f.pos(0, 4, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
        f.canvas().hanging(f.pos(0, 13, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** Two terraces of crops with water channels and crystal lamps. Half widths 5 by 4; the gate is in front. */
    void farm(Frame f) {
        Block[] crops = {Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS};
        Block first = crops[random.nextInt(4)], second = crops[random.nextInt(4)];
        for (int a = -5; a <= 5; a++)
            for (int b = -4; b <= 4; b++) {
                boolean rim = Math.abs(a) == 5 || Math.abs(b) == 4;
                int raised = b < 0 ? 1 : 0;
                if (raised == 1)
                    f.set(a, 0, b, VVBlocks.DARK.state());
                if (rim) {
                    f.set(a, raised, b, VVBlocks.DARK.state());
                    if (!(b == 4 && a == 0))
                        f.set(a, raised + 1, b, VVBlocks.FENCE.get().defaultBlockState());
                } else if (a == 0) {
                    f.set(a, raised, b, VVBlocks.BRICKS.state());
                } else if (Math.abs(a) == 3 && b != -1) {
                    f.set(a, raised, b, Blocks.WATER.defaultBlockState());
                } else {
                    f.set(a, raised, b, Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
                    Block crop = a < 0 ? first : second;
                    var age = crop == Blocks.BEETROOTS ? net.minecraft.world.level.block.BeetrootBlock.AGE : net.minecraft.world.level.block.CropBlock.AGE;
                    f.set(a, raised + 1, b, crop.defaultBlockState().setValue(age, random.nextInt(crop == Blocks.BEETROOTS ? 4 : 8)));
                }
            }
        f.set(0, 0, 4, VVBlocks.BRICKS.state());
        f.set(0, 1, -1, Canvas.stair(VVBlocks.BRICKS, f.back()));
        for (int[] at : new int[][] {{-5, -4}, {5, -4}, {-5, 4}, {5, 4}, {-5, 0}, {5, 0}}) {
            f.set(at[0], 2, at[1], VVBlocks.FENCE.get().defaultBlockState());
            f.set(at[0], 3, at[1], theme.glow().lantern());
        }
        f.set(4, 1, 3, Blocks.COMPOSTER.defaultBlockState());
        f.canvas().barrel(f.pos(-4, 1, 3), "vv_farm");
    }

    /** A stilted lookout with a ladder, lanterns and banners. Half width 3. */
    void watchtower(Frame f) {
        int top = 13;
        for (int[] post : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            f.fill(post[0], post[0], 1, 3, post[1], post[1], VVBlocks.DARK.state());
            f.fill(post[0], post[0], 4, top + 3, post[1], post[1], beam(Direction.Axis.Y));
        }
        for (int a = -2; a <= 2; a++)
            for (int b = -2; b <= 2; b++)
                f.set(a, 0, b, VVBlocks.COBBLE.state());
        int up = 6;
        for (int i = -1; i <= 1; i++) {
                f.set(i, up, -2, beam(f.right().getAxis()));
                f.set(i, up, 2, beam(f.right().getAxis()));
                f.set(-2, up, i, beam(f.front().getAxis()));
                f.set(2, up, i, beam(f.front().getAxis()));
            }
        f.fill(0, 0, 1, top, -1, -1, wall());
        f.fill(-3, 3, top, top, -3, 3, VVBlocks.PLANKS.state());
        f.fill(0, 0, 1, top, 0, 0, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.front()));
        for (int a = -3; a <= 3; a++)
            for (int b = -3; b <= 3; b++)
                if (Math.max(Math.abs(a), Math.abs(b)) == 3)
                    f.set(a, top + 1, b, VVBlocks.FENCE.get().defaultBlockState());
        spire(f, 2, top + 4, theme.glow().crystal());
        f.fill(-1, 1, top + 4, top + 4, 1, 1, beam(f.right().getAxis()));
        // Something for the front banner to hang on
        f.fill(-1, 1, top - 1, top - 1, 2, 2, beam(f.right().getAxis()));
        for (int[] at : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}})
            f.set(at[0], top + 2, at[1], theme.glow().lantern());
        f.set(0, top, 4, theme.banner().defaultBlockState().setValue(WallBannerBlock.FACING, f.front()));
        f.canvas().chest(f.pos(1, top + 1, -1), f.front(), "vv_house");
        f.canvas().hanging(f.pos(1, top + 3, 1), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A library with shelves to the eaves, a lectern, a map table and a skylight. Half widths 5 by 4. */
    void library(Frame f) {
        shell(f, 5, 4, 0, 5, false);
        gable(f, 5, 4, 6);
        // Skylight along the ridge
        for (int b = -2; b <= 2; b++) {
            f.set(0, 11, b, VVBlocks.GLASS.get().defaultBlockState());
            f.set(0, 12, b, Blocks.AIR.defaultBlockState());
        }
        entrance(f, 0, 4);
        for (int a : new int[] {-3, 3})
            window(f, a, 2, 4, f.front());
        window(f, -5, 2, 0, f.left());
        window(f, 5, 2, 0, f.right());
        for (int a = -4; a <= 4; a++)
            if (a != 0)
                f.fill(a, a, 1, 4, -3, -3, Blocks.BOOKSHELF.defaultBlockState());
        for (int b : new int[] {-2, 2})
            for (int side : new int[] {-4, 4})
                f.fill(side, side, 1, 3, b, b, Blocks.BOOKSHELF.defaultBlockState());
        f.set(0, 1, -2, Blocks.LECTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LecternBlock.FACING, f.front()));
        f.set(-2, 1, 0, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
        f.set(2, 1, 0, Canvas.slab(VVBlocks.PLANKS, true));
        f.set(2, 1, 1, Canvas.stair(VVBlocks.PLANKS, f.front()));
        for (int b = -1; b <= 3; b++)
            f.set(0, 1, b, theme.carpet().defaultBlockState());
        f.canvas().chest(f.pos(4, 1, 0), f.left(), "vv_library");
        f.canvas().chest(f.pos(-4, 1, 0), f.right(), "vv_library");
        for (int a : new int[] {-2, 2})
            f.canvas().hanging(f.pos(a, 5, 0), VVBlocks.LANTERN_PURPLE.get().defaultBlockState());
    }

    /** Barrels, crates and shelves. Half widths 3 by 3. */
    void storehouse(Frame f) {
        shell(f, 3, 3, 0, 4, true);
        gable(f, 3, 3, 5);
        entrance(f, 0, 3);
        for (int b = -2; b <= 1; b++) {
            f.canvas().barrel(f.pos(-2, 1, b), "vv_storage");
            f.set(-2, 2, b, random.nextBoolean() ? Blocks.BARREL.defaultBlockState() : Blocks.HAY_BLOCK.defaultBlockState());
            f.set(2, 2, b, Canvas.slab(VVBlocks.PLANKS, true));
            if (random.nextBoolean())
                f.set(2, 3, b, Blocks.FLOWER_POT.defaultBlockState());
        }
        f.canvas().chest(f.pos(2, 1, -1), f.left(), "vv_storage");
        f.canvas().chest(f.pos(0, 1, -2), f.front(), "vv_storage");
        f.canvas().hanging(f.pos(0, 4, 0), VVBlocks.LANTERN_WARM.get().defaultBlockState());
    }

    /** A small old shrine: carved pillars round a floating crystal core. Half width 3. */
    void shrine(Frame f, boolean ruined) {
        for (int a = -3; a <= 3; a++)
            for (int b = -3; b <= 3; b++)
                f.set(a, 0, b, Math.max(Math.abs(a), Math.abs(b)) == 2 ? VVBlocks.CARVED.get().defaultBlockState() : VVBlocks.DARK.state());
        for (int[] at : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            int h = ruined ? 2 + random.nextInt(3) : 5;
            f.fill(at[0], at[0], 1, h - 1, at[1], at[1], wall());
            f.set(at[0], h, at[1], VVBlocks.CARVED.get().defaultBlockState());
            if (h == 5)
                f.set(at[0], 6, at[1], theme.glow().lantern());
        }
        for (int i = -2; i <= 2; i++) {
            if (!ruined) {
                f.set(i, 5, -3, Canvas.slab(VVBlocks.DARK, false));
                f.set(i, 5, 3, Canvas.slab(VVBlocks.DARK, false));
            }
        }
        f.set(0, 1, 0, VVBlocks.CARVED.get().defaultBlockState());
        f.set(0, 3, 0, Theme.purple());
        f.set(0, 4, 0, Theme.purple());
        f.set(-1, 1, -2, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        f.canvas().chest(f.pos(0, 1, -2), f.front(), "vv_shrine");
    }

    /** Crystal outcrops and flowers either side of a path. Half widths 4 by 4. */
    void crystalGarden(Frame f) {
        Theme.Glow[] glows = Theme.Glow.values();
        for (int a = -4; a <= 4; a++)
            for (int b = -4; b <= 4; b++) {
                boolean path = a == 0 || b == 0;
                f.set(a, 0, b, path ? theme.path() : ModVoid.TURF.get().defaultBlockState());
                if (path)
                    continue;
                if (Math.abs(a) == 4 || Math.abs(b) == 4)
                    f.set(a, 1, b, hedge());
                else if (random.nextInt(4) == 0)
                    f.set(a, 1, b, ModVoid.VOID_BLOOM.get().defaultBlockState());
            }
        int i = 0;
        for (int[] at : new int[][] {{-2, -2}, {2, -2}, {-2, 2}, {2, 2}}) {
            BlockState crystal = (i == random.nextInt(4) ? Theme.purple() : glows[i].crystal());
            i++;
            int h = 2 + random.nextInt(3);
            f.fill(at[0], at[0], 1, h, at[1], at[1], crystal);
            f.set(at[0] + 1, 1, at[1], crystal);
            f.set(at[0], 1, at[1] - 1, crystal);
        }
    }

    /** The gate at the way in: two towers and a beam over a road three wide. */
    void gate(Frame f) {
        for (int a : new int[] {-3, -2, 2, 3}) {
            int h = Math.abs(a) == 3 ? 5 : 6;
            f.fill(a, a, 1, h, 0, 0, Math.abs(a) == 2 ? beam(Direction.Axis.Y) : wall());
            f.set(a, h + 1, 0, Math.abs(a) == 2 ? theme.glow().crystal() : Canvas.slab(theme.trim(), false));
        }
        for (int a = -1; a <= 1; a++) {
            f.set(a, 6, 0, beam(f.right().getAxis()));
            f.set(a, 7, 0, Canvas.slab(theme.trim(), false));
        }
        f.canvas().hanging(f.pos(0, 5, 0), theme.glow().lantern());
        for (int a : new int[] {-2, 2})
            f.set(a, 4, 1, theme.banner().defaultBlockState().setValue(WallBannerBlock.FACING, f.front()));
    }

    /** A treasure cellar under a building, reached by a hidden ladder under a carpet. */
    void basement(Frame f) {
        for (int up = -5; up <= -1; up++)
            for (int a = -3; a <= 3; a++)
                for (int b = -3; b <= 3; b++)
                    f.set(a, up, b, up == -5 || up == -1 || Math.max(Math.abs(a), Math.abs(b)) == 3 ? VVBlocks.COBBLE.state()
                            : Blocks.AIR.defaultBlockState());
        f.fill(-2, -2, -4, -1, -2, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, f.right()));
        f.set(-2, 0, -2, Blocks.WARPED_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, f.right())
                .setValue(TrapDoorBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        f.canvas().chest(f.pos(1, -4, -2), f.front(), "vv_basement");
        f.set(2, -4, -2, Blocks.BOOKSHELF.defaultBlockState());
        f.set(2, -4, 2, theme.glow().crystal());
        f.canvas().hanging(f.pos(0, -2, 0), VVBlocks.LANTERN_PURPLE.get().defaultBlockState());
    }
}
