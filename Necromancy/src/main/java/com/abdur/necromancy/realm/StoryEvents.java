package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** What the story does on its own in a normal world. */
public final class StoryEvents {
    /** Players this close to the dragon when it falls took part. */
    private static final double DRAGON_RANGE = 300;

    private StoryEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(StoryEvents::dragonFell);
    }

    private static void dragonFell(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon) || !(dragon.level() instanceof ServerLevel level)
                || !level.getGameRules().getBoolean(ModRealm.STORY_EVENTS))
            return;
        for (ServerPlayer player : level.players())
            if (!player.isSpectator() && player.distanceToSqr(dragon) < DRAGON_RANGE * DRAGON_RANGE)
                giveKey(player);
    }

    public static void giveKey(ServerPlayer player) {
        ItemStack key = new ItemStack(ModRealm.DRAGONS_SEAL_KEY.get());
        if (!player.getInventory().add(key))
            player.drop(key, false);
        player.sendSystemMessage(Component.translatable("dialogue.necromancy.seal_broken").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
