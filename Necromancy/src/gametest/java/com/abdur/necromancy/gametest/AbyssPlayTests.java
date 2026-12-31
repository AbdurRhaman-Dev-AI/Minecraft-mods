package com.abdur.necromancy.gametest;

import static com.abdur.necromancy.gametest.StoryPlayTests.*;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.abyss.Abyss;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.VoidArena;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.registry.ModVoid;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act IV played through: the temple over the cavern, the ocean and its skiff, the spire and the golden shield. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class AbyssPlayTests {
    private static final Class<?> DATA;

    static {
        try {
            DATA = Class.forName("com.abdur.necromancy.abyss.AbyssSites$Data", false, AbyssPlayTests.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object data() {
        try {
            var make = DATA.getDeclaredConstructor();
            make.setAccessible(true);
            return make.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "empty", batch = "play_abyss_temple", timeoutTicks = 8000)
    public static void theCorruptedTempleTopsTheCavernStair(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Brush brush = new Brush(level, -9000, 9000);
        BlockPos middle = brush.at(0, 0, 40);
        force(level, middle, 7);
        // The land the stair has to climb through; without it the stair ends in the open at once
        brush.fill(-3, 3, 30, 70, 30, 75, Blocks.STONE.defaultBlockState());
        BlockPos altar = VoidArena.cavern(brush);
        Object data = data();
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper);
        t.stand(altar.atY(100).south(60));
        Class<?>[] temple = {ServerLevel.class, ServerPlayer.class, DATA, BlockPos.class};
        helper.startSequence().thenWaitUntil(() -> {
            call("abyss.AbyssSites", "temple", temple, level, t.player, data, altar);
            if (field(data, "temple") == null)
                throw new GameTestAssertException("The temple has not been built");
        }).thenExecute(() -> {
            BlockPos head = (BlockPos) field(data, "temple");
            helper.assertTrue(Walk.reaches(level, altar.atY(altar.getY()).south(3), 100,
                    pos -> pos.getY() == head.getY() + 1 && pos.getZ() >= head.getZ() + 14),
                    "No way from the Red Leviathan's cavern up through the temple");

            Class<?>[] shrines = {ServerLevel.class, ServerPlayer.class, BlockPos.class};
            int[][] offsets = {{-8, -4}, {8, -4}, {-8, 8}, {8, 8}};
            t.forget();
            for (int i = 0; i < 4; i++) {
                t.stand(head.offset(offsets[i][0], 1, offsets[i][1] + 2));
                call("abyss.AbyssSites", "shrines", shrines, level, t.player, head);
                String key = "dialogue.necromancy.abyss.shrine." + i;
                helper.assertTrue(t.times(key) == 1 && Language.getInstance().has(key), "Shrine " + i + " silent");
                call("abyss.AbyssSites", "shrines", shrines, level, t.player, head);
                helper.assertTrue(t.times(key) == 1, "Shrine " + i + " spoke twice");
            }
            helper.assertTrue(t.times("dialogue.necromancy.abyss.shrine.all") == 1, "No last word from the shrines");
            t.leave();
            release(level, middle, 7);
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "play_abyss_ocean", timeoutTicks = 12000)
    public static void theOceanIsCrossedAndTheSpireClimbed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Brush sky = new Brush(level, 12000, 12000);
        BlockPos altar = VoidArena.terrace(sky);
        int centerZ = altar.getZ() + VoidArena.SERPENT_RADIUS - 6;
        int spireX = altar.getX() + 64, spireZ = centerZ + VoidArena.SERPENT_RADIUS - 1 + 8;
        int sea = level.getSeaLevel();
        BlockPos middle = new BlockPos(spireX + 30, sea, spireZ);
        force(level, middle, 7);
        Object data = data();
        VoidSites.forget(level);
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper);
        ServerPlayer player = t.player;
        t.stand(middle.above(20));
        Class<?>[] road = {ServerLevel.class, ServerPlayer.class, DATA, BlockPos.class};
        t.forget();
        helper.startSequence().thenWaitUntil(() -> {
            call("abyss.AbyssSites", "road", road, level, player, data, altar);
            if (!(boolean) field(data, "ocean") || !(boolean) field(data, "spire"))
                throw new GameTestAssertException("The ocean and spire have not been built");
        }).thenWaitUntil(() -> ticking(level, middle.above(1), new BlockPos(spireX + 89, sea + 1, spireZ))).thenExecute(() -> {
            try {
                helper.assertTrue(!t.heard("dialogue.necromancy.abyss.ocean"), "Sent to the ocean before any victory");
                VoidSites.beaten(level, 1);
                call("abyss.AbyssSites", "road", road, level, player, data, altar);
                call("abyss.AbyssSites", "road", road, level, player, data, altar);
                helper.assertTrue(t.times("dialogue.necromancy.abyss.ocean") == 1, "The way to the ocean, told "
                        + t.times("dialogue.necromancy.abyss.ocean") + " times");

                BlockPos mooring = new BlockPos(spireX + 95, sea + 1, spireZ);
                helper.assertTrue(level.getBlockState(mooring).is(Abyss.MOORING.get()), "No mooring");
                for (int x = 18; x <= 88; x++)
                    helper.assertTrue(level.getFluidState(new BlockPos(spireX + x, sea, spireZ)).is(Fluids.WATER)
                            && level.getBlockState(new BlockPos(spireX + x, sea + 1, spireZ)).isAir(), "The skiff's way is blocked at " + x);
                AABB shore = new AABB(mooring).inflate(24);
                player.getInventory().clearContent();
                t.stand(mooring.east());
                t.forget();
                interact(t, level, mooring);
                helper.assertTrue(t.heard("block.necromancy.rune_mooring.key") && player.getVehicle() == null
                        && level.getEntitiesOfClass(Boat.class, shore).isEmpty(), "A skiff without the key");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get()));
                interact(t, level, mooring);
                helper.assertTrue(player.getVehicle() instanceof Boat, "Not aboard the skiff");
                Boat skiff = (Boat) player.getVehicle();
                helper.assertTrue(level.getFluidState(skiff.blockPosition().below()).is(Fluids.WATER), "The skiff is not on the water");
                helper.assertTrue(count(player, ModRealm.DRAGONS_SEAL_KEY.get()) == 1, "The key was used up");
                helper.assertTrue(!skiff.hurt(level.damageSources().playerAttack(player), 100) && skiff.isAlive(), "The skiff breaks");
                player.stopRiding();
                t.stand(mooring.east());
                interact(t, level, mooring);
                helper.assertTrue(player.getVehicle() instanceof Boat && level.getEntitiesOfClass(Boat.class, shore).size() == 1,
                        "Old skiffs pile up: " + level.getEntitiesOfClass(Boat.class, shore).size());
                Boat last = (Boat) player.getVehicle();
                player.stopRiding();
                last.discard();

                helper.assertTrue(Walk.reaches(level, new BlockPos(spireX + 13, sea + 1, spireZ), 100,
                        pos -> pos.getY() == altar.getY() && Math.abs(pos.getX() - altar.getX()) <= 3
                                && Math.abs(pos.getZ() - altar.getZ()) <= 3),
                        "No way from the shore up the spire and over to the Golden Leviathan");
            } finally {
                VoidSites.forget(level);
                t.leave();
                release(level, middle, 7);
            }
        }).thenSucceed();
    }

    /** Deals a blow that would kill and says whether the traveller lived. */
    private static boolean survives(ServerPlayer player) {
        set(player);
        player.hurt(player.damageSources().generic(), 1000);
        return player.isAlive() && player.getHealth() > 0;
    }

    /** A player who has just joined cannot be hurt until ticked, which a stand-in never is. */
    private static void set(ServerPlayer player) {
        try {
            var field = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            field.setAccessible(true);
            field.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        player.invulnerableTime = 0;
    }

    @GameTestGenerator
    public static Collection<TestFunction> theGoldenShieldSavesOnceAFight() {
        return List.of(BossArena.test("golden_shield", 200, arena -> {
            VoidLeviathan boss = (VoidLeviathan) arena.boss(ModVoid.LEVIATHAN.get(), 0, -16);
            boss.setPhaseForTest(3);
            boss.bind();
            return tick -> {
                if (tick != 5)
                    return;
                ServerLevel level = arena.level;
                VoidSites.forget(level);
                try {
                    shield(arena, level, boss);
                } finally {
                    VoidSites.forget(level);
                }
                arena.close();
                arena.helper.succeed();
            };
        }));
    }

    private static StoryPlayTests.Traveller fighter(BossArena arena) {
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(arena.helper);
        t.player.moveTo(arena.at(0, 8));
        t.forget();
        return t;
    }

    private static void shield(BossArena arena, ServerLevel level, VoidLeviathan boss) {
        VoidSites.beaten(level, 1);
        StoryPlayTests.Traveller early = fighter(arena);
        arena.check(!survives(early.player), "Saved before the Golden Leviathan was beaten");
        early.leave();

        VoidSites.beaten(level, 2);
        StoryPlayTests.Traveller t = fighter(arena);
        ServerPlayer player = t.player;
        boss.setPhaseForTest(2);
        boss.setPhaseForTest(3);
        arena.check(survives(player), "No shield in the last level");
        arena.check(player.getHealth() >= player.getMaxHealth() / 2, "Health after the shield " + player.getHealth());
        arena.check(player.hasEffect(MobEffects.DAMAGE_RESISTANCE) && boss.isAlive(), "No shelter");
        arena.check(t.heard("dialogue.necromancy.abyss.shield")
                && Language.getInstance().has("dialogue.necromancy.abyss.shield"), "No word of the shield");
        player.removeAllEffects();
        arena.check(!survives(player), "The shield saved twice in one fight");
        t.leave();

        // The same traveller in a new fight is saved again
        StoryPlayTests.Traveller again = fighter(arena);
        arena.check(survives(again.player), "No shield for a second traveller");
        boss.discard();
        VoidLeviathan next = (VoidLeviathan) arena.boss(ModVoid.LEVIATHAN.get(), 0, -16);
        next.setPhaseForTest(3);
        next.bind();
        again.player.removeAllEffects();
        arena.check(survives(again.player), "No shield in a new fight");
        again.leave();

        // Not in an earlier level
        next.setPhaseForTest(2);
        StoryPlayTests.Traveller low = fighter(arena);
        arena.check(!survives(low.player), "Saved in level 2");
        low.leave();
    }
}
