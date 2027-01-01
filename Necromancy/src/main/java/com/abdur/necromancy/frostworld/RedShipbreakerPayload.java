package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.NecromancyMod;
import io.netty.buffer.ByteBuf;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Syncs whether an Aquamirae Shipbreaker event UUID should render and behave
 * as the blazing Crimson (Red-Light) destructive variant.
 */
public record RedShipbreakerPayload(UUID eventId, boolean active) implements CustomPacketPayload {
    public static final Type<RedShipbreakerPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "red_shipbreaker"));

    public static final StreamCodec<ByteBuf, RedShipbreakerPayload> CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, RedShipbreakerPayload::eventId,
            ByteBufCodecs.BOOL, RedShipbreakerPayload::active,
            RedShipbreakerPayload::new
    );

    @Override
    public Type<RedShipbreakerPayload> type() {
        return TYPE;
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent event) ->
                event.registrar("1").optional().playToClient(TYPE, CODEC,
                        (payload, context) -> context.enqueueWork(() ->
                                RedShipbreaker.handleClientSync(payload.eventId(), payload.active()))));
    }
}
