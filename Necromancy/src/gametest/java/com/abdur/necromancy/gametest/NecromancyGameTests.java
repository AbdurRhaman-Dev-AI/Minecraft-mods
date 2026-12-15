package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.entity.HellWolfEntity;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * In-world runtime GameTests verifying Hell Wolf combat, immunities, Nether spawn placement,
 * Black Bone taming/healing/breeding, Wither Skeleton drops, and Scythe Wither IV infliction.
 */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class NecromancyGameTests {

    @GameTest(template = "empty")
    public static void hellWolfCombatImmunitiesTamingHealingBreeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos groundPos = helper.absolutePos(new BlockPos(1, 0, 1));
        BlockPos spawnPos = groundPos.above();
        Player player = helper.makeMockServerPlayerInLevel();

        var server = level.getServer();
        Difficulty prevDifficulty = server.getWorldData().getDifficulty();
        if (prevDifficulty == Difficulty.PEACEFUL) {
            server.setDifficulty(Difficulty.NORMAL, true);
        }

        level.setBlockAndUpdate(groundPos, Blocks.NETHERRACK.defaultBlockState());
        level.setBlockAndUpdate(spawnPos, Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(spawnPos.above(), Blocks.AIR.defaultBlockState());

        HellWolfEntity wolf = ModEntities.HELL_WOLF.get().create(level);
        HellWolfEntity mate = ModEntities.HELL_WOLF.get().create(level);
        Pig victim = EntityType.PIG.create(level);
        AgeableMob offspring = null;
        helper.assertTrue(wolf != null && mate != null && victim != null, "Failed to instantiate test entities");

        try {
            wolf.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(wolf);

            // Base stats & Nether spawn checks
            helper.assertTrue(Math.abs(wolf.getMaxHealth() - 250.0F) < 0.01F, "Hell Wolf maxHealth must be 250 (125 hearts)");
            helper.assertTrue(Math.abs(wolf.getHealth() - 250.0F) < 0.01F, "Hell Wolf starting health must be 250");
            helper.assertTrue(Math.abs(wolf.getAttributeValue(Attributes.ATTACK_DAMAGE) - 4.0D) < 0.01D,
                    "Hell Wolf attack damage must be 4.0");
            helper.assertTrue(wolf.fireImmune(), "Hell Wolf must be fireImmune");
            helper.assertTrue(wolf.getWalkTargetValue(spawnPos, level) >= 0.0F,
                    "getWalkTargetValue on Netherrack must be non-negative");
            helper.assertTrue(wolf.checkSpawnRules(level, MobSpawnType.NATURAL),
                    "Mob.checkSpawnRules on Netherrack must succeed");
            helper.assertTrue(SpawnPlacements.checkSpawnRules(ModEntities.HELL_WOLF.get(), level, MobSpawnType.NATURAL, spawnPos, level.random),
                    "SpawnPlacements.checkSpawnRules on Netherrack must succeed");
            helper.assertTrue(wolf.removeWhenFarAway(200.0D), "Untamed Hell Wolf must be allowed to despawn far away");

            // Fire & Lava immunity
            helper.assertFalse(wolf.hurt(level.damageSources().inFire(), 5.0F), "Hell Wolf must ignore fire damage");
            helper.assertFalse(wolf.hurt(level.damageSources().lava(), 8.0F), "Hell Wolf must ignore lava damage");
            helper.assertTrue(Math.abs(wolf.getHealth() - 250.0F) < 0.01F, "Hell Wolf health must stay 250 after fire/lava");

            // Wither immunity
            helper.assertFalse(wolf.addEffect(new MobEffectInstance(MobEffects.WITHER, 200, 3)),
                    "Hell Wolf must reject Wither effect");
            helper.assertFalse(wolf.hasEffect(MobEffects.WITHER), "Hell Wolf must not hold Wither effect");

            // Normal wolf damage (4.0) + 3s fire bite
            victim.moveTo(spawnPos.getX() + 1.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(victim);
            float initialPigHp = victim.getHealth();
            helper.assertTrue(wolf.doHurtTarget(victim), "Hell Wolf doHurtTarget must succeed");
            helper.assertTrue(Math.abs(victim.getHealth() - (initialPigHp - 4.0F)) < 0.01F,
                    "Hell Wolf must deal 4.0 attack damage");
            helper.assertTrue(victim.getRemainingFireTicks() > 0, "Hell Wolf bite must ignite non-fireproof targets");

            // Taming with Black Bone
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BLACK_BONE.get(), 64));
            for (int i = 0; i < 40 && !wolf.isTame(); i++) {
                wolf.mobInteract(player, InteractionHand.MAIN_HAND);
            }
            helper.assertTrue(wolf.isTame(), "Hell Wolf should tame with Black Bones within 40 tries");
            helper.assertTrue(wolf.isOwnedBy(player), "Tamed Hell Wolf must belong to player");
            helper.assertTrue(wolf.isOrderedToSit(), "Newly tamed Hell Wolf must sit");
            helper.assertTrue(Math.abs(wolf.getMaxHealth() - 250.0F) < 0.01F, "Tamed Hell Wolf must retain 250 max HP");
            helper.assertTrue(Math.abs(wolf.getHealth() - 250.0F) < 0.01F, "Newly tamed Hell Wolf must be full HP");
            helper.assertFalse(wolf.removeWhenFarAway(200.0D), "Tamed Hell Wolf must never despawn");

            // Healing with Black Bone & Meat
            wolf.setHealth(200.0F);
            helper.assertTrue(wolf.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                    "Healing with Black Bone must succeed");
            helper.assertTrue(Math.abs(wolf.getHealth() - 220.0F) < 0.01F, "Black Bone must heal +20 HP");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COOKED_BEEF, 8));
            helper.assertTrue(wolf.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                    "Healing with Cooked Beef must succeed");
            helper.assertTrue(Math.abs(wolf.getHealth() - 240.0F) < 0.01F, "Cooked Beef must heal +20 HP");

            // Sit / Follow toggle when full health with empty hand
            wolf.setHealth(250.0F);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            helper.assertTrue(wolf.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                    "Stand toggle must succeed");
            helper.assertFalse(wolf.isOrderedToSit(), "Tamed Hell Wolf must stand on right-click");
            helper.assertTrue(wolf.mobInteract(player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS,
                    "Sit toggle must succeed");
            helper.assertTrue(wolf.isOrderedToSit(), "Tamed Hell Wolf must sit on second right-click");

            // Breeding offspring inheritance
            mate.moveTo(spawnPos.getX() + 2.0D, spawnPos.getY(), spawnPos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(mate);
            offspring = wolf.getBreedOffspring(level, mate);
            helper.assertTrue(offspring instanceof HellWolfEntity, "Offspring must be HellWolfEntity");
            HellWolfEntity pup = (HellWolfEntity) offspring;
            helper.assertTrue(pup.isTame(), "Offspring must be tamed");
            helper.assertTrue(player.getUUID().equals(pup.getOwnerUUID()), "Offspring must inherit owner UUID");
            helper.assertTrue(Math.abs(pup.getMaxHealth() - 250.0F) < 0.01F, "Offspring must have 250 max HP");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (wolf != null) wolf.discard();
            if (mate != null) mate.discard();
            if (victim != null) victim.discard();
            if (offspring != null) offspring.discard();
            server.setDifficulty(prevDifficulty, true);
        }

        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void witherSkeletonBlackBoneDropsAndScytheWitherIV(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        Player player = helper.makeMockServerPlayerInLevel();

        WitherSkeleton skeleton = EntityType.WITHER_SKELETON.create(level);
        Pig target = EntityType.PIG.create(level);
        helper.assertTrue(skeleton != null && target != null, "Failed to instantiate WitherSkeleton or Pig");

        try {
            skeleton.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(skeleton);

            // Base drop rate test (35% over 100 rolls)
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            int baseDrops = 0;
            for (int i = 0; i < 100; i++) {
                List<ItemEntity> drops = new ArrayList<>();
                NeoForge.EVENT_BUS.post(new LivingDropsEvent(skeleton, level.damageSources().playerAttack(player), drops, true));
                baseDrops += drops.stream()
                        .filter(e -> e.getItem().is(ModItems.BLACK_BONE.get()))
                        .mapToInt(e -> e.getItem().getCount())
                        .sum();
            }
            helper.assertTrue(baseDrops > 10 && baseDrops < 75,
                    "Expected ~35 Black Bones across 100 Wither Skeleton drops, got " + baseDrops);

            // Looting III drop rate test (65% + bonus count)
            ItemStack lootingSword = new ItemStack(Items.NETHERITE_SWORD);
            var enchRegistry = level.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
            lootingSword.enchant(enchRegistry.getHolderOrThrow(Enchantments.LOOTING), 3);
            player.setItemInHand(InteractionHand.MAIN_HAND, lootingSword);
            int lootingDrops = 0;
            for (int i = 0; i < 60; i++) {
                List<ItemEntity> drops = new ArrayList<>();
                NeoForge.EVENT_BUS.post(new LivingDropsEvent(skeleton, level.damageSources().playerAttack(player), drops, true));
                lootingDrops += drops.stream()
                        .filter(e -> e.getItem().is(ModItems.BLACK_BONE.get()))
                        .mapToInt(e -> e.getItem().getCount())
                        .sum();
            }
            helper.assertTrue(lootingDrops > 15,
                    "Expected > 15 Black Bones across 60 Looting III Wither Skeleton drops, got " + lootingDrops);

            // Scythe hit -> Wither IV (amplifier=3) for 200 ticks
            target.moveTo(pos.getX() + 1.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
            level.addFreshEntity(target);
            ItemStack scytheStack = new ItemStack(ModItems.NECROMANCY_SCYTHE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, scytheStack);
            helper.assertTrue(ModItems.NECROMANCY_SCYTHE.get().hurtEnemy(scytheStack, target, player),
                    "Scythe hurtEnemy must return true");
            MobEffectInstance wither = target.getEffect(MobEffects.WITHER);
            helper.assertTrue(wither != null, "Scythe hit must inflict Wither");
            helper.assertTrue(wither.getAmplifier() == 3, "Scythe must inflict Wither IV (amplifier 3)");
            helper.assertTrue(wither.getDuration() == 200, "Scythe Wither IV duration must be 200 ticks (10s)");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (skeleton != null) skeleton.discard();
            if (target != null) target.discard();
        }

        helper.succeed();
    }
}
