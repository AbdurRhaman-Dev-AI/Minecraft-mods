package com.abdur.necromancy.realm;

import java.util.Comparator;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/**
 * Has the land under a building site made in the background before anything is placed on it. Making new land while the
 * blocks go down is what freezes the game.
 */
final class Preload {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("necromancy_build", Comparator.comparingLong(ChunkPos::toLong), 1200);

    private Preload() {
    }

    /** Asks for the land within {@code radius} chunks of a block; true once all of it is there. */
    static boolean ready(ServerLevel level, int x, int z, int radius) {
        ChunkPos middle = new ChunkPos(x >> 4, z >> 4);
        level.getChunkSource().addRegionTicket(TICKET, middle, radius + 1, middle);
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                if (level.getChunkSource().getChunkNow(middle.x + dx, middle.z + dz) == null)
                    return false;
        return true;
    }
}
