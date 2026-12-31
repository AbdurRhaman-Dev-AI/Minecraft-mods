package com.abdur.necromancy.gametest;

import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.voidworld.VoidLandscape;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class VoidWorldTests {
    @GameTest(template = "grove_test", batch = "voidworld")
    public static void landscapeRespectsGround(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(7, 3, 7));
        level.setBlock(base, Blocks.AIR.defaultBlockState(), 2);
        level.setBlock(base.below(), Blocks.STONE.defaultBlockState(), 2);
        helper.assertTrue(!VoidLandscape.decorate(level, base, RandomSource.create(17)),
                "Landscape accepted non-void ground");
        level.setBlock(base.below(), ModVoid.TURF.get().defaultBlockState(), 2);
        level.setBlock(base, Blocks.CHEST.defaultBlockState(), 2);
        helper.assertTrue(!VoidLandscape.decorate(level, base, RandomSource.create(17))
                && level.getBlockState(base).is(Blocks.CHEST), "Landscape replaced an occupied site");
        helper.succeed();
    }
}
