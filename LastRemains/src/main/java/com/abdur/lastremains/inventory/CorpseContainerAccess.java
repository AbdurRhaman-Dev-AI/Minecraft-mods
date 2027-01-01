package com.abdur.lastremains.inventory;

import com.abdur.lastremains.data.CorpseData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Shared contract implemented by both {@code PlayerCorpseEntity} and {@code GraveBlockEntity}
 * so the same server-authoritative {@link CorpseMenu} serves both seamlessly.
 */
public interface CorpseContainerAccess {
    CorpseInventory getCorpseInventory();

    CorpseData getCorpseData();

    int getDecayStage();

    boolean isGrave();

    boolean isStillValidFor(Player player);

    boolean tryBury(ServerPlayer actor);

    void markContainerDirty();
}
