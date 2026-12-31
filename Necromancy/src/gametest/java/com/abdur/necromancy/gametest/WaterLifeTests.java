package com.abdur.necromancy.gametest;

import com.abdur.necromancy.water.AbyssalFish;
import com.abdur.necromancy.water.AbyssalLanternfish;
import com.abdur.necromancy.water.WaterLife;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The abyssal fish and lanternfish: their powers, their packs and their spawning. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class WaterLifeTests {
    @GameTest(template = "empty", batch = "water_bite")
    public static void theFrostBiteSlowsAndTheShockwaveHurts(GameTestHelper helper) {
        AbyssalFish fish = helper.spawnWithNoFreeWill(WaterLife.ABYSSAL_FISH.get(), new BlockPos(2, 2, 2));
        AbyssalFish mate = helper.spawnWithNoFreeWill(WaterLife.ABYSSAL_FISH.get(), new BlockPos(2, 2, 3));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 2));
        helper.assertTrue(fish.bite(pig), "The bite did not land");
        helper.assertTrue(pig.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "No frost on the bite");
        pig.invulnerableTime = 0;
        float before = pig.getHealth(), own = mate.getHealth();
        fish.shockwave();
        helper.assertTrue(pig.getHealth() < before, "The shockwave did nothing");
        helper.assertTrue(mate.getHealth() == own, "The shockwave hurt its own group");
        fish.discard();
        mate.discard();
        pig.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "water_pack")
    public static void anAttackOnOneBringsTheGroup(GameTestHelper helper) {
        AbyssalFish first = helper.spawnWithNoFreeWill(WaterLife.ABYSSAL_FISH.get(), new BlockPos(2, 2, 2));
        AbyssalFish second = helper.spawnWithNoFreeWill(WaterLife.ABYSSAL_FISH.get(), new BlockPos(4, 2, 2));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 2, 4));
        first.hurt(first.damageSources().mobAttack(pig), 1);
        helper.assertTrue(first.getTarget() == pig && second.getTarget() == pig, "The group did not turn on the attacker");
        first.discard();
        second.discard();
        pig.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "water_lantern")
    public static void theLanternfishBurstsAndCallsTheOthers(GameTestHelper helper) {
        AbyssalLanternfish caller = helper.spawnWithNoFreeWill(WaterLife.LANTERNFISH.get(), new BlockPos(2, 2, 2));
        AbyssalLanternfish other = helper.spawnWithNoFreeWill(WaterLife.LANTERNFISH.get(), new BlockPos(2, 2, 7));
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(5, 2, 2));
        caller.call(pig);
        helper.assertTrue(other.getTarget() == pig, "Nobody answered the call");
        float before = pig.getHealth();
        caller.phantomBurst();
        helper.assertTrue(pig.getHealth() < before, "The burst did nothing");
        caller.discard();
        other.discard();
        pig.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "water_spawn")
    public static void aNaturalSpawnBringsAGroup(GameTestHelper helper) {
        BlockPos.betweenClosed(0, 2, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
        var first = WaterLife.ABYSSAL_FISH.get().spawn(helper.getLevel(), helper.absolutePos(new BlockPos(4, 3, 4)), MobSpawnType.NATURAL);
        helper.assertTrue(first != null, "Nothing spawned");
        var group = first.group(12);
        BlockPos.betweenClosed(0, 2, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
        group.forEach(fish -> fish.discard());
        helper.assertTrue(group.size() >= 4 && group.size() <= 8, "Group of " + group.size());
        helper.succeed();
    }
}
