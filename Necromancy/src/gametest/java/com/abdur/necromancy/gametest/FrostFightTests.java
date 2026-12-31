package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossMinion;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.registry.ModBosses;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Whole Frost Queen fights: the three levels, the echoes, loot, clean-up, temporary blocks and her own choices. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class FrostFightTests {

    private static TestFunction test(String name, int ticks, Function<BossArena, IntConsumer> setup) {
        return BossArena.test("frost_" + name, ticks, setup);
    }

    private static void finish(BossArena arena) {
        arena.close();
        arena.helper.succeed();
    }

    @GameTestGenerator
    public static Collection<TestFunction> fights() {
        List<TestFunction> tests = new ArrayList<>();
        tests.add(test("three_levels_echoes_and_one_crown", 1800, FrostFightTests::levels));
        for (int level = 1; level <= 3; level++) {
            int at = level;
            tests.add(test("level_" + level + "_fights_by_itself", 1300, arena -> fight(arena, at)));
        }
        tests.add(test("arrows_hurt_her", 300, FrostFightTests::arrows));
        tests.add(test("mirrors_are_limited_and_cleaned_up", 500, FrostFightTests::mirrors));
        tests.add(test("ice_spares_player_blocks_and_expires", 900, FrostFightTests::blocks));
        tests.add(test("ice_respects_mob_griefing", 300, FrostFightTests::griefing));
        tests.add(test("throne_queen_leaves_an_empty_arena", BossEntity.ABANDON_AFTER + 200, FrostFightTests::abandoned));
        return tests;
    }

    private static FrostQueen queen(BossArena arena, double x, double z) {
        return arena.boss(ModBosses.FROST_QUEEN.get(), x, z);
    }

    private static List<FrostQueen> queens(BossArena arena, boolean echo) {
        return arena.entities(FrostQueen.class).stream().filter(q -> q.isAlive() && q.isEcho() == echo).toList();
    }

    private static void strike(FrostQueen queen, Husk attacker, float amount) {
        queen.invulnerableTime = 0;
        queen.hurt(queen.damageSources().mobAttack(attacker), amount);
    }

    private static IntConsumer levels(BossArena arena) {
        FrostQueen first = queen(arena, 0, 0);
        Husk attacker = arena.victim(0, 14);
        int[] stage = {0}, since = {0};
        FrostQueen[] current = {first};
        boolean[] protectedSeen = {false};
        return age -> {
            if (age < 5)
                return;
            if (age == 5) {
                arena.check(first.phase() == 1 && first.barName().getString().contains("1200 / 1200"), "Level 1 bar says " + first.barName().getString());
                strike(first, attacker, 100000);
                float lost = first.getMaxHealth() - first.getHealth();
                arena.check(Math.abs(lost - first.getMaxHealth() * BossTuning.MAX_HIT_FRACTION) < .1f, "A huge hit took " + lost);
                return;
            }
            FrostQueen queen = current[0];
            if (stage[0] < 2) {
                // Level 1 and 2: bring her down, then the next one has to stand up, protected for a moment
                if (queen.isAlive()) {
                    if (queen.isTransforming()) {
                        float before = queen.getHealth();
                        strike(queen, attacker, 50);
                        arena.check(queen.getHealth() == before, "Hurt while appearing");
                        protectedSeen[0] = true;
                    } else
                        strike(queen, attacker, 100000);
                    return;
                }
                if (!queen.isRemoved())
                    return;
                arena.check(!arena.entities(ExperienceOrb.class).isEmpty(), "No experience for level " + (stage[0] + 1));
                List<ItemEntity> spoils = arena.entities(ItemEntity.class);
                arena.check(!spoils.isEmpty() && spoils.stream().noneMatch(e -> e.getItem().is(ModBosses.ETERNAL_FROST_CROWN.get())),
                        "Level " + (stage[0] + 1) + " should leave loot but no crown");
                // Clear it away so that the echoes can be seen to leave nothing
                spoils.forEach(ItemEntity::discard);
                arena.entities(ExperienceOrb.class).forEach(ExperienceOrb::discard);
                List<FrostQueen> next = queens(arena, false);
                arena.check(next.size() == 1 && next.getFirst().phase() == stage[0] + 2, "After level " + (stage[0] + 1) + " came " + next.size() + " queens");
                current[0] = next.getFirst();
                arena.check(current[0].isTransforming(), "The next level did not make an entrance");
                stage[0]++;
                return;
            }
            if (stage[0] == 2) {
                arena.check(queen.effectiveHealth() > 1099, "Level 3 shows " + queen.effectiveHealth());
                if (queen.echoes().size() < 2) {
                    arena.check(++since[0] < 600, "The echoes never came: " + queen.echoes().size());
                    return;
                }
                List<BossEntity> echoes = queen.echoes();
                arena.check(echoes.stream().map(BossEntity::phase).sorted().toList().equals(List.of(1, 2)), "Echoes of the wrong levels");
                for (BossEntity echo : echoes) {
                    float full = BossTuning.LEVEL_HEALTH[echo.phase() - 1] * BossTuning.ECHO_HEALTH;
                    arena.check(Math.abs(echo.effectiveHealth() - full) < 1 && !echo.shouldBeSaved() && echo.damageScale() < 1, "Echo is wrong: " + echo.effectiveHealth());
                }
                stage[0] = 3;
                since[0] = 0;
                return;
            }
            if (stage[0] == 3) {
                // Cut one echo down: it must not start a next level, drops nothing and comes back
                List<FrostQueen> echoes = queens(arena, true);
                FrostQueen one = echoes.stream().filter(q -> q.phase() == 1).findFirst().orElse(null);
                if (one != null) {
                    if (!one.isTransforming())
                        strike(one, attacker, 100000);
                    return;
                }
                arena.check(queens(arena, false).size() == 1, "An echo started a new level");
                arena.check(arena.entities(ItemEntity.class).isEmpty() && arena.entities(ExperienceOrb.class).isEmpty(), "An echo gave loot");
                stage[0] = 4;
                return;
            }
            if (stage[0] == 4) {
                if (queens(arena, true).size() < 2) {
                    arena.check(++since[0] < BossTuning.ECHO_RETURN + 80, "The fallen echo did not return");
                    return;
                }
                arena.check(since[0] > 40, "The echo returned at once");
                stage[0] = 5;
                return;
            }
            if (queen.isAlive()) {
                if (!queen.isTransforming())
                    strike(queen, attacker, 100000);
                return;
            }
            arena.check(queens(arena, true).isEmpty(), "Echoes outlived the last level");
            if (!queen.isRemoved())
                return;
            List<ItemEntity> items = arena.entities(ItemEntity.class);
            arena.check(items.stream().filter(e -> e.getItem().is(ModBosses.ETERNAL_FROST_CROWN.get())).count() == 1, "Expected one crown, found " + items.size() + " items");
            arena.check(!arena.entities(ExperienceOrb.class).isEmpty(), "No experience");
            arena.check(queens(arena, false).isEmpty() && arena.entities(BossMinion.class).isEmpty() && arena.tempBlocks().isEmpty(), "Something is left after the fight");
            arena.check(protectedSeen[0], "No protected entrance");
            finish(arena);
        };
    }

    /** Left alone with a target, each level picks different abilities that fit it and hurts. */
    private static IntConsumer fight(BossArena arena, int level) {
        FrostQueen boss = queen(arena, 0, -6);
        boss.setPhaseForTest(level);
        boss.setAutonomous(true);
        Husk victim = arena.victim(0, 6);
        boss.setTarget(victim);
        Set<String> used = new HashSet<>();
        int[] hurt = {0};
        return age -> {
            if (victim.getHealth() < victim.getMaxHealth())
                hurt[0]++;
            victim.setHealth(victim.getMaxHealth());
            victim.removeAllEffects();
            boss.setTarget(victim);
            if (boss.currentCast() != null) {
                String id = boss.currentCast().t.id();
                used.add(id);
                arena.check(BossTuning.move(id).phase() <= boss.phase(), id + " used at level " + boss.phase());
            }
            if (age == 1200) {
                arena.check(used.size() >= 3 && hurt[0] > 0, "Level " + level + ": used " + used + ", hurt the target " + hurt[0] + " times");
                boss.discard();
                arena.check(arena.tempBlocks().isEmpty(), "Blocks left after she was removed: " + arena.tempBlocks().size());
                arena.check(arena.entities(BossMinion.class).stream().allMatch(Entity::isRemoved), "Summons left after she was removed");
                arena.check(queens(arena, true).isEmpty(), "Echoes left after she was removed");
                finish(arena);
            }
        };
    }

    private static IntConsumer arrows(BossArena arena) {
        FrostQueen boss = queen(arena, 0, 0);
        float[] before = {0};
        return age -> {
            if (age == 5) {
                before[0] = boss.getHealth();
                Vec3 aim = boss.getBoundingBox().getCenter();
                Arrow shot = new Arrow(arena.level, aim.x, aim.y, aim.z + 4, new ItemStack(Items.ARROW), null);
                shot.setNoGravity(true);
                shot.shoot(0, 0, -1, 2, 0);
                arena.level.addFreshEntity(shot);
            }
            if (age > 5 && boss.getHealth() < before[0])
                finish(arena);
            arena.check(age < 250, "The arrow did not hurt her");
        };
    }

    private static IntConsumer mirrors(BossArena arena) {
        FrostQueen boss = queen(arena, 0, -6);
        boss.setPhaseForTest(2);
        Husk victim = arena.victim(0, 6);
        int limit = BossTuning.move("ice_mirror").count();
        return age -> {
            if (age == 5 || age == 60 || age == 115)
                boss.forceCast("ice_mirror", victim);
            if (age == 180) {
                arena.check(boss.minions().size() == limit, "Expected " + limit + " mirrors, found " + boss.minions().size());
                // Unloading her (no clean-up call) still ends the mirrors on their next tick
                boss.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            }
            if (age == 190) {
                arena.check(arena.entities(BossMinion.class).isEmpty(), "Mirrors outlived their unloaded queen");
                finish(arena);
            }
        };
    }

    private static IntConsumer blocks(BossArena arena) {
        FrostQueen boss = queen(arena, 0, -10);
        Husk victim = arena.victim(0, 6);
        BlockPos chest = arena.middle.offset(4, 1, 6), planks = arena.middle.offset(-4, 1, 6);
        // The ring reaches past the test's own ground: keep that land ticking so its ice can melt
        var middle = new net.minecraft.world.level.ChunkPos(arena.middle);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                arena.level.setChunkForced(middle.x + x, middle.z + z, true);
        arena.level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        ((ChestBlockEntity) arena.level.getBlockEntity(chest)).setItem(0, new ItemStack(Items.DIAMOND, 5));
        arena.level.setBlockAndUpdate(planks, Blocks.OAK_PLANKS.defaultBlockState());
        BlockPos[] lasting = {null};
        FrostQueen[] reloaded = {null};
        return age -> {
            if (age == 5)
                boss.forceCast("frozen_ring", victim);
            if (age == 40) {
                arena.check(!arena.tempBlocks().isEmpty(), "No ring of ice was built");
                arena.check(arena.level.getBlockState(chest).is(Blocks.CHEST) && arena.level.getBlockState(planks).is(Blocks.OAK_PLANKS), "A player's block was replaced");
                arena.check(!boss.placeTemp(chest, ModBosses.ICE.get(), 100) && !boss.placeTemp(planks, ModBosses.ICE.get(), 100), "Placed into a player's block");
                arena.check(!boss.placeTemp(victim.blockPosition(), ModBosses.ICE.get(), 100), "Placed a block on a creature");
                // No further casts of her own: only the ring above may be left to melt
                boss.setNoAi(true);
            }
            if (age == 300) {
                arena.check(arena.tempBlocks().isEmpty(), "The ring did not go away by itself: " + arena.tempBlocks().size());
                ChestBlockEntity box = (ChestBlockEntity) arena.level.getBlockEntity(chest);
                arena.check(box != null && box.getItem(0).getCount() == 5, "The chest lost its content");
                lasting[0] = arena.middle.offset(8, 1, 8);
                arena.check(boss.placeTemp(lasting[0], ModBosses.ICE.get(), 2000), "Could not place ice");
                // Save and load again: the loaded queen still knows the block and her level
                boss.setPhaseForTest(2);
                CompoundTag saved = new CompoundTag();
                boss.saveWithoutId(saved);
                boss.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                reloaded[0] = ModBosses.FROST_QUEEN.get().create(arena.level);
                saved.remove("UUID");
                reloaded[0].load(saved);
                reloaded[0].setUUID(java.util.UUID.randomUUID());
                reloaded[0].setAutonomous(false);
                arena.level.addFreshEntity(reloaded[0]);
            }
            if (age == 310) {
                arena.check(reloaded[0].phase() == 2 && reloaded[0].tempBlockPositions().length > 0, "Level or blocks were not saved");
                arena.check(Math.abs(reloaded[0].effectiveHealth() - BossTuning.LEVEL_HEALTH[1]) < 1, "Health after loading: " + reloaded[0].effectiveHealth());
                arena.check(arena.level.getBlockState(lasting[0]).is(ModBosses.ICE.get()), "The ice should still be there");
                reloaded[0].kill();
            }
            if (age == 312) {
                arena.check(arena.level.getBlockState(lasting[0]).isAir(), "Her fall did not remove her ice");
                finish(arena);
            }
        };
    }

    private static IntConsumer griefing(BossArena arena) {
        var rule = arena.level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        FrostQueen boss = queen(arena, 0, -10);
        Husk victim = arena.victim(0, 6);
        return age -> {
            if (age == 5) {
                rule.set(false, arena.level.getServer());
                boss.forceCast("frozen_ring", victim);
            }
            if (age == 60) {
                boolean clean = arena.tempBlocks().isEmpty() && boss.tempBlockPositions().length == 0;
                rule.set(true, arena.level.getServer());
                arena.check(clean, "Ice was placed although mobGriefing is off");
                finish(arena);
            }
        };
    }

    private static IntConsumer abandoned(BossArena arena) {
        FrostQueen boss = queen(arena, 0, 0);
        boss.bind();
        // Stand-in players that earlier tests left nearby would keep her company
        var players = arena.level.getServer().getPlayerList();
        for (var player : java.util.List.copyOf(arena.level.players()))
            if (player.position().distanceToSqr(boss.position()) < BossEntity.ABANDON_RANGE * BossEntity.ABANDON_RANGE)
                players.remove(player);
        return age -> {
            if (age == 600)
                arena.check(!boss.isRemoved(), "She left too early");
            if (boss.isRemoved()) {
                arena.check(age >= BossEntity.ABANDON_AFTER - 5, "She left after only " + age + " ticks");
                finish(arena);
            }
        };
    }
}
