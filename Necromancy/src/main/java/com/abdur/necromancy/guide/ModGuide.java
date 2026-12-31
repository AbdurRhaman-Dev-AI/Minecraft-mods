package com.abdur.necromancy.guide;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModCreativeTabs;
import com.abdur.necromancy.story.CodexItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@EventBusSubscriber(modid = NecromancyMod.MODID)
public final class ModGuide {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final String RECEIVED = "necromancy_realm_guide_received";

    public static final DeferredItem<Item> REALM_GUIDE = ITEMS.register("realm_guide",
            () -> new CodexItem(new Item.Properties().stacksTo(1)
                    .component(DataComponents.WRITTEN_BOOK_CONTENT, GuidePages.content())));

    private ModGuide() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(ModGuide::creative);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(ModCreativeTabs.NECROMANCY_TAB.getKey()))
            event.accept(REALM_GUIDE.get());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player)
            giveFirstGuide(player);
    }

    public static void giveFirstGuide(ServerPlayer player) {
        CompoundTag data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (data.getBoolean(RECEIVED))
            return;
        ItemStack guide = REALM_GUIDE.toStack();
        if (!player.getInventory().add(guide))
            player.drop(guide, false);
        data.putBoolean(RECEIVED, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
    }
}
