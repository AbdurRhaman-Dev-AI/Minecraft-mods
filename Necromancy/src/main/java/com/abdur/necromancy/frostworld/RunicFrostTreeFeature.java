package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.registry.ModRealm;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Generates ancient Runic Frost Blue (with hanging frost willow vines) and
 * Runic Blossom Pink/Purple trees for the Frost Realm, featuring flaring buttress
 * roots, carved glowing runic trunks, arching boughs, and layered foliage clouds.
 * Leaves are placed with {@code PERSISTENT=false} and kept within Manhattan
 * distance &lt;= 5 of a log so they never decay naturally while remaining 100%
 * compatible with smooth cascade tree chopping.
 */
public final class RunicFrostTreeFeature extends Feature<NoneFeatureConfiguration> {

    private final boolean blue;

    public RunicFrostTreeFeature(boolean blue) {
        super(NoneFeatureConfiguration.CODEC);
        this.blue = blue;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return grow(context.level(), context.origin(), context.random(), this.blue);
    }

    public static boolean grow(WorldGenLevel level, BlockPos base, RandomSource random, boolean blue) {
        if (!canStandOn(level, base)) {
            return false;
        }
        // Keep scenic clearings between wide ancient canopies
        if (hasNearbyTrunk(level, base, 4)) {
            return false;
        }

        BlockState log = (blue ? ModRealm.FROST_RUNIC_LOG : ModRealm.BLOSSOM_RUNIC_LOG).get().defaultBlockState();
        BlockState leaf = (blue ? ModRealm.PASTEL_LEAVES_BLUE : ModRealm.PASTEL_LEAVES_PURPLE).get()
                .defaultBlockState()
                .setValue(LeavesBlock.PERSISTENT, false)
                .setValue(LeavesBlock.DISTANCE, 1);

        boolean grand = random.nextFloat() < 0.45F;
        int height = grand ? (10 + random.nextInt(4)) : (8 + random.nextInt(3));

        Map<BlockPos, BlockState> wood = new LinkedHashMap<>();
        Map<BlockPos, BlockState> crown = new LinkedHashMap<>();
        List<BlockPos> canopyCenters = new ArrayList<>();

        // Core trunk
        if (grand) {
            for (int y = 0; y < height; y++) {
                wood.put(base.offset(0, y, 0), log);
                if (y < height - 2) {
                    wood.put(base.offset(1, y, 0), log);
                    wood.put(base.offset(0, y, 1), log);
                    wood.put(base.offset(1, y, 1), log);
                }
            }
            addGrandRoots(level, wood, base, log, random);
        } else {
            for (int y = 0; y < height; y++) {
                wood.put(base.offset(0, y, 0), log);
            }
            addMediumRoots(level, wood, base, log, random);
        }

        // Wide arching boughs + secondary forks
        int boughCount = grand ? (6 + random.nextInt(3)) : (4 + random.nextInt(3));
        double angleOffset = random.nextDouble() * Math.PI * 2.0D;
        int minBranchY = Math.max(4, (int) (height * 0.55D));
        int maxBranchY = Math.max(minBranchY + 1, (int) (height * 0.92D));

        for (int i = 0; i < boughCount; i++) {
            double angle = angleOffset + (Math.PI * 2.0D * i / boughCount) + (random.nextDouble() - 0.5D) * 0.35D;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            int startY = minBranchY + random.nextInt(Math.max(1, maxBranchY - minBranchY + 1));
            int len = grand ? (4 + random.nextInt(3)) : (3 + random.nextInt(2));
            int rise = grand ? (2 + random.nextInt(2)) : (1 + random.nextInt(2));

            BlockPos start = grand
                    ? base.offset(dx >= 0 ? 1 : 0, startY, dz >= 0 ? 1 : 0)
                    : base.offset(0, startY, 0);

            BlockPos prev = start;
            for (int s = 1; s <= len; s++) {
                int ox = (int) Math.round(dx * s);
                int oz = (int) Math.round(dz * s);
                int oy = (int) Math.round(rise * (s / (double) len));
                BlockPos cur = start.offset(ox, oy, oz);
                BlockState seg = orientLog(log, cur, prev);
                wood.put(cur, seg);
                // Keep diagonal steps Manhattan-connected so leaves/TreeChopper stay linked
                if (cur.getX() != prev.getX() && cur.getZ() != prev.getZ()) {
                    BlockPos bridge = new BlockPos(cur.getX(), prev.getY(), prev.getZ());
                    wood.putIfAbsent(bridge, orientLog(log, bridge, prev));
                }
                if (s == len / 2 && len >= 4) {
                    // Short secondary fork for organic ancient silhouette
                    double sideAngle = angle + (random.nextBoolean() ? 0.85D : -0.85D);
                    int forkLen = 1 + random.nextInt(2);
                    BlockPos fPrev = cur;
                    for (int f = 1; f <= forkLen; f++) {
                        BlockPos fCur = cur.offset(
                                (int) Math.round(Math.cos(sideAngle) * f),
                                f == forkLen ? 1 : 0,
                                (int) Math.round(Math.sin(sideAngle) * f));
                        wood.put(fCur, orientLog(log, fCur, fPrev));
                        fPrev = fCur;
                    }
                    canopyCenters.add(fPrev.above());
                }
                prev = cur;
            }
            canopyCenters.add(prev.above());
        }

        // Apex canopy crown
        BlockPos apex = base.above(height);
        canopyCenters.add(apex);
        if (grand) {
            canopyCenters.add(apex.offset(1, 0, 1));
        }

        // Dry-run chunk write & free-space check on ALL wood blocks first
        for (BlockPos pos : wood.keySet()) {
            if (!free(level, pos)) {
                return false;
            }
        }

        // Build organic layered foliage clouds around branch tips & apex
        for (int i = 0; i < canopyCenters.size(); i++) {
            BlockPos c = canopyCenters.get(i);
            int radius = grand ? 3 : 2;
            addLeafCloud(crown, c, leaf, radius, random);
        }

        // Keep every leaf within Manhattan distance <= 5 of some wood block (zero unwanted decay)
        crown.entrySet().removeIf(e -> wood.containsKey(e.getKey()) || minManhattanToWood(e.getKey(), wood) > 5);

        // Place all wood first, then leaves with exact distance computed
        for (var entry : wood.entrySet()) {
            level.setBlock(entry.getKey(), entry.getValue(), 2);
        }

        List<BlockPos> placedLeaves = new ArrayList<>(crown.size());
        for (BlockPos pos : crown.keySet()) {
            if (!free(level, pos)) {
                continue;
            }
            int dist = Math.min(6, Math.max(1, minManhattanToWood(pos, wood)));
            level.setBlock(pos, leaf.setValue(LeavesBlock.DISTANCE, dist), 2);
            placedLeaves.add(pos);
        }

        // Hanging frost willow vines (blue) or delicate blossom drapes (purple)
        if (blue) {
            BlockState vine = ModRealm.FROST_WILLOW_VINE.get().defaultBlockState();
            for (BlockPos pos : placedLeaves) {
                if (random.nextFloat() >= 0.18F) {
                    continue;
                }
                if (crown.containsKey(pos.below()) || wood.containsKey(pos.below())) {
                    continue;
                }
                int len = 2 + random.nextInt(4);
                for (int i = 1; i <= len; i++) {
                    BlockPos hang = pos.below(i);
                    if (level.isOutsideBuildHeight(hang) || !level.ensureCanWrite(hang)) {
                        break;
                    }
                    if (!level.getBlockState(hang).isAir()) {
                        break;
                    }
                    level.setBlock(hang, vine, 2);
                }
            }
        } else {
            for (BlockPos pos : placedLeaves) {
                if (random.nextFloat() >= 0.10F) {
                    continue;
                }
                if (crown.containsKey(pos.below()) || wood.containsKey(pos.below())) {
                    continue;
                }
                int baseDist = minManhattanToWood(pos, wood);
                int len = 1 + random.nextInt(2);
                for (int i = 1; i <= len; i++) {
                    int d = baseDist + i;
                    if (d > 6) {
                        break;
                    }
                    BlockPos hang = pos.below(i);
                    if (level.isOutsideBuildHeight(hang) || !level.ensureCanWrite(hang)) {
                        break;
                    }
                    if (!level.getBlockState(hang).isAir()) {
                        break;
                    }
                    level.setBlock(hang, leaf.setValue(LeavesBlock.DISTANCE, d), 2);
                }
            }
        }

        return true;
    }

