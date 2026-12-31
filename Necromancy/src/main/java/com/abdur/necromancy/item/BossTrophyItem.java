package com.abdur.necromancy.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;

/** A boss's signature drop: rare, does not burn, and has no power of its own yet. */
public class BossTrophyItem extends Item {
    private final String name;

    public BossTrophyItem(String name) {
        super(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
        this.name = name;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.necromancy." + name).withStyle(ChatFormatting.GRAY));
    }
}
