package com.abdur.lastremains;

import com.abdur.lastremains.animation.CorpseAnimation;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.data.DeathHistorySavedData;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.grave.GraveBlockEntity;
import com.abdur.lastremains.grave.GraveSystem;
import com.abdur.lastremains.inventory.CorpseInventory;
import com.abdur.lastremains.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EphemeralTestServerProvider.class)
public class LastRemainsTest {

    @Test
    void testRegistriesAndDefaults() {
        assertTrue(ModRegistries.GRAVE_BLOCK.isBound(), "lastremains:grave block must be registered");
        assertTrue(ModRegistries.GRAVE_ITEM.isBound(), "lastremains:grave item must be registered");
        assertNotNull(ModRegistries.GRAVE_BLOCK_ENTITY.get());
        assertNotNull(ModRegistries.PLAYER_CORPSE.get());
        assertNotNull(ModRegistries.CORPSE_MENU.get());

        assertTrue(CorpseConfig.isEnabled());
        assertEquals(300, CorpseConfig.getLootProtectionSeconds());
        assertEquals(20, CorpseConfig.getDecayStage2Minutes());
        assertEquals(40, CorpseConfig.getDecayStage3Minutes());
        assertEquals(60, CorpseConfig.getCorpseLifetimeMinutes());
    }

    @Test
    void testPosesAndAnimationCurve() {
        assertEquals(5, CorpsePose.values().length, "Must implement all 5 death poses");
        RandomSource rng = RandomSource.create(99L);
        for (int i = 0; i < 20; i++) {
            CorpsePose p = CorpsePose.random(rng);
            assertEquals(p, CorpsePose.byId(p.getId()));
        }
        assertEquals(CorpsePose.BACK_DEATH, CorpsePose.byId(-5));
        assertEquals(CorpsePose.BACK_DEATH, CorpsePose.byId(99));

        assertEquals(0.0F, CorpseAnimation.getSettleProgress(0, 0.0F), 0.001F);
        assertEquals(1.0F, CorpseAnimation.getSettleProgress(CorpseAnimation.SETTLE_DURATION_TICKS, 0.0F), 0.001F);
        assertTrue(CorpseAnimation.shouldEmitImpactDust(12));
        assertFalse(CorpseAnimation.shouldEmitImpactDust(0));
        assertFalse(CorpseAnimation.shouldEmitImpactDust(20));
    }

    @Test
    void testCorpseDataRoundTripDecayAndProtection(MinecraftServer server) {
        UUID owner = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();
        UUID corpseId = UUID.randomUUID();
        BlockPos pos = new BlockPos(12, 64, -30);
        ResourceLocation dim = ResourceLocation.withDefaultNamespace("the_nether");
        ResolvableProfile profile = new ResolvableProfile(new GameProfile(owner, "AlexPlayer"));

        CorpseData original = new CorpseData(
                corpseId, owner, "AlexPlayer", profile,
                1000L, 1700000000000L, pos, dim, CorpsePose.COMBAT_DEATH, 135.5F, true
        );

        CompoundTag saved = original.save(new CompoundTag(), server.registryAccess());
        CorpseData loaded = CorpseData.load(saved, server.registryAccess());

        assertEquals(corpseId, loaded.getCorpseId());
        assertEquals(owner, loaded.getOwnerUuid());
        assertEquals("AlexPlayer", loaded.getOwnerName());
        assertEquals(pos, loaded.getDeathPos());
        assertEquals(dim, loaded.getDimensionId());
        assertEquals(CorpsePose.COMBAT_DEATH, loaded.getPose());
        assertEquals(135.5F, loaded.getDeathYaw(), 0.001F);
        assertTrue(loaded.isSlimModel());

        // 3-stage decay timings (0-20m Fresh, 20-40m Decayed, 40-60m Skeleton, >=60m Expired)
        assertEquals(CorpseData.STAGE_FRESH, loaded.computeDecayStage(1000L));
        assertEquals(CorpseData.STAGE_FRESH, loaded.computeDecayStage(1000L + 19L * 60L * 20L));
        assertEquals(CorpseData.STAGE_DECAYED, loaded.computeDecayStage(1000L + 20L * 60L * 20L));
        assertEquals(CorpseData.STAGE_SKELETON, loaded.computeDecayStage(1000L + 40L * 60L * 20L));
        assertFalse(loaded.isExpired(1000L + 59L * 60L * 20L));
        assertTrue(loaded.isExpired(1000L + 60L * 60L * 20L));

        // UUID protection rules
        assertTrue(loaded.canAccess(owner, false, false, 1000L, CorpseConfig.AccessMode.OWNER_ONLY, 300));
        assertFalse(loaded.canAccess(stranger, false, false, 1000L, CorpseConfig.AccessMode.OWNER_ONLY, 300));
        assertTrue(loaded.canAccess(stranger, true, false, 1000L, CorpseConfig.AccessMode.OWNER_ONLY, 300));
        assertTrue(loaded.canAccess(stranger, false, true, 1000L, CorpseConfig.AccessMode.TEAM_OR_OWNER, 300));
        assertFalse(loaded.canAccess(stranger, false, false, 1000L, CorpseConfig.AccessMode.TEAM_OR_OWNER, 300));
        assertFalse(loaded.canAccess(stranger, false, false, 1000L + 100L * 20L, CorpseConfig.AccessMode.OWNER_THEN_PUBLIC, 300));
        assertTrue(loaded.canAccess(stranger, false, false, 1000L + 300L * 20L, CorpseConfig.AccessMode.OWNER_THEN_PUBLIC, 300));
        assertTrue(loaded.canAccess(stranger, false, false, 1000L, CorpseConfig.AccessMode.PUBLIC, 300));
    }

