package com.abdur.necromancy.people;

import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.RealmSites;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Treasure maps the village people sell, with a red cross on the spot. */
public final class VillagerMaps {
    public enum Chart {
        /** The underground crypt with its guardian and the ember plate. */
        CRYPT(12),
        /** The rich seam of frost crystal, for the armour against fire. */
        CRYSTAL(8),
        /** The shrine of the Demon Realm, where the trial waits. */
        ONI(10),
        /** The seam of gold and old debris in the Demon Realm. */
        FOUNDRY(14);

        private final int price;

        Chart(int price) {
            this.price = price;
        }
    }

    private VillagerMaps() {
    }

    static Optional<MerchantOffer> offer(ServerLevel level, Chart chart) {
        Act act = Act.in(level.dimension());
        if (act == null)
            return Optional.empty();
        BlockPos spot = chart == Chart.CRYPT || chart == Chart.ONI ? RealmSites.crypt(level, act) : RealmSites.deposit(level, act);
        if (spot == null)
            return Optional.empty();
        ItemStack map = MapItem.create(level, spot.getX(), spot.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(level, map);
        MapItemSavedData.addTargetDecoration(map, spot, "+", MapDecorationTypes.RED_X);
        map.set(DataComponents.ITEM_NAME, Component.translatable("map.necromancy." + chart.name().toLowerCase(java.util.Locale.ROOT)));
        return Optional.of(new MerchantOffer(new ItemCost(Items.EMERALD, chart.price), map, 2, 5, .05f));
    }
}
