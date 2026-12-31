package com.abdur.necromancy.gametest;

import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.FrostCastle;
import com.abdur.necromancy.realm.RealmCastle;
import com.abdur.necromancy.realm.RealmTown;
import com.abdur.necromancy.realm.TempleArena;
import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModRealm;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The larger villages and the castles of the Frost and temple realms. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class TownsTests {
    @GameTest(template = "empty", batch = "towns_villages", timeoutTicks = 2000)
    public static void frostAndTempleVillagesGrowTenHouses(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int column = 0;
        for (String act : new String[] {"frost", "ancient"}) {
            Brush brush = new Brush(level, 12000 + column++ * 200, 12000);
            int floor = brush.surface(0, 0) - 1;
            var houses = RealmTown.buildNow(brush, act, floor);
            helper.assertTrue(houses.size() >= 10 && houses.size() <= 12, act + " has " + houses.size() + " houses");
            helper.assertTrue(houses.stream().map(RealmTown.House::design).collect(Collectors.toSet()).size() == 5,
                    act + " lacks a design");
            int beds = 0, inner = 0;
            for (int x = -47; x <= 47; x++)
                for (int z = -47; z <= 47; z++)
                    if (level.getBlockState(brush.at(x, floor + 1, z)).is(BlockTags.BEDS)) {
                        beds++;
                        if (Math.abs(x) <= 26 && Math.abs(z) <= 26)
                            inner++;
                    }
            helper.assertTrue(beds == houses.size() * 2, act + ": " + beds / 2 + " beds for " + houses.size() + " houses");
            helper.assertTrue(inner == 0, act + " outer houses reach into the old village");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "towns_frost", timeoutTicks = 6000)
    public static void theFrostCastleLeavesTheCourtAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Brush brush = new Brush(level, 13000, 12000);
        int floor = -48;
        FrostCastle.ARENA.build(brush, floor);
        RealmCastle.buildNow(brush, "frost", floor);
        check(helper, brush, floor, RealmCastle.style("frost"), FrostCastle.ARRIVAL);
        helper.assertTrue(level.getBlockState(brush.at(0, floor - 1, 0)).is(ModRealm.VOID_ANCHOR.get()), "No Void Anchor");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "towns_temple", timeoutTicks = 6000)
    public static void theTempleCastleLeavesTheCourtAlone(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Brush brush = new Brush(level, 14000, 12000);
        int floor = -48;
        TempleArena.ARENA.build(brush, floor);
        RealmCastle.buildNow(brush, "ancient", floor);
        check(helper, brush, floor, RealmCastle.style("ancient"), TempleArena.ARRIVAL);
        helper.assertTrue(level.getBlockState(brush.at(0, floor, 0).offset(TempleArena.THRONE)).is(ModAncient.ALTAR.get()), "No altar");
        helper.succeed();
    }

    private static void check(GameTestHelper helper, Brush brush, int floor, RealmCastle.Style style, int arrival) {
        ServerLevel level = helper.getLevel();
        for (int z = arrival - 3; z >= -12; z--)
            helper.assertTrue(!level.getBlockState(brush.at(0, floor, z)).isAir() && level.getBlockState(brush.at(0, floor + 1, z)).isAir(),
                    "The way to the throne is broken at z=" + z);
        int chests = 0;
        for (BlockPos pos : BlockPos.betweenClosed(brush.at(-style.west(), floor + 1, style.north()),
                brush.at(style.west(), floor + 36, style.south())))
            if (level.getBlockState(pos).is(Blocks.CHEST))
                chests++;
        helper.assertTrue(chests >= 60, "Only " + chests + " chests");
        helper.assertTrue(!level.getBlockState(brush.at(-style.west(), floor + 14, 0)).isAir(), "No west wall");
        helper.assertTrue(!level.getBlockState(brush.at(0, floor + 19, style.south())).isAir(), "No gatehouse");
    }
}
