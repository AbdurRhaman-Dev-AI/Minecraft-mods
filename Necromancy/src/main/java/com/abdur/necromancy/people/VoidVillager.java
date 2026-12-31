package com.abdur.necromancy.people;

import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.registry.ModVoid;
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

/** Someone of a void village: like other village people, with maps to the arenas, villages and places to find. */
public class VoidVillager extends RealmVillager {
    public enum Chart {
        BEACON_WEST(7), BEACON_EAST(9), BEACON_SOUTH(9), SEAM(6), RED_ARENA(6), SKY_ARENA(8), VOID_ARENA(10),
        CRYSTAL_HOLLOW(4), MOONBLOOM_TERRACES(4), ASTRAL_MARKET(5), RUIN_NORTH(5), RUIN_FAR(7), STAR_CRATER(8), GEODE_WEST(6), GEODE_EAST(7);

        private final int price;

        Chart(int price) {
            this.price = price;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private record Stock(Supplier<List<VillagerKind.Trade>> trades, List<Chart> maps) {
    }

    private static final Map<EntityType<?>, Stock> STOCK = new HashMap<>();

    public VoidVillager(EntityType<? extends RealmVillager> type, Level level) {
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
        if (level() instanceof ServerLevel server && server.dimension() == ModVoid.VOID_REALM)
            for (Chart chart : stock.maps()) {
                BlockPos spot = switch (chart) {
                    case SEAM -> RealmSites.deposit(server, ModVoid.ACT);
                    case VOID_ARENA -> RealmSites.arena(server, ModVoid.ACT);
                    case RED_ARENA -> VoidSites.serpentArena(server, 0);
                    case SKY_ARENA -> VoidSites.serpentArena(server, 1);
                    case BEACON_WEST, BEACON_EAST, BEACON_SOUTH -> VoidSites.beacon(server, chart.ordinal());
                    default -> Outposts.where(server, ModVoid.ACT, chart.id());
                };
                if (spot != null)
                    getOffers().add(map(server, chart, spot));
            }
    }

    private static MerchantOffer map(ServerLevel level, Chart chart, BlockPos spot) {
        ItemStack map = MapItem.create(level, spot.getX(), spot.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, spot, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("map.necromancy." + chart.id()));
        return new MerchantOffer(new ItemCost(Items.EMERALD, chart.price), map, 2, 5, .05f);
    }
}
