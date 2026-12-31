package com.abdur.necromancy.gametest;

import com.abdur.necromancy.mobs.Abilities;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.RealmZone;
import com.abdur.necromancy.registry.ModFrost;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The creatures' special moves, taming, and the music zones. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class FrostLifeTests {
    @GameTest(template = "empty", batch = "life")
    public static void everyFrostCreatureHasMovesThatLand(GameTestHelper helper) {
        for (var type : ModFrost.CREATURES) {
            RealmCreature creature = helper.spawn(type.get(), new BlockPos(2, 2, 2));
            RealmCreature dummy = helper.spawn(ModFrost.FROST_GOLEM.get(), new BlockPos(4, 2, 2));
            var moves = Abilities.of(creature.kind().id());
            helper.assertTrue(moves.size() >= 2, creature.kind().id() + " has no moves");
            creature.setTarget(dummy);
            moves.forEach(move -> move.land(creature, dummy));
            creature.discard();
            dummy.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "life")
    public static void aDeerCanBeTamedToldToStayAndRemembersIt(GameTestHelper helper) {
        RealmCreature deer = helper.spawn(ModFrost.ICE_DEER.get(), new BlockPos(2, 2, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SWEET_BERRIES, 64));
        for (int i = 0; i < 64 && deer.owner() == null; i++)
            deer.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getUUID().equals(deer.owner()), "Berries did not win the deer over");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        deer.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(deer.sitting(), "It did not stay");
        helper.assertFalse(deer.hurt(deer.damageSources().playerAttack(player), 5), "Its owner could hurt it");
        CompoundTag saved = new CompoundTag();
        deer.addAdditionalSaveData(saved);
        helper.assertTrue(saved.getUUID("Owner").equals(player.getUUID()) && saved.getBoolean("Sitting"), "Not saved");
        deer.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "crowd", timeoutTicks = 400)
    public static void aCrowdOfCreaturesIsThinnedOut(GameTestHelper helper) {
        var herd = new java.util.ArrayList<RealmCreature>();
        for (int i = 0; i < 20; i++)
            {
            // The test helper marks what it spawns as kept for good, which wild animals are not
            var deer = ModFrost.ICE_DEER.get().create(helper.getLevel());
            var at = helper.absolutePos(new BlockPos(2, 2, 2));
            deer.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
            helper.getLevel().addFreshEntity(deer);
            herd.add(deer);
        }
        helper.succeedWhen(() -> {
            long left = herd.stream().filter(RealmCreature::isAlive).count();
            var one = herd.stream().filter(RealmCreature::isAlive).findFirst().orElse(null);
            helper.assertTrue(left <= 4, left + " deer are still here" + (one == null ? "" : " age " + one.tickCount + " kept " + one.isPersistenceRequired()
                    + " target " + one.getTarget() + " player " + helper.getLevel().getNearestPlayer(one, 16) + " at " + one.blockPosition()));
        });
    }

    @GameTest(template = "empty", batch = "life")
    public static void theMusicZoneFollowsThePlace(GameTestHelper helper) {
        BlockPos arena = new BlockPos(640, 80, 0), village = new BlockPos(230, 70, 0), crypt = new BlockPos(0, 40, 330);
        helper.assertTrue(RealmZone.of(new BlockPos(0, 70, 0), arena, village, crypt) == RealmZone.WILDS, "wilds");
        helper.assertTrue(RealmZone.of(village.east(10), arena, village, crypt) == RealmZone.VILLAGE, "village");
        helper.assertTrue(RealmZone.of(arena.west(100), arena, village, crypt) == RealmZone.CASTLE, "castle");
        helper.assertTrue(RealmZone.of(crypt.above(), arena, village, crypt) == RealmZone.DEPTHS, "crypt");
        helper.assertTrue(RealmZone.of(crypt.above(30), arena, village, crypt) == RealmZone.WILDS, "above the crypt");
        helper.succeed();
    }
}