    @Test
    void testInventoryPersistenceAndAtomicTransfer(MinecraftServer server) {
        CorpseInventory inv = new CorpseInventory();
        inv.setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        inv.setItem(10, new ItemStack(Items.GOLDEN_APPLE, 12));
        inv.setItem(39, new ItemStack(Items.DIAMOND_HELMET));
        inv.setItem(40, new ItemStack(Items.TOTEM_OF_UNDYING));
        assertEquals(4, inv.countNonEmptySlots());

        // Verify NBT round-trip preserves all 41 slots
        CompoundTag saved = inv.save(new CompoundTag(), server.registryAccess());
        CorpseInventory reloaded = new CorpseInventory();
        reloaded.load(saved, server.registryAccess());
        assertEquals(4, reloaded.countNonEmptySlots());
        assertEquals(Items.DIAMOND_SWORD, reloaded.getItem(0).getItem());
        assertEquals(12, reloaded.getItem(10).getCount());
        assertEquals(Items.DIAMOND_HELMET, reloaded.getItem(39).getItem());
        assertEquals(Items.TOTEM_OF_UNDYING, reloaded.getItem(40).getItem());

        // Verify equipment snapshot round-trip (4 armor + mainhand + offhand)
        CompoundTag eqTag = reloaded.saveEquipmentSnapshot(server.registryAccess());
        ItemStack[] eq = CorpseInventory.loadEquipmentSnapshot(eqTag, server.registryAccess());
        assertEquals(6, eq.length);
        assertEquals(Items.DIAMOND_HELMET, eq[3].getItem());
        assertEquals(Items.DIAMOND_SWORD, eq[4].getItem());
        assertEquals(Items.TOTEM_OF_UNDYING, eq[5].getItem());

        // Verify atomic moveAllTo (corpse creation & corpse-to-grave conversion) has ZERO loss & ZERO duplication
        CorpseInventory corpseInv = new CorpseInventory();
        reloaded.moveAllTo(corpseInv);
        assertTrue(reloaded.isCompletelyEmpty(), "Source inventory must be empty after moveAllTo");
        assertEquals(4, corpseInv.countNonEmptySlots());

        CorpseInventory graveInv = new CorpseInventory();
        corpseInv.moveAllTo(graveInv);
        assertTrue(corpseInv.isCompletelyEmpty(), "Corpse inventory must be cleared after moving to grave");
        assertEquals(4, graveInv.countNonEmptySlots());
        assertEquals(Items.TOTEM_OF_UNDYING, graveInv.getItem(40).getItem());

        // Death history SavedData persists records per UUID (tested without requiring loaded overworld chunks)
        UUID owner = UUID.randomUUID();
        CorpseData data = new CorpseData(
                UUID.randomUUID(), owner, "SteveTester",
                new ResolvableProfile(new GameProfile(owner, "SteveTester")),
                500L, System.currentTimeMillis(),
                new BlockPos(0, 100, 0), ResourceLocation.withDefaultNamespace("overworld"),
                CorpsePose.SIDE_DEATH, 0.0F, false
        );
        DeathHistorySavedData history = new DeathHistorySavedData();
        history.record(owner, data);
        assertEquals(1, history.getEntries(owner).size());
        CompoundTag histTag = history.save(new CompoundTag(), server.registryAccess());
        DeathHistorySavedData reloadedHist = DeathHistorySavedData.load(histTag, server.registryAccess());
        assertEquals(1, reloadedHist.getEntries(owner).size());
        assertEquals(data.getCorpseId(), reloadedHist.getEntries(owner).get(0).corpseId());
        assertEquals(new BlockPos(0, 100, 0), reloadedHist.getEntries(owner).get(0).pos());
    }
}
