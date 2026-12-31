package com.abdur.necromancy.story;

import com.abdur.necromancy.boss.AncientGuardian;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.demon.DemonGeneral;
import com.abdur.necromancy.registry.ModAncient;
import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * What moves the story on: the dragon's fall, each sovereign's last fall, and the Seal Key pointing to the Vault in the
 * Overworld. Nothing happens while the story events game rule is off.
 */
final class Progress {
    /** The Vault is built when somebody first comes this close. */
    private static final double BUILD_RANGE = 96;

    private Progress() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Progress::fell);
        NeoForge.EVENT_BUS.addListener(Progress::useKey);
        NeoForge.EVENT_BUS.addListener(Progress::approach);
    }

    private static void fell(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !level.getGameRules().getBoolean(ModRealm.STORY_EVENTS))
            return;
        MinecraftServer server = level.getServer();
        if (dead instanceof EnderDragon) {
            dragonFallen(server);
            return;
        }
        // Only a sovereign's last form, in its own realm, counts: not an echo, a shade or a test in another world
        if (!(dead instanceof BossEntity boss) || boss.phase() != 3 || boss.isEcho())
            return;
        if (boss instanceof FrostQueen && level.dimension() == ModRealm.FROST_REALM)
            advance(server, 2);
        else if (boss instanceof DemonGeneral && level.dimension() == ModDemon.DEMON_REALM)
            advance(server, 3);
        else if (boss instanceof AncientGuardian && level.dimension() == ModAncient.ANCIENT_REALM)
            advance(server, 4);
        else if (boss instanceof VoidLeviathan && level.dimension() == ModVoid.VOID_REALM)
            coreWon(server);
    }

    /** Stage 1, and the Vault gets its place. Does nothing the second time. */
    private static void dragonFallen(MinecraftServer server) {
        StoryData data = StoryData.of(server);
        if (data.vault == null) {
            data.vault = Vault.choose(server.overworld());
            data.setDirty();
            tellAll(server, "story.necromancy.vault.calls", ChatFormatting.LIGHT_PURPLE);
        }
        advance(server, 1);
    }

    private static void advance(MinecraftServer server, int stage) {
        StoryData data = StoryData.of(server);
        if (data.restored || data.stage >= stage)
            return;
        data.stage = stage;
        data.setDirty();
        tellAll(server, "story.necromancy.stage." + stage, ChatFormatting.DARK_PURPLE);
    }

    /**
     * The last sovereign is down. The corruption holds at its worst until the Vault's choice is made, so the player is
     * told where to take the Core.
     */
    private static void coreWon(MinecraftServer server) {
        StoryData data = StoryData.of(server);
        if (data.restored)
            return;
        if (data.stage < 4) {
            data.stage = 4;
            data.setDirty();
        }
        tellAll(server, "story.necromancy.core", ChatFormatting.AQUA);
    }

    /** The choice is made and the Overworld is quiet again. */
    static void restore(MinecraftServer server) {
        StoryData data = StoryData.of(server);
        if (data.restored)
            return;
        data.restored = true;
        data.setDirty();
        tellAll(server, "story.necromancy.restored", ChatFormatting.AQUA);
    }

    private static void tellAll(MinecraftServer server, String key, ChatFormatting color) {
        server.getPlayerList().broadcastSystemMessage(Component.translatable(key).withStyle(color), false);
    }

    /**
     * In the Overworld the Seal Key pulls towards the Vault. Holding the key is proof that the dragon has fallen, so this
     * also serves worlds where that happened before the Vault existed. Opening a portal frame is not touched.
     */
    private static void useKey(PlayerInteractEvent.RightClickItem event) {
        if (!event.getItemStack().is(ModRealm.DRAGONS_SEAL_KEY.get()) || !(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !level.getGameRules().getBoolean(ModRealm.STORY_EVENTS))
            return;
        dragonFallen(level.getServer());
        Vault.point(level, player, StoryData.of(level.getServer()));
        player.getCooldowns().addCooldown(ModRealm.DRAGONS_SEAL_KEY.get(), 30);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static void approach(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || player.isSpectator()
                || !(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
            return;
        StoryData data = StoryData.of(level.getServer());
        if (data.vault == null || data.built && data.relics)
            return;
        double x = player.getX() - data.vault.getX(), z = player.getZ() - (data.vault.getZ() + Vault.ENTRANCE);
        if (x * x + z * z > BUILD_RANGE * BUILD_RANGE)
            return;
        // A Vault built before the pedestals existed only needs them added
        if (data.built)
            Vault.furnish(level, data.vault);
        else
            Vault.build(level, data.vault);
        data.built = true;
        data.relics = true;
        data.setDirty();
    }
}
