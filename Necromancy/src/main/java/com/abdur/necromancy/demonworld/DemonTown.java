package com.abdur.necromancy.demonworld;

import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Village;
import com.abdur.necromancy.registry.ModDemon;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The outer ring of a demon village: eight to ten more houses of five designs, set out differently in every village,
 * each with a path back to the square.
 */
public final class DemonTown {
    private static final int INNER = 26, OUTER = 48, SLOTS = 12;

    /** The five kinds of house: half width, half depth, wall height. */
    public enum Design {
        HUT(2, 2, 3), LONGHOUSE(5, 3, 4), LOFT(3, 3, 8), PAGODA(3, 3, 9), STORE(4, 3, 5);

        final int wide, deep, height;

        Design(int wide, int deep, int height) {
            this.wide = wide;
            this.deep = deep;
            this.height = height;
        }
    }

    private DemonTown() {
    }

    private static BlockState of(Block block) {
        return block.defaultBlockState();
    }

    /** Builds the ring around a village whose floor is given; returns the designs used, one per house. */
    public static List<Design> build(Brush brush, int floor) {
        RandomSource random = RandomSource.create(brush.level().getSeed() ^ brush.at(0, floor, 0).asLong());
        level(brush, floor);
        double start = random.nextDouble() * Math.PI * 2;
        List<Double> angles = new ArrayList<>();
        for (int i = 0; i < SLOTS; i++) {
            double a = start + i * Math.PI * 2 / SLOTS;
            // The south stays open as the way in
            if (Math.sin(a) < .9)
                angles.add(a);
        }
        int count = 8 + random.nextInt(3);
        while (angles.size() > count)
            angles.remove(random.nextInt(angles.size()));

        Village.Plan plan = ModDemon.village();
        List<Design> built = new ArrayList<>();
        int first = random.nextInt(Design.values().length);
        for (int i = 0; i < angles.size(); i++) {
            double a = angles.get(i);
            // Every design appears once before chance takes over
            Design design = Design.values()[i < 5 ? (first + i) % 5 : random.nextInt(5)];
            int distance = 36 + random.nextInt(4);
            int cx = (int) Math.round(Math.cos(a) * distance), cz = (int) Math.round(Math.sin(a) * distance);
            Direction front = Math.abs(cx) > Math.abs(cz) ? (cx > 0 ? Direction.WEST : Direction.EAST)
                    : (cz > 0 ? Direction.NORTH : Direction.SOUTH);
            path(brush, plan, floor, a, cx + front.getStepX() * (design.deep + 1), cz + front.getStepZ() * (design.deep + 1));
            house(brush, plan, design, cx, floor, cz, front, random);
            built.add(design);
        }
        return built;
    }

    private static void level(Brush brush, int floor) {
        BlockState ground = of(DemonWorld.MOSS.get()), rock = of(Blocks.BLACKSTONE);
        for (int x = -OUTER; x <= OUTER; x++)
            for (int z = -OUTER; z <= OUTER; z++) {
                int r = x * x + z * z;
                if (r <= INNER * INNER || r > OUTER * OUTER)
                    continue;
                brush.clear(x, x, floor + 1, floor + 20, z, z);
                brush.set(x, floor, z, ground);
                DemonBuild.footing(brush, x, floor, z, rock, 48);
                if (r > (OUTER - 1) * (OUTER - 1))
                    continue;
                int roll = Math.floorMod(x * 31 + z * 57, 61);
                if (roll == 0)
                    brush.set(x, floor + 1, z, of(DemonWorld.LANTERN.get()));
                else if (roll == 1)
                    brush.set(x, floor + 1, z, of(DemonWorld.REED.get()));
            }
    }

    private static void path(Brush brush, Village.Plan plan, int floor, double angle, int doorX, int doorZ) {
        double fromX = Math.cos(angle) * (INNER - 2), fromZ = Math.sin(angle) * (INNER - 2);
        for (int i = 0; i <= 24; i++) {
            int x = (int) Math.round(fromX + (doorX - fromX) * i / 24), z = (int) Math.round(fromZ + (doorZ - fromZ) * i / 24);
            for (int[] at : new int[][] {{x, z}, {x + 1, z}, {x, z + 1}}) {
                brush.set(at[0], floor, at[1], plan.path());
                brush.clear(at[0], at[0], floor + 1, floor + 3, at[1], at[1]);
            }
        }
        int x = (int) Math.round(fromX + (doorX - fromX) * .5) + 3, z = (int) Math.round(fromZ + (doorZ - fromZ) * .5);
        brush.fill(x, x, floor + 1, floor + 3, z, z, plan.fence());
        brush.set(x, floor + 4, z, plan.lamp());
    }

