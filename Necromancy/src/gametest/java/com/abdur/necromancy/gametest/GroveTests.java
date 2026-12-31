package com.abdur.necromancy.gametest;

import com.abdur.necromancy.grove.GroveFeature;
import com.abdur.necromancy.grove.GroveKind;
import com.abdur.necromancy.grove.GroveRegistry;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class GroveTests {
    @GameTest(template = "grove_test", batch = "grove")
    public static void allSaplingsGrow(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(7, 2, 7));
        for (GroveKind kind : GroveKind.values()) {
            var tree = GroveRegistry.TREES.get(kind);
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, -6), base.offset(6, 16, 6)))
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -3), base.offset(3, -1, 3)))
                level.setBlock(pos, ModVoid.TURF.get().defaultBlockState(), 2);
            var sapling = tree.sapling().get();
            var state = sapling.defaultBlockState().setValue(SaplingBlock.STAGE, 1);
            level.setBlock(base, state, 2);
            sapling.advanceTree(level, base, state, RandomSource.create(91));
            helper.assertTrue(level.getBlockState(base).is(tree.log().get()), kind + " sapling did not grow");
            int leaves = 0;
            int roots = 0;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, -6), base.offset(6, 16, 6))) {
                var placed = level.getBlockState(pos);
                if (placed.is(tree.leaves().get())) leaves++;
                if (placed.is(tree.root().get())) roots++;
            }
            helper.assertTrue(leaves > 80 && roots >= 4, kind + " crown or roots missing");
            helper.assertTrue(tree.leaves().get().defaultBlockState().getLightEmission() >= 11, kind + " foliage does not glow");
        }
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-6, 0, -6), base.offset(6, 16, 6)))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 2);
        helper.assertTrue(!GroveFeature.grow(level, base, GroveKind.AURORA, RandomSource.create(1), false),
                "Tree grew on invalid ground");
        level.setBlock(base.below(), ModVoid.TURF.get().defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.STONE.defaultBlockState(), 2);
        helper.assertTrue(!GroveFeature.grow(level, base, GroveKind.AURORA, RandomSource.create(1), false)
                && level.getBlockState(base).isAir(), "Obstruction left a partial tree");
        level.setBlock(base.above(2), Blocks.AIR.defaultBlockState(), 2);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -3), base.offset(3, -1, 3)))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        helper.succeed();
    }
}

