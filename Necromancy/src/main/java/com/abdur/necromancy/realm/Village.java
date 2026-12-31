package com.abdur.necromancy.realm;

import com.abdur.necromancy.people.RealmVillager;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * A village around a small square: one house for each of its people with their work block inside, paths, lamps and
 * whatever the act adds of its own.
 */
public final class Village {
    private static final int REACH = 26;

    private Village() {
    }

    /** One home: who lives there and the block they work at. */
    public record Home(Supplier<EntityType<RealmVillager>> who, BlockState work) {
    }

    /**
     * The look and the people of an act's village.
     *
     * @param roof   a stair block for the slopes; {@code ridge} closes the top
     * @param extras builds what only this village has, given the brush and the floor height
     */
    public record Plan(BlockState wall, BlockState beam, BlockState roof, BlockState ridge, BlockState floor, BlockState path,
            BlockState foundation, BlockState window, BlockState door, BlockState bed, BlockState fence, BlockState lamp,
            List<Home> homes, BiConsumer<Brush, Integer> extras) {
    }

    /** Levels the land, builds the village and moves its people in. Returns the middle of the square. */
    public static BlockPos build(Brush brush, Plan plan) {
        // A floor a little above the middle height of the land, never under the water
        int[] heights = new int[49];
        int n = 0;
        for (int x = -18; x <= 18; x += 6)
            for (int z = -18; z <= 18; z += 6)
                heights[n++] = brush.surface(x, z) - 1;
        java.util.Arrays.sort(heights);
        int floor = Math.max(brush.level().getSeaLevel(), heights[heights.length / 2]);

        for (int x = -REACH; x <= REACH; x++)
            for (int z = -REACH; z <= REACH; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > REACH)
                    continue;
                brush.clear(x, x, floor + 1, floor + 16, z, z);
                brush.set(x, floor, z, plan.floor());
                // Deep enough to reach the bed of a sea, so that no village hangs over the water
                for (int down = 1; down <= 48; down++) {
                    BlockState below = brush.level().getBlockState(brush.at(x, floor - down, z));
                    if (!below.isAir() && below.getFluidState().isEmpty() && down > 2)
                        break;
                    brush.set(x, floor - down, z, plan.foundation());
                }
            }

        // The square, the paths and the lamps
        for (int x = -6; x <= 6; x++)
            for (int z = -6; z <= 6; z++)
                if (x * x + z * z <= 38)
                    brush.set(x, floor, z, plan.path());
        int homes = plan.homes().size();
        for (int i = 0; i < homes; i++) {
            // Houses stand north, east and west of the square first; the south stays open as the way in
            Direction side = new Direction[] {Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH}[i % 4];
            int shift = i / 4 * 11;
            int x = side.getStepX() * 15 + side.getClockWise().getStepX() * shift;
            int z = side.getStepZ() * 15 + side.getClockWise().getStepZ() * shift;
            Direction toSquare = side.getOpposite();
            for (int d = 4; d <= 11; d++)
                for (int w = -1; w <= 1; w++)
                    brush.set(side.getStepX() * d + side.getClockWise().getStepX() * w, floor, side.getStepZ() * d + side.getClockWise().getStepZ() * w, plan.path());
            house(brush, plan, plan.homes().get(i), x, floor, z, toSquare);
        }
        for (int[] lamp : new int[][] {{-8, -8}, {8, -8}, {-8, 8}, {8, 8}, {-3, 16}, {3, 16}}) {
            brush.fill(lamp[0], lamp[0], floor + 1, floor + 3, lamp[1], lamp[1], plan.fence());
            brush.set(lamp[0], floor + 4, lamp[1], plan.lamp());
        }
        plan.extras().accept(brush, floor);
        mast(brush, plan, floor);
        return brush.at(0, floor + 1, 0);
    }

    /** A tall pole crowned with lamps, so that a village can be picked out from far off. */
    private static void mast(Brush brush, Plan plan, int floor) {
        int x = -17, z = -17, top = floor + 26;
        brush.clear(x - 1, x + 1, floor + 17, top + 3, z - 1, z + 1);
        brush.fill(x, x, floor + 1, top, z, z, plan.beam());
        brush.fill(x - 1, x + 1, top + 1, top + 1, z - 1, z + 1, plan.lamp());
        brush.fill(x, x, top + 2, top + 3, z, z, plan.lamp());
    }

    /** A seven by seven house whose door faces {@code front}. */
    private static void house(Brush brush, Plan plan, Home home, int cx, int floor, int cz, Direction front) {
        Direction right = front.getClockWise();
        for (int a = -3; a <= 3; a++)
            for (int b = -3; b <= 3; b++) {
                // a runs along the front wall, b from the back wall (-3) to the front wall (3)
                int x = cx + right.getStepX() * a + front.getStepX() * b, z = cz + right.getStepZ() * a + front.getStepZ() * b;
                brush.set(x, floor, z, plan.floor());
                boolean wallA = Math.abs(a) == 3, wallB = Math.abs(b) == 3;
                for (int up = 1; up <= 4; up++) {
                    if (wallA && wallB)
                        brush.set(x, floor + up, z, plan.beam());
                    else if (wallA || wallB)
                        brush.set(x, floor + up, z, up == 2 && (wallA ? Math.abs(b) <= 1 : Math.abs(a) == 2) ? plan.window() : plan.wall());
                }
                // Gable roof: rises from both sides towards the middle
                int rise = 3 - Math.abs(a);
                int y = floor + 5 + rise;
                if (a == 0)
                    brush.set(x, y, z, plan.ridge());
                else {
                    Direction up = a < 0 ? right : right.getOpposite();
                    brush.set(x, y, z, plan.roof().setValue(StairBlock.FACING, up));
                }
                if (wallB)
                    for (int gable = floor + 5; gable < y; gable++)
                        brush.set(x, gable, z, plan.wall());
            }
        BlockPos door = brush.at(cx + front.getStepX() * 3, floor + 1, cz + front.getStepZ() * 3);
        BlockState lower = plan.door().setValue(DoorBlock.FACING, front.getOpposite());
        brush.level().setBlock(door, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        brush.level().setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);

        brush.set(cx, floor + 4, cz, plan.lamp());
        // Bed along the back wall, the work block in the other back corner
        int bx = cx - right.getStepX() * 2 - front.getStepX() * 2, bz = cz - right.getStepZ() * 2 - front.getStepZ() * 2;
        BlockState bed = plan.bed().setValue(BedBlock.FACING, right);
        brush.level().setBlock(brush.at(bx, floor + 1, bz), bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
        brush.level().setBlock(brush.at(bx + right.getStepX(), floor + 1, bz + right.getStepZ()), bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
        brush.set(cx + right.getStepX() * 2 - front.getStepX() * 2, floor + 1, cz + right.getStepZ() * 2 - front.getStepZ() * 2, home.work());

        RealmVillager villager = home.who().get().create(brush.level());
        if (villager == null)
            return;
        BlockPos spot = brush.at(cx, floor + 1, cz);
        villager.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, front.toYRot(), 0);
        villager.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
        villager.live(brush.at(0, floor + 1, 0));
        brush.level().addFreshEntity(villager);
    }
}
