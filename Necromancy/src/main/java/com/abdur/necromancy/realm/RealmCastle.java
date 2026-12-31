package com.abdur.necromancy.realm;

import static com.abdur.necromancy.realm.RealmBuildQueue.of;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModFrost;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

/**
 * The castle that rises round a boss's court: curtain walls with a gatehouse and great towers, a keep behind the throne
 * and furnished halls along the sides. The court, its causeway, the landing and the stair off it are left as they are.
 */
public final class RealmCastle {
    /**
     * What one castle is made of and how large it is.
     *
     * @param core    radius round the court that is never touched
     * @param arrival where the court's landing lies, to the south
     */
    public record Style(String name, int core, int arrival, int west, int north, int south, boolean round, BlockState wall,
            BlockState trim, BlockState paving, BlockState floor, BlockState pane, BlockState roof, BlockState lamp,
            BlockState carpet, BlockState foundation, BlockState stair, BlockState bed, BlockState pillar) {
    }

    private static final int HEIGHT = 14, STOREY = 7, TILE = 12;

    private RealmCastle() {
    }

    /** Whether a realm's court has a castle of this kind. */
    public static boolean has(String act) {
        return act.equals("frost") || act.equals("ancient");
    }

    public static Style style(String act) {
        if (act.equals("frost"))
            return new Style("frost", 32, FrostCastle.ARRIVAL, 76, -72, 108, true, of(Blocks.PACKED_ICE), of(Blocks.BLUE_ICE),
                    of(Blocks.POLISHED_DIORITE), of(Blocks.SPRUCE_PLANKS), of(Blocks.LIGHT_BLUE_STAINED_GLASS),
                    of(Blocks.PURPUR_BLOCK), of(Blocks.SEA_LANTERN), of(Blocks.LIGHT_BLUE_CARPET), of(Blocks.CALCITE),
                    of(Blocks.QUARTZ_STAIRS), of(Blocks.LIGHT_BLUE_BED), of(Blocks.QUARTZ_PILLAR));
        return new Style("ancient", 42, TempleArena.ARRIVAL, 84, -82, 116, false, of(Blocks.STONE_BRICKS), of(Blocks.MOSSY_STONE_BRICKS),
                of(Blocks.SMOOTH_SANDSTONE), of(Blocks.JUNGLE_PLANKS), of(Blocks.LIME_STAINED_GLASS), of(Blocks.CUT_SANDSTONE),
                of(Blocks.SHROOMLIGHT), of(Blocks.GREEN_CARPET), of(Blocks.COBBLED_DEEPSLATE), of(Blocks.STONE_BRICK_STAIRS),
                of(Blocks.GREEN_BED), of(Blocks.STRIPPED_JUNGLE_LOG));
    }

    static void queue(Brush brush, String act, int floor) {
        RealmBuildQueue.add(brush, RealmBuildQueue.CASTLE, act, floor);
    }

    /** Builds the whole castle at once. */
    public static void buildNow(Brush brush, String act, int floor) {
        for (RealmBuildQueue.Step step : steps(act, floor))
            step.action().accept(brush);
    }

