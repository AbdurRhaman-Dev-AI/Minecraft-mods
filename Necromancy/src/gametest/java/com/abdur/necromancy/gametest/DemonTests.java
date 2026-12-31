package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.demon.DemonGeneral;
import com.abdur.necromancy.demon.Heat;
import com.abdur.necromancy.demon.OniShrineBlock;
import com.abdur.necromancy.demon.WarBannerBlock;
import com.abdur.necromancy.mobs.Abilities;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModSets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act II: the General's moves and levels, the demons, the trial, the heat and the places. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class DemonTests {
    @GameTestGenerator
    public static Collection<TestFunction> fights() {
        List<TestFunction> tests = new ArrayList<>();
        tests.add(BossArena.test("demon_every_move_runs", 2400, DemonTests::moves));
        tests.add(BossArena.test("demon_three_levels_and_one_katana", 2400, DemonTests::levels));
        return tests;
    }

    private static IntConsumer moves(BossArena arena) {
        DemonGeneral general = arena.boss(ModDemon.DEMON_GENERAL.get(), 0, -6);
        general.setPhaseForTest(3);
        Husk victim = arena.victim(0, 3);
        List<String> ids = new ArrayList<>(general.abilities().keySet());
        int[] next = {0}, hits = {0};
        return age -> {
            victim.setHealth(victim.getMaxHealth());
            victim.removeAllEffects();
            if (age % 110 != 0)
                return;
            if (next[0] < ids.size()) {
                general.moveTo(arena.at(0, -6));
                victim.moveTo(arena.at(0, 3));
                general.forceCast(ids.get(next[0]++), victim);
                return;
            }
            arena.check(ids.size() == 18, "Moves: " + ids.size());
            general.cleanUp();
            arena.close();
            arena.helper.succeed();
        };
    }

    private static IntConsumer levels(BossArena arena) {
        arena.boss(ModDemon.DEMON_GENERAL.get(), 0, 0);
        Husk attacker = arena.victim(0, 18);
        return age -> {
            List<DemonGeneral> alive = arena.entities(DemonGeneral.class).stream().filter(g -> !g.isEcho()).toList();
            if (!alive.isEmpty()) {
                for (BossEntity general : alive)
                    if (general.isAlive() && !general.isTransforming() && age % 5 == 0) {
                        general.invulnerableTime = 0;
                        general.hurt(general.damageSources().mobAttack(attacker), 100000);
                    }
                return;
            }
            if (age < 20)
                return;
            long blades = arena.entities(ItemEntity.class).stream().filter(e -> e.getItem().is(ModDemon.INFERNAL_KATANA.get())).count();
            arena.check(blades == 1, "Expected one katana, found " + blades);
            arena.close();
            arena.helper.succeed();
        };
    }

    @GameTest(template = "empty", batch = "demon_life")
    public static void demonMovesLandAndTheWandererNeedsSoulLight(GameTestHelper helper) {
        for (var type : List.of(ModDemon.SOLDIER, ModDemon.GOLEM, ModDemon.SPIRIT, ModDemon.WANDERER)) {
            RealmCreature demon = helper.spawn(type.get(), new BlockPos(2, 2, 2));
            RealmCreature dummy = helper.spawn(ModDemon.GOLEM.get(), new BlockPos(4, 2, 2));
            var moves = Abilities.of(demon.kind().id());
            helper.assertTrue(moves.size() == 4, demon.kind().id() + " has " + moves.size() + " moves");
            demon.setTarget(dummy);
            moves.forEach(move -> move.land(demon, dummy));
            demon.discard();
            dummy.discard();
        }
        RealmCreature wanderer = helper.spawn(ModDemon.WANDERER.get(), new BlockPos(2, 2, 2));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        float full = wanderer.getHealth();
        wanderer.hurt(wanderer.damageSources().playerAttack(player), 10);
        helper.assertTrue(wanderer.getHealth() == full, "Hurt in the dark");
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.SOUL_LANTERN);
        wanderer.invulnerableTime = 0;
        wanderer.hurt(wanderer.damageSources().playerAttack(player), 10);
        helper.assertTrue(wanderer.getHealth() < full, "Not hurt in soul light");
        wanderer.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "demon_life")
    public static void frostArmourHoldsOffTheHeatAndTheBannerWantsTheHeart(GameTestHelper helper) {
        Husk husk = helper.spawn(net.minecraft.world.entity.EntityType.HUSK, new BlockPos(2, 2, 2));
        helper.assertTrue(Heat.coolness(husk) == 0 && Heat.damageFactor(husk) > 1.6f, "Bare should burn");
        var frost = ModSets.ARMORS.get(2);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++)
            husk.setItemSlot(slots[i], new ItemStack(frost.get(i).get()));
        helper.assertTrue(Heat.coolness(husk) == 1 && Heat.damageFactor(husk) == 1, "Frost armour should protect");
        husk.discard();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, ModDemon.WAR_BANNER.get());
        WarBannerBlock banner = ModDemon.WAR_BANNER.get();
        helper.assertTrue(banner.challenge(helper.getLevel(), helper.absolutePos(at), player) != null, "Answered without the heart");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "demon_places", timeoutTicks = 6000)
    public static void theDemonRealmHasItsCourtShrineAndSamurai(GameTestHelper helper) {
        var level = helper.getLevel();
        RealmSites.ensure(level, ModDemon.ACT);
        BlockPos throne = RealmSites.throne(level, ModDemon.ACT), shrine = RealmSites.crypt(level, ModDemon.ACT),
                village = RealmSites.village(level, ModDemon.ACT);
        helper.assertTrue(level.getBlockState(throne).is(ModDemon.WAR_BANNER.get()), "No war banner");
        helper.assertTrue(level.getBlockState(shrine).is(ModDemon.ONI_SHRINE.get()), "No shrine");
        helper.assertTrue(OniShrineBlock.call(level, shrine) == null, "The Wanderer did not come");
        level.getEntitiesOfClass(RealmCreature.class, new net.minecraft.world.phys.AABB(shrine).inflate(48)).forEach(net.minecraft.world.entity.Entity::discard);
        List<RealmVillager> folk = level.getEntitiesOfClass(RealmVillager.class, new net.minecraft.world.phys.AABB(village).inflate(32, 16, 32));
        if (!folk.isEmpty())
            for (RealmVillager one : folk)
                helper.assertTrue(one.getOffers().stream().noneMatch(o -> o.getResult().getItem() instanceof ArmorItem), "Sells armour");
        for (var type : List.of(ModDemon.MERCHANT, ModDemon.SWORDSMITH, ModDemon.SHRINE_KEEPER, ModDemon.CAPTAIN)) {
            RealmVillager one = helper.spawn(type.get(), new BlockPos(2, 2, 2));
            helper.assertTrue(one.getOffers().size() >= 4, "Too few offers");
            helper.assertTrue(one.getOffers().stream().noneMatch(o -> o.getResult().getItem() instanceof ArmorItem), "Sells armour");
            one.discard();
        }
        helper.succeed();
    }
}
