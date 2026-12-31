package com.abdur.necromancy.ending;

import com.abdur.necromancy.story.ModStory;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The final choice. Touching the nest offers both endings as lines in the chat; each asks once more before it is done,
 * and only the player who was asked, still standing by the nest within a minute, can answer.
 */
public final class Ending {
    private static final int ANSWER_TICKS = 1200;
    private static final double REACH_SQR = 10 * 10;

    private record Offer(BlockPos nest, long until, int asked) {
    }

    private static final Map<UUID, Offer> OFFERS = new HashMap<>();

    private Ending() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Ending::commands);
        NeoForge.EVENT_BUS.addListener(Ending::name);
        NeoForge.EVENT_BUS.addListener(Ending::tabName);
        NeoForge.EVENT_BUS.addListener(Ending::mark);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (!OFFERS.isEmpty() && event.getServer().getTickCount() % 200 == 0)
                OFFERS.values().removeIf(offer -> event.getServer().overworld().getGameTime() > offer.until());
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent event) -> OFFERS.clear());
    }

    /** A hand on the nest. */
    static void touch(ServerLevel level, BlockPos nest, ServerPlayer player) {
        EndingData data = EndingData.of(level.getServer());
        if (data.chosen != EndingData.NONE) {
            if (data.chosen == EndingData.PURIFIED && player.getUUID().equals(data.chooser))
                callHatchling(level, nest, player, data);
            else
                player.sendSystemMessage(Component.translatable(data.chosen == EndingData.PURIFIED
                        ? "ending.necromancy.done.purified" : "ending.necromancy.done.kept").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!ready(level, nest, player))
            return;
        OFFERS.put(player.getUUID(), new Offer(nest.immutable(), level.getGameTime() + ANSWER_TICKS, EndingData.NONE));
        player.sendSystemMessage(Component.translatable("ending.necromancy.choice").withStyle(ChatFormatting.LIGHT_PURPLE));
        player.sendSystemMessage(button("ending.necromancy.option.purify", "/sealchoice purify", ChatFormatting.AQUA));
        player.sendSystemMessage(button("ending.necromancy.option.keep", "/sealchoice keep", ChatFormatting.DARK_PURPLE));
    }

    /** True when all four relics stand around the nest; otherwise the player is told which are missing. */
    private static boolean ready(ServerLevel level, BlockPos nest, ServerPlayer player) {
        Map<Relic, RelicPedestalBlockEntity> filled = filled(level, nest);
        if (filled.size() == Relic.values().length)
            return true;
        MutableComponent missing = Component.empty();
        boolean first = true;
        for (Relic relic : Relic.values()) {
            if (filled.containsKey(relic))
                continue;
            if (!first)
                missing.append(", ");
            missing.append(relic.item().getDescription());
            first = false;
        }
        player.sendSystemMessage(Component.translatable("ending.necromancy.missing", missing).withStyle(ChatFormatting.GRAY));
        return false;
    }

    private static Map<Relic, RelicPedestalBlockEntity> filled(ServerLevel level, BlockPos nest) {
        Map<Relic, RelicPedestalBlockEntity> found = new EnumMap<>(Relic.class);
        for (RelicPedestalBlockEntity pedestal : pedestals(level, nest)) {
            Relic relic = pedestal.getBlockState().getValue(RelicPedestalBlock.RELIC);
            if (pedestal.relic().is(relic.item()))
                found.put(relic, pedestal);
        }
        return found;
    }

    private static List<RelicPedestalBlockEntity> pedestals(ServerLevel level, BlockPos nest) {
        List<RelicPedestalBlockEntity> found = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(nest.offset(-7, -1, -7), nest.offset(7, 1, 7)))
            if (level.getBlockEntity(pos) instanceof RelicPedestalBlockEntity pedestal)
                found.add(pedestal);
        return found;
    }

    private static Component button(String key, String command, ChatFormatting color) {
        return Component.translatable(key).withStyle(style -> style.withColor(color).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(key + ".hover"))));
    }

    private static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("sealchoice")
                .then(Commands.literal("purify")
                        .executes(context -> ask(context, EndingData.PURIFIED))
                        .then(Commands.literal("confirm").executes(context -> confirm(context, EndingData.PURIFIED))))
                .then(Commands.literal("keep")
                        .executes(context -> ask(context, EndingData.KEPT))
                        .then(Commands.literal("confirm").executes(context -> confirm(context, EndingData.KEPT)))));
    }

    /** The open offer of this player, or null with a word why not. */
    private static Offer offer(ServerPlayer player) {
        Offer offer = OFFERS.get(player.getUUID());
        ServerLevel level = player.serverLevel();
        if (offer == null || level.getGameTime() > offer.until() || player.isSpectator()
                || !level.getBlockState(offer.nest()).is(ModEnding.DRAGON_NEST.get())
                || player.distanceToSqr(offer.nest().getCenter()) > REACH_SQR
                || EndingData.of(level.getServer()).chosen != EndingData.NONE) {
            player.sendSystemMessage(Component.translatable("ending.necromancy.expired").withStyle(ChatFormatting.GRAY));
            return null;
        }
        return offer;
    }

    private static int ask(CommandContext<CommandSourceStack> context, int choice) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Offer offer = offer(player);
        if (offer == null)
            return 0;
        OFFERS.put(player.getUUID(), new Offer(offer.nest(), offer.until(), choice));
        String path = choice == EndingData.PURIFIED ? "purify" : "keep";
        player.sendSystemMessage(Component.translatable("ending.necromancy.warning." + path).withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(button("ending.necromancy.confirm." + path, "/sealchoice " + path + " confirm",
                ChatFormatting.RED));
        return 1;
    }

    private static int confirm(CommandContext<CommandSourceStack> context, int choice) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        Offer offer = offer(player);
        if (offer == null || offer.asked() != choice || !ready(player.serverLevel(), offer.nest(), player))
            return 0;
        OFFERS.remove(player.getUUID());
        choose(player.serverLevel(), offer.nest(), player, choice);
        return 1;
    }

    /** Carries the ending out. Does nothing if this world has already chosen. */
    static void choose(ServerLevel level, BlockPos nest, ServerPlayer player, int choice) {
        MinecraftServer server = level.getServer();
        EndingData data = EndingData.of(server);
        if (data.chosen != EndingData.NONE)
            return;
        data.chosen = choice;
        data.chooser = player.getUUID();
        data.setDirty();
        ModStory.endCorruption(server);
        server.overworld().setWeatherParameters(24000, 0, false, false);
        pillar(level, nest);
        String path = choice == EndingData.PURIFIED ? "purify" : "keep";
        for (ServerPlayer each : server.getPlayerList().getPlayers()) {
            each.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("ending.necromancy.title." + path)));
            each.sendSystemMessage(Component.translatable("ending.necromancy.told." + path, player.getName())
                    .withStyle(choice == EndingData.PURIFIED ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE));
        }
        if (choice == EndingData.PURIFIED) {
            BlockState state = level.getBlockState(nest);
            if (state.is(ModEnding.DRAGON_NEST.get()))
                level.setBlockAndUpdate(nest, state.setValue(DragonNestBlock.HATCHED, true));
            level.playSound(null, nest, SoundEvents.SNIFFER_EGG_HATCH, SoundSource.BLOCKS, 2, .8f);
            callHatchling(level, nest, player, data);
        } else {
            player.refreshDisplayName();
            player.refreshTabListName();
        }
        giveBack(level, nest);
    }

    /** Each relic goes back to whoever laid it down; one whose owner is away waits on its pedestal. */
    private static void giveBack(ServerLevel level, BlockPos nest) {
        for (RelicPedestalBlockEntity pedestal : pedestals(level, nest)) {
            if (pedestal.relic().isEmpty() || pedestal.owner() == null)
                continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(pedestal.owner());
            if (owner != null)
                RelicPedestalBlock.give(owner, pedestal.take());
        }
    }

    private static void pillar(ServerLevel level, BlockPos nest) {
        double x = nest.getX() + .5, z = nest.getZ() + .5;
        for (int y = 1; y <= 40; y++)
            level.sendParticles(ParticleTypes.END_ROD, x, nest.getY() + y * .6, z, 6, .2, .2, .2, .01);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, nest.getY() + 1, z, 200, 3, 1, 3, .1);
        level.playSound(null, nest, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 3, .7f);
        level.playSound(null, nest, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, .5f, 1.3f);
    }

    /** Brings the hatchling to the nest, or a new one if it cannot be found. */
    private static void callHatchling(ServerLevel level, BlockPos nest, ServerPlayer player, EndingData data) {
        BlockPos spot = nest.south();
        if (data.hatchling != null && level.getEntity(data.hatchling) instanceof GuardianHatchling old && old.isAlive()) {
            old.setOrderedToSit(false);
            old.teleportTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5);
            return;
        }
        // One sitting out of sight in another realm is left behind for good
        for (ServerLevel other : level.getServer().getAllLevels()) {
            Entity old = data.hatchling == null ? null : other.getEntity(data.hatchling);
            if (old != null)
                old.discard();
        }
        GuardianHatchling young = ModEnding.HATCHLING.get().create(level);
        if (young == null)
            return;
        data.generation++;
        young.generation = data.generation;
        young.moveTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5, 0, 0);
        young.tame(player);
        young.setPersistenceRequired();
        level.addFreshEntity(young);
        data.hatchling = young.getUUID();
        data.setDirty();
    }

    private static boolean keeper(ServerPlayer player) {
        if (player.getServer() == null)
            return false;
        EndingData data = EndingData.of(player.getServer());
        return data.chosen == EndingData.KEPT && player.getUUID().equals(data.chooser);
    }

    private static void name(PlayerEvent.NameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player && keeper(player))
            event.setDisplayname(Component.translatable("ending.necromancy.keeper", event.getDisplayname())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private static void tabName(PlayerEvent.TabListNameFormat event) {
        if (event.getEntity() instanceof ServerPlayer player && keeper(player))
            event.setDisplayName(player.getDisplayName());
    }

    /** The Keeper's mark: a faint violet shimmer now and then. */
    private static void mark(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 0 || player.isSpectator()
                || player.isInvisible() || !keeper(player))
            return;
        player.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + 1, player.getZ(),
                3, .25, .4, .25, .01);
    }
}
