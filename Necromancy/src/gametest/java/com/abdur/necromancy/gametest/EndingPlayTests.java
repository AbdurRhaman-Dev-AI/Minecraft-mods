package com.abdur.necromancy.gametest;

import static com.abdur.necromancy.gametest.StoryPlayTests.*;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.ending.DragonNestBlock;
import com.abdur.necromancy.ending.EndingData;
import com.abdur.necromancy.ending.GuardianHatchling;
import com.abdur.necromancy.ending.ModEnding;
import com.abdur.necromancy.ending.Relic;
import com.abdur.necromancy.ending.RelicPedestalBlock;
import com.abdur.necromancy.ending.RelicPedestalBlockEntity;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The ending played through in a Vault's hall: the pedestals, the choice and both of its ends. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class EndingPlayTests {
    private record Hall(BlockPos nest, Map<Relic, BlockPos> pedestals) {
    }

    private static Hall find(GameTestHelper helper, ServerLevel level, BlockPos middle) {
        BlockPos nest = null;
        Map<Relic, BlockPos> pedestals = new EnumMap<>(Relic.class);
        for (BlockPos pos : BlockPos.betweenClosed(middle.getX() - 12, level.getMinBuildHeight(), middle.getZ() - 20,
                middle.getX() + 12, 20, middle.getZ() + 20)) {
            var state = level.getBlockState(pos);
            if (state.is(ModEnding.DRAGON_NEST.get()))
                nest = pos.immutable();
            else if (state.is(ModEnding.RELIC_PEDESTAL.get()))
                pedestals.put(state.getValue(RelicPedestalBlock.RELIC), pos.immutable());
        }
        helper.assertTrue(nest != null && pedestals.size() == 4, "Nest " + nest + ", pedestals " + pedestals.keySet());
        return new Hall(nest, pedestals);
    }

    private static Hall vault(GameTestHelper helper, ServerLevel level, BlockPos middle) {
        force(level, middle, 3);
        call("story.Vault", "build", new Class<?>[] {ServerLevel.class, BlockPos.class}, level, middle);
        return find(helper, level, middle);
    }

    private static RelicPedestalBlockEntity pedestal(ServerLevel level, Hall hall, Relic relic) {
        return (RelicPedestalBlockEntity) level.getBlockEntity(hall.pedestals().get(relic));
    }

    /** A relic as a player would bring it: worn, named and enchanted. */
    private static ItemStack treasured(ServerLevel level, Relic relic) {
        ItemStack stack = new ItemStack(relic.item());
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Mine " + relic));
        stack.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 3);
        if (stack.isDamageableItem())
            stack.setDamageValue(7);
        return stack;
    }

    private static void lay(StoryPlayTests.Traveller t, ServerLevel level, Hall hall, Relic relic, ItemStack stack) {
        t.player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        interact(t, level, hall.pedestals().get(relic));
    }

    private static boolean carries(ServerPlayer player, ItemStack wanted) {
        return player.getInventory().items.stream().anyMatch(held -> ItemStack.matches(held, wanted))
                || player.getInventory().armor.stream().anyMatch(held -> ItemStack.matches(held, wanted));
    }

    private static void touch(StoryPlayTests.Traveller t, ServerLevel level, Hall hall) {
        t.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        t.player.getInventory().selected = 8;
        t.player.getInventory().setItem(8, ItemStack.EMPTY);
        t.stand(hall.nest().south(2));
        interact(t, level, hall.nest());
    }

    private static void command(StoryPlayTests.Traveller t, String command) {
        t.player.server.getCommands().performPrefixedCommand(t.player.createCommandSourceStack(), command);
    }

    private static List<GuardianHatchling> hatchlings(ServerLevel level, Hall hall) {
        return level.getEntitiesOfClass(GuardianHatchling.class, new AABB(hall.nest()).inflate(30), GuardianHatchling::isAlive);
    }

    /** What the ending and the story keep in the world, to be put back afterwards. */
    private static Runnable remember(ServerLevel level) {
        EndingData ending = EndingData.of(level.getServer());
        Object story = call("story.StoryData", "of", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, level.getServer());
        String[] endingFields = {"chosen", "chooser", "hatchling", "generation"};
        String[] storyFields = {"stage", "restored", "vault", "built", "relics"};
        Object[] kept = new Object[9];
        for (int i = 0; i < 4; i++)
            kept[i] = field(ending, endingFields[i]);
        for (int i = 0; i < 5; i++)
            kept[4 + i] = field(story, storyFields[i]);
        return () -> {
            for (int i = 0; i < 4; i++)
                set(ending, endingFields[i], kept[i]);
            for (int i = 0; i < 5; i++)
                set(story, storyFields[i], kept[4 + i]);
            ending.setDirty();
            ((SavedData) story).setDirty();
        };
    }

    private static void undecided(ServerLevel level) {
        EndingData ending = EndingData.of(level.getServer());
        set(ending, "chosen", EndingData.NONE);
        set(ending, "chooser", null);
        set(ending, "hatchling", null);
    }

    @GameTest(template = "empty", batch = "play_pedestals", timeoutTicks = 3000)
    public static void eachPedestalTakesItsOwnRelicAndGivesItBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = new BlockPos(-7000, 0, -7000);
        Hall hall = vault(helper, level, middle);
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper);
        ServerPlayer player = t.player;
        for (Relic relic : Relic.values()) {
            BlockPos at = hall.pedestals().get(relic);
            t.stand(at.south());
            for (Relic other : Relic.values()) {
                if (other == relic)
                    continue;
                player.getInventory().clearContent();
                lay(t, level, hall, relic, new ItemStack(other.item()));
                helper.assertTrue(pedestal(level, hall, relic).relic().isEmpty() && count(player, other.item()) == 1,
                        relic + " took " + other);
            }
            player.getInventory().clearContent();
            lay(t, level, hall, relic, new ItemStack(Items.STICK));
            helper.assertTrue(pedestal(level, hall, relic).relic().isEmpty(), relic + " took a stick");

            ItemStack mine = treasured(level, relic);
            player.getInventory().clearContent();
            lay(t, level, hall, relic, mine);
            helper.assertTrue(ItemStack.matches(pedestal(level, hall, relic).relic(), mine) && count(player, relic.item()) == 0,
                    relic + " was not laid down");
            // Through a save and a load
            var registries = level.registryAccess();
            CompoundTag saved = pedestal(level, hall, relic).saveWithoutMetadata(registries);
            RelicPedestalBlockEntity read = new RelicPedestalBlockEntity(at, level.getBlockState(at));
            read.loadWithComponents(saved, registries);
            helper.assertTrue(ItemStack.matches(read.relic(), mine), relic + " changed when saved");

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            interact(t, level, at);
            helper.assertTrue(pedestal(level, hall, relic).relic().isEmpty() && carries(player, mine), relic + " did not come back");
            helper.assertTrue(Walk.reaches(level, hall.nest().atY(hall.nest().getY()).south(20), 40,
                    pos -> pos.distManhattan(at) == 1), relic + " pedestal out of reach");
        }
        t.leave();
        release(level, middle, 3);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "play_ending_purify", timeoutTicks = 3000)
    public static void thePurifyingEnding(GameTestHelper helper) {
        ending(helper, new BlockPos(-7400, 0, -7000), EndingData.PURIFIED, "purify", "keep");
    }

    @GameTest(template = "empty", batch = "play_ending_keep", timeoutTicks = 3000)
    public static void theKeepersEnding(GameTestHelper helper) {
        ending(helper, new BlockPos(-7800, 0, -7000), EndingData.KEPT, "keep", "purify");
    }

    private static void ending(GameTestHelper helper, BlockPos middle, int choice, String path, String other) {
        ServerLevel level = helper.getLevel();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
        Runnable restore = remember(level);
        undecided(level);
        Hall hall = vault(helper, level, middle);
        helper.startSequence().thenWaitUntil(() -> ticking(level, hall.nest(), hall.nest().south())).thenExecute(() -> {
            try {
                play(helper, level, middle, hall, choice, path, other);
            } finally {
                hatchlings(level, hall).forEach(GuardianHatchling::discard);
                restore.run();
                release(level, middle, 3);
            }
        }).thenSucceed();
    }

    private static void play(GameTestHelper helper, ServerLevel level, BlockPos middle, Hall hall, int choice, String path, String other) {
        var server = level.getServer();
        EndingData data = EndingData.of(server);
        Object story = call("story.StoryData", "of", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, server);
        set(story, "restored", false);
        StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper), friend = new StoryPlayTests.Traveller(helper);
        ServerPlayer player = t.player;
        Map<Relic, ItemStack> laid = new EnumMap<>(Relic.class);
        for (Relic relic : Relic.values())
            laid.put(relic, treasured(level, relic));
        // Three relics, one of them a friend's: not enough
        for (Relic relic : new Relic[] {Relic.CROWN, Relic.KATANA, Relic.HEART}) {
            StoryPlayTests.Traveller who = relic == Relic.HEART ? friend : t;
            who.stand(hall.pedestals().get(relic).south());
            lay(who, level, hall, relic, laid.get(relic));
        }
        t.forget();
        touch(t, level, hall);
        helper.assertTrue(t.heard("ending.necromancy.missing") && !t.heard("ending.necromancy.choice"), "Offered with three");
        command(t, "sealchoice " + path);
        command(t, "sealchoice " + path + " confirm");
        helper.assertTrue(data.chosen() == EndingData.NONE, "Chosen with three relics");

        t.stand(hall.pedestals().get(Relic.CORE).south());
        lay(t, level, hall, Relic.CORE, laid.get(Relic.CORE));
        t.forget();
        touch(t, level, hall);
        helper.assertTrue(t.heard("ending.necromancy.choice") && t.heard("ending.necromancy.option.purify")
                && t.heard("ending.necromancy.option.keep"), "No choice offered");
        command(t, "sealchoice " + path + " confirm");
        helper.assertTrue(data.chosen() == EndingData.NONE, "Chosen without being asked twice");
        command(t, "sealchoice " + other);
        command(t, "sealchoice " + path + " confirm");
        helper.assertTrue(data.chosen() == EndingData.NONE, "Confirming one ending after asking for the other");
        command(t, "sealchoice " + path);
        helper.assertTrue(t.heard("ending.necromancy.warning." + path), "No warning");
        command(friend, "sealchoice " + path + " confirm");
        t.stand(hall.nest().south(14));
        command(t, "sealchoice " + path + " confirm");
        helper.assertTrue(data.chosen() == EndingData.NONE && t.heard("ending.necromancy.expired"), "Chosen from afar");

        t.stand(hall.nest().south(2));
        t.forget();
        player.getInventory().clearContent();
        friend.player.getInventory().clearContent();
        command(t, "sealchoice " + path + " confirm");
        helper.assertTrue(data.chosen() == choice && player.getUUID().equals(field(data, "chooser")), "Not chosen");
        helper.assertTrue(t.heard("ending.necromancy.told." + path) && t.heard("story.necromancy.restored"), "Nothing told");
        for (String key : new String[] {"ending.necromancy.title." + path, "ending.necromancy.told." + path,
                "ending.necromancy.warning." + path, "ending.necromancy.confirm." + path})
            helper.assertTrue(Language.getInstance().has(key), "No words for " + key);
        helper.assertTrue((boolean) field(story, "restored"), "The corruption goes on");
        for (Relic relic : Relic.values()) {
            ServerPlayer owner = relic == Relic.HEART ? friend.player : player;
            helper.assertTrue(pedestal(level, hall, relic).relic().isEmpty() && carries(owner, laid.get(relic)),
                    relic + " did not go back to its owner");
        }
        CompoundTag saved = data.save(new CompoundTag(), level.registryAccess());
        helper.assertTrue(saved.getInt("Chosen") == choice && saved.getUUID("Chooser").equals(player.getUUID()), "Not saved");

        // Once per world
        int second = choice == EndingData.PURIFIED ? EndingData.KEPT : EndingData.PURIFIED;
        try {
            var choose = Class.forName("com.abdur.necromancy.ending.Ending", false, EndingPlayTests.class.getClassLoader())
                    .getDeclaredMethod("choose", ServerLevel.class, BlockPos.class, ServerPlayer.class, int.class);
            choose.setAccessible(true);
            choose.invoke(null, level, hall.nest(), friend.player, second);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        friend.forget();
        touch(friend, level, hall);
        command(friend, "sealchoice " + other);
        command(friend, "sealchoice " + other + " confirm");
        helper.assertTrue(data.chosen() == choice && !friend.heard("ending.necromancy.choice"), "A second choice");
        helper.assertTrue(friend.heard(choice == EndingData.PURIFIED ? "ending.necromancy.done.purified" : "ending.necromancy.done.kept"),
                "No word that it is done");

        boolean hatched = level.getBlockState(hall.nest()).getValue(DragonNestBlock.HATCHED);
        List<GuardianHatchling> young = hatchlings(level, hall);
        if (choice == EndingData.PURIFIED) {
            helper.assertTrue(hatched && young.size() == 1, "Hatched " + hatched + ", hatchlings " + young.size());
            GuardianHatchling one = young.get(0);
            helper.assertTrue(player.getUUID().equals(one.getOwnerUUID()), "Not the chooser's");
            helper.assertTrue(level.noCollision(one, one.getBoundingBox().move(0, .1, 0)), "The hatchling is stuck");
            touch(t, level, hall);
            helper.assertTrue(hatchlings(level, hall).equals(young), "Touching the nest made another");
            one.discard();
            touch(t, level, hall);
            helper.assertTrue(hatchlings(level, hall).size() == 1, "A lost hatchling cannot be called again");
        } else {
            helper.assertTrue(!hatched && young.isEmpty(), "Something hatched for the Keeper");
            helper.assertTrue(Language.getInstance().has("ending.necromancy.keeper")
                    && player.getDisplayName().getString().contains("Keeper of the Dimensions"),
                    "Not named Keeper: " + player.getDisplayName().getString());
        }

        t.leave();
        friend.leave();
    }

    @GameTest(template = "empty", batch = "play_old_vault", timeoutTicks = 3000)
    public static void anOlderVaultIsGivenItsPedestals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Runnable restore = remember(level);
        BlockPos middle = new BlockPos(-8200, 0, -7000);
        Hall hall = vault(helper, level, middle);
        try {
            // As the hall was before there were pedestals
            hall.pedestals().values().forEach(pos -> level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            level.setBlockAndUpdate(hall.nest(), Blocks.AIR.defaultBlockState());
            Object story = call("story.StoryData", "of", new Class<?>[] {net.minecraft.server.MinecraftServer.class}, level.getServer());
            set(story, "vault", middle);
            set(story, "built", true);
            set(story, "relics", false);
            StoryPlayTests.Traveller t = new StoryPlayTests.Traveller(helper);
            t.stand(middle.atY(-50).south(60));
            t.player.tickCount = 400;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(t.player));
            helper.assertTrue((boolean) field(story, "relics"), "The old Vault was not looked after");
            Hall now = find(helper, level, middle);
            helper.assertTrue(now.equals(hall), "The pedestals came back somewhere else");

            // Adding them again leaves what lies on them
            t.stand(now.pedestals().get(Relic.CROWN).south());
            ItemStack mine = treasured(level, Relic.CROWN);
            lay(t, level, now, Relic.CROWN, mine);
            set(story, "relics", false);
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(t.player));
            helper.assertTrue(ItemStack.matches(pedestal(level, now, Relic.CROWN).relic(), mine), "A relic was wiped");
            t.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            interact(t, level, now.pedestals().get(Relic.CROWN));
            t.leave();
        } finally {
            restore.run();
            release(level, middle, 3);
        }
        helper.succeed();
    }
}
