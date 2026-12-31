package com.abdur.necromancy.gametest;

import com.abdur.necromancy.guide.GuidePages;
import com.abdur.necromancy.guide.ModGuide;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class GuideTests {
    @GameTest(template = "empty", batch = "guide")
    public static void guideGivenOnlyOnce(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ModGuide.giveFirstGuide(player);
        helper.assertTrue(player.getInventory().countItem(ModGuide.REALM_GUIDE.get()) == 1, "First guide missing");
        player.getInventory().clearContent();
        ModGuide.giveFirstGuide(player);
        helper.assertTrue(player.getInventory().countItem(ModGuide.REALM_GUIDE.get()) == 0, "Guide given twice");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "guide")
    public static void guideHasWrittenPages(GameTestHelper helper) {
        ItemStack stack = ModGuide.REALM_GUIDE.toStack();
        WrittenBookContent book = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        helper.assertTrue(book != null && book.pages().size() == GuidePages.PAGE_COUNT
                && book.pages().size() <= 100, "Missing or invalid guide pages");
        helper.succeed();
    }
}