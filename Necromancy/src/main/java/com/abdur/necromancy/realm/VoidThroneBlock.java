package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModVoid;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/** The altar of the void. It answers only once both lesser serpents have fallen. */
public class VoidThroneBlock extends ThroneBlock {
    public VoidThroneBlock(Supplier<Act> act, Properties properties) {
        super(act, properties);
    }

    @Override
    protected Component touch(ServerLevel level, BlockPos pos) {
        boolean golden = level.getEntitiesOfClass(Player.class, new AABB(pos).inflate(6)).stream()
                .anyMatch(p -> p.getInventory().contains(ModVoid.GOLDEN_ESSENCE.toStack()));
        Component locked = VoidSites.unlock(level, 2, golden);
        // So large a thing has to rise well away from whoever calls it
        return locked != null ? locked : wake(level, pos, act(), VoidArena.AHEAD, boss -> {
        });
    }
}
