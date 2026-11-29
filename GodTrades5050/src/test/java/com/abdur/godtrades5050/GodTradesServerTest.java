package com.abdur.godtrades5050;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EphemeralTestServerProvider.class)
public class GodTradesServerTest {

    @Test
    void testVillagerTradesEventWrappedAllProfessions(MinecraftServer server) {
        List<VillagerProfession> professions = List.of(
                VillagerProfession.ARMORER,
                VillagerProfession.WEAPONSMITH,
                VillagerProfession.TOOLSMITH,
                VillagerProfession.FLETCHER,
                VillagerProfession.LIBRARIAN,
                VillagerProfession.FARMER,
                VillagerProfession.CLERIC,
                VillagerProfession.MASON
        );

        for (VillagerProfession prof : professions) {
            var levelMap = VillagerTrades.TRADES.get(prof);
            assertNotNull(levelMap, "Missing VillagerTrades map for " + prof);
            for (int lvl = 1; lvl <= 5; lvl++) {
                VillagerTrades.ItemListing[] listings = levelMap.get(lvl);
                if (listings == null || listings.length == 0) {
                    continue;
                }
                for (VillagerTrades.ItemListing listing : listings) {
                    assertInstanceOf(
                            VillagerTradeHandler.FiftyFiftyGodListing.class,
                            listing,
                            "Expected wrapped FiftyFiftyGodListing for " + prof + " level " + lvl
                    );
                }
            }
        }
    }

    @Test
    void testGodItemPoolsAcrossAllProfessions(MinecraftServer server) {
        RandomSource rand = RandomSource.create(12345L);
        List<VillagerProfession> professions = List.of(
                VillagerProfession.ARMORER,
                VillagerProfession.WEAPONSMITH,
                VillagerProfession.TOOLSMITH,
                VillagerProfession.FLETCHER,
                VillagerProfession.LIBRARIAN,
                VillagerProfession.FARMER,
                VillagerProfession.CLERIC,
                VillagerProfession.MASON
        );

        for (VillagerProfession prof : professions) {
            for (int i = 0; i < 20; i++) {
                ItemStack reward = VillagerTradeHandler.FiftyFiftyGodListing.createGodItem(
                        server.registryAccess(), prof, rand);
                assertFalse(reward.isEmpty(), "Empty God reward for " + prof);

                MerchantOffer offer = VillagerTradeHandler.FiftyFiftyGodListing.createGodOffer(reward);
                assertTrue(offer.getBaseCostA().is(Items.EMERALD));
                assertEquals(1, offer.getBaseCostA().getCount());
                assertEquals(64, offer.getMaxUses());
                assertEquals(30, offer.getXp());

                if (prof == VillagerProfession.LIBRARIAN) {
                    assertTrue(reward.is(Items.ENCHANTED_BOOK));
                    assertTrue(reward.has(DataComponents.STORED_ENCHANTMENTS));
                } else if (prof == VillagerProfession.ARMORER
                        || prof == VillagerProfession.WEAPONSMITH
                        || prof == VillagerProfession.TOOLSMITH
                        || prof == VillagerProfession.FLETCHER) {
                    assertTrue(reward.has(DataComponents.ENCHANTMENTS));
                }
            }
        }
    }

