package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModAncient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Guardian's temple court: a wide round floor of old stone with broken colonnades, the altar to the north and a
 * causeway south to a landing with the portal home. Built wide, for a titan.
 */
public final class TempleArena {
    public static final int RADIUS = 40, BRIDGE_END = 72, ARRIVAL = 78;
    public static final BlockPos THRONE = new BlockPos(0, 3, -32);

    public static final Act.Arena ARENA = new Act.Arena() {
        @Override
        public int floor(Brush brush) {
            int top = 70;
            for (int x = -RADIUS; x <= RADIUS; x += 10)
                for (int z = -RADIUS; z <= ARRIVAL; z += 10)
                    top = Math.max(top, brush.surface(x, z));
            return Math.min(top + 4, 200);
        }

        @Override
        public void build(Brush brush, int floor) {
            TempleArena.build(brush, floor);
        }
    };

    private TempleArena() {
    }

    private static void build(Brush brush, int floor) {
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState(), mossy = Blocks.MOSSY_STONE_BRICKS.defaultBlockState(),
                cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), moss = Blocks.MOSS_BLOCK.defaultBlockState(),
                chiseled = Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), lamp = Blocks.SHROOMLIGHT.defaultBlockState(),
                gold = Blocks.GOLD_BLOCK.defaultBlockState(), rock = Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                leaves = ModAncient.ELDER_LEAVES.get().defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);

        brush.clear(-RADIUS - 3, RADIUS + 3, floor + 1, floor + 34, -RADIUS - 3, RADIUS + 3);
        brush.clear(-6, 6, floor + 1, floor + 12, RADIUS + 1, ARRIVAL + 7);

        for (int x = -RADIUS - 2; x <= RADIUS + 2; x++)
            for (int z = -RADIUS - 2; z <= RADIUS + 2; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > RADIUS + 2)
                    continue;
                int pick = Math.floorMod(x * 31 + z * 17 + x * z, 11);
                boolean ring = Math.abs(r - 13) < .7 || Math.abs(r - 27) < .7;
                brush.set(x, floor, z, ring ? chiseled : pick == 0 ? moss : pick < 3 ? mossy : pick == 3 ? cracked : brick);
                for (int down = 1; down <= 8; down++)
                    if (r <= RADIUS + 2 - down * 4)
                        brush.set(x, floor - down, z, rock);
                // The broken wall of the court, hung with leaves
                if (r > RADIUS && !(z > 0 && Math.abs(x) <= 4)) {
                    int height = 2 + Math.floorMod((int) (Math.atan2(z, x) * 9) * 7, 6);
                    for (int up = 1; up <= height; up++)
                        brush.set(x, floor + up, z, up == height ? leaves : up % 3 == 0 ? mossy : brick);
                }
            }
        // Eight great pillars, every second one snapped
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i + Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * 36), z = (int) Math.round(Math.sin(a) * 36);
            int height = i % 2 == 0 ? 14 : 8;
            for (int up = 1; up <= height; up++)
                for (int dx = -1; dx <= 0; dx++)
                    for (int dz = -1; dz <= 0; dz++)
                        brush.set(x + dx, floor + up, z + dz, up % 5 == 0 ? chiseled : up % 3 == 0 ? mossy : brick);
            brush.set(x, floor + height + 1, z, lamp);
        }
        // Dais and altar to the north
        for (int step = 0; step < 2; step++)
            for (int x = -8 + step * 2; x <= 8 - step * 2; x++)
                for (int z = -36; z <= -28 - step; z++)
                    brush.set(x, floor + 1 + step, z, step == 0 ? mossy : chiseled);
        for (int x = -3; x <= 3; x++)
            for (int up = 1; up <= 10 - Math.abs(x) * 2; up++)
                brush.set(x, floor + 2 + up, -34, x == 0 && up == 9 ? gold : up % 3 == 0 ? mossy : brick);
        brush.set(THRONE.getX(), floor + THRONE.getY(), THRONE.getZ(), ModAncient.ALTAR.get().defaultBlockState());
        for (int x : new int[] {-5, 5}) {
            for (int up = 3; up <= 6; up++)
                brush.set(x, floor + up, -32, mossy);
            brush.set(x, floor + 7, -32, lamp);
        }

        // Causeway and landing
        for (int z = RADIUS + 3; z <= BRIDGE_END; z++) {
            for (int x = -3; x <= 3; x++)
                brush.set(x, floor, z, Math.abs(x) == 3 ? mossy : brick);
            if (z % 8 == 0)
                for (int x : new int[] {-3, 3}) {
                    brush.set(x, floor + 1, z, mossy);
                    brush.set(x, floor + 2, z, lamp);
                }
        }
        for (int x = -6; x <= 6; x++)
            for (int z = BRIDGE_END + 1; z <= ARRIVAL + 6; z++) {
                brush.set(x, floor, z, Math.abs(x) == 6 || z == ARRIVAL + 6 ? mossy : brick);
                brush.set(x, floor - 1, z, rock);
            }
        int door = ARRIVAL + 3;
        for (int x = -1; x <= 0; x++) {
            brush.set(x, floor, door, moss);
            brush.set(x, floor + 4, door, gold);
        }
        for (int up = 1; up <= 3; up++) {
            brush.set(-2, floor + up, door, mossy);
            brush.set(1, floor + up, door, mossy);
        }
        RealmPortalBlock.fill(brush.level(), ModAncient.PORTAL.get(), brush.at(-1, floor + 1, door), Direction.Axis.X);

        BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST);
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
