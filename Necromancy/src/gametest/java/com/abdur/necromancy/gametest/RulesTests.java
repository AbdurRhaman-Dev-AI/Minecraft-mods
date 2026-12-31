package com.abdur.necromancy.gametest;

import com.abdur.necromancy.rules.SafeSpot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Beds and death away from home. The Nether and the End stand in for every dimension where a night cannot be slept. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class RulesTests {
    @GameTest(template = "empty", batch = "rules")
    public static void aNetherBedSetsTheSpawnAndCatchesTheDead(GameTestHelper helper) {
        bedThenDeath(helper, Level.NETHER, new BlockPos(2000, 70, 2000));
    }

    @GameTest(template = "empty", batch = "rules")
    public static void anEndBedSetsTheSpawnAndCatchesTheDead(GameTestHelper helper) {
        bedThenDeath(helper, Level.END, new BlockPos(2000, 70, 2000));
    }

    @GameTest(template = "empty", batch = "rules")
    public static void deathWithoutABedStaysNearTheWayIn(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos room = new BlockPos(2300, 70, 2300);
        room(nether, room);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(nether, room.getX() + .5, room.getY(), room.getZ() + .5, 0, 0);
        player.teleportTo(room.getX() + 60.5, room.getY(), room.getZ() + .5);
        ServerPlayer back = die(player);
        helper.assertTrue(back.level().dimension() == Level.NETHER, "Sent out of the Nether");
        helper.assertTrue(back.blockPosition().closerThan(room, 6), "Not near the way in: " + back.blockPosition());
        helper.assertTrue(SafeSpot.safe(nether, back.blockPosition()), "Put somewhere unsafe");
        leave(back);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rules")
    public static void aChargedAnchorStillRules(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos room = new BlockPos(2600, 70, 2600);
        room(nether, room);
        nether.setBlock(room, Blocks.RESPAWN_ANCHOR.defaultBlockState().setValue(RespawnAnchorBlock.CHARGE, 2), 3);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setRespawnPosition(Level.NETHER, room, 0, false, false);
        ServerPlayer back = die(player);
        helper.assertTrue(back.level().dimension() == Level.NETHER, "The anchor was ignored");
        helper.assertTrue(nether.getBlockState(room).getValue(RespawnAnchorBlock.CHARGE) == 1, "No charge was spent");
        leave(back);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "rules")
    public static void safeSpotsAvoidLavaAndWalls(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos room = new BlockPos(2900, 70, 2900);
        room(nether, room);
        helper.assertTrue(SafeSpot.safe(nether, room), "A bare floor was refused");
        helper.assertFalse(SafeSpot.safe(nether, room.below()), "Inside the floor");
        helper.assertFalse(SafeSpot.safe(nether, room.above()), "In mid air");
        nether.setBlock(room.east(), Blocks.LAVA.defaultBlockState(), 18);
        helper.assertFalse(SafeSpot.safe(nether, room), "Beside lava");
        BlockPos spot = SafeSpot.find(nether, room, room, nether.getMinBuildHeight() + 1);
        helper.assertTrue(SafeSpot.safe(nether, spot), "Found an unsafe spot");
        helper.succeed();
    }

    private static void bedThenDeath(GameTestHelper helper, net.minecraft.resources.ResourceKey<Level> dimension, BlockPos room) {
        ServerLevel level = helper.getLevel().getServer().getLevel(dimension);
        room(level, room);
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
        BlockPos head = room.north();
        level.setBlock(room, bed.setValue(BedBlock.PART, BedPart.FOOT), 18);
        level.setBlock(head, bed.setValue(BedBlock.PART, BedPart.HEAD), 18);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.teleportTo(level, room.getX() + 1.5, room.getY(), room.getZ() + .5, 0, 0);
        player.gameMode.useItemOn(player, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(room), Direction.UP, room, false));
        helper.assertTrue(level.getBlockState(head).getBlock() instanceof BedBlock, "The bed blew up");
        helper.assertTrue(head.equals(player.getRespawnPosition()) && player.getRespawnDimension() == dimension,
                "Spawn point not set");
        player.teleportTo(room.getX() + 40.5, room.getY(), room.getZ() + .5);
        ServerPlayer back = die(player);
        helper.assertTrue(back.level().dimension() == dimension, "Sent out of the dimension");
        helper.assertTrue(back.blockPosition().closerThan(head, 4), "Not at the bed: " + back.blockPosition());
        helper.assertTrue(head.equals(back.getRespawnPosition()), "The bed was forgotten");
        leave(back);
        helper.succeed();
    }

    /** An obsidian floor with clear air above, its middle one block above the floor. */
    private static void room(ServerLevel level, BlockPos middle) {
        for (BlockPos pos : BlockPos.betweenClosed(middle.offset(-4, -1, -4), middle.offset(4, 4, 4)))
            level.setBlock(pos, (pos.getY() < middle.getY() ? Blocks.OBSIDIAN : Blocks.AIR).defaultBlockState(), 18);
    }

    private static ServerPlayer die(ServerPlayer player) {
        return player.server.getPlayerList().respawn(player, false, Entity.RemovalReason.KILLED);
    }

    private static void leave(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }
}
