package com.abdur.necromancy.gametest;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * A stand-in player has no client that agreed to any mod's messages, and sending one to it stops the server. Every
 * player on the test server is a stand-in, so their mod messages are dropped before they are sent.
 */
@EventBusSubscriber(modid = "necromancy_gametest")
final class MockPlayers {
    private static final class Deaf extends ServerGamePacketListenerImpl {
        Deaf(MinecraftServer server, Connection connection, ServerPlayer player) {
            super(server, connection, player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override
        public void send(Packet<?> packet, PacketSendListener listener) {
            if (!(packet instanceof ClientboundCustomPayloadPacket))
                super.send(packet, listener);
        }
    }

    private MockPlayers() {
    }

    /** Joining the level comes before anything starts to track the player, so nothing keeps the old listener. */
    @SubscribeEvent
    static void join(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.connection != null && !(player.connection instanceof Deaf))
            player.connection = new Deaf(player.server, player.connection.getConnection(), player);
    }
}
