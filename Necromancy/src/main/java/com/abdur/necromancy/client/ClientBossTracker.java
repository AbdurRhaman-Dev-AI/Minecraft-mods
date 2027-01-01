package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.AncientGuardian;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.demon.DemonGeneral;
import com.abdur.necromancy.mobs.VoidCreature;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * Tracks client-loaded boss and serpent entities so music handlers never scan
 * the entire {@code entitiesForRendering()} collection every 10 ticks.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class ClientBossTracker {
    private static final Set<Entity> TRACKED = Collections.newSetFromMap(new IdentityHashMap<>());

    private ClientBossTracker() {
    }

    private static boolean isTrackedBoss(Entity entity) {
        return entity instanceof FrostQueen
                || entity instanceof DemonGeneral
                || entity instanceof AncientGuardian
                || entity instanceof VoidLeviathan
                || (entity instanceof VoidCreature creature && creature.serpent());
    }

    public static Set<Entity> tracked() {
        return TRACKED;
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide && isTrackedBoss(event.getEntity())) {
            TRACKED.add(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) {
            TRACKED.remove(event.getEntity());
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        TRACKED.clear();
    }
}
