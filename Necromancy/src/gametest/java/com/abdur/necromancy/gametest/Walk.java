package com.abdur.necromancy.gametest;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/**
 * Whether a player on foot could get from one place to another: steps and jumps up of one block, drops of three, and
 * leaps over gaps of two. Heights are counted in half blocks, so slabs and stairs are followed; carpets and petals are walked over.
 */
final class Walk {
    private record Spot(int x, int half, int z) {
    }

    private Walk() {
    }

    private static boolean free(ServerLevel level, double x, double y, double z) {
        return level.noCollision(new AABB(x + .2, y + .07, z + .2, x + .8, y + 1.8, z + .8));
    }

    private static boolean stands(ServerLevel level, int x, int half, int z) {
        double y = half / 2.0;
        return free(level, x, y, z) && !level.noCollision(new AABB(x + .2, y - .05, z + .2, x + .8, y + .07, z + .8));
    }

    /**
     * True when a spot that {@code goal} accepts (the block of the player's feet) can be reached from {@code start},
     * without going further than {@code range} from it on the map.
     */
    static boolean reaches(ServerLevel level, BlockPos start, int range, Predicate<BlockPos> goal) {
        Set<Spot> seen = new HashSet<>();
        ArrayDeque<Spot> next = new ArrayDeque<>();
        Spot first = new Spot(start.getX(), start.getY() * 2, start.getZ());
        next.add(first);
        seen.add(first);
        while (!next.isEmpty() && seen.size() < 200000) {
            Spot at = next.poll();
            if (goal.test(new BlockPos(at.x, Math.floorDiv(at.half, 2), at.z)))
                return true;
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++) {
                    int far = dx * dx + dz * dz, x = at.x + dx, z = at.z + dz;
                    if (far == 0 || far > 10 || Math.abs(x - start.getX()) > range || Math.abs(z - start.getZ()) > range)
                        continue;
                    for (int half = at.half + 2; half >= at.half - 6; half--) {
                        Spot to = new Spot(x, half, z);
                        if (seen.contains(to) || !stands(level, x, half, z) || !clear(level, at, to))
                            continue;
                        seen.add(to);
                        next.add(to);
                    }
                }
        }
        return false;
    }

    /** Room to move from one spot to the other, at the higher of the two heights. */
    private static boolean clear(ServerLevel level, Spot from, Spot to) {
        double y = Math.max(from.half, to.half) / 2.0;
        for (int i = 0; i <= 8; i++)
            if (!free(level, from.x + (to.x - from.x) * i / 8.0, y, from.z + (to.z - from.z) * i / 8.0))
                return false;
        return true;
    }
}
