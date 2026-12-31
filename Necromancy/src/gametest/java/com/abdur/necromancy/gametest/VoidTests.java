package com.abdur.necromancy.gametest;

import com.abdur.necromancy.boss.Cast;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.SerpentAltarBlock;
import com.abdur.necromancy.realm.Village;
import com.abdur.necromancy.realm.VoidArena;
import com.abdur.necromancy.realm.VoidBeaconBlock;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.registry.ModVoid;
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
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act IV: the Leviathan's moves and the seal, the creatures, the order of the arenas and the places of the void realm. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class VoidTests {
    /** Abilities that mend or move rather than hurt. */
    private static final Set<String> HELPFUL = Set.of("void_regen", "void_reversal");

    @GameTestGenerator
    public static Collection<TestFunction> everyLeviathanAbility() {
        List<TestFunction> tests = new ArrayList<>();
        for (String id : VoidLeviathan.ABILITIES)
            tests.add(BossArena.test("leviathan_" + id, 900, arena -> run(arena, id)));
        return tests;
    }

    private static IntConsumer run(BossArena arena, String id) {
        VoidLeviathan boss = (VoidLeviathan) arena.boss(ModVoid.LEVIATHAN.get(), 0, -10);
        boss.setPhaseForTest(3);
        Husk victim = arena.victim(0, 6);
        Cast[] cast = {null};
        boolean[] hurt = {false};
        return tick -> {
            if (cast[0] == null) {
                if (tick == 5) {
                    arena.check(boss.abilities().size() == VoidLeviathan.ABILITIES.size(), "Abilities missing");
                    cast[0] = boss.forceCast(id, victim);
                }
                return;
            }
            // Keep the target alive and in place so that every part of the cast can be seen
            if (victim.getHealth() < victim.getMaxHealth())
                hurt[0] = true;
            victim.setHealth(victim.getMaxHealth());
            if (cast[0].settled() || tick > 800) {
                arena.check(HELPFUL.contains(id) || hurt[0] || cast[0].hits() > 0, id + " never touched its target");
                // Nothing may be left for a later arena to find
                for (BlockPos pos : BlockPos.betweenClosed(arena.middle.offset(-48, 1, -48), arena.middle.offset(48, 8, 48)))
                    if (arena.level.getBlockState(pos).is(ModVoid.SPIKES.get()))
                        arena.level.removeBlock(pos, false);
                arena.close();
                arena.helper.succeed();
            }
        };
    }

    @GameTest(template = "empty", batch = "void")
    public static void theSealAndTheCharmCount(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(VoidLeviathan.unsealed(player), "Sealed with nothing");
        helper.assertTrue(VoidLeviathan.grip(player) == 1, "Softened with nothing");
        player.getInventory().add(new ItemStack(ModVoid.ANCHOR_SEAL.get()));
        player.getInventory().add(new ItemStack(ModVoid.GOLDEN_CHARM.get()));
        helper.assertFalse(VoidLeviathan.unsealed(player), "The seal did nothing");
        helper.assertTrue(VoidLeviathan.grip(player) < 1, "The charm did nothing");
        helper.assertTrue(ModVoid.gate() != null, "No gate");
        helper.succeed();
    }

    /** In one test, so that nothing else touches the world's progress meanwhile. */
    @GameTest(template = "empty", batch = "void_order")
    public static void theArenasOpenInOrderAndStayWon(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        VoidSites.forget(level);
        helper.assertTrue(VoidSites.unlock(level, 1, true) != null, "The sky was open from the start");
        helper.assertTrue(VoidSites.unlock(level, 2, true) != null, "The court was open from the start");
        helper.assertFalse(VoidSites.beaten(level, 2), "The second arena counted before the first");
        helper.assertTrue(VoidSites.beaten(level, 1) && VoidSites.won(level) == 1, "The first win was lost");
        helper.assertTrue(VoidSites.unlock(level, 1, false) != null, "The sky opened without its key");
        helper.assertTrue(VoidSites.unlock(level, 1, true) == null, "The key did not open the sky");
        helper.assertTrue(VoidSites.unlock(level, 1, false) == null, "The sky closed again");
        helper.assertTrue(VoidSites.unlock(level, 2, true) != null, "The court opened after one win");
        helper.assertFalse(VoidSites.beaten(level, 1), "The first arena counted twice");
        helper.assertTrue(VoidSites.beaten(level, 2) && VoidSites.unlock(level, 2, true) == null, "The court did not open");
        int[] saved = VoidSites.reload(level);
        helper.assertTrue(saved[0] == 2 && saved[1] == 6, "Progress did not survive saving");
        VoidSites.forget(level);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "void")
    public static void everyVoidCreatureHasMovesAndAnimatedFall(GameTestHelper helper) {
        helper.getLevel().getServer().setDifficulty(Difficulty.NORMAL, true);
        for (var type : ModVoid.CREATURES) {
            VoidCreature creature = (VoidCreature) helper.spawn(type.get(), new BlockPos(2, 2, 2));
            RealmCreature dummy = helper.spawn(ModVoid.SHARD_SENTINEL.get(), new BlockPos(4, 2, 2));
            var moves = VoidCreature.moves(creature.kind().id());
            helper.assertTrue(moves.size() >= (creature.serpent() ? 4 : 1), creature.kind().id() + " has too few moves");
            helper.assertTrue(creature.fallTicks() > 20, "Falls too fast");
            creature.setTarget(dummy);
            moves.forEach(move -> move.land(creature, (LivingEntity) dummy));
            creature.discard();
            dummy.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "void_places", timeoutTicks = 12000)
    public static void theThreeArenasStand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        Brush court = new Brush(level, 8000, 8000);
        int floor = VoidArena.ARENA.floor(court);
        VoidArena.ARENA.build(court, floor);
        helper.assertTrue(level.getBlockState(court.at(0, floor, 0).offset(VoidArena.THRONE)).is(ModVoid.ALTAR.get()), "No altar");
        for (int y = 1; y <= 26; y++)
            helper.assertTrue(level.getBlockState(court.at(0, floor + y, -28 + VoidArena.AHEAD)).isAir(), "The Leviathan would not fit");
        BlockPos below = VoidArena.cavern(new Brush(level, 8400, 8000)), above = VoidArena.terrace(new Brush(level, 8800, 8000));
        for (int kind = 0; kind < 2; kind++) {
            BlockPos altar = kind == 0 ? below : above;
            BlockState state = level.getBlockState(altar);
            helper.assertTrue(state.is(ModVoid.SERPENT_ALTAR.get()) && state.getValue(SerpentAltarBlock.KIND) == kind, "No serpent altar");
            // Room for a serpent where it rises
            for (int y = 0; y < 9; y++)
                helper.assertTrue(level.getBlockState(altar.offset(0, y, SerpentAltarBlock.AHEAD)).getCollisionShape(level,
                        altar.offset(0, y, SerpentAltarBlock.AHEAD)).isEmpty(), "No room for serpent " + kind + " at " + y);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "void_places", timeoutTicks = 12000)
    public static void theVillagesAndPlacesStand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = Village.build(new Brush(level, 9200, 8000), ModVoid.village());
        helper.assertTrue(!level.getBlockState(middle).isAir(), "No spire");
        List<Outposts.Site> sites = Outposts.of("void");
        helper.assertTrue(sites.size() >= 9, "Too few places: " + sites.size());
        for (int i = 0; i < sites.size(); i++) {
            Brush brush = new Brush(level, 9600 + i * 160, 8000);
            Outposts.build(brush, sites.get(i));
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "void_places", timeoutTicks = 6000)
    public static void aHeldBeaconGivesItsShard(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = VoidSites.beaconAt(new Brush(level, 8000, 8600));
        BlockState state = level.getBlockState(pos);
        helper.assertTrue(state.is(ModVoid.BEACON.get()), "No beacon");
        VoidBeaconBlock beacon = (VoidBeaconBlock) state.getBlock();
        level.setBlockAndUpdate(pos, state.setValue(VoidBeaconBlock.CHARGE, 1));
        beacon.step(level, pos, level.getBlockState(pos), false);
        helper.assertTrue(level.getBlockState(pos).getValue(VoidBeaconBlock.CHARGE) == 0, "It stayed lit unheld");
        level.setBlockAndUpdate(pos, state.setValue(VoidBeaconBlock.CHARGE, VoidBeaconBlock.FULL));
        beacon.step(level, pos, level.getBlockState(pos), true);
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).stream()
                .anyMatch(item -> item.getItem().is(ModVoid.SEAL_SHARD.get())), "No shard");
        helper.succeed();
    }
}
