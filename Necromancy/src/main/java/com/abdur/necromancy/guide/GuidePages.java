package com.abdur.necromancy.guide;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.component.WrittenBookContent;

public final class GuidePages {
    private static final int[] CHAPTER_STARTS = {2, 4, 10, 18, 20, 38, 40, 45};
    public static final int PAGE_COUNT = 46;

    private GuidePages() {}

    public static WrittenBookContent content() {
        List<Filterable<Component>> pages = new ArrayList<>();
        MutableComponent contents = Component.translatable("guide.necromancy.contents");
        for (int i = 0; i < CHAPTER_STARTS.length; i++) {
            contents.append(link("guide.necromancy.chapter." + i, CHAPTER_STARTS[i])).append("\n");
        }
        pages.add(Filterable.passThrough(contents));
        for (int page = 2; page <= PAGE_COUNT; page++) {
            pages.add(Filterable.passThrough(Component.translatable("guide.necromancy.page." + page)
                    .append("\n\n").append(link("guide.necromancy.back", 1))));
        }
        return new WrittenBookContent(Filterable.passThrough("Realm Guide"), "Necromancy", 0, pages, true);
    }

    private static MutableComponent link(String key, int page) {
        return Component.translatable(key).withStyle(style -> style.withColor(ChatFormatting.DARK_BLUE)
                .withUnderlined(true).withClickEvent(new ClickEvent(ClickEvent.Action.CHANGE_PAGE, Integer.toString(page))));
    }
}
