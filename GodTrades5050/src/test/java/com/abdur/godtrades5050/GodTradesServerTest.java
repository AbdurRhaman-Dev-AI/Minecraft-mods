package com.abdur.godtrades5050;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.io.DataInputStream;
import java.io.InputStream;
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

    @Test
    void testRicardoItemsAttributesTradesAndUntouchedMesh(MinecraftServer server) throws Exception {
        // 100 hearts (200 HP), 2.2 blocks tall, fire-immune & 10-minute despawn timer from spawn
        assertEquals(200.0D, RicardoEntity.createAttributes().build().getValue(Attributes.MAX_HEALTH));
        assertEquals(2.2F, RicardoRegistry.RICARDO_MILOS.get().getDimensions().height());
        assertTrue(RicardoRegistry.RICARDO_MILOS.get().fireImmune(), "Ricardo must be fire/lava immune");
        assertEquals(12_000, RicardoEntity.POST_TRADE_DESPAWN_TICKS);
        if (server.overworld() != null) {
            RicardoEntity spawnedRicardo = RicardoRegistry.RICARDO_MILOS.get().create(server.overworld());
            assertNotNull(spawnedRicardo);
            assertEquals(12_000, spawnedRicardo.getPostTradeDespawnTicks(), "Ricardo must start 10-minute despawn timer immediately on spawn");
        }
        assertEquals(2400, RicardoSpawner.CHECK_INTERVAL_TICKS);
        assertEquals(25, RicardoSpawner.SPAWN_CHANCE_DENOMINATOR);
        assertEquals(24_000, RicardoSpawner.POST_SPAWN_COOLDOWN_TICKS);

        // Diamond-matching durability & defense for Bandana Helmet & USA Flag Leggings
        ItemStack bandana = new ItemStack(RicardoRegistry.RED_BANDANA.get());
        ItemStack shorts = new ItemStack(RicardoRegistry.USA_SHORTS.get());
        ItemStack disc = new ItemStack(RicardoRegistry.DOTA_MUSIC_DISC.get());
        assertEquals(363, bandana.getMaxDamage(), "Red Bandana must match Diamond Helmet durability (363)");
        assertEquals(495, shorts.getMaxDamage(), "USA Shorts must match Diamond Leggings durability (495)");
        assertEquals(3, ((ArmorItem) bandana.getItem()).getDefense());
        assertEquals(6, ((ArmorItem) shorts.getItem()).getDefense());
        assertTrue(disc.has(DataComponents.JUKEBOX_PLAYABLE), "DotA disc must be playable in a Jukebox");

        // Ricardo Emerald trades include Red Bandana, USA Shorts, DotA Disc, and fixed 2-Emerald Jukebox
        MerchantOffers offers = RicardoEntity.buildDefaultOffers(server.registryAccess(), RandomSource.create(7L));
        assertTrue(offers.stream().allMatch(o -> o.getBaseCostA().is(Items.EMERALD)));
        Set<Item> sold = offers.stream().map(o -> o.getResult().getItem()).collect(Collectors.toSet());
        assertTrue(sold.containsAll(List.of(
                RicardoRegistry.RED_BANDANA.get(),
                RicardoRegistry.USA_SHORTS.get(),
                RicardoRegistry.DOTA_MUSIC_DISC.get(),
                Items.JUKEBOX,
                Items.END_ROD
        )));
        MerchantOffer jukeboxOffer = offers.stream()
                .filter(o -> o.getResult().is(Items.JUKEBOX))
                .findFirst()
                .orElseThrow();
        assertEquals(2, jukeboxOffer.getBaseCostA().getCount(), "Jukebox must cost exactly 2 Emeralds");
        assertEquals(0.0F, jukeboxOffer.getPriceMultiplier(), "Jukebox price must stay fixed at 2 Emeralds");

        MerchantOffer endRodOffer = offers.stream()
                .filter(o -> o.getResult().is(Items.END_ROD))
                .findFirst()
                .orElseThrow();
        assertEquals(1, endRodOffer.getBaseCostA().getCount(), "End Rods must cost exactly 1 Emerald");
        assertEquals(5, endRodOffer.getResult().getCount(), "Ricardo must sell 5 End Rods per trade");
        assertEquals(0.0F, endRodOffer.getPriceMultiplier(), "End Rod price must stay fixed at 1 Emerald");

        // Verify untouched GLB skinned v2 mesh resource & 6 textures exist on classpath with valid 20,347 triangles
        try (InputStream is = RicardoEntity.class.getResourceAsStream("/assets/godtrades5050/models/entity/ricardo_mesh.bin");
             DataInputStream in = new DataInputStream(is)) {
            assertNotNull(is, "Missing ricardo_mesh.bin");
            int magic = in.readInt();
            assertEquals(-1, magic, "Expected skinned v2 mesh marker");
            int numParts = in.readInt();
            assertEquals(6, numParts);
            int totalTris = 0;
            for (int p = 0; p < numParts; p++) {
                int matIdx = in.readInt();
                assertTrue(matIdx >= 0 && matIdx < 6);
                int numVerts = in.readInt();
                for (int i = 0; i < numVerts; i++) {
                    for (int k = 0; k < 8; k++) {
                        assertTrue(Float.isFinite(in.readFloat()));
                    }
                    byte b0 = in.readByte();
                    byte b1 = in.readByte();
                    float w0 = in.readFloat();
                    assertTrue(b0 >= 0 && b0 < 10 && b1 >= 0 && b1 < 10);
                    assertTrue(w0 >= 0.0F && w0 <= 1.0F);
                }
                int numIndices = in.readInt();
                for (int i = 0; i < numIndices; i++) {
                    int idx = in.readInt();
                    assertTrue(idx >= 0 && idx < numVerts);
                }
                totalTris += numIndices / 3;
                assertNotNull(RicardoEntity.class.getResourceAsStream(
                        "/assets/godtrades5050/textures/entity/ricardo_" + matIdx + ".png"));
            }
            assertEquals(20347, totalTris, "Must preserve all 20,347 untouched GLB triangles");
        }
        assertNotNull(RicardoEntity.class.getResourceAsStream("/assets/godtrades5050/sounds/ricardo_dota.ogg"));

        try (DataInputStream danceIn = new DataInputStream(new java.io.BufferedInputStream(
                RicardoEntity.class.getResourceAsStream("/assets/godtrades5050/models/entity/ricardo_dances.bin")))) {
            int clips = danceIn.readInt();
            assertEquals(2, clips, "Expected 2 Mixamo dance clips (Dancing_Twerk & Hip_Hop_Dancing)");
            for (int c = 0; c < clips; c++) {
                float fps = danceIn.readFloat();
                int frames = danceIn.readInt();
                assertEquals(30.0F, fps, 0.01F);
                assertTrue(frames > 300, "Expected full Mixamo clip frame count, got " + frames);
                for (int f = 0; f < frames; f++) {
                    for (int k = 0; k < 3 + 11 * 4; k++) {
                        assertTrue(Float.isFinite(danceIn.readFloat()));
                    }
                }
            }
        }
    }
}
