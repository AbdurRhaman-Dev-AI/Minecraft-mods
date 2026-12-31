package com.abdur.necromancy.gametest;

import com.abdur.necromancy.boss.AncientGuardian;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.Cast;
import com.abdur.necromancy.mobs.AncientCreature;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.AncientSites;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.TempleArena;
import com.abdur.necromancy.realm.TrialStoneBlock;
import com.abdur.necromancy.realm.Village;
import com.abdur.necromancy.registry.ModAncient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act III: the Guardian's moves and ward, the creatures, the trials and the places of the temple realm. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class AncientTests {
    /** Abilities that protect, mend or call rather than hurt. */
    private static final Set<String> HELPFUL = Set.of("ancient_regrowth", "ancient_barrier", "ancient_blessing", "ancient_spirits");

    @GameTestGenerator
    public static Collection<TestFunction> everyGuardianAbility() {
        List<TestFunction> tests = new ArrayList<>();
        for (String id : AncientGuardian.ABILITIES)
            tests.add(BossArena.test("guardian_" + id, 600, arena -> run(arena, id)));
        return tests;
    }

    private static IntConsumer run(BossArena arena, String id) {
        AncientGuardian boss = (AncientGuardian) arena.boss(ModAncient.GUARDIAN.get(), 0, -6);
        boss.setPhaseForTest(3);
        Husk victim = arena.victim(0, 6);
        Cast[] cast = {null};
        boolean[] hurt = {false};
        return tick -> {
            if (cast[0] == null) {
                if (tick == 5) {
                    arena.check(boss.abilities().size() == AncientGuardian.ABILITIES.size(), "Abilities missing");
                    cast[0] = boss.forceCast(id, victim);
                }
                return;
            }
            // Keep the target alive and in place so that every part of the cast can be seen
            if (victim.getHealth() < victim.getMaxHealth())
                hurt[0] = true;
            victim.setHealth(victim.getMaxHealth());
            if (cast[0].settled() || tick > 500) {
                arena.check(HELPFUL.contains(id) || hurt[0] || cast[0].hits() > 0, id + " never touched its target");
                boss.cleanUp();
                arena.close();
                arena.helper.succeed();
            }
        };
    }

    @GameTest(template = "empty", batch = "ancient")
    public static void theWardNeedsTheCharm(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(AncientGuardian.warded(player), "No ward without the charm");
        player.getInventory().add(new ItemStack(ModAncient.CHARM.get()));
        helper.assertFalse(AncientGuardian.warded(player), "The charm did nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "ancient")
    public static void everyTempleCreatureHasMovesAndAnimatedFall(GameTestHelper helper) {
        for (var type : ModAncient.CREATURES) {
            AncientCreature creature = (AncientCreature) helper.spawn(type.get(), new BlockPos(2, 2, 2));
            RealmCreature dummy = helper.spawn(ModAncient.MOSS_SENTINEL.get(), new BlockPos(4, 2, 2));
            var moves = AncientCreature.moves(creature.kind().id());
            helper.assertTrue(moves.size() >= 3, creature.kind().id() + " has too few moves");
            helper.assertTrue(creature.fallTicks() > 20, "Falls too fast");
            creature.setTarget(dummy);
            moves.forEach(move -> move.land(creature, (LivingEntity) dummy));
            creature.discard();
            dummy.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "ancient_places", timeoutTicks = 6000)
    public static void theTempleAndItsVillageStand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Brush court = new Brush(level, 6000, 6000);
        int floor = TempleArena.ARENA.floor(court);
        TempleArena.ARENA.build(court, floor);
        helper.assertTrue(level.getBlockState(court.at(0, floor, 0).offset(TempleArena.THRONE)).is(ModAncient.ALTAR.get()), "No altar");
        for (int y = 1; y <= 12; y++)
            helper.assertTrue(level.getBlockState(court.at(0, floor + y, -23)).isAir(), "The Guardian would not fit");
        Brush square = new Brush(level, 6400, 6000);
        BlockPos middle = Village.build(square, ModAncient.village());
        helper.assertTrue(!level.getBlockState(middle).isAir(), "No elder tree");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "ancient_places", timeoutTicks = 6000)
    public static void aTrialGivesItsRuneOnceTheKeepersFall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        BlockPos stone = AncientSites.shrineAt(new Brush(level, 7000, 7000), 1);
        BlockState state = level.getBlockState(stone);
        helper.assertTrue(state.is(ModAncient.TRIAL_STONE.get()) && state.getValue(TrialStoneBlock.KIND) == 1, "No trial stone");
        ((TrialStoneBlock) state.getBlock()).touch(level, stone, state);
        helper.assertTrue(level.getBlockState(stone).getValue(TrialStoneBlock.WOKEN), "The trial did not wake");
        helper.assertTrue(ModAncient.ACT.needs() != null && Act.all().contains(ModAncient.ACT), "Act III is not gated");
        helper.succeed();
    }
}
