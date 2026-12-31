package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The three arenas. The great court of the Void Leviathan is a ringed disc with curved pillars and one long stair; the
 * Red Leviathan has a closed cavern under the ground and the Golden one a walled terrace in the sky.
 */
public final class VoidArena {
    public static final int HEIGHT = 96, RADIUS = 38;
    /** From the altar to where the Void Leviathan rises. */
    public static final int AHEAD = 22;
    public static final BlockPos THRONE = new BlockPos(0, 1, -28);
    /** The serpent arenas: floor heights and radius. */
    public static final int CAVE_FLOOR = 24, SKY_FLOOR = 140, SERPENT_RADIUS = 22;

    public static final Act.Arena ARENA = new Act.Arena() {
        @Override
        public int floor(Brush brush) {
            return Math.min(HEIGHT, brush.level().getMaxBuildHeight() - 48);
        }

        @Override
        public void build(Brush brush, int floor) {
            court(brush, floor);
        }
    };

    private VoidArena() {
    }

    private static void court(Brush brush, int floor) {
        BlockState stone = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), deep = Blocks.BLACKSTONE.defaultBlockState(),
                ring = Blocks.PURPUR_BLOCK.defaultBlockState(), weep = Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                crystal = ModVoid.CRYSTAL_BLOCK.get().defaultBlockState(), dark = Blocks.OBSIDIAN.defaultBlockState();
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > RADIUS)
                    continue;
                brush.clear(x, x, floor + 1, floor + 32, z, z);
                BlockState top = Math.abs(r - 12) < .8 || Math.abs(r - 24) < .8 ? ring : Math.abs(r - 18) < .5 ? weep
                        : r > RADIUS - 2 ? dark : r < 3 ? crystal : stone;
                brush.set(x, floor, z, top);
                // A rough underside that runs to a point
                int depth = 2 + (int) ((1 - r / RADIUS) * 12) + Math.floorMod(x * 7 + z * 13, 3);
                for (int down = 1; down <= depth; down++)
                    brush.set(x, floor - down, z, down == depth && Math.floorMod(x * 5 + z * 3, 17) == 0 ? crystal : deep);
            }
        // Great ribs, leaning in; the south is left open for the stair
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12 + Math.PI / 12;
            if (Math.sin(a) > .9)
                continue;
            for (int step = 0; step <= 60; step++) {
                double t = step / 60.0, r = RADIUS - 2 - 11 * t * t;
                int x = (int) Math.round(Math.cos(a) * r), z = (int) Math.round(Math.sin(a) * r), y = floor + 1 + (int) (t * 24);
                BlockState bone = step > 54 ? crystal : dark;
                brush.set(x, y, z, bone);
                if (t < .7) {
                    brush.set(x + 1, y, z, bone);
                    brush.set(x, y, z + 1, bone);
                }
            }
        }
        // The altar on its step
        brush.fill(THRONE.getX() - 2, THRONE.getX() + 2, floor, floor, THRONE.getZ() - 2, THRONE.getZ() + 2, weep);
        brush.set(THRONE.getX(), floor + THRONE.getY(), THRONE.getZ(), ModVoid.ALTAR.get().defaultBlockState());
        for (int side : new int[] {-4, 4}) {
            brush.fill(side, side, floor + 1, floor + 5, THRONE.getZ(), THRONE.getZ(), dark);
            brush.set(side, floor + 6, THRONE.getZ(), crystal);
        }
        stair(brush, floor, RADIUS - 1, false);
    }

    /** A closed cavern inside a mass of dark stone, with a stair down from the land. Returns where its altar stands. */
    public static BlockPos cavern(Brush brush) {
        int floor = Math.max(brush.level().getMinBuildHeight() + 6, CAVE_FLOOR), outer = SERPENT_RADIUS + 4, height = 18;
        BlockState shell = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), ground = Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                red = Blocks.SHROOMLIGHT.defaultBlockState(), vein = Blocks.RED_NETHER_BRICKS.defaultBlockState();
        for (int x = -outer; x <= outer; x++)
            for (int z = -outer; z <= outer; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > outer)
                    continue;
                for (int y = floor - 3; y <= floor + height + 3; y++) {
                    boolean room = r <= SERPENT_RADIUS && y > floor && y <= floor + height - (int) (r * r / 90);
                    BlockState state = room ? Blocks.AIR.defaultBlockState()
                            : y == floor && r <= SERPENT_RADIUS ? (Math.abs(r - 9) < .7 || Math.abs(r - 17) < .7 ? vein : ground) : shell;
                    brush.set(x, y, z, state);
                }
                if (r > SERPENT_RADIUS - 2 && r <= SERPENT_RADIUS - 1 && Math.floorMod(x * 3 + z * 5, 11) == 0)
                    brush.set(x, floor, z, red);
            }
        BlockPos altar = altar(brush, floor, 0);
        // A walled stair from the south wall up to the open air
        for (int i = 0; i <= 70; i++) {
            int z = SERPENT_RADIUS - 1 + i, y = floor + Math.max(0, i - 4);
            // Only up at the height of the land: below it there is often nothing but void
            boolean open = i > 8 && y >= brush.level().getSeaLevel() - 4 && brush.level().getBlockState(brush.at(0, y + 4, z)).isAir()
                    && brush.level().getBlockState(brush.at(0, y + 1, z)).isAir();
            for (int x = -3; x <= 3; x++) {
                brush.set(x, y, z, ground);
                for (int up = 1; up <= 4; up++)
                    brush.set(x, y + up, z, Math.abs(x) == 3 ? shell : Blocks.AIR.defaultBlockState());
                if (!open)
                    brush.set(x, y + 5, z, shell);
            }
            if (i % 6 == 0) {
                brush.set(-3, y + 2, z, red);
                brush.set(3, y + 2, z, red);
            }
            if (open)
                break;
        }
        return altar;
    }

    /** A walled terrace high above the land, with a railed stair up to it. Returns where its altar stands. */
    public static BlockPos terrace(Brush brush) {
        int floor = Math.min(SKY_FLOOR, brush.level().getMaxBuildHeight() - 40);
        BlockState stone = Blocks.END_STONE_BRICKS.defaultBlockState(), gold = Blocks.GOLD_BLOCK.defaultBlockState(),
                wall = Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), pillar = Blocks.PURPUR_PILLAR.defaultBlockState();
        for (int x = -SERPENT_RADIUS; x <= SERPENT_RADIUS; x++)
            for (int z = -SERPENT_RADIUS; z <= SERPENT_RADIUS; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > SERPENT_RADIUS)
                    continue;
                brush.set(x, floor, z, Math.abs(r - 9) < .7 || Math.abs(r - 17) < .7 ? gold : stone);
                int depth = 1 + (int) ((1 - r / SERPENT_RADIUS) * 9);
                for (int down = 1; down <= depth; down++)
                    brush.set(x, floor - down, z, Blocks.END_STONE.defaultBlockState());
                // A wall too high to be knocked over, open only where the stair arrives
                if (r > SERPENT_RADIUS - 1.5 && !(z > 0 && Math.abs(x) <= 2))
                    for (int up = 1; up <= 4; up++)
                        brush.set(x, floor + up, z, up == 1 ? stone : wall);
            }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i + Math.PI / 8;
            int x = (int) Math.round(Math.cos(a) * (SERPENT_RADIUS - 2)), z = (int) Math.round(Math.sin(a) * (SERPENT_RADIUS - 2));
            brush.fill(x, x, floor + 1, floor + 8, z, z, pillar);
            brush.set(x, floor + 9, z, Blocks.GLOWSTONE.defaultBlockState());
        }
        BlockPos altar = altar(brush, floor, 1);
        stair(brush, floor, SERPENT_RADIUS - 1, true);
        return altar;
    }

    private static BlockPos altar(Brush brush, int floor, int kind) {
        int z = -(SERPENT_RADIUS - 6);
        brush.fill(-1, 1, floor, floor, z - 1, z + 1, Blocks.CRYING_OBSIDIAN.defaultBlockState());
        brush.set(0, floor + 1, z, ModVoid.SERPENT_ALTAR.get().defaultBlockState().setValue(SerpentAltarBlock.KIND, kind));
        return brush.at(0, floor + 1, z);
    }

    /** Down from a south edge, one step at a time, until it meets land. */
    private static void stair(Brush brush, int floor, int edge, boolean railed) {
        BlockState step = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), rail = Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
        int bottom = brush.level().getMinBuildHeight() + 2;
        for (int i = 1; i <= 110 && floor - i > bottom; i++) {
            int z = edge + i, y = floor - i;
            // Never on down past the height of the land, into a gap between islands
            if (i > 6 && (y < brush.level().getSeaLevel() - 6 || !brush.level().getBlockState(brush.at(0, y, z)).isAir()))
                break;
            for (int x = -2; x <= 2; x++) {
                brush.set(x, y, z, step);
                brush.clear(x, x, y + 1, y + 4, z, z);
            }
            if (railed)
                for (int x : new int[] {-3, 3}) {
                    brush.set(x, y, z, step);
                    brush.fill(x, x, y + 1, y + 2, z, z, rail);
                }
            if (i % 8 == 0)
                for (int x : new int[] {-3, 3}) {
                    brush.set(x, y, z, step);
                    brush.set(x, y + (railed ? 3 : 1), z, Blocks.SEA_LANTERN.defaultBlockState());
                }
        }
    }
}
