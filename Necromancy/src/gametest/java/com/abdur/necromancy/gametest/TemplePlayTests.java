package com.abdur.necromancy.gametest;

import static com.abdur.necromancy.gametest.StoryPlayTests.*;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.AncientGuardian;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.temple.MuralBlock;
import com.abdur.necromancy.temple.TempleStory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Act III played through: the road of the temple realm, the Sanctum and the Guardian's last words. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class TemplePlayTests {
    /** The height the places are built at, as if the realm's land lay there. */
    private static final int FLOOR = 80;
    private static final String SAY = "dialogue.necromancy.temple.";

    /** One place as the road laid it out. */
    private record Place(BlockPos middle, Direction ahead) {
        BlockPos at(int along, int side, int y) {
            return middle.relative(ahead, along).relative(ahead.getClockWise(), side).atY(y);
        }

        int along(BlockPos pos) {
            return (pos.getX() - middle.getX()) * ahead.getStepX() + (pos.getZ() - middle.getZ()) * ahead.getStepZ();
        }

        int side(BlockPos pos) {
            Direction s = ahead.getClockWise();
            return (pos.getX() - middle.getX()) * s.getStepX() + (pos.getZ() - middle.getZ()) * s.getStepZ();
        }
    }

    private static Map<String, Place> places() {
        try {
            var field = TempleStory.class.getDeclaredField("PLACES");
            field.setAccessible(true);
            Map<String, Place> found = new LinkedHashMap<>();
            for (var entry : ((Map<?, ?>) field.get(null)).entrySet()) {
                Object place = entry.getValue();
                found.put(((String) entry.getKey()).substring("temple_".length()), new Place(
                        new BlockPos((int) field(place, "x"), 0, (int) field(place, "z")), (Direction) field(place, "ahead")));
            }
            return found;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void said(GameTestHelper helper, StoryPlayTests.Traveller t, String key) {
        helper.assertTrue(t.heard(key), "Not told: " + key);
        helper.assertTrue(Language.getInstance().has(key), "No words for " + key);
    }

    @GameTest(template = "empty", batch = "play_temple", timeoutTicks = 8000)
    public static void theTempleRoadIsWalked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        Map<String, Place> places = places();
        helper.assertTrue(places.size() == 6, "Places laid out: " + places.keySet());
        places.values().forEach(p -> force(level, p.middle(), 3));
        Object data = call("temple.TempleStory", "data", new Class<?>[] {ServerLevel.class}, level);
        CompoundTag before = ((CompoundTag) field(data, "tag")).copy();
        helper.startSequence().thenWaitUntil(() -> ticking(level, places.values().stream().map(p -> p.middle().atY(FLOOR))
                .toArray(BlockPos[]::new))).thenExecute(() -> {
            set(data, "tag", new CompoundTag());
            places.forEach((id, p) -> Outposts.of(ModAncient.ACT.id()).stream().filter(s -> s.id().equals("temple_" + id))
                    .findFirst().orElseThrow().builder().accept(new Brush(level, p.middle().getX(), p.middle().getZ()), FLOOR));
        }).thenIdle(5).thenExecute(() -> {
            try {
                walk(helper, level, places);
            } finally {
                set(data, "tag", before);
                ((net.minecraft.world.level.saveddata.SavedData) data).setDirty();
                places.values().forEach(p -> release(level, p.middle(), 3));
            }
        }).thenSucceed();
    }

    private static void walk(GameTestHelper helper, ServerLevel level, Map<String, Place> places) {
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper);
        ServerPlayer player = t.player;
        Class<?>[] travel = {ServerLevel.class, ServerPlayer.class};
        Runnable tick = () -> call("temple.TempleStory", "travel", travel, level, player);

        t.stand(new BlockPos(0, FLOOR + 1, 0));
        t.forget();
        tick.run();
        said(helper, t, SAY + "arrival");

        String[] ids = {"garden", "cavern", "ruins", "forgotten"};
        String[] words = {"garden", "cavern", "ruins", "temple"};
        int[] expected = {3, 7, 5, 3};
        for (int i = 0; i < ids.length; i++) {
            Place p = places.get(ids[i]);
            int y = ids[i].equals("cavern") ? FLOOR - 17 : FLOOR + 1;
            t.stand(p.at(0, 0, y));
            t.forget();
            tick.run();
            said(helper, t, SAY + words[i]);
            if (!ids[i].equals("forgotten"))
                said(helper, t, SAY + words[i] + ".next");
            List<RealmCreature> called = creatures(level, p.middle().atY(FLOOR), 30, null);
            helper.assertTrue(called.size() == expected[i], ids[i] + " creatures: " + called.size());
            for (RealmCreature one : called) {
                // A creature's feet may rest in the petals and grass, which have no shape
                helper.assertTrue(level.noCollision(one), ids[i] + ": " + one.kind().id() + " stuck at "
                        + one.blockPosition().subtract(p.middle().atY(FLOOR)) + inside(level, one, p.middle().atY(FLOOR)));
            }
            called.forEach(RealmCreature::discard);
            t.forget();
            tick.run();
            helper.assertTrue(creatures(level, p.middle().atY(FLOOR), 30, null).isEmpty(), ids[i] + " creatures came twice");
            helper.assertTrue(!t.heard(SAY + words[i]), words[i] + " was told twice");
        }
        Place temple = places.get("forgotten");
        t.stand(temple.at(18, 0, FLOOR + 1));
        t.forget();
        tick.run();
        said(helper, t, SAY + "sanctum");
        said(helper, t, SAY + "sanctum.next");

        // Down into the cavern and back up
        Place cavern = places.get("cavern");
        helper.assertTrue(Walk.reaches(level, cavern.at(-30, 0, FLOOR + 1), 45,
                pos -> pos.getY() == FLOOR - 17 && cavern.along(pos) == 0 && cavern.side(pos) == 0), "No way down into the cavern");
        helper.assertTrue(Walk.reaches(level, cavern.at(0, 0, FLOOR - 17), 45,
                pos -> pos.getY() == FLOOR + 1 && cavern.along(pos) <= -30), "No way up out of the cavern");
        helper.assertTrue(Walk.reaches(level, cavern.at(0, 0, FLOOR - 17), 45,
                pos -> pos.getY() == FLOOR - 17 && cavern.side(pos) == 14), "No way into the Void pocket");
        // Up the stone steps onto the great island
        Place isle = places.get("isles_near");
        helper.assertTrue(Walk.reaches(level, isle.middle().offset(9, FLOOR + 2, 0), 30,
                pos -> pos.getY() == FLOOR + 17 && Math.abs(pos.getX() - isle.middle().getX()) <= 3
                        && Math.abs(pos.getZ() - isle.middle().getZ()) <= 3), "No way up onto the floating island");

        sanctum(helper, level, t, temple);
        t.leave();
    }

    private static List<BlockPos> blocks(ServerLevel level, Place p, net.minecraft.world.level.block.Block block) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(p.at(-28, -13, FLOOR), p.at(34, 13, FLOOR + 10)))
            if (level.getBlockState(pos).is(block))
                found.add(pos.immutable());
        return found;
    }

    private static void sanctum(GameTestHelper helper, ServerLevel level, StoryPlayTests.Traveller t, Place temple) {
        ServerPlayer player = t.player;
        var door = TempleStory.SANCTUM_DOOR.get();
        List<BlockPos> doors = blocks(level, temple, door);
        List<BlockPos> front = doors.stream().filter(p -> temple.along(p) == 8).toList();
        List<BlockPos> back = doors.stream().filter(p -> temple.along(p) == 28).toList();
        helper.assertTrue(front.size() == 21 && back.size() == 21, "Doors: " + front.size() + " and " + back.size());
        BlockPos hall = temple.at(-22, 0, FLOOR + 1);
        java.util.function.Predicate<BlockPos> within = pos -> temple.along(pos) == 18 && temple.side(pos) == 0;
        helper.assertTrue(!Walk.reaches(level, hall, 70, within), "The Sanctum can be entered past a shut door");

        player.getInventory().clearContent();
        t.stand(temple.at(6, 0, FLOOR + 1));
        t.forget();
        interact(t, level, front.get(0));
        helper.assertTrue(level.getBlockState(front.get(0)).is(door), "Opened by hand");
        said(helper, t, "block.necromancy.sanctum_door.locked");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get()));
        interact(t, level, front.get(0));
        helper.assertTrue(front.stream().allMatch(p -> level.getBlockState(p).isAir()), "Part of the door stayed");
        helper.assertTrue(back.stream().allMatch(p -> level.getBlockState(p).is(door)), "The far door opened by itself");
        helper.assertTrue(count(player, ModRealm.DRAGONS_SEAL_KEY.get()) == 1, "The key was used up");
        helper.assertTrue(Walk.reaches(level, hall, 70, within), "The open door cannot be walked through");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        List<BlockPos> murals = blocks(level, temple, TempleStory.MURAL.get());
        helper.assertTrue(murals.size() == 4, "Murals: " + murals.size());
        for (BlockPos mural : murals) {
            int panel = level.getBlockState(mural).getValue(MuralBlock.PANEL) + 1;
            helper.assertTrue(Walk.reaches(level, hall, 70, pos -> pos.distManhattan(mural) == 1), "Mural out of reach " + panel);
            t.forget();
            interact(t, level, mural);
            said(helper, t, "dialogue.necromancy.mural.title");
            said(helper, t, "dialogue.necromancy.mural." + panel);
            said(helper, t, "dialogue.necromancy.mural." + panel + ".sight");
        }

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get()));
        interact(t, level, back.get(0));
        helper.assertTrue(back.stream().allMatch(p -> level.getBlockState(p).isAir()), "The far door stayed");
        helper.assertTrue(Walk.reaches(level, hall, 70, pos -> temple.along(pos) == 31), "No way on past the Sanctum");
    }

    @GameTestGenerator
    public static Collection<TestFunction> theGuardianForgivesOnce() {
        return List.of(BossArena.test("guardian_forgives", 300, arena -> {
            AncientGuardian boss = (AncientGuardian) arena.boss(ModAncient.GUARDIAN.get(), 0, -8);
            boss.setPhaseForTest(3);
            StoryPlayTests.Traveller[] t = {null};
            String[] lines = {"defeat", "forgive1", "forgive2", "forgive3"};
            return tick -> {
                if (tick == 2) {
                    t[0] = new StoryPlayTests.Traveller(arena.helper);
                    Vec3 spot = arena.at(0, 10);
                    t[0].player.moveTo(spot);
                    t[0].forget();
                    boss.hurt(arena.level.damageSources().genericKill(), Float.MAX_VALUE);
                    arena.check(boss.isDeadOrDying(), "It did not fall");
                    arena.check(!t[0].heard("dialogue.necromancy.ancient_guardian.forgive1"), "Forgiven before it fell");
                }
                if (tick == 2 + boss.defeatTicks() + 40) {
                    for (String line : lines) {
                        String key = "dialogue.necromancy.ancient_guardian." + line;
                        arena.check(t[0].times(key) == 1, line + " was said " + t[0].times(key) + " times");
                        arena.check(Language.getInstance().has(key), "No words for " + key);
                    }
                    arena.check(boss.isRemoved(), "The body stayed");
                    t[0].leave();
                    arena.close();
                    arena.helper.succeed();
                }
            };
        }));
    }
}
