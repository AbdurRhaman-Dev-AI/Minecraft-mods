package com.abdur.necromancy.realm;

import static com.abdur.necromancy.realm.RealmBuildQueue.of;

import com.abdur.necromancy.people.RealmVillager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The outer ring of a village in the Frost and temple realms: ten to twelve more houses of five shapes, set out
 * differently in every village, each with a path back towards the square. The village in the middle is left as it is.
 */
public final class RealmTown {
    /** The inner village reaches this far; the ring goes on to {@code OUTER}, counted along either axis. */
    private static final int INNER = 26, OUTER = 47;

    /** The shapes of house: half width, half depth, wall height. */
    public enum Design {
        ROUND(3, 3, 3), CABIN(3, 3, 4), LONG(5, 3, 4), TALL(3, 3, 8), EIGHT(4, 4, 4);

        final int wide, deep, height;

        Design(int wide, int deep, int height) {
            this.wide = wide;
            this.deep = deep;
            this.height = height;
        }
    }

    /** Where one house stands, counted from the middle of the village. */
    public record House(Design design, int x, int z, Direction front) {
    }

    private RealmTown() {
    }

    /** Whether a realm's villages have this outer ring. */
    public static boolean has(String act) {
        return act.equals("frost") || act.equals("ancient");
    }

    static void queue(Brush brush, String act, int floor) {
        RealmBuildQueue.add(brush, RealmBuildQueue.TOWN, act, floor);
    }

    /** Builds the whole ring at once; returns the houses. */
    public static List<House> buildNow(Brush brush, String act, int floor) {
        for (RealmBuildQueue.Step step : steps(brush.level(), act, brush.centerX(), brush.centerZ(), floor))
            step.action().accept(brush);
        return layout(brush.level(), brush.centerX(), brush.centerZ());
    }

    private static RandomSource random(ServerLevel level, int x, int z, int salt) {
        return RandomSource.create(level.getSeed() ^ new BlockPos(x, salt, z).asLong());
    }

