package com.abdur.lastremains.network;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.inventory.CorpseMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server-bound action packets for the Last Remains recovery GUI.
 */
public final class CorpsePayloads {
    private CorpsePayloads() {
    }

    public record TakeAllPayload(int containerId) implements CustomPacketPayload {
        public static final Type<TakeAllPayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "take_all"));
        public static final StreamCodec<ByteBuf, TakeAllPayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, TakeAllPayload::containerId, TakeAllPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(TakeAllPayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer sp
                        && sp.containerMenu instanceof CorpseMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.handleTakeAll(sp);
                }
            });
        }
    }

    public record BuryCorpsePayload(int containerId) implements CustomPacketPayload {
        public static final Type<BuryCorpsePayload> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "bury_corpse"));
        public static final StreamCodec<ByteBuf, BuryCorpsePayload> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, BuryCorpsePayload::containerId, BuryCorpsePayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public static void handle(BuryCorpsePayload payload, IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer sp
                        && sp.containerMenu instanceof CorpseMenu menu
                        && menu.containerId == payload.containerId()) {
                    menu.handleBury(sp);
                }
            });
        }
    }
}
