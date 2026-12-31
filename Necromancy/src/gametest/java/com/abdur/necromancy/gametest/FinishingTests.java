package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.demonworld.DemonWorld;
import com.abdur.necromancy.demonworld.DemonworldFloraFeature;
import com.abdur.necromancy.grove.GroveLeaves;
import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.voidworld.VoidLandscape;
import com.abdur.necromancy.voidworld.VoidWorldRegistry;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Void waterfalls, the hurrying of plants under Void trees, and the optional Demon Realm flora. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class FinishingTests {
    private static void clear(GameTestHelper helper, BlockPos middle, int reach, int down, int up) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-reach, -down, -reach), middle.offset(reach, up, reach)))
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
    }

    @GameTest(template = "empty", batch = "finishing_falls")
    public static void waterfallHangsFromTheRimWithoutFluid(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos base = new BlockPos(15000, 150, 15000);
        level.getChunkAt(base);
        clear(helper, base, 16, 45, 3);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-3, -1, -3), base.offset(3, -1, 3)))
            level.setBlock(pos, ModVoid.TURF.get().defaultBlockState(), 2);
        helper.assertTrue(VoidLandscape.waterfall(level, base, RandomSource.create(5)), "No waterfall");
        int falls = 0;
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-5, -20, -5), base.offset(5, -1, 5)))
            if (level.getBlockState(pos).is(VoidWorldRegistry.WATERFALL.get())) {
                helper.assertTrue(level.getFluidState(pos).isEmpty(), "The waterfall is a fluid");
                falls++;
            }
        helper.assertTrue(falls >= 18, "Short waterfall: " + falls);
        clear(helper, base, 16, 45, 3);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "finishing_energy")
    public static void crownsReachThePlantsBelow(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos leaf = new BlockPos(15200, 150, 15200);
        level.getChunkAt(leaf);
        clear(helper, leaf, 4, 8, 1);
        for (BlockPos pos : BlockPos.betweenClosed(leaf.offset(-3, -5, -3), leaf.offset(3, -5, 3)))
            level.setBlock(pos, Blocks.OAK_SAPLING.defaultBlockState(), 2 | 16);
        helper.assertTrue(GroveLeaves.voidEnergy(level, leaf, RandomSource.create(3)), "No plant was reached");
        clear(helper, leaf, 4, 8, 1);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "finishing_flora")
    public static void foreignFloraIsOptional(GameTestHelper helper) {
        var level = helper.getLevel();
        helper.assertTrue(level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).containsKey(
                ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "demonworld_foreign_flora")), "No placed feature");
        BlockPos base = new BlockPos(15400, 150, 15400);
        level.getChunkAt(base);
        clear(helper, base, 8, 4, 4);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-7, -1, -7), base.offset(7, -1, 7)))
            level.setBlock(pos, DemonWorld.MOSS.get().defaultBlockState(), 2);
        helper.assertTrue(!DemonworldFloraFeature.scatter(level, base, RandomSource.create(7), List.of(), List.of()),
                "Placed something with no mod");
        helper.assertTrue(DemonworldFloraFeature.scatter(level, base, RandomSource.create(7), List.of(Blocks.FERN), List.of()),
                "No plants");
        clear(helper, base, 8, 4, 4);
        helper.succeed();
    }
}
