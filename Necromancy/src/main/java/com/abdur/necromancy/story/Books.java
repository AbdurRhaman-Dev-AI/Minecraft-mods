package com.abdur.necromancy.story;

import com.abdur.necromancy.NecromancyMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The books of the Grand Archive. Every page is a line of the language file (written by
 * scripts/build_story_assets.py, which checks the page counts given here).
 */
final class Books {
    private static final int CODEX_PAGES = 21;

    private record Lore(String id, String title, int pages) {
    }

    /** The five lore books, one to a lectern. A title may be 32 letters at most. */
    private static final List<Lore> LORE = List.of(
            new Lore("warden", "The Warden's Pact", 3),
            new Lore("echo", "On the Perpetual Echo", 3),
            new Lore("lament", "Lament of the Ice Sovereign", 3),
            new Lore("edict", "The Crimson War-Edict", 3),
            new Lore("testament", "The Architect's Testament", 3));

    private Books() {
    }

    static WrittenBookContent codex() {
        return content("codex." + NecromancyMod.MODID, "Codex of the Broken Seal", CODEX_PAGES);
    }

    static ItemStack lore(int which) {
        Lore book = LORE.get(which);
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                content("lore." + NecromancyMod.MODID + "." + book.id(), book.title(), book.pages()));
        return stack;
    }

    private static WrittenBookContent content(String key, String title, int count) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < count; i++)
            pages.add(Filterable.passThrough(Component.translatable(key + "." + i)));
        return new WrittenBookContent(Filterable.passThrough(title), "The Forgotten Kingdom", 0, pages, true);
    }
}
