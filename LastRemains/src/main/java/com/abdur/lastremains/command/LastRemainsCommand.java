package com.abdur.lastremains.command;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.DeathHistorySavedData;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = LastRemainsMod.MODID)
public final class LastRemainsCommand {
    private LastRemainsCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("lastremains")
                .then(Commands.literal("list").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    List<DeathHistorySavedData.Entry> entries =
                            DeathHistorySavedData.get(player.getServer()).getEntries(player.getUUID());
                    if (entries.isEmpty()) {
                        ctx.getSource().sendSuccess(
                                () -> Component.translatable("command.lastremains.empty").withStyle(ChatFormatting.GRAY),
                                false
                        );
                        return 0;
                    }
                    ctx.getSource().sendSuccess(
                            () -> Component.translatable("command.lastremains.header", entries.size())
                                    .withStyle(ChatFormatting.GOLD),
                            false
                    );
                    int shown = Math.min(entries.size(), 5);
                    for (int i = 0; i < shown; i++) {
                        DeathHistorySavedData.Entry e = entries.get(i);
                        int idx = i + 1;
                        ctx.getSource().sendSuccess(
                                () -> Component.literal(String.format(
                                        "  #%d: %d, %d, %d (%s)",
                                        idx, e.pos().getX(), e.pos().getY(), e.pos().getZ(), e.dimension()
                                )).withStyle(ChatFormatting.AQUA),
                                false
                        );
                    }
                    return shown;
                }))
                .then(Commands.literal("info").executes(ctx -> {
                    ctx.getSource().sendSuccess(
                            () -> Component.literal(String.format(
                                    "Last Remains: enabled=%s, access=%s (%ds), decay=%d/%dm, grave=%dm",
                                    CorpseConfig.isEnabled(),
                                    CorpseConfig.getAccessMode(),
                                    CorpseConfig.getLootProtectionSeconds(),
                                    CorpseConfig.getDecayStage2Minutes(),
                                    CorpseConfig.getDecayStage3Minutes(),
                                    CorpseConfig.getCorpseLifetimeMinutes()
                            )).withStyle(ChatFormatting.YELLOW),
                            false
                    );
                    return 1;
                })));
    }
}
