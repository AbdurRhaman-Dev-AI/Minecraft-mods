package com.abdur.necromancy.gametest;

import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The further villages of the first three realms. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class VillageTests {
    @GameTest(template = "empty", batch = "villages", timeoutTicks = 6000)
    public static void everyRealmHasThreeMoreVillagesWithBeds(GameTestHelper helper) {
        int column = 0;
        for (String act : new String[] {"frost", "demon", "ancient"}) {
            var sites = Outposts.of(act).stream().filter(s -> s.id().startsWith("village_")).toList();
            helper.assertTrue(sites.size() == 3, act + " has " + sites.size() + " villages");
            for (Outposts.Site site : sites) {
                Brush brush = new Brush(helper.getLevel(), 4000 + column++ * 90, 4000);
                int floor = Outposts.build(brush, site);
                int beds = 0;
                for (int x = -26; x <= 26; x++)
                    for (int z = -26; z <= 26; z++)
                        for (int y = -2; y <= 6; y++)
                            if (helper.getLevel().getBlockState(brush.at(x, brush.surface(0, 20) - 1 + y, z)).is(BlockTags.BEDS))
                                beds++;
                helper.assertTrue(beds >= 4, act + " " + site.id() + " has " + beds / 2 + " beds");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "preload", timeoutTicks = 1500)
    public static void aRealmGetsReadyByItselfOverSeveralTicks(GameTestHelper helper) {
        com.abdur.necromancy.realm.RealmSites.ready(helper.getLevel(), com.abdur.necromancy.registry.ModVoid.ACT);
        helper.succeedWhen(() -> helper.assertTrue(
                com.abdur.necromancy.realm.RealmSites.ready(helper.getLevel(), com.abdur.necromancy.registry.ModVoid.ACT),
                "The realm is still not ready"));
    }
}