    private static List<House> layout(ServerLevel level, int centerX, int centerZ) {
        RandomSource random = random(level, centerX, centerZ, 0);
        int count = 10 + random.nextInt(3), reach = 37;
        // Spread along a square ring, leaving the way in to the south open
        double gap = 11, length = 8 * reach - 2 * gap, stride = length / count;
        int first = random.nextInt(Design.values().length);
        List<House> houses = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double t = gap + stride * (i + .5) + random.nextInt(5) - 2;
            int out = reach - 2 + random.nextInt(6);
            // Which side of the square, starting at the middle of the south side and going east
            int side = (int) ((t + reach) / (2 * reach)) % 4;
            int along = (int) Math.round((t + reach) % (2 * reach)) - reach;
            int x = side == 0 ? along : side == 1 ? out : side == 2 ? -along : -out;
            int z = side == 0 ? out : side == 1 ? -along : side == 2 ? -out : along;
            Direction front = side == 0 ? Direction.NORTH : side == 1 ? Direction.WEST : side == 2 ? Direction.SOUTH : Direction.EAST;
            Design design = Design.values()[i < 5 ? (first + i) % 5 : random.nextInt(5)];
            houses.add(new House(design, x, z, front));
        }
        return houses;
    }

    static List<RealmBuildQueue.Step> steps(ServerLevel level, String actId, int centerX, int centerZ, int floor) {
        Act act = Act.all().stream().filter(a -> a.id().equals(actId)).findFirst().orElseThrow();
        Village.Plan plan = act.village().get();
        boolean frost = actId.equals("frost");
        List<RealmBuildQueue.Step> steps = new ArrayList<>();
        for (int x = -OUTER; x <= OUTER; x += 12)
            for (int z = -OUTER; z <= OUTER; z += 12) {
                int x1 = x, z1 = z;
                steps.add(new RealmBuildQueue.Step(x + 6, z + 6, brush -> ground(brush, plan, frost, floor, x1, z1)));
            }
        List<House> houses = layout(level, centerX, centerZ);
        for (int i = 0; i < houses.size(); i++) {
            House house = houses.get(i);
            int salt = i + 1;
            if (story(level, centerX + house.x(), centerZ + house.z()))
                continue;
            steps.add(new RealmBuildQueue.Step(house.x(), house.z(), brush -> {
                path(brush, plan, floor, house);
                house(brush, plan, frost, floor, house, random(brush.level(), brush.centerX(), brush.centerZ(), salt));
            }));
        }
        return steps;
    }

    /** Whether a spot belongs to one of the Frost realm's story places, which the ring must not build over. */
    private static boolean story(ServerLevel level, int x, int z) {
        for (Outposts.Site site : Outposts.of("frost")) {
            if (site.id().startsWith("village_"))
                continue;
            BlockPos at = Outposts.where(level, Act.FROST, site.id());
            if (level.dimension() == Act.FROST.dimension() && Math.hypot(x - at.getX(), z - at.getZ()) < 48)
                return true;
        }
        return false;
    }

    private static void ground(Brush brush, Village.Plan plan, boolean frost, int floor, int x1, int z1) {
        BlockState top = of(frost ? Blocks.SNOW_BLOCK : Blocks.MOSS_BLOCK);
        for (int x = x1; x < x1 + 12 && x <= OUTER; x++)
            for (int z = z1; z < z1 + 12 && z <= OUTER; z++) {
                if (x * x + z * z <= INNER * INNER || story(brush.level(), brush.centerX() + x, brush.centerZ() + z))
                    continue;
                int high = Math.max(floor + 4, brush.surface(x, z) + 8);
                brush.clear(x, x, floor + 1, high, z, z);
                brush.set(x, floor, z, top);
                RealmBuildQueue.footing(brush, x, floor, z, plan.foundation());
                if (Math.floorMod(x * 31 + z * 57, 71) == 0)
                    brush.set(x, floor + 1, z, of(frost ? Blocks.FERN : Blocks.FLOWERING_AZALEA));
            }
    }

    private static void path(Brush brush, Village.Plan plan, int floor, House house) {
        int doorX = house.x() + house.front().getStepX() * (house.design().deep + 1);
        int doorZ = house.z() + house.front().getStepZ() * (house.design().deep + 1);
        double shrink = (INNER - 2) / Math.hypot(doorX, doorZ);
        double fromX = doorX * shrink, fromZ = doorZ * shrink;
        for (int i = 0; i <= 28; i++) {
            int x = (int) Math.round(fromX + (doorX - fromX) * i / 28), z = (int) Math.round(fromZ + (doorZ - fromZ) * i / 28);
            for (int[] at : new int[][] {{x, z}, {x + 1, z}, {x, z + 1}}) {
                brush.set(at[0], floor, at[1], plan.path());
                brush.clear(at[0], at[0], floor + 1, floor + 3, at[1], at[1]);
            }
        }
    }

    /** Whether a spot, counted across and forward from the middle of a house, is inside its outline grown by {@code pad}. */
    private static boolean inside(Design design, int a, int b, int pad) {
        int w = design.wide + pad, d = design.deep + pad;
        if (design == Design.ROUND)
            return a * a + b * b <= w * w + w;
        if (Math.abs(a) > w || Math.abs(b) > d)
            return false;
        return design != Design.EIGHT || Math.abs(a) + Math.abs(b) <= w + d - 3;
    }

    private static void house(Brush brush, Village.Plan plan, boolean frost, int floor, House house, RandomSource random) {
        Design design = house.design();
        Direction front = house.front(), right = front.getClockWise();
        int cx = house.x(), cz = house.z(), w = design.wide, d = design.deep, h = design.height;
        BlockState wall = of(switch (design) {
            case ROUND -> frost ? Blocks.SNOW_BLOCK : Blocks.BAMBOO_PLANKS;
            case CABIN -> frost ? Blocks.SPRUCE_PLANKS : Blocks.STRIPPED_BAMBOO_BLOCK;
            case LONG -> frost ? Blocks.CALCITE : Blocks.MOSSY_STONE_BRICKS;
            case TALL -> frost ? Blocks.POLISHED_DIORITE : Blocks.STONE_BRICKS;
            case EIGHT -> frost ? Blocks.PACKED_ICE : Blocks.CUT_SANDSTONE;
        });
        BlockState window = of(frost ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.LIME_STAINED_GLASS);
        BlockState air = of(Blocks.AIR);
        for (int a = -w - 1; a <= w + 1; a++)
            for (int b = -d - 1; b <= d + 1; b++) {
                if (!inside(design, a, b, 0))
                    continue;
                int x = x(cx, right, front, a, b), z = z(cz, right, front, a, b);
                boolean edge = !inside(design, a + 1, b, 0) || !inside(design, a - 1, b, 0)
                        || !inside(design, a, b + 1, 0) || !inside(design, a, b - 1, 0);
                boolean post = edge && Math.abs(a) == w && Math.abs(b) == d;
                brush.set(x, floor, z, plan.floor());
                for (int up = 1; up <= h; up++) {
                    boolean storey = design == Design.TALL && up == 4;
                    BlockState state = post ? plan.beam() : edge
                            ? storey ? plan.beam() : up % 4 == 2 && (a == 0 || Math.abs(b) <= 1) && !(a == 0 && b > 0) ? window : wall
                            : storey ? plan.floor() : air;
                    brush.set(x, floor + up, z, state);
                }
            }
        roof(brush, plan, frost, design, cx, floor + h + 1, cz, right, front);

        BlockPos door = brush.at(x(cx, right, front, 0, d), floor + 1, z(cz, right, front, 0, d));
        BlockState lower = plan.door().setValue(DoorBlock.FACING, front.getOpposite());
        brush.level().setBlock(door, lower.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        brush.level().setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        brush.set(cx, floor + (design == Design.TALL ? 3 : h), cz, plan.lamp());

        int back = design == Design.ROUND ? -1 : design == Design.EIGHT ? -2 : -d + 1;
        String table = frost ? "frost_castle_house" : "ancient_castle_house";
        RealmBuildQueue.chest(brush, x(cx, right, front, 1, back), floor + 1, z(cz, right, front, 1, back), front, table);
        BlockState bed = plan.bed().setValue(BedBlock.FACING, right);
        BlockPos foot = brush.at(x(cx, right, front, -2, back), floor + 1, z(cz, right, front, -2, back));
        brush.level().setBlock(foot, bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
        brush.level().setBlock(foot.relative(right), bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
        if (design == Design.TALL) {
            RealmBuildQueue.chest(brush, x(cx, right, front, 0, back), floor + 5, z(cz, right, front, 0, back), front, table);
            int lx = x(cx, right, front, -w + 1, d - 1), lz = z(cz, right, front, -w + 1, d - 1);
            brush.fill(lx, lx, floor + 1, floor + 4, lz, lz, of(Blocks.LADDER).setValue(LadderBlock.FACING, right));
        }
        if (design == Design.LONG || design == Design.EIGHT) {
            int px = x(cx, right, front, w - 1, 0), pz = z(cz, right, front, w - 1, 0);
            brush.set(px, floor + 1, pz, of(Blocks.BARREL));
            brush.set(x(cx, right, front, -w + 1, 0), floor + 1, z(cz, right, front, -w + 1, 0), of(Blocks.CRAFTING_TABLE));
        }

        Village.Home home = plan.homes().get(random.nextInt(plan.homes().size()));
        brush.set(x(cx, right, front, 2, back + 1), floor + 1, z(cz, right, front, 2, back + 1), home.work());
        RealmVillager villager = home.who().get().create(brush.level());
        if (villager == null)
            return;
        BlockPos spot = brush.at(cx, floor + 1, cz);
        villager.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, front.toYRot(), 0);
        villager.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(spot), MobSpawnType.STRUCTURE, null);
        villager.live(brush.at(0, floor + 1, 0));
        brush.level().addFreshEntity(villager);
    }

    private static void roof(Brush brush, Village.Plan plan, boolean frost, Design design, int cx, int y, int cz,
            Direction right, Direction front) {
        BlockState roof = of(switch (design) {
            case ROUND -> frost ? Blocks.SNOW_BLOCK : Blocks.HAY_BLOCK;
            case CABIN -> frost ? Blocks.BLUE_ICE : Blocks.JUNGLE_PLANKS;
            case LONG -> frost ? Blocks.PURPUR_BLOCK : Blocks.MOSS_BLOCK;
            case TALL -> frost ? Blocks.PACKED_ICE : Blocks.MOSSY_STONE_BRICKS;
            case EIGHT -> frost ? Blocks.PURPUR_PILLAR : Blocks.SMOOTH_SANDSTONE;
        });
        // Cabins and long houses have gables; the rest draw in on all sides
        boolean gable = design == Design.CABIN || design == Design.LONG;
        for (int tier = 0; tier <= 6; tier++) {
            boolean any = false;
            for (int a = -design.wide - 1; a <= design.wide + 1; a++)
                for (int b = -design.deep - 1; b <= design.deep + 1; b++) {
                    boolean in = gable ? Math.abs(a) <= design.wide + 1 - tier : inside(design, a, b, 1 - tier);
                    if (!in || !gable && design.wide + 1 - tier < 0)
                        continue;
                    any = true;
                    brush.set(x(cx, right, front, a, b), y + tier, z(cz, right, front, a, b), roof);
                }
            if (!any)
                break;
        }
        if (design == Design.TALL)
            brush.set(cx, y + design.wide + 2, cz, plan.lamp());
    }

    private static int x(int cx, Direction right, Direction front, int a, int b) {
        return cx + right.getStepX() * a + front.getStepX() * b;
    }

    private static int z(int cz, Direction right, Direction front, int a, int b) {
        return cz + right.getStepZ() * a + front.getStepZ() * b;
    }
}
