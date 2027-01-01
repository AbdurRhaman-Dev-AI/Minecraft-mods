package com.abdur.necromancy.gametest;

import com.abdur.necromancy.overworld.FlowerLimiter;
import com.abdur.necromancy.overworld.FloweringTree;
import com.abdur.necromancy.overworld.IceRarity;
import com.abdur.necromancy.overworld.TreeChopper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class OverworldTests {
    @GameTest(template = "empty")
    public static void fallbackAndStructureTemplates(GameTestHelper helper) {
        boolean plants = net.neoforged.fml.ModList.get().isLoaded("more_orn_plants");
        helper.assertTrue(plants != FloweringTree.foliage(true).is(Blocks.NETHER_WART_BLOCK), "Wrong crimson leaves");
        helper.assertTrue(plants != FloweringTree.foliage(false).is(Blocks.CHERRY_LEAVES), "Wrong pink leaves");
        var manager = helper.getLevel().getStructureManager();
        for (int i = 0; i < 8; i++) {
            var village = manager.get(ResourceLocation.fromNamespaceAndPath("necromancy", "overworld_village_"+i));
            helper.assertTrue(village.isPresent() && village.get().getSize().getX() == 101, "Missing village variant " + i);
        }
        for (int i = 0; i < 3; i++) {
            var castle = manager.get(ResourceLocation.fromNamespaceAndPath("necromancy", "overworld_castle_"+i));
            helper.assertTrue(castle.isPresent() && castle.get().getSize().getX() == 125 && castle.get().getSize().getY() > 55,
                    "Missing fortress variant " + i);
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void flowerLimitThinsAndProtectsClearedArea(GameTestHelper helper) {
        helper.assertTrue(FlowerLimiter.isThinnedGroundPlant(Blocks.POPPY.defaultBlockState()), "Poppy should be limited");
        helper.assertTrue(FlowerLimiter.isThinnedGroundPlant(Blocks.LILAC.defaultBlockState()), "Lilac should be limited");
        helper.assertTrue(FlowerLimiter.isThinnedGroundPlant(Blocks.PINK_PETALS.defaultBlockState()), "Pink petals should be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.OAK_SAPLING.defaultBlockState()), "Sapling must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.WHEAT.defaultBlockState()), "Wheat must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.SWEET_BERRY_BUSH.defaultBlockState()), "Berry bush must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.SHORT_GRASS.defaultBlockState()), "Short grass must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.GRASS_BLOCK.defaultBlockState()), "Grass block must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.CHERRY_LEAVES.defaultBlockState()), "Cherry leaves must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState()), "Flowering azalea leaves must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.FLOWERING_AZALEA.defaultBlockState()), "Flowering azalea must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.VINE.defaultBlockState()), "Vines must not be limited");
        helper.assertTrue(!FlowerLimiter.isThinnedGroundPlant(Blocks.WEEPING_VINES.defaultBlockState()), "Weeping vines must not be limited");

        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(FlowerLimiter.FLOWER_LIMIT);
        int previous = rule.get();
        try {
            rule.set(2, level.getServer());
            for (int x = 0; x <= 6; x++) {
                for (int z = 0; z <= 6; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
            }
            BlockPos saplingRel = new BlockPos(0, 2, 0);
            helper.setBlock(saplingRel, Blocks.OAK_SAPLING.defaultBlockState());
            BlockPos leavesRel = new BlockPos(6, 2, 6);
            helper.setBlock(leavesRel, Blocks.CHERRY_LEAVES.defaultBlockState());

            SimpleBlockConfiguration poppyConfig = new SimpleBlockConfiguration(BlockStateProvider.simple(Blocks.POPPY));
            BlockPos centerAbs = helper.absolutePos(new BlockPos(3, 2, 3));
            for (int i = 0; i < 60; i++) {
                BlockPos target = helper.absolutePos(new BlockPos(1 + (i % 5), 2, 1 + ((i / 5) % 5)));
                Feature.SIMPLE_BLOCK.place(poppyConfig, level, level.getChunkSource().getGenerator(), level.random, target);
            }
            int placed = countPoppies(helper, 1, 5, 1, 5);
            helper.assertTrue(placed >= 1 && placed <= 2, "Expected 1..2 poppies with limit 2, found " + placed);

            int cleared = FlowerLimiter.clearArea(level, centerAbs, 4);
            helper.assertTrue(cleared >= 1, "clearArea should remove placed poppies");
            helper.assertTrue(countPoppies(helper, 1, 5, 1, 5) == 0, "Poppies should be cleared");
            helper.assertTrue(helper.getBlockState(saplingRel).is(Blocks.OAK_SAPLING), "clearArea must not remove saplings");
            helper.assertTrue(helper.getBlockState(leavesRel).is(Blocks.CHERRY_LEAVES), "clearArea must not remove cherry leaves");
            helper.assertTrue(FlowerLimiter.isCleared(level, centerAbs), "Cleared area should be marked");

            for (int i = 0; i < 60; i++) {
                BlockPos target = helper.absolutePos(new BlockPos(1 + (i % 5), 2, 1 + ((i / 5) % 5)));
                Feature.SIMPLE_BLOCK.place(poppyConfig, level, level.getChunkSource().getGenerator(), level.random, target);
            }
            int regrown = countPoppies(helper, 1, 5, 1, 5);
            helper.assertTrue(regrown <= 1, "Expected at most 1 regrown poppy in cleared area, found " + regrown);

            FlowerLimiter.clearArea(level, centerAbs, 4);
            rule.set(0, level.getServer());
            for (int i = 0; i < 30; i++) {
                BlockPos target = helper.absolutePos(new BlockPos(1 + (i % 5), 2, 1 + ((i / 5) % 5)));
                Feature.SIMPLE_BLOCK.place(poppyConfig, level, level.getChunkSource().getGenerator(), level.random, target);
            }
            helper.assertTrue(countPoppies(helper, 1, 5, 1, 5) == 0, "Limit 0 should block automatic flower placement");
        } finally {
            rule.set(previous, level.getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void iceBiomesAreRarerAndGapFree(GameTestHelper helper) {
        Climate.Parameter full = Climate.Parameter.span(-1.0F, 1.0F);
        Climate.ParameterPoint frozen = new Climate.ParameterPoint(
                Climate.Parameter.span(-1.0F, -0.45F), full, full, full, full, full, 0L);
        Climate.ParameterPoint cool = new Climate.ParameterPoint(
                Climate.Parameter.span(-0.45F, -0.15F), full, full, full, full, full, 0L);
        Climate.ParameterPoint warm = new Climate.ParameterPoint(
                Climate.Parameter.span(0.2F, 0.55F), full, full, full, full, full, 0L);

        Climate.ParameterPoint newFrozen = IceRarity.tightenFrozenBand(frozen);
        Climate.ParameterPoint newCool = IceRarity.tightenFrozenBand(cool);
        Climate.ParameterPoint newWarm = IceRarity.tightenFrozenBand(warm);

        helper.assertTrue(newFrozen.temperature().min() == Climate.quantizeCoord(-1.0F), "Frozen min shifted");
        helper.assertTrue(newFrozen.temperature().max() == IceRarity.NEW_FROZEN_MAX, "Frozen max not tightened to -0.68");
        helper.assertTrue(newCool.temperature().min() == IceRarity.NEW_FROZEN_MAX, "Gap between frozen and cool bands");
        helper.assertTrue(newCool.temperature().max() == Climate.quantizeCoord(-0.15F), "Cool max shifted");
        helper.assertTrue(newWarm.temperature().min() == warm.temperature().min()
                && newWarm.temperature().max() == warm.temperature().max(), "Warm band should be untouched");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void treeChopperChopsNaturalTreeAndProtectsHouse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var rule = level.getGameRules().getRule(TreeChopper.TREE_CHOP);
        boolean previous = rule.get();
        try {
            rule.set(true, level.getServer());
            helper.assertTrue(TreeChopper.maxLogsForTool(new ItemStack(Items.WOODEN_AXE)) == 48, "Wooden axe cap should be 48");
            helper.assertTrue(TreeChopper.maxLogsForTool(new ItemStack(Items.IRON_AXE)) == 96, "Iron axe cap should be 96");
            helper.assertTrue(TreeChopper.maxLogsForTool(new ItemStack(Items.DIAMOND_AXE)) == 192, "Diamond axe cap should be 192");

            // 1. House pillar with NO leaves must NOT be chopped
            BlockPos pillarBase = new BlockPos(1, 2, 1);
            for (int y = 0; y < 5; y++) {
                helper.setBlock(pillarBase.above(y), Blocks.OAK_LOG.defaultBlockState());
            }
            var pillarScan = TreeChopper.scanTree(level, helper.absolutePos(pillarBase), Blocks.OAK_LOG, 48);
            helper.assertFalse(pillarScan.hasNaturalCanopy(), "Bare log pillar must not trigger tree chop");

            // 2. Player-placed persistent leaves must NOT trigger tree chop
            var persistentLeaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    helper.setBlock(pillarBase.offset(dx, 4, dz), persistentLeaf);
                }
            }
            var persistentScan = TreeChopper.scanTree(level, helper.absolutePos(pillarBase), Blocks.OAK_LOG, 48);
            helper.assertFalse(persistentScan.hasNaturalCanopy(), "Persistent leaves must not trigger tree chop");

            // 3. Natural tree (grass base, 5 logs, natural non-persistent canopy leaves)
            BlockPos treeBase = new BlockPos(6, 2, 6);
            helper.setBlock(treeBase.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            for (int y = 0; y < 5; y++) {
                helper.setBlock(treeBase.above(y), Blocks.OAK_LOG.defaultBlockState());
            }
            var naturalLeaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    helper.setBlock(treeBase.offset(dx, 5, dz), naturalLeaf);
                }
            }
            BlockPos absStump = helper.absolutePos(treeBase);
            var treeScan = TreeChopper.scanTree(level, absStump, Blocks.OAK_LOG, 96);
            helper.assertTrue(treeScan.hasNaturalCanopy(), "Natural tree canopy must be detected");
            helper.assertTrue(treeScan.logs().size() == 4, "Expected 4 upper logs above stump, got " + treeScan.logs().size());

            // 4. Simulate breaking stump and running cascade chop to completion
            helper.setBlock(treeBase, Blocks.AIR.defaultBlockState());
            boolean queued = TreeChopper.enqueueChop(level, null, absStump, Blocks.OAK_LOG, new ItemStack(Items.IRON_AXE));
            helper.assertTrue(queued, "Tree chop job should be queued");
            for (int i = 0; i < 40 && TreeChopper.activeJobCount() > 0; i++) {
                TreeChopper.tickAll(level.getServer());
            }
            helper.assertTrue(TreeChopper.activeJobCount() == 0, "Tree chop job should finish");
            for (int y = 1; y < 5; y++) {
                helper.assertTrue(helper.getBlockState(treeBase.above(y)).isAir(), "Log at y+" + y + " should be chopped");
            }
            int droppedLogs = level.getEntitiesOfClass(ItemEntity.class, new AABB(absStump).inflate(2.0D)).stream()
                    .filter(e -> e.getItem().is(Items.OAK_LOG))
                    .mapToInt(e -> e.getItem().getCount())
                    .sum();
            helper.assertTrue(droppedLogs == 4, "Expected 4 oak log items dropped at stump, got " + droppedLogs);
        } finally {
            TreeChopper.clearJobs();
            rule.set(previous, level.getServer());
        }
        helper.succeed();
    }

    private static int countPoppies(GameTestHelper helper, int minX, int maxX, int minZ, int maxZ) {
        int count = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (helper.getBlockState(new BlockPos(x, 2, z)).is(Blocks.POPPY))
                    count++;
            }
        }
        return count;
    }
}
