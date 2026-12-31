package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Frost Queen's ice castle: a walled round arena with her throne to the north, the Void Anchor under its floor, and
 * to the south a bridge to a landing with a portal home.
 */
public final class FrostCastle {
    public static final int RADIUS = 30, BRIDGE_END = 64, ARRIVAL = 70;

    public static final Act.Arena ARENA = new Act.Arena() {
        @Override
        public int floor(Brush brush) {
            int top = 70;
            for (int x = -RADIUS; x <= RADIUS; x += 10)
                for (int z = -RADIUS; z <= ARRIVAL; z += 10)
                    top = Math.max(top, brush.surface(x, z));
            return Math.min(top + 6, 220);
        }

        @Override
        public void build(Brush brush, int floor) {
            FrostCastle.build(brush, floor);
        }
    };

    private FrostCastle() {
    }

    private static void build(Brush brush, int floor) {
        ServerLevel level = brush.level();
        BlockState packed = Blocks.PACKED_ICE.defaultBlockState(), blue = Blocks.BLUE_ICE.defaultBlockState(),
                snow = Blocks.SNOW_BLOCK.defaultBlockState(), stone = Blocks.CALCITE.defaultBlockState(),
                lamp = Blocks.SEA_LANTERN.defaultBlockState(), crystal = Blocks.AMETHYST_BLOCK.defaultBlockState();

        brush.clear(-RADIUS - 3, RADIUS + 3, floor + 1, floor + 34, -RADIUS - 3, RADIUS + 3);
        brush.clear(-6, 6, floor + 1, floor + 12, RADIUS + 1, ARRIVAL + 7);

        // Floor on a thick, tapering slab of ice, with rings of pale stone
        for (int x = -RADIUS - 2; x <= RADIUS + 2; x++)
            for (int z = -RADIUS - 2; z <= RADIUS + 2; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > RADIUS + 2)
                    continue;
                boolean ring = Math.abs(r - 10) < .7 || Math.abs(r - 20) < .7;
                brush.set(x, floor, z, ring ? stone : packed);
                for (int down = 1; down <= 6; down++)
                    if (r <= RADIUS + 2 - down * 4)
                        brush.set(x, floor - down, z, down > 3 ? blue : packed);
            }
        // The anchor under a window in the floor
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++) {
                brush.set(x, floor, z, Blocks.PURPLE_STAINED_GLASS.defaultBlockState());
                brush.set(x, floor - 1, z, x == 0 && z == 0 ? ModRealm.VOID_ANCHOR.get().defaultBlockState() : blue);
            }

        // Walls: a ring with a tall spire every thirty degrees and a gate to the south
        for (int x = -RADIUS - 2; x <= RADIUS + 2; x++)
            for (int z = -RADIUS - 2; z <= RADIUS + 2; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r <= RADIUS - .5 || r > RADIUS + 1.5 || z > 0 && Math.abs(x) <= 3)
                    continue;
                double degrees = Math.toDegrees(Math.atan2(z, x)) + 360;
                double off = Math.abs(degrees % 30 - 15);
                int height = off > 12.5 ? 16 : off > 10.5 ? 11 : 7;
                for (int up = 1; up <= height; up++)
                    brush.set(x, floor + up, z, up == height ? snow : up % 4 == 0 ? blue : packed);
                if (off > 13.5)
                    brush.set(x, floor + height + 1, z, lamp);
            }
        // Gate arch
        for (int x = -4; x <= 4; x++)
            for (int up = 7; up <= 9; up++)
                brush.set(x, floor + up, RADIUS, up == 9 && x == 0 ? lamp : blue);

        // Dais and throne to the north
        for (int step = 0; step < 2; step++)
            for (int x = -7 + step * 2; x <= 7 - step * 2; x++)
                for (int z = -27; z <= -18 - step * 2; z++)
                    brush.set(x, floor + 1 + step, z, step == 0 ? stone : packed);
        for (int x = -2; x <= 2; x++)
            for (int up = 1; up <= 7 - Math.abs(x) * 2; up++)
                brush.set(x, floor + 2 + up, -24, x == 0 && up == 6 ? crystal : blue);
        brush.set(0, floor + 3, -23, ModRealm.FROST_THRONE.get().defaultBlockState());
        for (int x : new int[] {-4, 4}) {
            for (int up = 3; up <= 5; up++)
                brush.set(x, floor + up, -23, packed);
            brush.set(x, floor + 6, -23, lamp);
        }
        // Light pillars in the arena
        for (int i = 0; i < 6; i++) {
            double a = Math.PI / 3 * i;
            int x = (int) Math.round(Math.cos(a) * 26), z = (int) Math.round(Math.sin(a) * 26);
            for (int up = 1; up <= 5; up++)
                brush.set(x, floor + up, z, up == 5 ? lamp : packed);
        }

        // Bridge and arrival platform
        for (int z = RADIUS + 3; z <= BRIDGE_END; z++) {
            for (int x = -3; x <= 3; x++)
                brush.set(x, floor, z, Math.abs(x) == 3 ? blue : packed);
            if (z % 6 == 0)
                for (int x : new int[] {-3, 3}) {
                    brush.set(x, floor + 1, z, packed);
                    brush.set(x, floor + 2, z, lamp);
                }
        }
        for (int x = -6; x <= 6; x++)
            for (int z = BRIDGE_END + 1; z <= ARRIVAL + 6; z++) {
                brush.set(x, floor, z, Math.abs(x) == 6 || z == ARRIVAL + 6 ? blue : stone);
                brush.set(x, floor - 1, z, packed);
            }

        // The portal home: bottom in the floor, sides of ice, glass on top
        int door = ARRIVAL + 3;
        for (int x = -1; x <= 0; x++) {
            brush.set(x, floor, door, crystal);
            brush.set(x, floor + 4, door, Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState());
        }
        for (int up = 1; up <= 3; up++) {
            brush.set(-2, floor + up, door, packed);
            brush.set(1, floor + up, door, packed);
        }
        RealmPortalBlock.fill(level, ModRealm.FROST_PORTAL.get(), brush.at(-1, floor + 1, door), Direction.Axis.X);

        // Stairs from the east side of the platform down to the ground
        BlockState stair = Blocks.QUARTZ_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
        for (int step = 1; step <= 160; step++) {
            int x = 6 + step, y = floor - step + 1;
            if (brush.surface(x, ARRIVAL) >= y)
                break;
            for (int z = ARRIVAL - 1; z <= ARRIVAL + 1; z++) {
                brush.set(x, y, z, stair);
                for (int up = 1; up <= 4; up++)
                    brush.set(x, y + up, z, Blocks.AIR.defaultBlockState());
            }
        }
    }
}
