package com.abdur.necromancy.realm;

import com.abdur.necromancy.NecromancyMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

/** Tells a player's game which part of a realm they are in, so the background music can follow them. */
public record RealmZone(int zone) implements CustomPacketPayload {
    public static final int NONE = 0, WILDS = 1, VILLAGE = 2, CASTLE = 3, DEPTHS = 4;
    public static final Type<RealmZone> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "realm_zone"));
    public static final StreamCodec<ByteBuf, RealmZone> CODEC = ByteBufCodecs.VAR_INT.map(RealmZone::new, RealmZone::zone);

    /** The last zone this game was told, and when; only the client reads them. */
    public static volatile int heard;
    public static volatile long heardAt;

    @Override
    public Type<RealmZone> type() {
        return TYPE;
    }

    /** Which part of the realm a place is in, given where its village, castle and crypt stand. */
    public static int of(BlockPos here, @Nullable BlockPos arena, @Nullable BlockPos village, @Nullable BlockPos crypt) {
        if (crypt != null && flat(here, crypt) < 40 * 40 && here.getY() <= crypt.getY() + 9)
            return DEPTHS;
        if (arena != null && flat(here, arena) < 150 * 150)
            return CASTLE;
        if (village != null && flat(here, village) < 48 * 48)
            return VILLAGE;
        return WILDS;
    }

    private static double flat(BlockPos a, BlockPos b) {
        double x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
        return x * x + z * z;
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional().playToClient(TYPE, CODEC,
                (payload, context) -> {
                    heard = payload.zone;
                    heardAt = System.currentTimeMillis();
                }));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 40 == 0
                    && player.level() instanceof ServerLevel level) {
                Act act = Act.in(level.dimension());
                if (act != null)
                    PacketDistributor.sendToPlayer(player, new RealmZone(of(player.blockPosition(), RealmSites.arena(level, act),
                            RealmSites.village(level, act), RealmSites.crypt(level, act))));
            }
        });
    }
}
