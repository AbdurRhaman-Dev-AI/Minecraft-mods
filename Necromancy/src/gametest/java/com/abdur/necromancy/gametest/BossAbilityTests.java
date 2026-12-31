package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossAnimations;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossMinion;
import com.abdur.necromancy.boss.BossProjectile;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.boss.Cast;
import com.abdur.necromancy.registry.ModBosses;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * One test for each ability of the Frost Queen on a real server: the cast runs to its end, warns before it hurts, hurts a
 * target that stands still, and leaves nothing behind when the boss goes away.
 */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class BossAbilityTests {
    /** Ticks a warning has to be visible before the first damage. */
    private static final int LEAST_WARNING = 10;

    /** How far away the target stands where the default of 8 blocks is not where the ability hits. */
    private static final Map<String, Double> DISTANCE = Map.of("frost_nova", 5.0, "eternal_frost_aura", 4.0);

    @GameTestGenerator
    public static Collection<TestFunction> everyAbility() {
        List<TestFunction> tests = new ArrayList<>();
        for (String id : new String[] {"frost_spike", "ice_lance", "blizzard_beam", "frozen_ring", "crystal_barrage", "snowstorm",
                "ice_shards", "frost_nova", "frozen_chains", "arctic_explosion", "absolute_zero", "ice_mirror", "frozen_domain", "crystal_wings",
                "eternal_frost_aura", "eternal_winter", "glacial_apocalypse", "heart_of_the_frozen_world"})
            tests.add(BossArena.test("boss_ability_" + id, 1300, arena -> run(arena, ModBosses.FROST_QUEEN.get(), id)));
        return tests;
    }

    /** What the running test keeps between ticks. */
    private static final class State {
        BossEntity boss;
        Husk victim;
        Cast cast;
        int age, mostMinions;
    }

    private static IntConsumer run(BossArena arena, EntityType<? extends BossEntity> type, String id) {
        State state = new State();
        BossTuning.Move move = BossTuning.move(id);
        double distance = DISTANCE.getOrDefault(id, Math.max(8, move.min() + 2));
        state.boss = arena.boss(type, 0, 0);
        // A very large boss reaches further
        distance += state.boss.extraReach();
        state.boss.moveTo(arena.at(0, -distance / 2));
        state.victim = arena.victim(0, distance / 2);
        return tick -> {
            BossEntity boss = state.boss;
            if (state.cast == null) {
                // Give both a few ticks to settle on the floor
                if (tick < 5)
                    return;
                arena.check(boss.abilities().size() == 18, boss.getType() + " has " + boss.abilities().size() + " abilities, not 18");
                String animation = boss.abilities().get(id).anim();
                arena.check(BossAnimations.of(boss.stats.id()).isEmpty() || BossAnimations.has(boss.stats.id(), animation),
                        id + " uses the animation " + animation + " that the model does not have");
                state.cast = boss.forceCast(id, state.victim);
                state.age = 0;
                return;
            }
            state.age++;
            state.mostMinions = Math.max(state.mostMinions, boss.minions().size());
            Cast cast = state.cast;
            boolean effect = cast.hits() > 0;
            if (!(effect && cast.settled() && boss.zoneCount() == 0)) {
                arena.check(state.age < 1200, id + " did not finish with an effect: hits " + cast.hits() + ", settled " + cast.settled() + ", zones "
                        + boss.zoneCount() + ", most minions " + state.mostMinions + ", warned at " + cast.firstWarning());
                return;
            }
            arena.check(!cast.cancelled(), id + " was cancelled");
            arena.check(cast.firstWarning() >= 0, id + " never showed a warning");
            if (cast.hits() > 0)
                arena.check(cast.firstHarm() - cast.firstWarning() >= LEAST_WARNING,
                        id + " hurt " + (cast.firstHarm() - cast.firstWarning()) + " ticks after its first warning");
            // Nothing may stay when the boss goes away
            boss.discard();
            arena.check(arena.entities(BossMinion.class).stream().allMatch(e -> e.isRemoved()), id + " left a summon behind");
            arena.check(arena.entities(BossProjectile.class).stream().allMatch(e -> e.isRemoved()), id + " left a projectile behind");
            arena.check(arena.tempBlocks().isEmpty(), id + " left " + arena.tempBlocks().size() + " temporary blocks behind");
            arena.close();
            arena.helper.succeed();
        };
    }
}
