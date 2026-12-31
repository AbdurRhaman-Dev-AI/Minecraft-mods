package com.abdur.necromancy.people;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.jetbrains.annotations.Nullable;

/** What one of a realm's people sells. */
public record VillagerKind(String id, Supplier<List<Trade>> trades, @Nullable VillagerMaps.Chart map) {
    public VillagerKind(String id, Supplier<List<Trade>> trades) {
        this(id, trades, null);
    }


    /** Pay {@code count} of {@code pay} for {@code sold}, at most {@code uses} times before restocking. */
    public record Trade(ItemCost pay, ItemStack sold, int uses) {
        MerchantOffer offer() {
            return new MerchantOffer(pay, sold.copy(), uses, 2, .05f);
        }
    }
}
