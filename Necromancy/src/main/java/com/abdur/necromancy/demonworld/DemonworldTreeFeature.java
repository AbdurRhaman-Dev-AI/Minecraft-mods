package com.abdur.necromancy.demonworld;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A tall red-leaved tree with a thick trunk, limbs and a broad crown. Where BetterNether is installed, some trees wear
 * its wood and leaves instead of ours.
 */
public class DemonworldTreeFeature extends Feature<NoneFeatureConfiguration> {
    private static final String[] FOREIGN = {"nether_sakura", "willow", "rubeus"};

    public DemonworldTreeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        return grow(context.level(), context.origin(), context.random());
    }

    public static boolean grow(WorldGenLevel level, BlockPos base, RandomSource random) {
        BlockState ground = level.getBlockState(base.below());
        if (!(ground.is(BlockTags.DIRT) || ground.is(DemonWorld.MOSS.get())) || !level.getFluidState(base).isEmpty())
            return false;
        BlockState log = DemonWorld.LOG.get().defaultBlockState();
        BlockState leaf = DemonWorld.LEAVES.get().defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        if (random.nextInt(3) == 0) {
            String skin = FOREIGN[random.nextInt(FOREIGN.length)];
            Block wood = foreign(skin + "_log"), crown = foreign(skin + "_leaves");
            if (wood != null && crown != null) {
                log = wood.defaultBlockState();
                leaf = crown.defaultBlockState();
                if (leaf.hasProperty(LeavesBlock.PERSISTENT))
                    leaf = leaf.setValue(LeavesBlock.PERSISTENT, true);
            }
        }
        boolean giant = random.nextInt(3) == 0;
        int height = (giant ? 16 : 9) + random.nextInt(5);
        Map<BlockPos, BlockState> wood = new LinkedHashMap<>(), crown = new LinkedHashMap<>();
        for (int y = 0; y < height; y++) {
            wood.put(base.above(y), log);
            if (giant && y < height - 3) {
                wood.put(base.offset(1, y, 0), log);
                wood.put(base.offset(0, y, 1), log);
                wood.put(base.offset(1, y, 1), log);
            }
        }
        List<BlockPos> tips = new ArrayList<>();
        int limbs = giant ? 6 : 3, turn = random.nextInt(4);
        for (int i = 0; i < limbs; i++) {
            Direction way = Direction.from2DDataValue(turn + i);
            BlockPos tip = base.above(height - 3 - i % 3 * 2);
            int length = (giant ? 4 : 2) + random.nextInt(2);
            for (int step = 1; step <= length; step++) {
                tip = tip.relative(way);
                BlockState limb = log.hasProperty(RotatedPillarBlock.AXIS) ? log.setValue(RotatedPillarBlock.AXIS, way.getAxis()) : log;
                wood.put(tip, limb);
                if (step % 2 == 0) {
                    tip = tip.above();
                    wood.put(tip, log);
                }
            }
            tips.add(tip);
        }
        for (BlockPos tip : tips)
            ball(crown, tip.above(), leaf, giant ? 3 : 2);
        ball(crown, base.above(height), leaf, giant ? 5 : 3);

        for (BlockPos pos : wood.keySet())
            if (!free(level, pos))
                return false;
        wood.forEach((pos, state) -> level.setBlock(pos, state, 2));
        BlockState vine = DemonWorld.VINE.get().defaultBlockState();
        for (var entry : crown.entrySet())
            if (free(level, entry.getKey()) && !wood.containsKey(entry.getKey()))
                level.setBlock(entry.getKey(), entry.getValue(), 2);
        for (BlockPos pos : crown.keySet()) {
            if (random.nextInt(14) != 0 || crown.containsKey(pos.below()))
                continue;
            for (int i = 1, length = 1 + random.nextInt(4); i <= length; i++) {
                BlockPos hang = pos.below(i);
                if (!level.ensureCanWrite(hang) || !level.getBlockState(hang).isAir())
                    break;
                level.setBlock(hang, vine, 2);
            }
        }
        return true;
    }

    private static final java.util.Map<String, java.util.Optional<Block>> FOREIGN_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    private static Block foreign(String name) {
        return FOREIGN_CACHE.computeIfAbsent(name,
                n -> BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("betternether", n))).orElse(null);
    }

    private static boolean free(WorldGenLevel level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos) || !level.ensureCanWrite(pos))
            return false;
        BlockState there = level.getBlockState(pos);
        return there.isAir() || there.is(BlockTags.LEAVES) || there.canBeReplaced() && there.getFluidState().isEmpty();
    }

    /** A squashed, ragged ball of leaves. */
    private static void ball(Map<BlockPos, BlockState> crown, BlockPos middle, BlockState leaf, int radius) {
        for (int x = -radius; x <= radius; x++)
            for (int y = -radius / 2; y <= radius / 2 + 1; y++)
                for (int z = -radius; z <= radius; z++)
                    if (x * x + z * z + y * y * 3 <= radius * radius + 1)
                        crown.put(middle.offset(x, y, z), leaf);
    }
}
