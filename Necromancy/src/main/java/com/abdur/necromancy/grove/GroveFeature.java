package com.abdur.necromancy.grove;

import com.abdur.necromancy.registry.ModVoid;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Shared tree builder for saplings and natural groves. */
public class GroveFeature extends Feature<NoneFeatureConfiguration> {
    private final GroveKind single;

    public GroveFeature(GroveKind single) {
        super(NoneFeatureConfiguration.CODEC);
        this.single = single;
    }

    public static boolean validGround(BlockState state) {
        return state.is(ModVoid.TURF.get()) || state.is(Blocks.BLACKSTONE);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (single != null)
            return grow(context.level(), context.origin(), single, context.random(), false);
        if (!context.level().getLevel().dimension().equals(ModVoid.VOID_REALM))
            return false;
        return grove(context.level(), context.origin(), context.random());
    }

    private static BlockPos surface(WorldGenLevel level, BlockPos pos) {
        BlockPos surface = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE_WG, pos);
        // A crown may overhang a neighbouring slot. Find the original ground beneath it.
        for (int i = 0; i < 25 && surface.getY() > level.getMinBuildHeight(); i++) {
            if (validGround(level.getBlockState(surface.below())) && level.getBlockState(surface).isAir())
                return surface;
            surface = surface.below();
        }
        return surface;
    }

    private static boolean grove(WorldGenLevel level, BlockPos origin, RandomSource random) {
        BlockPos center = new BlockPos((origin.getX() & ~15) + 8, origin.getY(), (origin.getZ() & ~15) + 8);
        boolean large = random.nextInt(3) == 0;
        int target = large ? 8 + random.nextInt(8) : 3 + random.nextInt(4);
        List<BlockPos> slots = new ArrayList<>();
        for (int x = -12; x <= 12; x += 8)
            for (int z = -12; z <= 12; z += 8)
                slots.add(center.offset(x, 0, z));
        int planted = 0;
        int color = random.nextInt(4);
        if (large && random.nextInt(5) == 0 && grow(level, surface(level, center), GroveKind.values()[color], random, true))
            planted++;
        while (!slots.isEmpty() && planted < target) {
            BlockPos pos = surface(level, slots.remove(random.nextInt(slots.size())));
            GroveKind kind = GroveKind.values()[(color + planted) % 4];
            if (grow(level, pos, kind, random, false)) {
                planted++;
                if (random.nextInt(4) == 0)
                    crystals(level, surface(level, pos.offset(3, 0, 3)), random);
            }
        }
        return planted > 0;
    }

    public static boolean grow(WorldGenLevel level, BlockPos base, GroveKind kind, RandomSource random, boolean giant) {
        if (!validGround(level.getBlockState(base.below())))
            return false;
        if (giant && (!validGround(level.getBlockState(base.offset(1, -1, 0)))
                || !validGround(level.getBlockState(base.offset(0, -1, 1)))
                || !validGround(level.getBlockState(base.offset(1, -1, 1)))))
            return false;
        var blocks = GroveRegistry.TREES.get(kind);
        BlockState log = blocks.log().get().defaultBlockState();
        BlockState leaf = blocks.leaves().get().defaultBlockState();
        int height = switch (kind) {
            case AURORA -> 9;
            case SAKURA -> 6;
            case CRYSTAL -> 10;
            case ECLIPSE -> 8;
        } + random.nextInt(3) + (giant ? 7 : 0);
        Map<BlockPos, BlockState> trunks = new LinkedHashMap<>();
        Map<BlockPos, BlockState> leaves = new LinkedHashMap<>();
        for (int y = 0; y <= height; y++) {
            trunks.put(base.above(y), log);
            if (giant && y < height - 4) {
                trunks.put(base.offset(1, y, 0), log);
                trunks.put(base.offset(0, y, 1), log);
                trunks.put(base.offset(1, y, 1), log);
            }
        }
        int branchCount = giant ? 8 : 4;
        int rotation = random.nextInt(4);
        for (int i = 0; i < branchCount; i++) {
            Direction direction = Direction.from2DDataValue((rotation + i) % 4);
            int y = height - 2 - (i % 2) * 2 - (i >= 4 ? 4 : 0);
            int length = kind == GroveKind.SAKURA ? 3 : 2;
            if (giant) length++;
            BlockPos tip = base.above(y);
            for (int step = 1; step <= length; step++) {
                tip = tip.relative(direction);
                trunks.put(tip, log.setValue(RotatedPillarBlock.AXIS, direction.getAxis()));
                if (step == length || kind == GroveKind.CRYSTAL) {
                    tip = tip.above();
                    trunks.put(tip, log);
                }
            }
            crown(leaves, tip.above(), leaf, kind, giant ? 3 : 2);
        }
        crown(leaves, base.above(height + 1), leaf, kind, giant ? 3 : 2);
        // Trunks must fit completely; crowns may merge with neighbouring foliage.
        for (BlockPos pos : trunks.keySet())
            if (!writable(level, pos) || !(level.getBlockState(pos).isAir() || level.getBlockState(pos).getBlock() instanceof GroveLeaves))
                return false;
        for (BlockPos pos : leaves.keySet())
            if (!writable(level, pos))
                return false;
        trunks.forEach((pos, state) -> level.setBlock(pos, state, 2));
        // Multi-source BFS from trunk blocks instead of O(leaves * trunks) Manhattan distance checks
        Map<BlockPos, Integer> distMap = new java.util.HashMap<>(leaves.size() + trunks.size());
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>(trunks.size());
        for (BlockPos trunk : trunks.keySet()) {
            distMap.put(trunk, 0);
            queue.add(trunk);
        }
        while (!queue.isEmpty()) {
            BlockPos cur = queue.poll();
            int nextDist = distMap.get(cur) + 1;
            if (nextDist >= 7)
                continue;
            for (Direction dir : Direction.values()) {
                BlockPos nb = cur.relative(dir);
                if (leaves.containsKey(nb) && !distMap.containsKey(nb)) {
                    distMap.put(nb, nextDist);
                    queue.add(nb);
                }
            }
        }
        for (BlockPos pos : leaves.keySet()) {
            if (!level.getBlockState(pos).isAir())
                continue;
            int distance = distMap.getOrDefault(pos, 7);
            if (distance < 7)
                level.setBlock(pos, leaf.setValue(LeavesBlock.DISTANCE, Math.max(1, distance)), 2);
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int step = 1; step <= (giant ? 3 : 2); step++) {
                BlockPos pos = base.relative(direction, step);
                if (writable(level, pos) && level.getBlockState(pos).isAir() && validGround(level.getBlockState(pos.below())))
                    level.setBlock(pos, blocks.root().get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, direction.getAxis()), 2);
            }
        }
        if (kind == GroveKind.AURORA) {
            for (BlockPos pos : leaves.keySet()) {
                if (random.nextInt(12) != 0 || !level.getBlockState(pos).is(blocks.leaves().get()))
                    continue;
                int length = 2 + random.nextInt(giant ? 5 : 3);
                for (int j = 1; j <= length; j++) {
                    BlockPos hanging = pos.below(j);
                    if (!writable(level, hanging) || !level.getBlockState(hanging).isAir() || hanging.getY() <= base.getY() + 1)
                        break;
                    level.setBlock(hanging, GroveRegistry.VINE.get().defaultBlockState(), 2);
                }
            }
        }
        return true;
    }

    private static boolean writable(WorldGenLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.ensureCanWrite(pos);
    }

    private static void crown(Map<BlockPos, BlockState> leaves, BlockPos center, BlockState state, GroveKind kind, int radius) {
        int bottom = kind == GroveKind.AURORA ? -2 : -1;
        int top = kind == GroveKind.CRYSTAL ? 3 : 2;
        for (int y = bottom; y <= top; y++) {
            int width = switch (kind) {
                case AURORA -> y < 1 ? radius : radius - 1;
                case SAKURA -> y == 0 ? radius + 1 : radius;
                case CRYSTAL -> Math.max(0, radius - Math.abs(y));
                case ECLIPSE -> Math.max(1, radius - Math.abs(y) / 2);
            };
            for (int x = -width; x <= width; x++)
                for (int z = -width; z <= width; z++)
                    if (kind == GroveKind.CRYSTAL ? Math.abs(x) + Math.abs(z) <= width
                            : x * x + z * z <= width * width + 1)
                        leaves.put(center.offset(x, y, z), state);
        }
    }

    private static void crystals(WorldGenLevel level, BlockPos base, RandomSource random) {
        if (!validGround(level.getBlockState(base.below())))
            return;
        for (int i = 0; i < 5; i++) {
            BlockPos pos = i == 0 ? base : base.relative(Direction.from2DDataValue(i - 1));
            if (!validGround(level.getBlockState(pos.below())))
                continue;
            int height = i == 0 ? 2 + random.nextInt(3) : 1 + random.nextInt(2);
            for (int y = 0; y < height; y++) {
                BlockPos crystal = pos.above(y);
                if (!writable(level, crystal) || !level.getBlockState(crystal).isAir())
                    break;
                level.setBlock(crystal, ModVoid.CRYSTAL_BLOCK.get().defaultBlockState(), 2);
            }
        }
    }
}


