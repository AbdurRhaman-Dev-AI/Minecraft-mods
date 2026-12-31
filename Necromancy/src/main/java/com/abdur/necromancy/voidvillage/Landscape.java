package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.grove.GroveKind;
import com.abdur.necromancy.grove.GroveRegistry;
import com.abdur.necromancy.registry.ModVoid;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Islands, trees and the small things between the buildings. */
final class Landscape {
    private Landscape() {
    }

    /**
     * One of the four void trees, chosen by the glow colour and drawn small: nothing reaches further than two blocks
     * from the trunk. {@code base} is the first block above the ground; needs two clear blocks around the trunk.
     */
    static void tree(Canvas canvas, BlockPos base, Theme.Glow glow, Random random) {
        GroveKind kind = GroveKind.values()[glow.ordinal()];
        var blocks = GroveRegistry.TREES.get(kind);
        BlockState trunk = blocks.log().get().defaultBlockState();
        // Persistent, as nothing works out leaf distances while the village is laid down
        BlockState leaf = blocks.leaves().get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        int height = switch (kind) {
            case AURORA -> 6;
            case SAKURA -> 4;
            case CRYSTAL -> 7;
            case ECLIPSE -> 5;
        } + random.nextInt(2);
        BlockPos top = base.above(height);
        int bottom = kind == GroveKind.AURORA ? -2 : -1;
        for (int y = bottom; y <= (kind == GroveKind.CRYSTAL ? 3 : 2); y++) {
            int width = switch (kind) {
                case AURORA -> y < 1 ? 2 : 1;
                case SAKURA -> y == 2 ? 1 : 2;
                case CRYSTAL -> Math.max(0, 2 - Math.abs(y));
                case ECLIPSE -> Math.max(1, 2 - Math.abs(y) / 2);
            };
            for (int x = -width; x <= width; x++)
                for (int z = -width; z <= width; z++)
                    if (kind == GroveKind.CRYSTAL ? Math.abs(x) + Math.abs(z) <= width : x * x + z * z <= width * width + 1)
                        canvas.set(top.offset(x, y, z), leaf);
        }
        for (int up = 0; up <= height; up++)
            canvas.set(base.above(up), trunk);
        int lamp = random.nextInt(4);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos branch = top.below().relative(side);
            canvas.set(branch, trunk.setValue(RotatedPillarBlock.AXIS, side.getAxis()));
            // A lamp needs a log to hang from; leaves will not hold it
            if (side.get2DDataValue() == lamp)
                canvas.hanging(branch.below(), glow.lantern());
            else if (kind == GroveKind.AURORA && random.nextBoolean()) {
                BlockPos hang = top.offset(side.getStepX() * 2, -3, side.getStepZ() * 2);
                if (canvas.get(hang.above()).is(blocks.leaves().get()))
                    canvas.set(hang, GroveRegistry.VINE.get().defaultBlockState());
            }
            if (random.nextBoolean())
                canvas.set(base.relative(side), blocks.root().get().defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, side.getAxis()));
        }
    }

    /** The wobbling outline of an island. */
    static double radius(int r, double phase, double angle) {
        return r * (1 + .08 * Math.sin(3 * angle + phase) + .05 * Math.sin(7 * angle + phase * 2.3));
    }

    /**
     * One island column: turf or a retaining rim on top, rock tapering to a point below, and now and then a chain or
     * a glowing vine under the edge.
     *
     * @param inside how far in from the outline this column is
     */
    static void column(Canvas canvas, int x, int y, int z, double inside, Theme theme, Random random) {
        boolean rim = inside < 1.6;
        canvas.set(new BlockPos(x, y, z), rim ? (random.nextInt(4) == 0 ? VVBlocks.COBBLE.state() : VVBlocks.BRICKS.state())
                : ModVoid.TURF.get().defaultBlockState());
        double wave = Math.sin(x * .37) * Math.cos(z * .29) * 2.5;
        int depth = Math.max(2, (int) (2 + Math.min(inside, 24) * .55 + wave + random.nextInt(3)));
        for (int down = 1; down <= depth; down++) {
            BlockState rock;
            if (rim && down == 1)
                rock = VVBlocks.DARK.state();
            else if (random.nextInt(70) == 0)
                rock = theme.glow().crystal();
            else if (down <= 2)
                rock = VVBlocks.COBBLE.state();
            else if (down > depth - 3)
                rock = Blocks.BLACKSTONE.defaultBlockState();
            else
                rock = random.nextInt(5) == 0 ? Blocks.END_STONE.defaultBlockState() : Blocks.DEEPSLATE.defaultBlockState();
            canvas.set(new BlockPos(x, y - down, z), rock);
        }
        BlockPos under = new BlockPos(x, y - depth - 1, z);
        if (inside < 7 && random.nextInt(18) == 0) {
            int length = 2 + random.nextInt(4);
            for (int i = 0; i < length; i++)
                canvas.set(under.below(i), Blocks.CHAIN.defaultBlockState());
            canvas.hanging(under.below(length), theme.glow().lantern());
        } else if (inside < 9 && random.nextInt(14) == 0) {
            int length = 1 + random.nextInt(4);
            for (int i = 0; i < length; i++)
                canvas.set(under.below(i), Blocks.CAVE_VINES_PLANT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.CaveVines.BERRIES, random.nextInt(4) == 0));
            canvas.set(under.below(length), Blocks.CAVE_VINES.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.CaveVines.BERRIES, true));
        }
    }
}
