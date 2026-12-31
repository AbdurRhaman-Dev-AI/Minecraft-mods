package com.abdur.necromancy.gametest;

import com.abdur.necromancy.wolf.DemonWolf;
import com.abdur.necromancy.wolf.ModWolf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.IntConsumer;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The Demon Wolf: taming, commands, collar, armour, loyalty and fighting for its owner. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class DemonWolfTests {
    @GameTestGenerator
    public static Collection<TestFunction> wolves() {
        List<TestFunction> tests = new ArrayList<>();
        tests.add(BossArena.test("demon_wolf_obeys_its_owner", 200, DemonWolfTests::obeys));
        tests.add(BossArena.test("demon_wolf_fights_for_its_owner", 600, DemonWolfTests::fights));
        return tests;
    }

    private static DemonWolf wolf(BossArena arena, double x, double z) {
        DemonWolf wolf = ModWolf.DEMON_WOLF.get().create(arena.level);
        wolf.moveTo(arena.at(x, z));
        arena.level.addFreshEntity(wolf);
        return wolf;
    }

    private static ServerPlayer owner(BossArena arena) {
        ServerPlayer player = arena.helper.makeMockServerPlayerInLevel();
        Vec3 spot = arena.at(0, -6);
        player.teleportTo(spot.x, spot.y, spot.z);
        return player;
    }

    private static void finish(BossArena arena, DemonWolf wolf, ServerPlayer player) {
        wolf.discard();
        arena.level.getServer().getPlayerList().remove(player);
        arena.close();
        arena.helper.succeed();
    }

    private static void use(DemonWolf wolf, ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        wolf.mobInteract(player, InteractionHand.MAIN_HAND);
    }

    private static IntConsumer obeys(BossArena arena) {
        ServerPlayer player = owner(arena);
        DemonWolf wolf = wolf(arena, 0, 0);
        return age -> {
            if (age < 10)
                return;
            for (int i = 0; i < 100 && !wolf.isTame(); i++)
                use(wolf, player, new ItemStack(ModWolf.DEMON_BONE.get()));
            arena.check(wolf.isTame() && wolf.isOwnedBy(player), "Demon Bones did not tame it");
            use(wolf, player, ItemStack.EMPTY);
            arena.check(wolf.isOrderedToSit(), "It did not sit");
            use(wolf, player, ItemStack.EMPTY);
            arena.check(!wolf.isOrderedToSit(), "It did not stand up");
            use(wolf, player, new ItemStack(Items.BLUE_DYE));
            arena.check(wolf.collar() == DyeColor.BLUE, "The collar kept its colour");
            use(wolf, player, new ItemStack(ModWolf.DEMON_WOLF_ARMOR.get()));
            arena.check(wolf.armoured(), "The armour was not put on");
            wolf.setHealth(20);
            use(wolf, player, new ItemStack(ModWolf.DEMON_BONE.get()));
            arena.check(wolf.getHealth() > 20, "A bone did not mend it");
            wolf.setTarget(player);
            arena.check(wolf.getTarget() == null && !wolf.canAttack(player), "It turned on its owner");
            float before = wolf.getHealth();
            wolf.hurt(wolf.damageSources().playerAttack(player), 10);
            arena.check(wolf.getHealth() == before, "The owner could hurt it");
            finish(arena, wolf, player);
        };
    }

    private static IntConsumer fights(BossArena arena) {
        ServerPlayer player = owner(arena);
        DemonWolf wolf = wolf(arena, -3, -6);
        Husk enemy = arena.victim(0, 6);
        return age -> {
            if (age == 10)
                wolf.tameBy(player);
            if (age == 30)
                player.setLastHurtByMob(enemy);
            if (age > 30 && enemy.getHealth() < enemy.getMaxHealth())
                finish(arena, wolf, player);
        };
    }
}
