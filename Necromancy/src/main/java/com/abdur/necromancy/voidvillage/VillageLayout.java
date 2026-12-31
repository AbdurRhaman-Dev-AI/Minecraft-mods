package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.voidvillage.Canvas.Frame;
import com.abdur.necromancy.voidvillage.Canvas.Resident;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a whole void village: islands, plaza, landmark, roads, buildings, bridges, lamps, gardens and people. A building
 * is only placed where its whole footprint is free ground and a walk from its door to a road exists.
 */
public final class VillageLayout {
    public enum Size {
        SMALL(28, 0, 5, 9, 5, 8), MEDIUM(34, 1, 10, 17, 8, 13), LARGE(40, 3, 18, 28, 12, 18);

        final int radius, sides;
        public final int minBuildings, maxBuildings, minPeople, maxPeople;

        Size(int radius, int sides, int minBuildings, int maxBuildings, int minPeople, int maxPeople) {
            this.radius = radius;
            this.sides = sides;
            this.minBuildings = minBuildings;
            this.maxBuildings = maxBuildings;
            this.minPeople = minPeople;
            this.maxPeople = maxPeople;
        }
    }

    private static final class Island {
        final int x, y, z, r;
        final double phase;

        Island(int x, int y, int z, int r, double phase) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.r = r;
            this.phase = phase;
        }