    private static void house(Brush brush, Village.Plan plan, Design design, int cx, int floor, int cz, Direction front, RandomSource random) {
        Direction right = front.getClockWise();
        int w = design.wide, d = design.deep, h = design.height;
        BlockState wall = switch (design) {
            case HUT -> of(Blocks.BAMBOO_PLANKS);
            case STORE -> of(Blocks.STONE_BRICKS);
            case PAGODA -> of(Blocks.RED_TERRACOTTA);
            default -> random.nextBoolean() ? plan.wall() : of(Blocks.PINK_TERRACOTTA);
        };
        BlockState roof = of(design == Design.PAGODA ? Blocks.RED_NETHER_BRICKS : design == Design.HUT ? Blocks.DARK_OAK_PLANKS
                : Blocks.DEEPSLATE_TILES);
        for (int a = -w; a <= w; a++)
            for (int b = -d; b <= d; b++) {
                int x = x(cx, right, front, a, b), z = z(cz, right, front, a, b);
                brush.set(x, floor, z, plan.floor());
                boolean side = Math.abs(a) == w, end = Math.abs(b) == d;
                for (int up = 1; up <= h; up++) {
                    boolean upper = design == Design.LOFT && up == 4;
                    BlockState state = side && end ? plan.beam() : side || end
                            ? upper ? plan.beam() : (up % 4 == 2 && (side ? b % 2 == 0 : Math.abs(a) == w - 1) ? plan.window() : wall)
                            : upper ? plan.floor() : of(Blocks.AIR);
                    brush.set(x, floor + up, z, state);
                }
            }
        roof(brush, design, roof, cx, floor + h + 1, cz, right, front);

        BlockPos door = brush.at(x(cx, right, front, 0, d), floor + 1, z(cz, right, front, 0, d));
        BlockState lower = plan.door().setValue(DoorBlock.FACING, front.getOpposite());
        brush.level().setBlock(door, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        brush.level().setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        brush.set(cx, floor + (design == Design.LOFT ? 3 : Math.min(h, 4)), cz, plan.lamp());

        int back = -d + 1;
        int chestX = x(cx, right, front, w - 1, back), chestZ = z(cz, right, front, w - 1, back);
        DemonBuild.chest(brush, chestX, floor + 1, chestZ, front, design == Design.STORE ? "supplies" : "house");
        if (design == Design.STORE) {
            for (int a = -w + 1; a <= w - 2; a++)
                brush.fill(x(cx, right, front, a, back), x(cx, right, front, a, back), floor + 1, floor + 2,
                        z(cz, right, front, a, back), z(cz, right, front, a, back), of(a % 2 == 0 ? Blocks.BARREL : Blocks.HAY_BLOCK));
            return;
        }
        if (design == Design.LOFT) {
            DemonBuild.chest(brush, x(cx, right, front, -w + 1, back), floor + 5, z(cz, right, front, -w + 1, back), front, "house");
            int lx = x(cx, right, front, -w + 1, d - 1), lz = z(cz, right, front, -w + 1, d - 1);
            brush.fill(lx, lx, floor + 1, floor + 4, lz, lz,
                    of(Blocks.LADDER).setValue(net.minecraft.world.level.block.LadderBlock.FACING, right));
        }
        BlockState bed = plan.bed().setValue(BedBlock.FACING, right);
        BlockPos foot = brush.at(x(cx, right, front, -w + 1, back), floor + 1, z(cz, right, front, -w + 1, back));
        brush.level().setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
        brush.level().setBlock(foot.relative(right), bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);

        Village.Home home = plan.homes().get(random.nextInt(plan.homes().size()));
        if (w > 2)
            brush.set(x(cx, right, front, w - 1, 0), floor + 1, z(cz, right, front, w - 1, 0), home.work());
        RealmVillager villager = home.who().get().create(brush.level());
        if (villager == null)
            return;
        BlockPos spot = brush.at(cx, floor + 1, cz);
        villager.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, front.toYRot(), 0);
        villager.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
        villager.live(brush.at(0, floor + 1, 0));
        brush.level().addFreshEntity(villager);
    }

    private static void roof(Brush brush, Design design, BlockState roof, int cx, int y, int cz, Direction right, Direction front) {
        int w = design.wide + 1, d = design.deep + 1;
        boolean gable = design == Design.LONGHOUSE || design == Design.LOFT || design == Design.HUT;
        for (int tier = 0; w >= 0 && d >= 0; tier++) {
            for (int a = -w; a <= w; a++)
                for (int b = -d; b <= d; b++)
                    brush.set(x(cx, right, front, a, b), y + tier, z(cz, right, front, a, b), roof);
            // A gable keeps its length and narrows from front to back; the others narrow on all sides
            d--;
            if (!gable)
                w--;
            if (design == Design.PAGODA && tier == 0) {
                w--;
                d--;
            }
        }
    }

    private static int x(int cx, Direction right, Direction front, int a, int b) {
        return cx + right.getStepX() * a + front.getStepX() * b;
    }

    private static int z(int cz, Direction right, Direction front, int a, int b) {
        return cz + right.getStepZ() * a + front.getStepZ() * b;
    }
}
