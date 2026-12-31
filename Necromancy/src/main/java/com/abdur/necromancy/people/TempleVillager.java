package com.abdur.necromancy.people;

import com.abdur.necromancy.realm.AncientSites;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModAncient;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Someone of the temple village: like other village people, with maps to the shrines and the amber. */
public class TempleVillager extends RealmVillager {
    public enum Chart {
        VERDANT(8), SUN(10), DUSK(10), AMBER(7);

        private final int price;

        Chart(int price) {
            this.price = price;
        }
    }

    private record Stock(Supplier<List<VillagerKind.Trade>> trades, List<Chart> maps) {
    }

    private static final Map<EntityType<?>, Stock> STOCK = new HashMap<>();

    public TempleVillager(EntityType<? extends RealmVillager> type, Level level) {
        super(type, level);
    }

    public static void define(EntityType<?> type, Supplier<List<VillagerKind.Trade>> trades, List<Chart> maps) {
        STOCK.put(type, new Stock(trades, maps));
    }

    @Override
    protected void updateTrades() {
        Stock stock = STOCK.get(getType());
        for (VillagerKind.Trade trade : stock.trades().get())
            getOffers().add(trade.offer());
        if (level() instanceof ServerLevel server && server.dimension() == ModAncient.ANCIENT_REALM)
            for (Chart chart : stock.maps()) {
                BlockPos spot = chart == Chart.AMBER ? RealmSites.deposit(server, ModAncient.ACT) : AncientSites.shrine(server, chart.ordinal());
                if (spot != null)
                    getOffers().add(map(server, chart, spot));
            }
    }

    private static MerchantOffer map(ServerLevel level, Chart chart, BlockPos spot) {
        ItemStack map = MapItem.create(level, spot.getX(), spot.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, spot, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("map.necromancy." + chart.name().toLowerCase(Locale.ROOT)));
        return new MerchantOffer(new ItemCost(Items.EMERALD, chart.price), map, 2, 5, .05f);
    }
}