    private static boolean canStandOn(WorldGenLevel level, BlockPos base) {
        if (level.isOutsideBuildHeight(base) || !level.ensureCanWrite(base) || !level.ensureCanWrite(base.below())) {
            return false;
        }
        if (!level.getFluidState(base).isEmpty()) {
            return false;
        }
        BlockState here = level.getBlockState(base);
        if (!(here.isAir() || here.is(Blocks.SNOW) || here.canBeReplaced())) {
            return false;
        }
        BlockState ground = level.getBlockState(base.below());
        return ground.is(BlockTags.DIRT) || ground.is(Blocks.SNOW_BLOCK)
                || ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PACKED_ICE);
    }

    private static boolean hasNearbyTrunk(WorldGenLevel level, BlockPos base, int radius) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    m.set(base.getX() + dx, base.getY() + dy, base.getZ() + dz);
                    if (!level.isOutsideBuildHeight(m) && level.ensureCanWrite(m) && level.getBlockState(m).is(BlockTags.LOGS)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void addGrandRoots(WorldGenLevel level, Map<BlockPos, BlockState> wood,
                                      BlockPos base, BlockState log, RandomSource random) {
        int count = 5 + random.nextInt(2);
        double offset = random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < count; i++) {
            double a = offset + (Math.PI * 2.0D * i / count) + (random.nextDouble() - 0.5D) * 0.3D;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            int len = 2 + random.nextInt(3);
            BlockPos start = base.offset(dx >= 0 ? 1 : 0, 1, dz >= 0 ? 1 : 0);
            for (int s = 1; s <= len; s++) {
                int ox = (int) Math.round(dx * s);
                int oz = (int) Math.round(dz * s);
                int oy = s == 1 ? 0 : -1;
                BlockPos rp = start.offset(ox, oy, oz);
                if (!free(level, rp) || !anchorRootDown(level, wood, rp, log)) {
                    break;
                }
                wood.put(rp, s == 1 ? orientLog(log, rp, start) : log);
            }
        }
    }

    private static void addMediumRoots(WorldGenLevel level, Map<BlockPos, BlockState> wood,
                                       BlockPos base, BlockState log, RandomSource random) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int len = 1 + random.nextInt(2);
            for (int s = 1; s <= len; s++) {
                BlockPos rp = base.relative(dir, s);
                if (!free(level, rp) || !anchorRootDown(level, wood, rp, log)) {
                    break;
                }
                wood.put(rp, s == 1 ? log.setValue(RotatedPillarBlock.AXIS, dir.getAxis()) : log);
            }
        }
    }

    /** Steps roots down up to 6 blocks into uneven snow/slopes; commits only if ground is reached (no floating roots). */
    private static boolean anchorRootDown(WorldGenLevel level, Map<BlockPos, BlockState> wood,
                                          BlockPos rp, BlockState log) {
        List<BlockPos> pending = new ArrayList<>(6);
        boolean grounded = false;
        for (int d = 1; d <= 6; d++) {
            BlockPos below = rp.below(d);
            if (level.isOutsideBuildHeight(below) || !level.ensureCanWrite(below)) {
                break;
            }
            BlockState st = level.getBlockState(below);
            if (st.blocksMotion() && !st.is(Blocks.SNOW)) {
                grounded = true;
                break;
            }
            pending.add(below);
        }
        if (grounded) {
            for (BlockPos p : pending) {
                wood.put(p, log);
            }
        }
        return grounded;
    }

    private static void addLeafCloud(Map<BlockPos, BlockState> crown, BlockPos center,
                                     BlockState leaf, int radius, RandomSource random) {
        for (int dy = -1; dy <= 2; dy++) {
            int r = (dy == 2) ? Math.max(1, radius - 1) : radius;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    int distSq = dx * dx + dz * dz;
                    int maxSq = r * r + (dy == 0 ? 1 : 0);
                    if (distSq > maxSq) {
                        continue;
                    }
                    // Trim outer corners slightly for an organic feathered canopy silhouette
                    if (distSq >= maxSq - 1 && dy != 0 && random.nextInt(3) == 0) {
                        continue;
                    }
                    crown.putIfAbsent(center.offset(dx, dy, dz), leaf);
                }
            }
        }
    }

    private static BlockState orientLog(BlockState log, BlockPos cur, BlockPos prev) {
        int adx = Math.abs(cur.getX() - prev.getX());
        int ady = Math.abs(cur.getY() - prev.getY());
        int adz = Math.abs(cur.getZ() - prev.getZ());
        if (adx > ady && adx > adz) {
            return log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        }
        if (adz > ady && adz > adx) {
            return log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
        }
        return log.setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
    }

    private static int minManhattanToWood(BlockPos pos, Map<BlockPos, BlockState> wood) {
        int best = 99;
        for (BlockPos w : wood.keySet()) {
            int d = Math.abs(pos.getX() - w.getX())
                    + Math.abs(pos.getY() - w.getY())
                    + Math.abs(pos.getZ() - w.getZ());
            if (d < best) {
                best = d;
                if (best == 1) {
                    return 1;
                }
            }
        }
        return best;
    }

    private static boolean free(WorldGenLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.ensureCanWrite(pos)) {
            return false;
        }
        BlockState there = level.getBlockState(pos);
        return there.isAir()
                || there.is(Blocks.SNOW)
                || there.is(BlockTags.LEAVES)
                || (there.canBeReplaced() && there.getFluidState().isEmpty());
    }
}
