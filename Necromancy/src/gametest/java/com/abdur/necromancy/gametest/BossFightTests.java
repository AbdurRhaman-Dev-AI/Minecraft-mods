package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModDemon;
import java.util.List;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import java.util.function.Supplier;
import com.abdur.necromancy.registry.ModFrost;
import com.abdur.necromancy.registry.ModVoid;
import com.abdur.necromancy.registry.ModAncient;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.warden.Warden;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** How a boss carries itself in a fight: square on its enemy, moving, and taking on whatever else is a threat. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class BossFightTests {
    @GameTestGenerator
    public static List<TestFunction> fights() {
        return List.of(duel("frost_queen", ModBosses.FROST_QUEEN::get), duel("demon_general", ModDemon.DEMON_GENERAL::get),
                duel("ancient_guardian", ModAncient.GUARDIAN::get), duel("void_leviathan", ModVoid.LEVIATHAN::get),
                feud("creatures_of_two_realms_fight", ModFrost.FROST_GOLEM::get, ModDemon.GOLEM::get),
                feud("monsters_and_realm_creatures_fight", ModFrost.FROST_GOLEM::get, () -> EntityType.ZOMBIE),
                travels("demon_dash_is_seen", ModDemon.DEMON_GENERAL::get, "demon_dash"),
                travels("leviathan_flies_to_its_mark", ModVoid.LEVIATHAN::get, "void_teleport"),
                BossArena.test("boss_faces_its_enemy", 200, arena -> {
            BossEntity boss = arena.boss(ModBosses.FROST_QUEEN.get(), 0, 0);
            Husk victim = arena.victim(9, 0);
            return tick -> {
                if (tick == 5)
                    boss.setTarget(victim);
                if (tick < 40)
                    return;
                float wanted = (float) (Mth.atan2(victim.getZ() - boss.getZ(), victim.getX() - boss.getX()) * Mth.RAD_TO_DEG) - 90;
                float off = Math.max(Math.abs(Mth.degreesDifference(boss.yBodyRot, wanted)), Math.abs(Mth.degreesDifference(boss.yHeadRot, wanted)));
                arena.check(off < 8, "The boss looks " + off + " degrees past its enemy");
                arena.close();
                arena.helper.succeed();
            };
        }), BossArena.test("bosses_fight_each_other", 1500, arena -> {
            BossEntity queen = arena.boss(ModBosses.FROST_QUEEN.get(), -8, 0);
            BossEntity general = arena.boss(ModDemon.DEMON_GENERAL.get(), 8, 0);
            queen.setAutonomous(true);
            general.setAutonomous(true);
            return tick -> {
                if (queen.getHealth() >= queen.getMaxHealth() || general.getHealth() >= general.getMaxHealth())
                    return;
                arena.check(queen.getTarget() == general && general.getTarget() == queen, "Two bosses are not fighting each other");
                arena.close();
                arena.helper.succeed();
            };
        }));
    }

    /** A boss and a woken Warden left to fight it out. Who wins is only reported: the Warden keeps all its strength. */
    private static <T extends BossEntity> TestFunction duel(String name, Supplier<EntityType<T>> type) {
        return BossArena.test("warden_loses_to_" + name, 1500, arena -> {
            BossEntity boss = arena.boss(type.get(), -7, 0);
            boss.setAutonomous(true);
            Warden warden = EntityType.WARDEN.create(arena.level);
            warden.moveTo(arena.at(7, 0));
            warden.setPersistenceRequired();
            // A Warden nobody disturbs digs itself away
            warden.getBrain().setMemoryWithExpiry(MemoryModuleType.DIG_COOLDOWN, Unit.INSTANCE, 100000);
            arena.level.addFreshEntity(warden);
            float[] least = {1};
            return tick -> {
                if (tick % 20 == 0 && warden.isAlive())
                    warden.increaseAngerAt(boss, 150, false);
                least[0] = Math.min(least[0], boss.getHealth() / boss.getMaxHealth());
                if (!warden.isDeadOrDying() && !warden.isRemoved() && boss.isAlive() && tick < 1480)
                    return;
                System.out.println("Duel " + name + ": " + tick / 20 + " s, boss kept " + (int) (least[0] * 100) + "%, warden "
                        + (int) warden.getHealth() + " of " + (int) warden.getMaxHealth());
                arena.check(!warden.isRemoved() || warden.isDeadOrDying(), "The Warden left the fight");
                arena.check(least[0] < 1 || warden.getHealth() < warden.getMaxHealth(), name + " and the Warden never hurt each other");
                arena.close();
                arena.helper.succeed();
            };
        });
    }

    /** An ability that carries the boss somewhere takes it there step by step, never in one jump. */
    private static <T extends BossEntity> TestFunction travels(String name, Supplier<EntityType<T>> type, String ability) {
        return BossArena.test(name, 300, arena -> {
            BossEntity boss = arena.boss(type.get(), 0, -10);
            Husk victim = arena.victim(0, 10);
            Vec3[] last = {null};
            double[] longest = {0}, gone = {0};
            return tick -> {
                if (tick == 10)
                    boss.forceCast(ability, victim);
                if (tick > 10 && last[0] != null) {
                    double step = boss.position().distanceTo(last[0]);
                    longest[0] = Math.max(longest[0], step);
                    gone[0] += step;
                }
                last[0] = boss.position();
                if (tick < 150)
                    return;
                arena.check(gone[0] > 5 && longest[0] < 6, ability + " went " + gone[0] + " blocks, the longest step " + longest[0]);
                arena.check(!boss.travelling() && !boss.isNoGravity(), ability + " did not come to rest");
                arena.close();
                arena.helper.succeed();
            };
        });
    }

    /** Two creatures that are enemies find each other without being provoked. */
    private static <A extends Mob, B extends Mob> TestFunction feud(String name, Supplier<EntityType<A>> one, Supplier<EntityType<B>> other) {
        return BossArena.test(name, 400, arena -> {
            A first = one.get().create(arena.level);
            B second = other.get().create(arena.level);
            first.moveTo(arena.at(-4, 0));
            second.moveTo(arena.at(4, 0));
            for (Mob mob : new Mob[] {first, second}) {
                mob.setPersistenceRequired();
                // No sunlight burning a zombie while it is being watched
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                arena.level.addFreshEntity(mob);
            }
            return tick -> {
                if (first.getTarget() != second || second.getTarget() != first)
                    return;
                first.discard();
                second.discard();
                arena.close();
                arena.helper.succeed();
            };
        });
    }
}