    static List<RealmBuildQueue.Step> steps(String act, int floor) {
        Style s = style(act);
        List<RealmBuildQueue.Step> steps = new ArrayList<>();
        for (int x = -s.west; x <= s.west; x += TILE)
            for (int z = s.north; z <= s.south; z += TILE) {
                int x1 = x, z1 = z;
                steps.add(new RealmBuildQueue.Step(x + TILE / 2, z + TILE / 2, b -> ground(b, s, floor, x1, z1)));
            }
        for (int x = -s.west; x <= s.west; x += 16) {
            int from = x, to = Math.min(s.west, x + 15);
            steps.add(new RealmBuildQueue.Step(x + 8, s.north, b -> walls(b, s, floor, from, to, s.north, s.north + 3)));
            steps.add(new RealmBuildQueue.Step(x + 8, s.south, b -> walls(b, s, floor, from, to, s.south - 3, s.south)));
        }
        for (int z = s.north + 4; z <= s.south - 4; z += 16) {
            int from = z, to = Math.min(s.south - 4, z + 15);
            steps.add(new RealmBuildQueue.Step(-s.west, z + 8, b -> walls(b, s, floor, -s.west, -s.west + 3, from, to)));
            steps.add(new RealmBuildQueue.Step(s.west, z + 8, b -> walls(b, s, floor, s.west - 3, s.west, from, to)));
        }
        for (int x : new int[] {-s.west + 4, s.west - 4})
            for (int z : new int[] {s.north + 4, s.south - 4})
                tower(steps, s, floor, x, z, 7, 35);
        for (int x : new int[] {-s.west + 3, s.west - 3})
            tower(steps, s, floor, x, 8, 5, 28);
        for (int x : new int[] {-12, 12})
            tower(steps, s, floor, x, s.south - 3, 5, 28);
        steps.add(new RealmBuildQueue.Step(0, s.south, b -> gate(b, s, floor)));

        // The keep behind the throne, then the halls along both sides and in the outer ward
        hall(steps, s, floor, -26, 26, s.north + 12, -s.core - 4, 3, Direction.SOUTH, "keep");
        tower(steps, s, floor, -31, s.north + 18, 4, 42);
        tower(steps, s, floor, 31, s.north + 18, 4, 42);
        int inner = s.core + 5, outer = s.west - 13;
        hall(steps, s, floor, -outer, -inner, -44, -20, 2, Direction.EAST, "feast");
        hall(steps, s, floor, -outer, -inner, -12, 16, 2, Direction.EAST, "library");
        hall(steps, s, floor, -outer, -inner, 24, 52, 1, Direction.EAST, "barracks");
        hall(steps, s, floor, inner, outer, -44, -20, 2, Direction.WEST, "armory");
        hall(steps, s, floor, inner, outer, -12, 16, 2, Direction.WEST, "barracks");
        hall(steps, s, floor, inner, outer, 24, 52, 1, Direction.WEST, "kitchen");
        hall(steps, s, floor, -50, -24, s.south - 24, s.south - 9, 1, Direction.EAST, "store");
        hall(steps, s, floor, 24, 50, s.south - 24, s.south - 9, 1, Direction.WEST, "armory");

        // The keepers of the walls, well away from the court
        int[][] posts = {{-s.west + 12, s.south - 30}, {s.west - 12, s.south - 30}, {-10, s.south - 12}, {10, s.south - 12},
                {-s.west + 9, -30}, {s.west - 9, -30}, {-34, s.north + 9}, {34, s.north + 9}};
        for (int i = 0; i < posts.length; i++) {
            int[] at = posts[i];
            int number = i;
            steps.add(new RealmBuildQueue.Step(at[0], at[1], b -> keeper(b, s, floor, at[0], at[1], number)));
        }
        return steps;
    }

    /** The court, the causeway, the landing and the trench of the landing's stair. */
    private static boolean kept(Style s, int x, int z) {
        // The causeway is seven wide, the landing at its end thirteen
        int half = z > s.arrival - 6 ? 6 : 3;
        return x * x + z * z <= s.core * s.core || Math.abs(x) <= half && z > 0 && z <= s.arrival + 6 || trench(s, x, z);
    }

    private static boolean trench(Style s, int x, int z) {
        return x > 6 && Math.abs(z - s.arrival) <= 2;
    }

