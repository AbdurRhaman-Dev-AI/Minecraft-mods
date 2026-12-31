package com.abdur.necromancy.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class NetherEndTests {
    /** A reactor that counts as a solid cube makes the blocks beside it invisible through its glass. */
    @GameTest(template = "empty", batch = "netherend")
    public static void theArcReactorDoesNotHideItsNeighbours(GameTestHelper helper) {
        var reactor = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("godtechascension", "arc_reactor"));
        BlockPos at = new BlockPos(1, 2, 1);
        helper.setBlock(at, reactor.defaultBlockState());
        var state = helper.getBlockState(at);
        var pos = helper.absolutePos(at);
        helper.assertTrue(state.getBlock() == reactor, "No reactor to test");
        helper.assertTrue(state.getOcclusionShape(helper.getLevel(), pos).isEmpty(), "The reactor still hides faces");
        helper.assertTrue(!state.isSolidRender(helper.getLevel(), pos), "The reactor is still drawn as solid");
        helper.succeed();
    }
}