    @Test
    void testMobTradeCatalogCowSheepZombieAndAllTypes(MinecraftServer server) {
        RandomSource rand = RandomSource.create(99L);

        MerchantOffers cowOffers = MobTradeCatalog.generateOffers(
                EntityType.COW, null, server.registryAccess(), rand);
        assertTrue(cowOffers.stream().allMatch(o -> o.getBaseCostA().is(Items.WHEAT)), "Cow must accept Wheat");
        Set<Item> cowRewards = cowOffers.stream().map(o -> o.getResult().getItem()).collect(Collectors.toSet());
        assertTrue(cowRewards.containsAll(List.of(Items.LEATHER, Items.MILK_BUCKET, Items.BEEF, Items.COOKED_BEEF)),
                "Cow must sell Leather, Milk Bucket, Raw Beef, and Cooked Beef");

        MerchantOffers sheepOffers = MobTradeCatalog.generateOffers(
                EntityType.SHEEP, DyeColor.BLUE, server.registryAccess(), rand);
        assertTrue(sheepOffers.stream().allMatch(o -> o.getBaseCostA().is(Items.WHEAT)), "Sheep must accept Wheat");
        Set<Item> sheepRewards = sheepOffers.stream().map(o -> o.getResult().getItem()).collect(Collectors.toSet());
        assertTrue(sheepRewards.containsAll(List.of(Items.BLUE_WOOL, Items.MUTTON, Items.COOKED_MUTTON)),
                "Blue Sheep must sell Blue Wool, Raw Mutton, and Cooked Mutton");

        MerchantOffers zombieOffers = MobTradeCatalog.generateOffers(
                EntityType.ZOMBIE, null, server.registryAccess(), rand);
        assertTrue(zombieOffers.stream().allMatch(o -> o.getBaseCostA().is(Items.ROTTEN_FLESH)),
                "Zombie must accept Rotten Flesh");
        Set<Item> zombieRewards = zombieOffers.stream().map(o -> o.getResult().getItem()).collect(Collectors.toSet());
        assertTrue(zombieRewards.contains(Items.ROTTEN_FLESH), "Zombie must offer Rotten Flesh trade");
        assertTrue(zombieOffers.size() >= 5, "Zombie must include random & 50/50 bonus offers");

        for (EntityType<?> type : List.of(
                EntityType.MOOSHROOM, EntityType.PIG, EntityType.CHICKEN, EntityType.RABBIT,
                EntityType.HORSE, EntityType.LLAMA, EntityType.DROWNED,
                EntityType.SKELETON, EntityType.WITHER_SKELETON, EntityType.CREEPER,
                EntityType.SPIDER, EntityType.ENDERMAN, EntityType.BLAZE, EntityType.GHAST,
                EntityType.PIGLIN, EntityType.WITCH, EntityType.SLIME, EntityType.MAGMA_CUBE,
                EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.BEE,
                EntityType.WOLF, EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM,
                EntityType.EVOKER, EntityType.BREEZE, EntityType.GUARDIAN,
                EntityType.SHULKER, EntityType.PHANTOM, EntityType.WARDEN, EntityType.SILVERFISH
        )) {
            MerchantOffers offers = MobTradeCatalog.generateOffers(type, null, server.registryAccess(), rand);
            assertTrue(offers.size() >= 3, "Every mob must generate multiple trade offers: " + type);
        }
    }

    @Test
    void testMobOffersNbtPersistenceAndGraceWindow(MinecraftServer server) {
        MobTradeHandler.clearAllForTests();
        RandomSource rand = RandomSource.create(42L);

        // Verify MerchantOffers encode/decode round-trip and usage tracking
        MerchantOffers original = MobTradeCatalog.generateOffers(
                EntityType.ZOMBIE, null, server.registryAccess(), rand);
        original.getFirst().increaseUses();
        Tag nbt = MobMerchant.encodeOffers(server.registryAccess(), original);
        assertNotNull(nbt, "MobMerchant must encode offers to NBT");
        MerchantOffers decoded = MobMerchant.decodeOffers(server.registryAccess(), nbt);
        assertNotNull(decoded, "MobMerchant must decode offers from NBT");
        assertEquals(original.size(), decoded.size());
        assertEquals(1, decoded.getFirst().getUses(), "Trade usage must persist across NBT serialization");

        // Verify 3-second post-trade grace window activates and expires cleanly
        UUID playerId = UUID.randomUUID();
        assertFalse(MobTradeHandler.isWithinGraceWindow(playerId, 100L));
        MobTradeHandler.startGraceWindowForTest(playerId, 100L);
        assertTrue(MobTradeHandler.isWithinGraceWindow(playerId, 100L));
        assertTrue(MobTradeHandler.isWithinGraceWindow(playerId, 159L));
        assertFalse(MobTradeHandler.isWithinGraceWindow(playerId, 160L),
                "Grace protection must end after 60 ticks (3 seconds) so mobs attack again");

        MobTradeHandler.clearAllForTests();
    }
}