    private static void ground(Brush brush, Style s, int floor, int x1, int z1) {
        for (int x = x1; x < x1 + TILE && x <= s.west; x++)
            for (int z = z1; z < z1 + TILE && z <= s.south; z++) {
                // Piers carry the paving and the court alike down to the land; the walls stand on solid stone
                boolean pier = Math.floorMod(x, 10) < 2 && Math.floorMod(z, 10) < 2;
                boolean under = Math.abs(x) > s.west - 4 || z < s.north + 4 || z > s.south - 4;
                if (trench(s, x, z))
                    continue;
                if (kept(s, x, z)) {
                    if (pier)
                        RealmBuildQueue.footing(brush, x, floor - 8, z, s.foundation);
                    continue;
                }
                brush.clear(x, x, floor + 1, Math.max(floor + 4, brush.surface(x, z) + 8), z, z);
                brush.set(x, floor, z, Math.floorMod(x, 9) == 0 || Math.floorMod(z, 9) == 0 ? s.trim : s.paving);
                brush.set(x, floor - 1, z, s.foundation);
                if (pier || under)
                    RealmBuildQueue.footing(brush, x, floor - 1, z, s.foundation);
            }
    }

    private static void walls(Brush brush, Style s, int floor, int x1, int x2, int z1, int z2) {
        for (int x = x1; x <= x2; x++)
            for (int z = z1; z <= z2; z++) {
                boolean outer = Math.abs(x) == s.west || z == s.north || z == s.south;
                boolean inner = Math.abs(x) == s.west - 3 || z == s.north + 3 || z == s.south - 3;
                int along = Math.abs(x) > s.west - 4 ? z : x;
                // The way through for the landing's stair
                int from = x > 0 && Math.abs(z - s.arrival) <= 2 ? 7 : 1;
                for (int up = from; up <= HEIGHT; up++)
                    brush.set(x, floor + up, z, up == HEIGHT - 3 || up == HEIGHT ? s.trim : s.wall);
                if (outer && Math.floorMod(along, 3) != 0) {
                    brush.set(x, floor + HEIGHT + 1, z, s.wall);
                    brush.set(x, floor + HEIGHT + 2, z, s.trim);
                } else if (inner && Math.floorMod(along, 8) == 0) {
                    brush.set(x, floor + HEIGHT + 1, z, s.lamp);
                }
            }
    }

