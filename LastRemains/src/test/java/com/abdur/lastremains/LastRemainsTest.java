package com.abdur.lastremains;

import com.abdur.lastremains.animation.CorpseAnimation;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.data.DeathHistorySavedData;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.grave.GraveBlock;
import com.abdur.lastremains.grave.GraveBlockEntity;
import com.abdur.lastremains.inventory.CorpseInventory;
import com.abdur.lastremains.registry.ModRegistries;
import com.mojang.authlib.GameProfile;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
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

        // Verify equipment snapshot round-trip (4 armor slots only)
        CompoundTag eqTag = reloaded.saveEquipmentSnapshot(server.registryAccess());
        ItemStack[] eq = CorpseInventory.loadEquipmentSnapshot(eqTag, server.registryAccess());
        assertEquals(4, eq.length);
        assertEquals(Items.DIAMOND_HELMET, eq[3].getItem());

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

    @Test
    void testGraveShapesClientItemCountAndHistoryCap(MinecraftServer server) {
        GraveBlock block = ModRegistries.GRAVE_BLOCK.get();

        // Headstone rotates with model: NORTH->Z>0.6, SOUTH->Z<0.4, EAST->X<0.4, WEST->X>0.6
        VoxelShape north = block.getShape(block.defaultBlockState().setValue(GraveBlock.FACING, Direction.NORTH), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        VoxelShape south = block.getShape(block.defaultBlockState().setValue(GraveBlock.FACING, Direction.SOUTH), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        VoxelShape east = block.getShape(block.defaultBlockState().setValue(GraveBlock.FACING, Direction.EAST), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
        VoxelShape west = block.getShape(block.defaultBlockState().setValue(GraveBlock.FACING, Direction.WEST), EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());

        // Check upper headstone slab bounds (y > 0.5)
        assertTrue(north.toAabbs().stream().anyMatch(b -> b.maxY > 0.5D && b.minZ > 0.6D), "NORTH headstone must be at high Z");
        assertTrue(south.toAabbs().stream().anyMatch(b -> b.maxY > 0.5D && b.maxZ < 0.4D), "SOUTH headstone must be at low Z");
        assertTrue(east.toAabbs().stream().anyMatch(b -> b.maxY > 0.5D && b.maxX < 0.4D), "EAST headstone must be at low X (matches y:90 rotation)");
        assertTrue(west.toAabbs().stream().anyMatch(b -> b.maxY > 0.5D && b.minX > 0.6D), "WEST headstone must be at high X (matches y:270 rotation)");

        // Verify DeathHistorySavedData enforces MAX_ENTRIES_PER_PLAYER = 20 cap
        UUID player = UUID.randomUUID();
        DeathHistorySavedData history = new DeathHistorySavedData();
        for (int i = 0; i < 25; i++) {
            CorpseData d = new CorpseData(
                    UUID.randomUUID(), player, "CapTester",
                    new ResolvableProfile(new GameProfile(player, "CapTester")),
                    i * 20L, i * 1000L, new BlockPos(i, 64, 0),
                    ResourceLocation.withDefaultNamespace("overworld"), CorpsePose.BACK_DEATH, 0.0F, false
            );
            history.record(player, d);
        }
        assertEquals(20, history.getEntries(player).size(), "History must cap at 20 entries per player");
        assertEquals(24, history.getEntries(player).get(0).pos().getX(), "Most recent death must be first");

        // Verify randomPosesEnabled getter works safely in COMMON config
        assertTrue(CorpseConfig.isRandomPosesEnabled());
    }

    @Test
    void testModLogoAndManifest() throws Exception {
        ClassLoader cl = LastRemainsMod.class.getClassLoader();
        for (String name : new String[]{"logo.png", "pack.png"}) {
            boolean found512 = false;
            var urls = cl.getResources(name);
            while (urls.hasMoreElements()) {
                try (InputStream is = urls.nextElement().openStream()) {
                    BufferedImage img = ImageIO.read(is);
                    if (img != null && img.getWidth() == 512 && img.getHeight() == 512) {
                        found512 = true;
                        break;
                    }
                }
            }
            assertTrue(found512, "Missing mod's 512x512 " + name + " on classpath");
        }
        boolean foundLogo = false;
        var urls = cl.getResources("META-INF/neoforge.mods.toml");
        while (urls.hasMoreElements()) {
            try (InputStream is = urls.nextElement().openStream()) {
                String txt = new String(is.readAllBytes(), StandardCharsets.UTF_8);
                if (txt.contains("modId = \"lastremains\"") && txt.contains("logoFile = \"logo.png\"")) {
                    foundLogo = true;
                    break;
                }
            }
        }
        assertTrue(foundLogo, "META-INF/neoforge.mods.toml must declare logoFile = \"logo.png\"");
    }

    @Test
    void testFloatingSoulAssetsAndSafetyDefaults(MinecraftServer server) throws Exception {
        ClassLoader cl = LastRemainsMod.class.getClassLoader();
        Object[][] expected = {
                {"assets/lastremains/textures/entity/corpse_soul.png", 64, 64},
                {"assets/lastremains/textures/entity/soul_rune_circle.png", 64, 64},
                {"assets/lastremains/textures/entity/soul_ribbon.png", 32, 16}
        };
        for (Object[] spec : expected) {
            String path = (String) spec[0];
            int ew = (int) spec[1];
            int eh = (int) spec[2];
            boolean found = false;
            var urls = cl.getResources(path);
            while (urls.hasMoreElements()) {
                try (InputStream is = urls.nextElement().openStream()) {
                    BufferedImage img = ImageIO.read(is);
                    if (img != null && img.getWidth() == ew && img.getHeight() == eh) {
                        found = true;
                        break;
                    }
                }
            }
            assertTrue(found, "Missing " + ew + "x" + eh + " texture: " + path);
        }

        assertTrue(CorpseConfig.isFloatOnFluidsEnabled());
        assertFalse(CorpseConfig.isGraveConversionEnabled(), "Corpses stay with floating soul until manually buried by default");
        assertTrue(CorpseConfig.isAnimatedSoulEnabled());
        assertTrue(CorpseConfig.isSoulRuneCircleEnabled());
        assertTrue(CorpseConfig.isSoulMistBeamEnabled());
        assertTrue(CorpseConfig.isSoulAmbientSoundEnabled());

        // EphemeralTestServerProvider has no loaded overworld chunks, so test live entity if available
        // and always verify the safety override methods exist on PlayerCorpseEntity
        var cls = PlayerCorpseEntity.class;
        assertEquals(cls, cls.getDeclaredMethod("fireImmune").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("displayFireAnimation").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("lavaHurt").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("setRemainingFireTicks", int.class).getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("isPushedByFluid").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("ignoreExplosion", net.minecraft.world.level.Explosion.class).getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("canBeHitByProjectile").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("getBoundingBoxForCulling").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("isAttackable").getDeclaringClass());
        assertEquals(cls, cls.getDeclaredMethod("isPushable").getDeclaringClass());

        if (server.overworld() != null) {
            PlayerCorpseEntity corpse = ModRegistries.PLAYER_CORPSE.get().create(server.overworld());
            assertNotNull(corpse, "PlayerCorpseEntity must instantiate cleanly");
            assertTrue(corpse.fireImmune());
            assertFalse(corpse.displayFireAnimation());
            assertFalse(corpse.isPushedByFluid());
            assertTrue(corpse.ignoreExplosion(null));
            assertFalse(corpse.canBeHitByProjectile());
            assertFalse(corpse.isAttackable());
            assertFalse(corpse.isPushable());
            corpse.setRemainingFireTicks(100);
            assertEquals(0, corpse.getRemainingFireTicks());
            assertTrue(corpse.getBoundingBoxForCulling().maxY >= corpse.getBoundingBox().maxY + 4.7D);
        }
    }
}
