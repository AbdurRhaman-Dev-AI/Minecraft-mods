package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The story's places and the caves under them. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class StoryPlaceTests {
    @GameTest(template = "empty", batch = "story_places", timeoutTicks = 6000)
    public static void everyFrostAndDemonPlaceCanBeBuilt(GameTestHelper helper) {
        int column = 0;
        for (String act : new String[] {"frost", "demon"}) {
            var sites = Outposts.of(act).stream().filter(s -> !s.id().startsWith("village_")).toList();
            helper.assertTrue(sites.size() >= (act.equals("frost") ? 2 : 6), act + " has only " + sites.size() + " places");
            for (Outposts.Site site : sites) {
                Brush brush = new Brush(helper.getLevel(), 6000 + column++ * 160, 6000);
                int floor = Outposts.build(brush, site);
                // Anything that is not the test world's own ground; some places, like the lake, lie at floor level
                int placed = 0;
                for (int x = -24; x <= 24; x++)
                    for (int z = -24; z <= 24; z++)
                        for (int y = -3; y <= 12; y++) {
                            var state = helper.getLevel().getBlockState(brush.at(x, floor + y, z));
                            if (!state.isAir() && !state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT)
                                    && !state.is(Blocks.BEDROCK))
                                placed++;
                        }
                helper.assertTrue(placed > 20, site.id() + " left only " + placed + " blocks");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "story_vault", timeoutTicks = 2000)
    public static void theVaultCanBeBuilt(GameTestHelper helper) throws ReflectiveOperationException {
        var build = Class.forName("com.abdur.necromancy.story.Vault", true, NecromancyMod.class.getClassLoader())
                .getDeclaredMethod("build", ServerLevel.class, BlockPos.class);
        build.setAccessible(true);
        build.invoke(null, helper.getLevel(), new BlockPos(9000, 80, 9000));
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "story_caves", timeoutTicks = 2000)
    public static void frostAndDemonLandHasCaves(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String realm : new String[] {"frost_realm", "demon_realm"}) {
            var settings = registries.registryOrThrow(Registries.NOISE_SETTINGS).getOrThrow(ResourceKey.create(
                    Registries.NOISE_SETTINGS, ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, realm)));
            RandomState random = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), 12345L);
            DensityFunction density = random.router().finalDensity();
            int hollow = 0, all = 0;
            for (int x = -400; x < 400; x += 16)
                for (int z = -400; z < 400; z += 16)
                    for (int y = -40; y <= 24; y += 8) {
                        all++;
                        if (density.compute(new DensityFunction.SinglePointContext(x, y, z)) < 0)
                            hollow++;
                    }
            double share = (double) hollow / all;
            System.out.println("Cave share underground in " + realm + ": " + share);
            helper.assertTrue(share > .02 && share < .45, realm + " is " + Math.round(share * 100) + "% hollow underground");
        }
        helper.succeed();
    }
}