        double inside(int cx, int cz) {
            double dx = cx - x, dz = cz - z;
            return Landscape.radius(r, phase, Math.atan2(dz, dx)) - Math.sqrt(dx * dx + dz * dz);
        }
    }

    /** A placed building: its name, footprint on the map, the way in and the beds it holds. */
    public record Building(String kind, int minX, int minZ, int maxX, int maxZ, BlockPos approach, List<BlockPos> beds) {
        public boolean overlaps(Building o) {
            return minX <= o.maxX && maxX >= o.minX && minZ <= o.maxZ && maxZ >= o.minZ;
        }
    }

    /** Everything about one drawn village. */
    public record Village(Size size, Theme theme, BlockPos plaza, Canvas canvas, List<Building> buildings, Set<Long> paths,
            List<int[]> clear, int reach, int islands) {
    }

    private final Canvas canvas = new Canvas();
    private final Random random;
    private final Size size;
    private final Theme theme;
    private final Buildings make;
    private final List<Island> islands = new ArrayList<>();
    private final Map<Long, Island> ground = new HashMap<>();
    private final Set<Long> reserved = new HashSet<>(), paths = new HashSet<>();
    private final List<Building> buildings = new ArrayList<>();
    private final List<BlockPos> posts = new ArrayList<>();
    private final BlockPos plaza;

    private VillageLayout(BlockPos plaza, long seed, Theme theme, Size size) {
        this.plaza = plaza;
        this.random = new Random(seed);
        this.theme = theme;
        this.size = size;
        this.make = new Buildings(theme, random);
    }

    /** {@code plaza} is the floor block in the middle of the main island. */
    public static Village design(BlockPos plaza, long seed, Theme theme, Size size) {
        // A crowded arrangement can run out of ground before everyone has a bed: draw it again another way
        Village best = null;
        long most = -1;
        for (int attempt = 0; attempt < 24; attempt++) {
            Village village = new VillageLayout(plaza, seed + attempt * 0x9E3779B97F4A7C15L, theme, size).draw();
            long people = village.canvas().residents.stream()
                    .filter(r -> !r.kind().equals("vv_guard") && !r.kind().equals("vv_golem")).count();
            if (people >= size.minPeople && connected(village))
                return village;
            if (people > most) {
                best = village;
                most = people;
            }
        }
        return best;
    }

    /** True when every building can be walked to from the square along the roads. */
    private static boolean connected(Village village) {
        Set<Long> reached = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> open = new java.util.ArrayDeque<>();
        int sx = village.plaza().getX(), sz = village.plaza().getZ() + 4;
        open.add(new int[] {sx, sz});
        reached.add(key(sx, sz));
        while (!open.isEmpty()) {
            int[] at = open.poll();
            for (Direction way : Direction.Plane.HORIZONTAL) {
                int x = at[0] + way.getStepX(), z = at[1] + way.getStepZ();
                if (village.paths().contains(key(x, z)) && reached.add(key(x, z)))
                    open.add(new int[] {x, z});
            }
        }
        return village.buildings().stream().allMatch(b -> reached.contains(key(b.approach().getX(), b.approach().getZ())));
    }

    static long key(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    private Village draw() {
        Island main = new Island(plaza.getX(), plaza.getY(), plaza.getZ(), size.radius, random.nextDouble() * 6);
        islands.add(main);
        Direction[] sideDirs = {Direction.EAST, Direction.WEST, Direction.NORTH};
        if (random.nextBoolean())
            sideDirs = new Direction[] {Direction.WEST, Direction.EAST, Direction.NORTH};
        int sides = size == Size.MEDIUM ? 1 + random.nextInt(2) : size == Size.LARGE ? 2 + random.nextInt(2) : 0;
        for (int i = 0; i < sides; i++) {
            int r = 15 + random.nextInt(3), far = size.radius + 14 + random.nextInt(5) + r, dy = random.nextInt(5) - 2;
            islands.add(new Island(plaza.getX() + sideDirs[i].getStepX() * far, plaza.getY() + dy,
                    plaza.getZ() + sideDirs[i].getStepZ() * far, r, random.nextDouble() * 6));
        }
        List<int[]> clear = new ArrayList<>();
        int reach = size.radius + 6;
        for (Island island : islands) {
            int e = (int) (island.r * 1.15) + 1;
            for (int x = island.x - e; x <= island.x + e; x++)
                for (int z = island.z - e; z <= island.z + e; z++) {
                    double inside = island.inside(x, z);
                    if (inside < 0 || ground.containsKey(key(x, z)))
                        continue;
                    ground.put(key(x, z), island);
                    clear.add(new int[] {x, island.y, z});
                    Landscape.column(canvas, x, island.y, z, inside, theme, random);
                }
            reach = Math.max(reach, Math.max(Math.abs(island.x - plaza.getX()), Math.abs(island.z - plaza.getZ())) + e);
        }

        plaza();
        landmark();
        Frame gate = new Frame(canvas, plaza.getX(), plaza.getY(), plaza.getZ() + size.radius - 6, Direction.SOUTH, Direction.EAST);
        make.gate(gate);
        for (int a : new int[] {-3, -2, 2, 3})
            reserved.add(key(gate.x() + a, gate.z()));
        buildings.add(new Building("gate", gate.x() - 3, gate.z(), gate.x() + 3, gate.z(), gate.pos(0, 1, 2), List.of()));

        // Main roads: in through the gate, and out to every side
        road(main, plaza.getX(), plaza.getZ() + size.radius - 3);
        for (Direction dir : new Direction[] {Direction.EAST, Direction.WEST, Direction.NORTH}) {
            int far = (int) (size.radius * .85) - 1;
            road(main, plaza.getX() + dir.getStepX() * far, plaza.getZ() + dir.getStepZ() * far);
        }
        for (int i = 1; i < islands.size(); i++)
            bridge(main, islands.get(i), sideDirs[i - 1], i);
        entranceDock();
        if (theme == Theme.AURORA)
            for (int i = sides; i < 2; i++)
                lookout(main, sideDirs[i]);

        structures(main);
        lamps();
        decorate();
        residents(main);
        return new Village(size, theme, plaza, canvas, buildings, paths, clear, reach, islands.size());
    }

    // ------------------------------------------------------------------ centre

    private void plaza() {
        int pattern = random.nextInt(3), px = plaza.getX(), py = plaza.getY(), pz = plaza.getZ();
        BlockState inlay = theme.glow().crystal();
        for (int x = -8; x <= 8; x++)
            for (int z = -8; z <= 8; z++) {
                if (x * x + z * z > 72)
                    continue;
                boolean line = switch (pattern) {
                    case 0 -> (int) Math.sqrt(x * x + z * z) == 5;
                    case 1 -> Math.abs(x) == Math.abs(z);
                    default -> Math.abs(x) + Math.abs(z) == 6;
                };
                BlockState state = line ? VVBlocks.DARK.state() : theme.path();
                if (line && (x + z & 3) == 0 && (theme == Theme.AURORA || random.nextInt(3) == 0))
                    state = inlay;
                canvas.set(new BlockPos(px + x, py, pz + z), state);
                paths.add(key(px + x, pz + z));
            }
        // The crystal monument
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++) {
                reserved.add(key(px + x, pz + z));
                paths.remove(key(px + x, pz + z));
                boolean edge = Math.max(Math.abs(x), Math.abs(z)) == 2;
                canvas.set(new BlockPos(px + x, py + 1, pz + z), edge ? Canvas.slab(VVBlocks.DARK, false) : VVBlocks.CARVED.get().defaultBlockState());
            }
        for (int up = 2; up <= 7; up++)
            canvas.set(plaza.above(up), Theme.purple());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int h = 3 + random.nextInt(3);
            for (int up = 2; up <= h; up++)
                canvas.set(plaza.above(up).relative(side), up == h ? inlay : Theme.purple());
        }
        // Notice board and benches round the edge
        BlockPos board = plaza.offset(-6, 1, -4);
        reserved.add(key(board.getX(), board.getZ()));
        paths.remove(key(board.getX(), board.getZ()));
        canvas.set(board, Blocks.WARPED_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.StandingSignBlock.ROTATION, 14));
        canvas.signs.put(board, List.of(Component.translatable("sign.necromancy.vv_notice.0"), Component.translatable("sign.necromancy.vv_notice.1"),
                Component.translatable("sign.necromancy.vv_notice.2"), Component.translatable("sign.necromancy.vv_notice.3")));
        for (int i = -1; i <= 1; i++)
            for (int[] bench : new int[][] {{6, i + 3}, {-6, i + 3}}) {
                canvas.set(plaza.offset(bench[0], 1, bench[1]), Canvas.stair(VVBlocks.PLANKS, bench[0] > 0 ? Direction.EAST : Direction.WEST));
                reserved.add(key(px + bench[0], pz + bench[1]));
                paths.remove(key(px + bench[0], pz + bench[1]));
            }
    }

    private void landmark() {
        boolean tower = random.nextInt(3) == 0;
        int back = 16;
        Frame f = new Frame(canvas, plaza.getX(), plaza.getY(), plaza.getZ() - back, Direction.SOUTH, Direction.EAST);
        if (tower)
            make.voidTower(f);
        else
            make.hall(f);
        claim(tower ? "tower_landmark" : "hall", f, tower ? 6 : 8, tower ? 6 : 6, List.of());
        connect(islands.get(0), f.pos(0, 0, (tower ? 6 : 6) + 2), 1);
        if (theme == Theme.ANCIENT || random.nextInt(4) == 0) {
            Frame cellar = tower ? new Frame(canvas, f.x() + 4, f.y(), f.z() + 4, f.front(), f.right())
                    : new Frame(canvas, f.x() + 7, f.y(), f.z() + 4, f.front(), f.right());
            make.basement(cellar);
            canvas.set(cellar.pos(-2, 1, -2), theme.carpet().defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ ground, roads and footprints

    private boolean free(Island island, int x, int z) {
        long k = key(x, z);
        return ground.get(k) == island && !reserved.contains(k);
    }

    private Building claim(String kind, Frame f, int w, int d, List<BlockPos> beds) {
        BlockPos one = f.pos(-w, 0, -d), two = f.pos(w, 0, d + 1);
        int minX = Math.min(one.getX(), two.getX()), maxX = Math.max(one.getX(), two.getX());
        int minZ = Math.min(one.getZ(), two.getZ()), maxZ = Math.max(one.getZ(), two.getZ());
        for (int x = minX; x <= maxX; x++)
            for (int z = minZ; z <= maxZ; z++) {
                reserved.add(key(x, z));
                paths.remove(key(x, z));
            }
        Building building = new Building(kind, minX, minZ, maxX, maxZ, f.pos(0, 1, d + 2), beds);
        buildings.add(building);
        return building;
    }

    /** The shortest walk over free ground from a spot to any road, or null when there is none. */
    private List<int[]> walk(Island island, int x, int z) {
        if (!free(island, x, z))
            return null;
        Map<Long, int[]> from = new HashMap<>();
        ArrayDeque<int[]> open = new ArrayDeque<>();
        open.add(new int[] {x, z});
        from.put(key(x, z), null);
        while (!open.isEmpty()) {
            int[] at = open.poll();
            if (paths.contains(key(at[0], at[1]))) {
                List<int[]> way = new ArrayList<>();
                for (int[] step = at; step != null; step = from.get(key(step[0], step[1])))
                    way.add(step);
                return way;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int nx = at[0] + dir.getStepX(), nz = at[1] + dir.getStepZ();
                if (free(island, nx, nz) && !from.containsKey(key(nx, nz))) {
                    from.put(key(nx, nz), at);
                    open.add(new int[] {nx, nz});
                }
            }
        }
        return null;
    }

    private void pave(Island island, int x, int z) {
        if (!free(island, x, z) || !paths.add(key(x, z)))
            return;
        canvas.set(new BlockPos(x, island.y, z), random.nextInt(7) == 0 ? VVBlocks.COBBLE.state() : theme.path());
    }

    /** Paves a walk from a spot to the roads; {@code wide} 1 gives three blocks, 0 two. */
    private void paveWalk(Island island, List<int[]> way, int wide) {
        for (int[] at : way)
            for (int dx = wide == 1 ? -1 : 0; dx <= 1; dx++)
                for (int dz = wide == 1 ? -1 : 0; dz <= 1; dz++)
                    if (wide == 1 || dx == 0 || dz == 0)
                        pave(island, at[0] + dx, at[1] + dz);
    }

    private void connect(Island island, BlockPos spot, int wide) {
        List<int[]> way = walk(island, spot.getX(), spot.getZ());
        if (way != null)
            paveWalk(island, way, wide);
    }

    private void road(Island island, int x, int z) {
        connect(island, new BlockPos(x, island.y, z), 1);
    }

    // ------------------------------------------------------------------ bridges

    private void deck(int x, int z, int half, BlockState full, BlockState slab) {
        int y = half / 2;
        canvas.set(new BlockPos(x, y, z), full);
        if ((half & 1) == 1)
            canvas.set(new BlockPos(x, y + 1, z), slab);
        paths.add(key(x, z));
    }

    private void bridge(Island main, Island side, Direction dir, int index) {
        Direction across = dir.getClockWise();
        int length = Math.abs(side.x - main.x) + Math.abs(side.z - main.z);
        int start = 0, end = length;
        for (int k = 0; k <= length; k++) {
            Island here = ground.get(key(main.x + dir.getStepX() * k, main.z + dir.getStepZ() * k));
            if (here == main)
                start = k;
            if (here == side) {
                end = k;
                break;
            }
        }
        // 0 void stone, 1 arch, 2 crystal, 3 hanging
        int style = index == 1 ? random.nextInt(2) : 2 + random.nextInt(2);
        BlockState full = style == 3 ? VVBlocks.PLANKS.state() : style == 2 ? theme.path() : VVBlocks.BRICKS.state();
        BlockState slab = Canvas.slab(style == 3 ? VVBlocks.PLANKS : VVBlocks.BRICKS, false);
        BlockState rail = style >= 2 ? VVBlocks.FENCE.get().defaultBlockState() : VVBlocks.WALL.get().defaultBlockState();
        for (int k = Math.min(start - 4, (int) (main.r * .8) - 2); k <= end + 4; k++) {
            double t = Math.max(0, Math.min(1, (k - start - 1) / (double) Math.max(1, end - start - 2)));
            int half = (int) Math.round(main.y * 2 + (side.y - main.y) * 2 * t);
            for (int a = -2; a <= 2; a++) {
                int x = main.x + dir.getStepX() * k + across.getStepX() * a, z = main.z + dir.getStepZ() * k + across.getStepZ() * a;
                Island here = ground.get(key(x, z));
                if (here != null) {
                    if (Math.abs(a) <= 1)
                        pave(here, x, z);
                    continue;
                }
                if (Math.abs(a) <= 1) {
                    deck(x, z, half, full, slab);
                    continue;
                }
                // Railing, lamps and what holds it all up
                BlockPos edge = new BlockPos(x, half / 2, z);
                canvas.set(edge, VVBlocks.DARK.state());
                canvas.set(edge.above(), rail);
                if ((half & 1) == 1)
                    canvas.set(edge.above(2), rail);
                int post = edge.getY() + ((half & 1) == 1 ? 3 : 2);
                if (k % 5 == 0) {
                    canvas.set(new BlockPos(x, post, z), VVBlocks.FENCE.get().defaultBlockState());
                    canvas.set(new BlockPos(x, post + 1, z), style == 2 ? theme.glow().crystal() : theme.glow().lantern());
                }
                if (style == 2 && k % 4 == 0)
                    canvas.set(edge.below(), theme.glow().crystal());
                if (style == 3 && k % 3 == 0)
                    canvas.set(edge.below(), Blocks.CHAIN.defaultBlockState());
                if (style == 1) {
                    // The underside curves up to the middle of the span
                    double s = (k - start) / (double) Math.max(1, end - start);
                    int drop = (int) Math.round(6 * Math.pow(Math.abs(2 * Math.max(0, Math.min(1, s)) - 1), 2));
                    for (int down = 1; down <= drop; down++)
                        canvas.set(edge.below(down), down == drop ? VVBlocks.DARK.state() : VVBlocks.BRICKS.state());
                }
            }
        }
        posts.add(new BlockPos(main.x + dir.getStepX() * (start - 3), main.y + 1, main.z + dir.getStepZ() * (start - 3)));
        // The road goes on into the side island
        for (int k = end; k <= length - 2; k++)
            for (int a = -1; a <= 1; a++)
                pave(side, main.x + dir.getStepX() * k + across.getStepX() * a, main.z + dir.getStepZ() * k + across.getStepZ() * a);
    }

    /** South of the gate the road runs out to a landing with lamps, the way in and the way out. */
    private void entranceDock() {
        int y = plaza.getY(), from = plaza.getZ() + (int) (size.radius * .8);
        int to = plaza.getZ() + size.radius + 14;
        for (int z = from; z <= to; z++)
            for (int x = -3; x <= 3; x++) {
                int px = plaza.getX() + x;
                boolean landing = z > to - 5;
                Island here = ground.get(key(px, z));
                if (here != null && Math.abs(x) <= 1)
                    pave(here, px, z);
                if (ground.containsKey(key(px, z)) || (!landing && Math.abs(x) > 2))
                    continue;
                if (Math.abs(x) <= 1 || landing && Math.abs(x) <= 2 && z < to)
                    deck(px, z, y * 2, theme.path(), Canvas.slab(VVBlocks.BRICKS, false));
                else {
                    canvas.set(new BlockPos(px, y, z), VVBlocks.DARK.state());
                    canvas.set(new BlockPos(px, y + 1, z), VVBlocks.WALL.get().defaultBlockState());
                    if (z % 5 == 0 || z == to)
                        canvas.set(new BlockPos(px, y + 2, z), theme.glow().lantern());
                }
            }
        for (int x = -2; x <= 2; x++) {
            canvas.set(new BlockPos(plaza.getX() + x, y, to), VVBlocks.DARK.state());
            canvas.set(new BlockPos(plaza.getX() + x, y + 1, to), VVBlocks.WALL.get().defaultBlockState());
        }
        posts.add(new BlockPos(plaza.getX(), y + 1, plaza.getZ() + size.radius - 3));
    }

    /** A narrow crystal bridge out to a round platform with a view. */
    private void lookout(Island main, Direction dir) {
        Direction across = dir.getClockWise();
        int start = (int) (size.radius * .8), centre = size.radius + 13, y = main.y;
        for (int k = start; k <= centre; k++)
            for (int a = -2; a <= 2; a++) {
                int x = main.x + dir.getStepX() * k + across.getStepX() * a, z = main.z + dir.getStepZ() * k + across.getStepZ() * a;
                Island here = ground.get(key(x, z));
                if (here != null) {
                    if (Math.abs(a) <= 1)
                        pave(here, x, z);
                    continue;
                }
                if (Math.abs(a) <= 1 && k < centre)
                    deck(x, z, y * 2, theme.path(), Canvas.slab(VVBlocks.BRICKS, false));
                else {
                    canvas.set(new BlockPos(x, y, z), VVBlocks.DARK.state());
                    canvas.set(new BlockPos(x, y + 1, z), VVBlocks.FENCE.get().defaultBlockState());
                    if (k % 4 == 0)
                        canvas.set(new BlockPos(x, y - 1, z), theme.glow().crystal());
                }
            }
        int cx = main.x + dir.getStepX() * (centre + 3), cz = main.z + dir.getStepZ() * (centre + 3);
        for (int x = -4; x <= 4; x++)
            for (int z = -4; z <= 4; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 4.3 || ground.containsKey(key(cx + x, cz + z)))
                    continue;
                deck(cx + x, cz + z, y * 2, r > 3 ? VVBlocks.DARK.state() : theme.path(), Canvas.slab(VVBlocks.BRICKS, false));
                for (int down = 1; down <= 4 - (int) r; down++)
                    canvas.set(new BlockPos(cx + x, y - down, cz + z), VVBlocks.COBBLE.state());
                boolean mouth = x * -dir.getStepX() + z * -dir.getStepZ() >= 3 && Math.abs(x * across.getStepX() + z * across.getStepZ()) <= 1;
                if (r > 3.2 && !mouth)
                    canvas.set(new BlockPos(cx + x, y + 1, cz + z), VVBlocks.FENCE.get().defaultBlockState());
                else
                    canvas.set(new BlockPos(cx + x, y + 1, cz + z), Blocks.AIR.defaultBlockState());
            }
        canvas.set(new BlockPos(cx, y + 1, cz), theme.glow().crystal());
    }

    // ------------------------------------------------------------------ buildings

    /**
     * Looks for room for a building near a wished for spot and builds it there, door towards the island's middle.
     * Returns null when there is no room with a safe way to a road.
     */
    private Building place(String kind, Island island, double wishAngle, int w, int d, Consumer<Frame> build) {
        for (int attempt = 0; attempt < 700; attempt++) {
            double spread = .4 + attempt / 150.0, angle = wishAngle + (random.nextDouble() - .5) * spread * 2;
            double far = Math.sqrt(random.nextDouble()) * (island.r - Math.min(w, d));
            int x = island.x + (int) Math.round(Math.cos(angle) * far), z = island.z + (int) Math.round(Math.sin(angle) * far);
            int dx = island.x - x, dz = island.z - z;
            Direction front = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST)
                    : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
            Direction right = random.nextBoolean() ? front.getClockWise() : front.getCounterClockWise();
            Frame f = new Frame(canvas, x, island.y, z, front, right);
            if (!fits(island, f, w, d))
                continue;
            BlockPos step = f.pos(0, 0, d + 2);
            // The doorstep is part of the plot; look for the road from just beyond it
            BlockPos out = f.pos(0, 0, d + 3);
            // The walk must go round the plot, not through the house that is about to stand there
            List<Long> plot = new ArrayList<>();
            for (int a = -w; a <= w; a++)
                for (int b = -d; b <= d + 1; b++) {
                    BlockPos at = f.pos(a, 0, b);
                    plot.add(key(at.getX(), at.getZ()));
                }
            reserved.addAll(plot);
            List<int[]> way = walk(island, out.getX(), out.getZ());
            if (way == null) {
                plot.forEach(reserved::remove);
                continue;
            }
            int before = canvas.beds.size();
            build.accept(f);
            for (int a = -w; a <= w; a++)
                for (int b = d + 1; b <= d + 2; b++) {
                    BlockPos at = f.pos(a, 0, b);
                    if (Math.abs(a) <= 1)
                        canvas.set(at, theme.path());
                }
            Building building = claim(kind, f, w, d, List.copyOf(canvas.beds.subList(before, canvas.beds.size())));
            paths.add(key(step.getX(), step.getZ()));
            paveWalk(island, way, 0);
            return building;
        }
        return null;
    }

    /** The whole plot, one block of air round it included, must be free ground of one island. */
    private boolean fits(Island island, Frame f, int w, int d) {
        for (int a = -w - 1; a <= w + 1; a++)
            for (int b = -d - 1; b <= d + 2; b++) {
                BlockPos at = f.pos(a, 0, b);
                long k = key(at.getX(), at.getZ());
                if (ground.get(k) != island || reserved.contains(k) || paths.contains(k))
                    return false;
            }
        return true;
    }

    /** On the wished for island if there is room, else on any other. */
    private Building placeAnywhere(String kind, int wished, double angle, int w, int d, Consumer<Frame> build) {
        Island first = islands.get(Math.min(wished, islands.size() - 1));
        Building built = place(kind, first, angle, w, d, build);
        for (int i = 0; built == null && i < islands.size(); i++)
            built = place(kind, islands.get(i), angle, w, d, build);
        return built;
    }

    private void structures(Island main) {
        double south = Math.PI / 2, west = Math.PI, east = 0, north = -Math.PI / 2;
        boolean large = size == Size.LARGE, small = size == Size.SMALL;
        if (!small) {
            placeAnywhere("market", 0, west + .6, 6, 4, make::market);
            placeAnywhere("blacksmith", 0, east + .4, 4, 4, make::blacksmith);
        }
        if (!small || theme == Theme.ECLIPSE)
            placeAnywhere("windmill", 1, north, 8, 3, make::windmill);
        int farms = small ? 1 : large ? 3 : 2;
        for (int i = 0; i < farms; i++)
            placeAnywhere("farm", i == 2 ? 2 : 1, random.nextDouble() * 6, 5, 4, make::farm);
        if (!small) {
            placeAnywhere("library", large ? 2 : 0, north + .7, 5, 4, make::library);
            placeAnywhere("storehouse", 1, random.nextDouble() * 6, 3, 3, make::storehouse);
            placeAnywhere("watchtower", 2, south + 1, 3, 3, make::watchtower);
        }
        if (large)
            placeAnywhere("watchtower", 3, north - 1, 3, 3, make::watchtower);
        if (large || theme == Theme.CRYSTAL || theme == Theme.ANCIENT || random.nextInt(4) == 0)
            placeAnywhere("shrine", 2, north - .5, 3, 3, f -> make.shrine(f, theme == Theme.ANCIENT));
        if (small && theme == Theme.CRYSTAL && buildings.stream().noneMatch(b -> b.kind().equals("shrine")))
            placeAnywhere("library", 0, north, 5, 4, make::library);

        // Houses of five shapes until everybody has a bed
        int people = size.minPeople + random.nextInt(size.maxPeople - size.minPeople + 1);
        int wished = size == Size.SMALL ? 4 + random.nextInt(2) : size == Size.MEDIUM ? 5 + random.nextInt(3) : 9 + random.nextInt(4);
        int houses = 0, design = random.nextInt(5);
        for (int tries = 0; tries < 30 && count() < size.maxBuildings; tries++) {
            if (houses >= wished && canvas.beds.size() >= people && count() >= size.minBuildings)
                break;
            double angle = south + (random.nextDouble() - .5) * 4.5;
            int island = large && tries % 5 == 4 ? 3 : 0;
            int w, d;
            Building built = switch (design++ % 5) {
                case 0 -> {
                    int cw = 3 + random.nextInt(2), cd = 3;
                    yield placeAnywhere("house_cottage", island, angle, cw, cd, f -> make.cottage(f, cw, cd));
                }
                case 1 -> {
                    int tw = 3 + random.nextInt(2);
                    yield placeAnywhere("house_townhouse", island, angle, tw, 3, f -> make.townhouse(f, tw, 3));
                }
                case 2 -> {
                    int ew = 5;
                    yield placeAnywhere("house_ell", island, angle, ew + 1, 3, f -> make.ell(f, ew, 3));
                }
                case 3 -> placeAnywhere("house_tower", island, angle, 4, 4, make::towerHouse);
                default -> {
                    int lw = 5 + random.nextInt(2);
                    yield placeAnywhere("house_long", island, angle, lw, 3, f -> make.longhouse(f, lw, 3));
                }
            };
            if (built == null)
                built = placeAnywhere("house_cottage", 0, angle, 3, 3, f -> make.cottage(f, 3, 3));
            if (built != null)
                houses++;
        }
        for (int i = 0; count() < size.minBuildings && i < 4; i++)
            placeAnywhere("storehouse", 0, random.nextDouble() * 6, 3, 3, make::storehouse);
        if (theme == Theme.SAKURA || theme == Theme.CRYSTAL || !small && random.nextBoolean())
            placeAnywhere("garden", 2, random.nextDouble() * 6, 4, 4, make::crystalGarden);
    }

    private int count() {
        return (int) buildings.stream().filter(b -> !b.kind().equals("gate") && !b.kind().equals("garden")).count();
    }

    // ------------------------------------------------------------------ lamps, gardens, trees

    private boolean open(int x, int z) {
        return ground.containsKey(key(x, z)) && !reserved.contains(key(x, z)) && !paths.contains(key(x, z));
    }

    private boolean openAround(int x, int z, int r) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                if (!open(x + dx, z + dz))
                    return false;
        return true;
    }

    private void lamp(int x, int z) {
        int y = ground.get(key(x, z)).y;
        canvas.set(new BlockPos(x, y + 1, z), VVBlocks.DARK.state());
        canvas.set(new BlockPos(x, y + 2, z), VVBlocks.FENCE.get().defaultBlockState());
        canvas.set(new BlockPos(x, y + 3, z), VVBlocks.FENCE.get().defaultBlockState());
        canvas.set(new BlockPos(x, y + 4, z), theme == Theme.SAKURA ? Theme.Glow.PINK.lantern()
                : random.nextBoolean() ? theme.glow().lantern() : Theme.Glow.AMBER.lantern());
        reserved.add(key(x, z));
    }

    private void lamps() {
        List<BlockPos> lit = new ArrayList<>();
        for (long k : paths.stream().sorted().toList()) {
            int x = (int) (k >> 32), z = (int) k;
            BlockPos here = new BlockPos(x, 0, z);
            if (lit.stream().anyMatch(o -> o.distSqr(here) < 64))
                continue;
            for (Direction dir : Direction.Plane.HORIZONTAL)
                if (open(x + dir.getStepX(), z + dir.getStepZ())) {
                    lamp(x + dir.getStepX(), z + dir.getStepZ());
                    lit.add(here);
                    break;
                }
        }
    }

    private void decorate() {
        Theme.Glow[] glows = Theme.Glow.values();
        List<BlockPos> trees = new ArrayList<>();
        List<Long> columns = ground.keySet().stream().sorted().collect(java.util.stream.Collectors.toList());
        java.util.Collections.shuffle(columns, random);
        int ruins = theme == Theme.ANCIENT ? 6 : random.nextInt(2), falls = 1;
        for (long k : columns) {
            int x = (int) (k >> 32), z = (int) k;
            Island island = ground.get(k);
            if (!open(x, z) || island.inside(x, z) < 2)
                continue;
            BlockPos above = new BlockPos(x, island.y + 1, z);
            BlockPos flat = above.atY(0);
            if (openAround(x, z, 2) && island.inside(x, z) > 3 && trees.stream().noneMatch(t -> t.distSqr(flat) < 81)) {
                // Mostly the village's own colour, with every other one somewhere among them
                Theme.Glow glow = trees.size() % 3 == 2 ? glows[(trees.size() / 3) % 4] : theme.glow();
                Landscape.tree(canvas, above, glow, random);
                trees.add(flat);
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        reserved.add(key(x + dx, z + dz));
                continue;
            }
            if (ruins > 0 && openAround(x, z, 2)) {
                ruins--;
                ruin(above);
                continue;
            }
            int roll = random.nextInt(100);
            BlockState deco = null;
            if (roll < 7)
                deco = ModVoid.VOID_BLOOM.get().defaultBlockState();
            else if (roll < (theme == Theme.SAKURA ? 16 : 10))
                deco = Blocks.PINK_PETALS.defaultBlockState();
            else if (roll < 18)
                deco = ModVoid.VOID_LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            else if (roll == 18)
                deco = theme.glow().crystal();
            else if (roll == 19)
                deco = Blocks.BARREL.defaultBlockState();
            if (deco != null) {
                canvas.set(above, deco);
                reserved.add(k);
            } else if (falls > 0 && island.inside(x, z) < 3 && roll < 40) {
                falls--;
                waterfall(x, island, z);
                reserved.add(k);
            }
        }
    }

    /** A spring at the rim that spills over the edge. */
    private void waterfall(int x, Island island, int z) {
        double dx = x - island.x, dz = z - island.z;
        Direction out = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
        BlockPos at = new BlockPos(x, island.y, z);
        for (int i = 0; i < 6 && ground.containsKey(key(at.getX(), at.getZ())); i++) {
            if (paths.contains(key(at.getX(), at.getZ())) || reserved.contains(key(at.getX(), at.getZ())) && i > 0)
                return;
            at = at.relative(out);
        }
        for (BlockPos p = new BlockPos(x, island.y, z); !p.equals(at); p = p.relative(out)) {
            canvas.set(p, Blocks.WATER.defaultBlockState());
            canvas.set(p.below(), theme.glow().crystal());
            for (Direction side : new Direction[] {out.getClockWise(), out.getCounterClockWise()})
                canvas.set(p.relative(side), VVBlocks.COBBLE.state());
            canvas.water.add(p.immutable());
        }
        canvas.set(new BlockPos(x, island.y, z).relative(out.getOpposite()), VVBlocks.BRICKS.state());
    }

    /** A broken stretch of old wall, or a headless statue. */
    private void ruin(BlockPos at) {
        if (random.nextBoolean()) {
            for (int i = -2; i <= 2; i++) {
                int h = random.nextInt(4);
                for (int up = 0; up < h; up++)
                    canvas.set(at.offset(i, up, 0), random.nextBoolean() ? VVBlocks.CRACKED.get().defaultBlockState() : VVBlocks.COBBLE.state());
            }
        } else {
            canvas.set(at, VVBlocks.CARVED.get().defaultBlockState());
            canvas.set(at.above(), VVBlocks.WALL.get().defaultBlockState());
            canvas.set(at.above(2), VVBlocks.CRACKED.get().defaultBlockState());
            canvas.set(at.above(2).east(), Canvas.slab(VVBlocks.COBBLE, true));
            canvas.set(at.above(2).west(), Canvas.slab(VVBlocks.COBBLE, true));
        }
        for (int i = -2; i <= 2; i++)
            reserved.add(key(at.getX() + i, at.getZ()));
    }

    // ------------------------------------------------------------------ people

    private Building find(String kind) {
        return buildings.stream().filter(b -> b.kind().equals(kind)).findFirst().orElse(null);
    }

    private void residents(Island main) {
        List<BlockPos> jobs = new ArrayList<>();
        List<String> kinds = new ArrayList<>();
        for (Building b : buildings) {
            String kind = switch (b.kind()) {
                case "farm" -> "vv_farmer";
                case "blacksmith" -> "vv_blacksmith";
                case "market" -> "vv_merchant";
                case "library" -> "vv_librarian";
                case "windmill" -> "vv_miller";
                default -> null;
            };
            if (kind == null)
                continue;
            kinds.add(kind);
            jobs.add(b.approach());
            if (b.kind().equals("market")) {
                kinds.add(kind);
                jobs.add(b.approach());
            }
        }
        BlockPos square = plaza.offset(0, 1, 5);
        int people = 0, limit = size.minPeople + random.nextInt(size.maxPeople - size.minPeople + 1);
        for (Building house : buildings)
            for (BlockPos bed : house.beds()) {
                if (people >= limit)
                    break;
                String kind = people < kinds.size() ? kinds.get(people) : "vv_villager";
                BlockPos work = people < jobs.size() ? jobs.get(people) : square;
                canvas.residents.add(new Resident(kind, house.approach(), bed, work, List.of()));
                people++;
            }

        List<BlockPos> round = new ArrayList<>(posts);
        round.add(square);
        for (Building b : buildings)
            if (b.kind().equals("watchtower") || b.kind().equals("hall") || b.kind().equals("tower_landmark"))
                round.add(b.approach());
        int guards = switch (size) {
            case SMALL -> 1 + random.nextInt(2);
            case MEDIUM -> 2 + random.nextInt(2);
            case LARGE -> 3 + random.nextInt(3);
        };
        for (int i = 0; i < guards; i++) {
            List<BlockPos> route = new ArrayList<>(round);
            java.util.Collections.rotate(route, i * 2);
            canvas.residents.add(new Resident("vv_guard", square.offset(i - 2, 0, 0), square, square, route));
        }
        if (size == Size.LARGE || size == Size.MEDIUM && random.nextInt(4) == 0)
            canvas.residents.add(new Resident("vv_golem", plaza.offset(4, 1, 5), square, square, List.of(square, plaza.offset(-5, 1, 5))));
    }
}
