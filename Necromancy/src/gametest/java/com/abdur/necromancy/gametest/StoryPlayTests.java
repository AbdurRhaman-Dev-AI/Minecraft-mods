package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.frost.FrostStory;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.FrostCastle;
import com.abdur.necromancy.realm.Outposts;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.story.ModStory;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The story played through by a stand-in traveller: rescue, bridge, road, vault, corruption, gates and arrival. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class StoryPlayTests {
    /** A survival player on the server, whose chat can be read back. */
    static final class Traveller {
        final ServerPlayer player;
        private final EmbeddedChannel channel;
        private final List<String> heard = new ArrayList<>();

        Traveller(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "traveller"), false);
            player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
        }

        void stand(BlockPos at) {
            player.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5);
        }

        /** Whether a message with this key arrived since the last call of {@link #forget}. */
        boolean heard(String key) {
            channel.runPendingTasks();
            // The server holds messages back while it ticks, which would hide those of a test that waited a tick
            channel.flush();
            for (Object sent; (sent = channel.readOutbound()) != null;)
                if (sent instanceof ClientboundSystemChatPacket chat)
                    keys(chat.content());
            return heard.contains(key);
        }

        private void keys(Component line) {
            if (line.getContents() instanceof TranslatableContents t)
                heard.add(t.getKey());
        }

        /** How many messages with this key arrived since the last call of {@link #forget}. */
        int times(String key) {
            heard(key);
            return java.util.Collections.frequency(heard, key);
        }

        void forget() {
            heard("");
            heard.clear();
        }

        void leave() {
            player.server.getPlayerList().remove(player);
        }
    }

    static Object call(String type, String name, Class<?>[] types, Object... with) {
        try {
            Method method = Class.forName("com.abdur.necromancy." + type).getDeclaredMethod(name, types);
            method.setAccessible(true);
            return method.invoke(null, with);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static Object field(Object of, String name) {
        try {
            Field field = of.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(of);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void set(Object of, String name, Object value) {
        try {
            Field field = of.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(of, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void force(ServerLevel level, BlockPos at, int chunks) {
        for (int x = -chunks; x <= chunks; x++)
            for (int z = -chunks; z <= chunks; z++)
                level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
    }

    static void release(ServerLevel level, BlockPos at, int chunks) {
        for (int x = -chunks; x <= chunks; x++)
            for (int z = -chunks; z <= chunks; z++)
                level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, false);
    }

    static void ticking(ServerLevel level, BlockPos... spots) {
        for (BlockPos at : spots)
            if (!level.isPositionEntityTicking(at) || !level.areEntitiesLoaded(new ChunkPos(at).toLong()))
                throw new GameTestAssertException("Chunks not ready");
    }

    static List<RealmCreature> creatures(ServerLevel level, BlockPos at, double range, String tag) {
        return level.getEntitiesOfClass(RealmCreature.class, new AABB(at).inflate(range),
                c -> c.isAlive() && (tag == null || c.getTags().contains(tag)));
    }

    /** The blocks a creature overlaps, counted from {@code from}. */
    static String inside(ServerLevel level, net.minecraft.world.entity.Entity one, BlockPos from) {
        AABB box = one.getBoundingBox().deflate(1.0E-7);
        StringBuilder found = new StringBuilder(" box " + box.getXsize() + "x" + box.getYsize() + " in:");
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty())
                found.append(' ').append(level.getBlockState(pos).getBlock().getDescriptionId().replace("block.", ""))
                        .append(pos.subtract(from).toShortString());
        return found.toString();
    }

    // ------------------------------------------------------------------ Luma

    @GameTest(template = "empty", batch = "play_luma", timeoutTicks = 6000)
    public static void lumaIsRescuedTamedAndCalledBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        Outposts.Site site = Outposts.of("frost").stream().filter(s -> s.id().equals("mystic_grove")).findFirst().orElseThrow();
        BlockPos middle = new BlockPos(-3000, 0, 3000);
        force(level, middle, 6);
        BlockPos[] grove = {null};
        helper.startSequence().thenWaitUntil(() -> ticking(level, middle.above(70))).thenExecute(() -> {
            int floor = Outposts.build(new Brush(level, middle.getX(), middle.getZ()), site);
            grove[0] = new BlockPos(middle.getX(), floor, middle.getZ());
        }).thenWaitUntil(() -> ticking(level, grove[0])).thenExecute(() -> {
            Traveller t = new Traveller(helper);
            ServerPlayer player = t.player;
            t.stand(grove[0].offset(0, 1, 12));
            Class<?>[] levelOnly = {ServerLevel.class};
            call("frost.FrostStory", "grove", levelOnly, level);
            var cornered = creatures(level, grove[0], 48, "necromancy_luma_cornered");
            var pack = creatures(level, grove[0], 48, "necromancy_grove_pack");
            helper.assertTrue(cornered.size() == 1 && pack.size() == 3, "Grove: luma " + cornered.size() + ", pack " + pack.size());
            RealmCreature luma = cornered.get(0);
            for (RealmCreature one : pack)
                helper.assertTrue(level.noCollision(one), "A wolf is stuck in blocks at " + one.blockPosition());
            helper.assertTrue(level.noCollision(luma), "Luma is stuck in blocks");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE, 2));
            t.forget();
            player.interactOn(luma, InteractionHand.MAIN_HAND);
            helper.assertTrue(luma.owner() == null && t.heard("frost.necromancy.luma.cornered"), "Tamed while still cornered");
            pack.forEach(RealmCreature::kill);
            call("frost.FrostStory", "grove", levelOnly, level);
            helper.assertTrue(luma.getTags().contains("necromancy_luma_freed"), "Pack dead but Luma not freed");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            player.interactOn(luma, InteractionHand.MAIN_HAND);
            helper.assertTrue(luma.owner() == null, "A stick healed her");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE, 2));
            t.forget();
            player.interactOn(luma, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getUUID().equals(luma.owner()), "The golden apple did not tame her");
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "Apple count " + player.getMainHandItem().getCount());
            helper.assertTrue(t.heard("frost.necromancy.luma.joined") && !luma.isNoAi() && !luma.isInvulnerable(), "Still helpless");

            // Recall while alive brings her over, for nothing
            BlockPos shrine = grove[0].offset(27, 2, 0);
            Class<?>[] recall = {ServerLevel.class, BlockPos.class, ServerPlayer.class};
            player.getInventory().clearContent();
            t.stand(grove[0].offset(20, 1, 12));
            call("frost.Luma", "recall", recall, level, shrine, player);
            helper.assertTrue(luma.isAlive() && luma.distanceTo(player) < 2, "She did not come");

            t.forget();
            luma.kill();
            helper.assertTrue(t.heard("frost.necromancy.luma.fell"), "No word that she fell");
            call("frost.Luma", "recall", recall, level, shrine, player);
            helper.assertTrue(t.heard("frost.necromancy.luma.price") && creatures(level, player.blockPosition(), 16, "necromancy_luma").isEmpty(),
                    "Called back without crystals");
            player.getInventory().add(new ItemStack(ModPrep.FROST_CRYSTAL.get(), 5));
            call("frost.Luma", "recall", recall, level, shrine, player);
            var back = creatures(level, player.blockPosition(), 16, "necromancy_luma");
            helper.assertTrue(back.size() == 1 && player.getUUID().equals(back.get(0).owner()), "Not called back: " + back.size());
            int left = player.getInventory().countItem(ModPrep.FROST_CRYSTAL.get());
            helper.assertTrue(left == 2, "Recall should cost 3, left " + left);
            // With a companion the grove stays empty
            call("frost.FrostStory", "grove", levelOnly, level);
            helper.assertTrue(creatures(level, grove[0], 48, "necromancy_luma_cornered").isEmpty(), "A second Luma appeared");
            back.get(0).discard();
            t.leave();
            release(level, middle, 6);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the Ice Bridge

    @GameTest(template = "empty", batch = "play_bridge", timeoutTicks = 6000)
    public static void theBridgeGolemsAreFoughtOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        RealmSites.ensure(level, Act.FROST);
        BlockPos arena = RealmSites.arena(level, Act.FROST), bridge = arena.offset(0, 1, 48), gate = arena.offset(0, 1, FrostCastle.RADIUS);
        force(level, bridge, 4);
        helper.startSequence().thenWaitUntil(() -> ticking(level, bridge, arena.offset(0, 1, 35))).thenExecute(() -> {
            for (int z = FrostCastle.RADIUS; z <= 58; z++)
                helper.assertTrue(!level.getBlockState(arena.offset(0, 0, z)).isAir(), "Hole in the bridge at z=" + z);
            Traveller t = new Traveller(helper);
            Class<?>[] levelOnly = {ServerLevel.class};
            Object data = call("frost.FrostData", "of", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, level.getServer());
            ((net.minecraft.nbt.CompoundTag) field(data, "done")).remove("gauntlet");
            call("frost.Gauntlet", "clear", new Class<?>[0]);
            Runnable tick = () -> call("frost.Gauntlet", "tick", levelOnly, level);
            String tag = "necromancy_bridge_golem";
            BlockPos far = arena.offset(200, 1, 200);

            // Start it, walk away: it goes back to sleep
            t.stand(bridge);
            t.forget();
            tick.run();
            var golems = creatures(level, arena, 100, tag);
            helper.assertTrue(golems.size() == 2 && t.heard("frost.necromancy.bridge.wake"), "Wave 1 golems: " + golems.size());
            for (RealmCreature golem : golems)
                helper.assertTrue(level.noCollision(golem), "Golem stuck" + inside(level, golem, arena));
            helper.assertTrue(level.getBlockState(gate).is(Blocks.PACKED_ICE), "The gate did not freeze");
            t.stand(far);
            for (int i = 0; i < 19; i++)
                tick.run();
            helper.assertTrue(creatures(level, arena, 100, tag).size() == 2, "Reset too early");
            tick.run();
            helper.assertTrue(creatures(level, arena, 100, tag).isEmpty() && level.getBlockState(gate).isAir(), "No reset after leaving");

            // Again, to the end
            t.stand(bridge);
            int[] waves = {2, 2, 1};
            for (int wave = 0; wave < 3; wave++) {
                tick.run();
                golems = creatures(level, arena, 100, tag);
                helper.assertTrue(golems.size() == waves[wave], "Wave " + (wave + 1) + " has " + golems.size());
                for (RealmCreature golem : golems)
                    helper.assertTrue(level.noCollision(golem), "Golem stuck in wave " + (wave + 1) + inside(level, golem, arena));
                golems.forEach(RealmCreature::kill);
            }
            t.forget();
            tick.run();
            helper.assertTrue(t.heard("frost.necromancy.bridge.open") && level.getBlockState(gate).isAir(), "The gate stayed shut");
            tick.run();
            helper.assertTrue(creatures(level, arena, 100, tag).isEmpty() && level.getBlockState(gate).isAir(), "It woke a second time");
            t.leave();
            release(level, bridge, 4);
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the demon road

    @GameTest(template = "empty", batch = "play_road", timeoutTicks = 8000)
    public static void theDemonRoadSpeaksAndCallsItsKeepers(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        String[] ids = {"crimson_forest", "demon_cavern", "soul_graveyard", "sacred_shrine", "blood_bridge", "demon_tower"};
        List<BlockPos> spots = new ArrayList<>();
        for (String id : ids) {
            BlockPos at = Outposts.where(level, ModDemon.ACT, "story_" + id);
            helper.assertTrue(at != null, "The road was not laid out: " + id);
            spots.add(at);
            force(level, at, 4);
        }
        int[] floors = new int[ids.length];
        helper.startSequence().thenWaitUntil(() -> ticking(level, spots.toArray(BlockPos[]::new))).thenExecute(() -> {
            for (int i = 0; i < ids.length; i++) {
                String id = "story_" + ids[i];
                var site = Outposts.of("demon").stream().filter(s -> s.id().equals(id)).findFirst().orElseThrow();
                floors[i] = Outposts.build(new Brush(level, spots.get(i).getX(), spots.get(i).getZ()), site);
            }
        }).thenIdle(5).thenExecute(() -> {
            Traveller t = new Traveller(helper);
            Class<?>[] travel = {ServerLevel.class, ServerPlayer.class};
            t.stand(new BlockPos(0, floors[0] + 1, 0));
            t.forget();
            call("demon.DemonStory", "travel", travel, level, t.player);
            helper.assertTrue(t.heard("dialogue.necromancy.demon_road.arrival"), "No word at the landing");
            int[] keepers = {0, 3, 3, 0, 3, 0};
            for (int i = 0; i < ids.length; i++) {
                BlockPos at = spots.get(i).atY(floors[i]);
                for (int y : i == 1 ? new int[] {1, -8} : new int[] {1}) {
                    t.stand(at.above(y));
                    t.forget();
                    creatures(level, at, 40, null).forEach(RealmCreature::discard);
                    call("demon.DemonStory", "travel", travel, level, t.player);
                    if (y == 1) {
                        helper.assertTrue(t.heard("dialogue.necromancy.demon_road." + ids[i]), "No message at " + ids[i]);
                        helper.assertTrue(t.heard("dialogue.necromancy.demon_road.next"), "No way onward at " + ids[i]);
                    }
                }
                var called = creatures(level, at, 40, null);
                helper.assertTrue(called.size() == keepers[i], ids[i] + " keepers: " + called.size());
                for (RealmCreature one : called)
                    helper.assertTrue(level.noCollision(one), ids[i] + ": keeper stuck in blocks, " + one.kind().id() + " at "
                            + one.blockPosition().subtract(at) + inside(level, one, at));
                called.forEach(RealmCreature::discard);
                t.forget();
                call("demon.DemonStory", "travel", travel, level, t.player);
                helper.assertTrue(creatures(level, at, 40, null).isEmpty() && !t.heard("dialogue.necromancy.demon_road." + ids[i]),
                        ids[i] + " repeated itself");
            }
            t.leave();
            spots.forEach(at -> release(level, at, 4));
        }).thenSucceed();
    }

    // ------------------------------------------------------------------ the Vault, corruption

    private static Object storyData(ServerLevel level) {
        return call("story.StoryData", "of", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, level.getServer());
    }

    static void interact(Traveller t, ServerLevel level, BlockPos pos) {
        t.player.gameMode.useItemOn(t.player, level, t.player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false));
    }

    static int count(ServerPlayer player, net.minecraft.world.item.Item item) {
        return player.getInventory().countItem(item);
    }

    @GameTest(template = "empty", batch = "play_vault", timeoutTicks = 3000)
    public static void theKeyOpensTheVaultAndTheChestGivesOneCodex(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getGameRules().getRule(ModRealm.STORY_EVENTS).set(true, level.getServer());
        BlockPos middle = new BlockPos(-5000, 0, -5000);
        force(level, middle, 4);
        call("story.Vault", "build", new Class<?>[] {ServerLevel.class, BlockPos.class}, level, middle);
        List<BlockPos> doors = new ArrayList<>(), chests = new ArrayList<>(), lecterns = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(middle.getX() - 12, level.getMinBuildHeight(), middle.getZ() - 20,
                middle.getX() + 12, 20, middle.getZ() + 50)) {
            var state = level.getBlockState(pos);
            if (state.is(ModStory.VAULT_DOOR.get()))
                doors.add(pos.immutable());
            else if (state.is(ModStory.SEALED_CHEST.get()))
                chests.add(pos.immutable());
            else if (state.is(Blocks.LECTERN))
                lecterns.add(pos.immutable());
        }
        helper.assertTrue(doors.size() == 12 && chests.size() == 1 && lecterns.size() == 5,
                "Doors " + doors.size() + ", chests " + chests.size() + ", lecterns " + lecterns.size());
        for (BlockPos pos : lecterns) {
            helper.assertTrue(level.getBlockState(pos).getValue(LecternBlock.HAS_BOOK), "Empty lectern");
            var book = ((LecternBlockEntity) level.getBlockEntity(pos)).getBook().get(DataComponents.WRITTEN_BOOK_CONTENT);
            helper.assertTrue(book != null && book.pages().size() == 3, "Bad lore book");
            book.getPages(false).forEach(page -> written(helper, page));
        }
        new ItemStack(ModStory.CODEX.get()).get(DataComponents.WRITTEN_BOOK_CONTENT).getPages(false)
                .forEach(page -> written(helper, page));

        Traveller t = new Traveller(helper);
        BlockPos door = doors.get(0), chest = chests.get(0);
        t.stand(door.south());
        interact(t, level, door);
        helper.assertTrue(level.getBlockState(door).is(ModStory.VAULT_DOOR.get()), "Opened by hand");
        interact(t, level, chest);
        helper.assertTrue(count(t.player, ModStory.CODEX.get()) == 0, "Codex without the key");
        t.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get()));
        interact(t, level, door);
        for (BlockPos pos : doors)
            helper.assertTrue(level.getBlockState(pos).isAir(), "Part of the door stayed");
        helper.assertTrue(count(t.player, ModRealm.DRAGONS_SEAL_KEY.get()) == 1, "The key was used up");
        BlockPos taken = lecterns.get(0);
        ((LecternBlockEntity) level.getBlockEntity(taken)).clearContent();
        LecternBlock.resetBookState(null, level, taken, level.getBlockState(taken), false);
        t.stand(chest.south());
        interact(t, level, chest);
        interact(t, level, chest);
        helper.assertTrue(count(t.player, ModStory.CODEX.get()) == 1, "Codex count " + count(t.player, ModStory.CODEX.get()));
        helper.assertTrue(level.getBlockState(taken).getValue(LecternBlock.HAS_BOOK), "Lore book not put back");
        t.leave();
        release(level, middle, 4);
        helper.succeed();
    }

    private static void written(GameTestHelper helper, Component page) {
        helper.assertTrue(page.getContents() instanceof TranslatableContents t && Language.getInstance().has(t.getKey()),
                "Page without text: " + page);
    }

    @GameTest(template = "empty", batch = "play_story", timeoutTicks = 2000)
    public static void theDragonStartsTheCorruption(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().getRule(ModRealm.STORY_EVENTS).set(true, level.getServer());
        Object data = storyData(level);
        set(data, "stage", 0);
        set(data, "restored", false);
        set(data, "vault", null);
        set(data, "built", false);
        Traveller t = new Traveller(helper);
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.moveTo(t.player.position());
        t.forget();
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(dragon, level.damageSources().generic()));
        helper.assertTrue((int) field(data, "stage") == 1 && field(data, "vault") != null, "Dragon: no stage 1 or vault");
        helper.assertTrue(t.heard("story.necromancy.stage.1") && t.heard("story.necromancy.vault.calls"), "Nothing told");
        helper.assertTrue(count(t.player, ModRealm.DRAGONS_SEAL_KEY.get()) == 1, "No key");

        // A queen dying outside her realm does not count
        FrostQueen queen = ModBosses.FROST_QUEEN.get().create(level);
        queen.setPhaseForTest(3);
        NeoForge.EVENT_BUS.post(new LivingDeathEvent(queen, level.damageSources().generic()));
        helper.assertTrue((int) field(data, "stage") == 1, "An overworld queen advanced the story");

        // The later steps themselves; the realms they need are not part of the test server
        Class<?>[] step = {net.minecraft.server.MinecraftServer.class, int.class};
        for (int stage : new int[] {2, 3, 2, 4}) {
            call("story.Progress", "advance", step, level.getServer(), stage);
            helper.assertTrue(t.heard("story.necromancy.stage." + stage), "No line for stage " + stage);
        }
        helper.assertTrue((int) field(data, "stage") == 4, "Stage " + field(data, "stage"));
        // Living through every stage
        for (int stage = 1; stage <= 4; stage++) {
            set(data, "stage", stage);
            call("story.Corruption", "spell", new Class<?>[] {ServerPlayer.class, int.class}, t.player, stage);
            for (int tick = 10; tick <= 400; tick += 10) {
                t.player.tickCount = tick;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(t.player));
            }
        }
        call("story.Progress", "restore", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, level.getServer());
        helper.assertTrue((boolean) field(data, "restored") && t.heard("story.necromancy.restored"), "Not restored");

        // The key points to the Vault, and coming near builds it
        set(data, "built", false);
        BlockPos vault = (BlockPos) field(data, "vault");
        force(level, vault, 4);
        ItemStack key = new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get());
        t.player.setItemInHand(InteractionHand.MAIN_HAND, key);
        t.stand(vault.atY(-50).south(60));
        t.player.tickCount = 400;
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(t.player));
        helper.assertTrue((boolean) field(data, "built"), "The Vault was not built");
        set(data, "stage", 0);
        set(data, "restored", false);
        set(data, "vault", null);
        set(data, "built", false);
        t.leave();
        release(level, vault, 4);
        helper.succeed();
    }

    // ------------------------------------------------------------------ the gate and arrival

    @GameTest(template = "empty", batch = "play_gate")
    public static void aWornInfernalKatanaStillOpensTheAncientGate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(ModAncient.ACT.needs().get() == ModDemon.INFERNAL_KATANA.get(), "The gate asks for something else");
        BlockPos corner = helper.absolutePos(BlockPos.ZERO).above(8);
        for (int x = 0; x < 2; x++) {
            level.setBlockAndUpdate(corner.offset(x, -1, 0), Blocks.MOSS_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(x, 3, 0), Blocks.GOLD_BLOCK.defaultBlockState());
        }
        for (int y = 0; y < 3; y++) {
            level.setBlockAndUpdate(corner.offset(-1, y, 0), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(corner.offset(2, y, 0), Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
        }
        Traveller t = new Traveller(helper);
        t.stand(corner.south(2));
        t.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get()));
        BlockPos base = corner.below();
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(base), Direction.UP, base, false);
        t.player.gameMode.useItemOn(t.player, level, t.player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(level.getBlockState(corner).isAir(), "Opened without the katana");
        ItemStack blade = new ItemStack(ModDemon.INFERNAL_KATANA.get());
        blade.setDamageValue(blade.getMaxDamage() / 2);
        t.player.getInventory().add(blade);
        t.player.gameMode.useItemOn(t.player, level, t.player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(level.getBlockState(corner).is(ModAncient.ACT.portal().get()), "A worn katana did not open it");
        helper.assertTrue(count(t.player, ModDemon.INFERNAL_KATANA.get()) == 1, "The katana was taken");
        t.leave();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "play_arrive", timeoutTicks = 8000)
    public static void arrivingTellsTheWayToTheVillage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Act real : List.of(Act.FROST, ModDemon.ACT, ModAncient.ACT)) {
            RealmSites.ensure(level, real);
            // The test server has no realms, so for a moment its own world stands in for this one
            Act here = new Act(real.id(), level.dimension(), real.portal(), real.bottom(), real.side(), real.top(), real.needs(),
                    real.arena(), real.throne(), real.boss(), real.village());
            Traveller t = new Traveller(helper);
            t.forget();
            Act.all().add(0, here);
            try {
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerChangedDimensionEvent(t.player, net.minecraft.world.level.Level.NETHER,
                        level.dimension()));
                t.player.tickCount = 20;
                NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(t.player));
            } finally {
                Act.all().remove(here);
            }
            helper.assertTrue(t.heard("compass.necromancy.village") && t.heard("compass.necromancy.arena"), "No way told in " + real.id());
            t.leave();
        }
        helper.succeed();
    }
}
