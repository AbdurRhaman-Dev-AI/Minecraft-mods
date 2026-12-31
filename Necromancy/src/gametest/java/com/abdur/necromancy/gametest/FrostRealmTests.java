package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.realm.FrostCastle;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.realm.VoidAnchorBlock;
import com.abdur.necromancy.registry.ModRealm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The way into Act I: the Seal Key, the Frost Portal, the realm, the castle, the throne and the Void Anchor. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class FrostRealmTests {

    private static int keys(ServerPlayer player) {
        return player.getInventory().countItem(ModRealm.DRAGONS_SEAL_KEY.get());
    }

    @GameTest(template = "empty", batch = "story")
    public static void dragonLeavesTheSealKey(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(BlockPos.ZERO).above(2));
        player.moveTo(at);
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.moveTo(at);
        var rule = level.getGameRules().getRule(ModRealm.STORY_EVENTS);
        rule.set(false, level.getServer());
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(dragon, level.damageSources().generic()));
        int without = keys(player);
        rule.set(true, level.getServer());
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(dragon, level.damageSources().generic()));
        int with = keys(player);
        level.getServer().getPlayerList().remove(player);
        helper.assertTrue(without == 0, "A key although story events are off");
        helper.assertTrue(with == 1, "Expected one key, found " + with);
        helper.succeed();
    }

    /** Builds a frame whose inside starts at {@code corner}, along x. */
    private static void frame(ServerLevel level, BlockPos corner) {
        for (int x = 0; x < 2; x++) {
            level.setBlockAndUpdate(corner.offset(x, -1, 0), Blocks.AMETHYST_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(x, 3, 0), Blocks.GLASS.defaultBlockState());
        }
        for (int y = 0; y < 3; y++) {
            level.setBlockAndUpdate(corner.offset(-1, y, 0), Blocks.PACKED_ICE.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(2, y, 0), Blocks.PACKED_ICE.defaultBlockState());
        }
    }

    private static int portals(ServerLevel level, BlockPos corner) {
        int found = 0;
        for (int x = 0; x < 2; x++)
            for (int y = 0; y < 3; y++)
                if (level.getBlockState(corner.offset(x, y, 0)).is(ModRealm.FROST_PORTAL.get()))
                    found++;
        return found;
    }

    @GameTest(template = "empty", batch = "story")
    public static void keyOpensThePortalAndBreakingTheFrameClosesIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos corner = helper.absolutePos(BlockPos.ZERO).above(8);
        frame(level, corner);
        ItemStack key = new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, key);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(corner.below()), Direction.UP, corner.below(), false);

        // A frame with one wrong block stays dark
        level.setBlockAndUpdate(corner.offset(-1, 1, 0), Blocks.STONE.defaultBlockState());
        key.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(portals(level, corner) == 0, "A broken frame opened");
        level.setBlockAndUpdate(corner.offset(-1, 1, 0), Blocks.PACKED_ICE.defaultBlockState());

        key.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(portals(level, corner) == 6, "Expected 6 portal blocks, found " + portals(level, corner));
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "The key was used up");

        // Going through remembers a spot in front of the portal, not inside it
        player.moveTo(Vec3.atBottomCenterOf(corner));
        ModRealm.FROST_PORTAL.get().getPortalDestination(level, player, corner);
        net.minecraft.nbt.CompoundTag from = player.getPersistentData().getCompound("necromancy_return_frost");
        if (level.getServer().getLevel(ModRealm.FROST_REALM) != null)
            helper.assertTrue(Math.abs(from.getDouble("z") - (corner.getZ() + .5)) > 1, "The way back ends inside the portal");

        level.setBlockAndUpdate(corner.offset(2, 0, 0), Blocks.AIR.defaultBlockState());
        helper.assertTrue(portals(level, corner) == 0, "The portal stayed open in a broken frame: " + portals(level, corner));
        level.getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "story")
    public static void demonPortalOpensWithSnowAndStoresReturnDim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos corner = helper.absolutePos(BlockPos.ZERO).above(8);
        for (int x = 0; x < 2; x++) {
            level.setBlockAndUpdate(corner.offset(x, -1, 0), Blocks.MAGMA_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(x, 3, 0), Blocks.SHROOMLIGHT.defaultBlockState());
        }
        for (int y = 0; y < 3; y++) {
            level.setBlockAndUpdate(corner.offset(-1, y, 0), Blocks.RED_NETHER_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(2, y, 0), Blocks.RED_NETHER_BRICKS.defaultBlockState());
        }
        // Snow layers inside the frame should not block lighting the portal
        level.setBlockAndUpdate(corner, Blocks.SNOW.defaultBlockState());
        level.setBlockAndUpdate(corner.offset(1, 0, 0), Blocks.SNOW.defaultBlockState());

        ItemStack key = new ItemStack(com.abdur.necromancy.registry.ModRealm.DRAGONS_SEAL_KEY.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, key);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(corner.below()), Direction.UP, corner.below(), false);

        // Fails without the Eternal Frost Crown
        key.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        int closedCount = 0;
        for (int x = 0; x < 2; x++)
            for (int y = 0; y < 3; y++)
                if (level.getBlockState(corner.offset(x, y, 0)).is(com.abdur.necromancy.registry.ModDemon.DEMON_PORTAL.get()))
                    closedCount++;
        helper.assertTrue(closedCount == 0, "Demon portal opened without Eternal Frost Crown");

        // Opens cleanly with Eternal Frost Crown even with snow layers inside
        player.getInventory().add(new ItemStack(com.abdur.necromancy.registry.ModBosses.ETERNAL_FROST_CROWN.get()));
        key.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        int openCount = 0;
        for (int x = 0; x < 2; x++)
            for (int y = 0; y < 3; y++)
                if (level.getBlockState(corner.offset(x, y, 0)).is(com.abdur.necromancy.registry.ModDemon.DEMON_PORTAL.get()))
                    openCount++;
        helper.assertTrue(openCount == 6, "Expected 6 demon portal blocks, found " + openCount);

        // Entering stores origin dimension in return NBT when target dimension exists
        player.moveTo(Vec3.atBottomCenterOf(corner));
        com.abdur.necromancy.registry.ModDemon.DEMON_PORTAL.get().getPortalDestination(level, player, corner);
        if (level.getServer().getLevel(com.abdur.necromancy.registry.ModDemon.DEMON_REALM) != null) {
            net.minecraft.nbt.CompoundTag from = player.getPersistentData().getCompound("necromancy_return_demon");
            helper.assertTrue(from.contains("dim") && from.getString("dim").equals(level.dimension().location().toString()),
                    "Return NBT did not store origin dimension");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "castle", timeoutTicks = 6000)
    public static void castleThroneAndAnchor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        // The test server has no custom dimensions, so the castle is built in its normal world here; travel to the
        // realm itself is checked on a dedicated server
        ServerLevel realm = level;
        Vec3 arrival = RealmSites.ensure(realm, Act.FROST);
        BlockPos middle = RealmSites.arena(realm, Act.FROST), village = RealmSites.village(realm, Act.FROST);
        int floor = middle.getY();
        BlockPos throne = RealmSites.throne(realm, Act.FROST), anchor = middle.below();
        double away = Math.hypot(middle.getX() - arrival.x, middle.getZ() - arrival.z);
        helper.assertTrue(away > 600, "The castle is only " + (int) away + " blocks from where travellers arrive");
        helper.assertTrue(realm.getBlockState(throne).is(ModRealm.FROST_THRONE.get()), "No throne");
        helper.assertTrue(realm.getBlockState(anchor).is(ModRealm.VOID_ANCHOR.get()), "No Void Anchor");
        helper.assertTrue(realm.getBlockState(middle.offset(0, 1, FrostCastle.ARRIVAL + 3)).is(ModRealm.FROST_PORTAL.get()), "No portal home at the castle");
        BlockPos landing = BlockPos.containing(arrival);
        helper.assertTrue(realm.getBlockState(landing.offset(0, 0, 4)).is(ModRealm.FROST_PORTAL.get()), "No portal home at the landing");
        helper.assertTrue(!realm.getBlockState(landing.below()).isAir() && realm.getBlockState(landing).isAir(), "Nowhere to stand on arrival");
        for (int z = FrostCastle.ARRIVAL - 3; z >= -12; z--)
            helper.assertTrue(!realm.getBlockState(middle.offset(0, 0, z)).isAir() && realm.getBlockState(middle.offset(0, 1, z)).isAir(),
                    "The way to the throne is broken at z=" + z);
        helper.assertTrue(RealmSites.ensure(realm, Act.FROST).equals(arrival), "The landing moved");
        helper.assertTrue(village != null && Math.hypot(village.getX(), village.getZ()) > 150, "No village along the way");
        int beds = 0;
        for (BlockPos pos : BlockPos.betweenClosed(village.offset(-26, -1, -26), village.offset(26, 3, 26)))
            if (realm.getBlockState(pos).is(net.minecraft.tags.BlockTags.BEDS))
                beds++;
        helper.assertTrue(beds == 6, "Expected three beds in the village, found " + beds / 2);
        realm.setBlockAndUpdate(anchor, ModRealm.VOID_ANCHOR.get().defaultBlockState());
        List<int[]> forced = new ArrayList<>();
        for (int x = (middle.getX() >> 4) - 3; x <= (middle.getX() >> 4) + 3; x++)
            for (int z = (middle.getZ() >> 4) - 3; z <= (middle.getZ() >> 4) + 3; z++)
                if (realm.setChunkForced(x, z, true))
                    forced.add(new int[] {x, z});
        FrostQueen[] queen = {null};
        int[] age = {0};
        helper.onEachTick(() -> {
            if (queen[0] == null) {
                if (!realm.isPositionEntityTicking(throne.south(9)))
                    return;
                helper.assertTrue(ThroneBlock.wake(realm, throne, Act.FROST) == null, "The throne did not answer");
                List<FrostQueen> found = realm.getEntitiesOfClass(FrostQueen.class, new AABB(throne).inflate(40));
                helper.assertTrue(found.size() == 1, "Expected one queen, found " + found.size());
                queen[0] = found.getFirst();
                queen[0].setAutonomous(false);
                helper.assertTrue(queen[0].phase() == 1 && Math.abs(queen[0].getY() - (floor + 1)) < 1.5, "She stands at " + queen[0].position());
                helper.assertTrue(ThroneBlock.wake(realm, throne, Act.FROST) != null, "The throne woke a second queen");
                return;
            }
            age[0]++;
            if (age[0] == 90) {
                queen[0].appear(3);
                helper.assertTrue(realm.getBlockState(anchor).getValue(VoidAnchorBlock.ACTIVE), "The anchor did not wake");
            }
            if (age[0] == 200) {
                queen[0].kill();
                helper.assertTrue(!realm.getBlockState(anchor).getValue(VoidAnchorBlock.ACTIVE), "The anchor stayed awake");
            }
            if (age[0] == 320) {
                helper.assertTrue(queen[0].isRemoved(), "She never left");
                realm.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(throne).inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
                forced.forEach(c -> realm.setChunkForced(c[0], c[1], false));
                helper.succeed();
            }
        });
    }
}