    /** A tower of floors with windows, a chest on each and a ladder through them; round ones end in a spire. */
    private static void tower(List<RealmBuildQueue.Step> steps, Style s, int floor, int cx, int cz, int half, int height) {
        steps.add(new RealmBuildQueue.Step(cx, cz, brush -> {
            int reach = s.round ? half * half + half : 2 * half * half;
            for (int x = -half; x <= half; x++)
                for (int z = -half; z <= half; z++) {
                    if (x * x + z * z > reach)
                        continue;
                    boolean wall = Math.abs(x) == half || Math.abs(z) == half || s.round
                            && ((Math.abs(x) + 1) * (Math.abs(x) + 1) + z * z > reach || x * x + (Math.abs(z) + 1) * (Math.abs(z) + 1) > reach);
                    brush.set(cx + x, floor, cz + z, s.paving);
                    RealmBuildQueue.footing(brush, cx + x, floor, cz + z, s.foundation);
                    for (int up = 1; up <= height; up++) {
                        int level = up % STOREY;
                        BlockState state = level == 0 ? (wall ? s.trim : s.floor) : !wall ? of(Blocks.AIR)
                                : (level == 3 || level == 4) && (x == 0 || z == 0) ? s.pane : s.wall;
                        brush.set(cx + x, floor + up, cz + z, state);
                    }
                }
            // The roof: a spire for the frost, stepped terraces for the temple
            int y = floor + height + 1;
            for (int r = half + 1, tier = 0; r >= 0; r--) {
                int thick = s.round ? 2 : 1;
                for (int t = 0; t < thick; t++, tier++)
                    for (int x = -r; x <= r; x++)
                        for (int z = -r; z <= r; z++)
                            if (!s.round || x * x + z * z <= r * r + r)
                                brush.set(cx + x, y + tier, cz + z, r % 3 == 0 ? s.trim : s.roof);
                if (r == 0)
                    brush.set(cx, y + tier, cz, s.lamp);
            }
            // A door to the middle of the castle, the ladder on a post of its own, and what each floor holds
            // (the gate towers open northwards, as the gatehouse stands beside them)
            int sx = Integer.signum(cx), sz = Integer.signum(cz);
            boolean gateTower = Math.abs(cx) < 20;
            for (int up = 1; up <= 3; up++)
                for (int depth = 0; depth < 2; depth++)
                    brush.set(gateTower ? cx : cx - sx * (half - depth), floor + up, gateTower ? cz - half + depth : cz,
                            of(Blocks.AIR));
            // Ways out on to the wall walk, from the floor level with its top
            for (int e = half - 2; e <= half; e++)
                for (int d = 1; d <= 3; d++)
                    for (int up = HEIGHT + 1; up <= HEIGHT + 2; up++) {
                        if (half == 7 && d > 1) {
                            brush.set(cx - sx * e, floor + up, cz + sz * d, of(Blocks.AIR));
                            brush.set(cx + sx * d, floor + up, cz - sz * e, of(Blocks.AIR));
                        } else if (Math.abs(cx) > 40 && half == 5 && d < 3) {
                            brush.set(cx + sx * d, floor + up, cz - e, of(Blocks.AIR));
                            brush.set(cx + sx * d, floor + up, cz + e, of(Blocks.AIR));
                        }
                    }
            int top = (height - 1) / STOREY * STOREY;
            brush.fill(cx + 1, cx + 1, floor + 1, floor + top, cz - half + 1, cz - half + 1, s.pillar);
            brush.fill(cx + 1, cx + 1, floor + 1, floor + top, cz - half + 2, cz - half + 2,
                    of(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
            for (int base = 0, level = 0; base < height - 1; base += STOREY, level++) {
                brush.set(cx, floor + base + STOREY - 1, cz, s.lamp);
                RealmBuildQueue.chest(brush, cx, floor + base + 1, cz + half - 2, Direction.NORTH,
                        s.name + "_castle_" + (level % 2 == 0 ? "supplies" : "armory"));
            }
        }));
    }

    private static void gate(Brush brush, Style s, int floor) {
        brush.fill(-6, 6, floor + 1, floor + 18, s.south - 6, s.south, s.wall);
        brush.clear(-3, 3, floor + 1, floor + 9, s.south - 6, s.south);
        brush.fill(-6, 6, floor + 19, floor + 19, s.south - 6, s.south, s.trim);
        for (int x = -6; x <= 6; x += 3)
            brush.set(x, floor + 20, s.south, s.lamp);
        // The raised portcullis
        brush.fill(-3, 3, floor + 8, floor + 9, s.south - 1, s.south - 1, of(Blocks.IRON_BARS));
        // Steps from the gate down to the land
        BlockState stair = s.stair.setValue(StairBlock.FACING, Direction.NORTH);
        for (int step = 1; step <= 200; step++) {
            int z = s.south + step, y = floor - step + 1;
            if (brush.surface(0, z) >= y)
                break;
            for (int x = -3; x <= 3; x++) {
                brush.set(x, y, z, stair);
                brush.clear(x, x, y + 1, y + 5, z, z);
                if (Math.abs(x) == 3 || step % 8 == 0)
                    RealmBuildQueue.footing(brush, x, y, z, s.foundation);
            }
        }
    }

    /** A furnished hall of one or more floors under a ridged roof, its great door on the {@code door} side. */
    private static void hall(List<RealmBuildQueue.Step> steps, Style s, int floor, int x1, int x2, int z1, int z2, int floors,
            Direction door, String use) {
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        steps.add(new RealmBuildQueue.Step(mx, mz, brush -> {
            int top = floors * STOREY;
            for (int x = x1; x <= x2; x++)
                for (int z = z1; z <= z2; z++) {
                    boolean wx = x == x1 || x == x2, wz = z == z1 || z == z2;
                    brush.set(x, floor, z, s.floor);
                    for (int up = 1; up <= top; up++) {
                        int level = up % STOREY;
                        BlockState state = wx && wz || (wx && (z - z1) % 6 == 0) || (wz && (x - x1) % 6 == 0) ? s.pillar
                                : wx || wz ? level == 0 ? s.trim : level >= 3 && level <= 4 && (x + z & 3) < 2 ? s.pane : s.wall
                                : level == 0 ? s.floor : of(Blocks.AIR);
                        brush.set(x, floor + up, z, state);
                    }
                }
            // Roof tiers drawing in along the shorter side
            boolean alongZ = z2 - z1 > x2 - x1;
            for (int tier = 0; ; tier++) {
                int a1 = alongZ ? x1 - 1 + tier : x1 - 1, a2 = alongZ ? x2 + 1 - tier : x2 + 1;
                int b1 = alongZ ? z1 - 1 : z1 - 1 + tier, b2 = alongZ ? z2 + 1 : z2 + 1 - tier;
                if (a1 > a2 || b1 > b2)
                    break;
                brush.fill(a1, a2, floor + top + 1 + tier, floor + top + 1 + tier, b1, b2, tier % 4 == 0 ? s.trim : s.roof);
            }
        }));
        steps.add(new RealmBuildQueue.Step(mx, mz, brush -> furnish(brush, s, floor, x1, x2, z1, z2, floors, door, use)));
    }

    private static void furnish(Brush brush, Style s, int floor, int x1, int x2, int z1, int z2, int floors, Direction door,
            String use) {
        int mx = (x1 + x2) / 2, mz = (z1 + z2) / 2;
        // The great door
        if (door.getAxis() == Direction.Axis.X) {
            int x = door == Direction.EAST ? x2 : x1;
            brush.clear(x, x, floor + 1, floor + 4, mz - 2, mz + 2);
        } else {
            brush.clear(mx - 2, mx + 2, floor + 1, floor + 5, z2, z2);
        }
        String table = s.name + "_castle_";
        for (int level = 0; level < floors; level++) {
            int y = floor + level * STOREY + 1;
            for (int x = x1 + 5; x <= x2 - 4; x += 8)
                for (int z = z1 + 5; z <= z2 - 4; z += 8)
                    brush.set(x, y + STOREY - 2, z, s.lamp);
            String kind = use.equals("keep") ? level == 0 ? "feast" : level == 1 ? "library" : "treasury"
                    : level == 0 ? use : use.equals("feast") ? "barracks" : "store";
            switch (kind) {
                case "feast" -> {
                    brush.fill(mx - 1, mx + 1, y, y, z1 + 4, z2 - 4, of(Blocks.SPRUCE_SLAB));
                    for (int z = z1 + 5; z <= z2 - 5; z += 3)
                        for (int x : new int[] {mx - 3, mx + 3})
                            brush.set(x, y, z, s.stair.setValue(StairBlock.FACING, x < mx ? Direction.WEST : Direction.EAST));
                    RealmBuildQueue.chest(brush, x1 + 1, y, z1 + 1, Direction.SOUTH, table + "supplies");
                    RealmBuildQueue.chest(brush, x2 - 1, y, z1 + 1, Direction.SOUTH, table + "supplies");
                }
                case "library" -> {
                    for (int x = x1 + 3; x <= x2 - 3; x += 4)
                        brush.fill(x, x, y, y + 3, z1 + 3, mz - 4, of(Blocks.BOOKSHELF));
                    for (int x = x1 + 3; x <= x2 - 3; x += 4)
                        brush.fill(x, x, y, y + 3, mz + 4, z2 - 3, of(Blocks.BOOKSHELF));
                    brush.set(mx, y, z1 + 1, of(Blocks.ENCHANTING_TABLE));
                    brush.set(mx - 2, y, z1 + 1, of(Blocks.LECTERN));
                    RealmBuildQueue.chest(brush, x1 + 1, y, z2 - 1, Direction.NORTH, table + "house");
                }
                case "armory" -> {
                    for (int x = x1 + 3; x <= x2 - 3; x += 4) {
                        brush.set(x, y, z1 + 1, of((x - x1) % 8 == 3 ? Blocks.ANVIL : Blocks.SMITHING_TABLE));
                        RealmBuildQueue.chest(brush, x, y, z2 - 1, Direction.NORTH, table + "armory");
                    }
                    brush.set(mx - 3, y, z1 + 3, of(Blocks.BLAST_FURNACE));
                    brush.set(mx + 3, y, z1 + 3, of(Blocks.GRINDSTONE));
                }
                case "barracks" -> {
                    for (int z = z1 + 4; z <= z2 - 4; z += 3)
                        if (Math.abs(z - mz) > 2)
                            for (int x : new int[] {x1 + 1, x2 - 2}) {
                                BlockState bed = s.bed.setValue(BedBlock.FACING, Direction.EAST);
                                brush.level().setBlock(brush.at(x, y, z), bed.setValue(BedBlock.PART, BedPart.FOOT), 2 | 16);
                                brush.level().setBlock(brush.at(x + 1, y, z), bed.setValue(BedBlock.PART, BedPart.HEAD), 2 | 16);
                            }
                    brush.fill(mx - 1, mx + 1, y, y, mz, mz, s.carpet);
                    RealmBuildQueue.chest(brush, mx - 2, y, z1 + 1, Direction.SOUTH, table + "house");
                    RealmBuildQueue.chest(brush, mx + 2, y, z2 - 1, Direction.NORTH, table + "armory");
                }
                case "kitchen" -> {
                    for (int x = x1 + 2; x <= x2 - 2; x += 2)
                        brush.set(x, y, z1 + 1, of(x % 6 == 0 ? Blocks.CAULDRON : x % 4 == 0 ? Blocks.SMOKER : Blocks.CRAFTING_TABLE));
                    brush.fill(mx - 4, mx + 4, y, y, mz, mz, of(Blocks.SPRUCE_SLAB));
                    for (int x = x1 + 2; x <= x2 - 2; x += 5)
                        RealmBuildQueue.chest(brush, x, y, z2 - 1, Direction.NORTH, table + "supplies");
                }
                case "treasury" -> {
                    brush.fill(mx - 3, mx + 3, y, y, z1 + 1, z1 + 2, of(Blocks.GOLD_BLOCK));
                    for (int x = x1 + 4; x <= x2 - 4; x += 6)
                        RealmBuildQueue.chest(brush, x, y, z2 - 2, Direction.NORTH, table + "treasury");
                }
                default -> {
                    for (int x = x1 + 4; x <= x2 - 2; x += 4) {
                        brush.fill(x, x + 1, y, y + 1, z1 + 1, z1 + 2, of(x % 8 == 0 ? Blocks.HAY_BLOCK : Blocks.BARREL));
                        RealmBuildQueue.chest(brush, x, y, z2 - 1, Direction.NORTH, table + "supplies");
                    }
                }
            }
        }
        // Ladders between the floors, on the back wall
        if (floors > 1) {
            int x = x1 + 2, z = z1 + 1;
            brush.fill(x, x, floor + 1, floor + (floors - 1) * STOREY, z, z,
                    of(Blocks.LADDER).setValue(LadderBlock.FACING, Direction.SOUTH));
            brush.clear(x, x, floor + (floors - 1) * STOREY + 1, floor + (floors - 1) * STOREY + 2, z, z);
        }
    }

    private static void keeper(Brush brush, Style s, int floor, int x, int z, int number) {
        if (brush.level().getDifficulty() == Difficulty.PEACEFUL)
            return;
        EntityType<RealmCreature> type = s.name.equals("frost")
                ? (number % 2 == 0 ? ModFrost.FROST_GOLEM : ModFrost.FROST_PALES).get()
                : (number % 3 == 0 ? ModAncient.MOSS_SENTINEL : number % 3 == 1 ? ModAncient.THORN_STALKER : ModAncient.ANCESTRAL_SPIRIT).get();
        RealmCreature creature = type.create(brush.level());
        if (creature == null)
            return;
        BlockPos at = brush.at(x, floor + 1, z);
        creature.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        creature.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        creature.setPersistenceRequired();
        brush.level().addFreshEntity(creature);
    }
}
