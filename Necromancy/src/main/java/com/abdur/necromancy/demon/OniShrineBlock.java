package com.abdur.necromancy.demon;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.ThroneBlock;
import com.abdur.necromancy.registry.ModDemon;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.phys.AABB;

/** The old shrine in the wilds: touching it calls the Masked Wanderer. */
public class OniShrineBlock extends ThroneBlock {
    public OniShrineBlock(Supplier<Act> act, Properties properties) {
        super(act, properties);
    }

    @Override
    protected Component touch(ServerLevel level, BlockPos pos) {
        return call(level, pos);
    }

    public static Component call(ServerLevel level, BlockPos pos) {
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return Component.translatable("block.necromancy.throne.peaceful");
        if (!level.getEntitiesOfClass(RealmCreature.class, new AABB(pos).inflate(48),
                c -> c.getType() == ModDemon.WANDERER.get()).isEmpty())
            return Component.translatable("block.necromancy.throne.busy");
        RealmCreature wanderer = ModDemon.WANDERER.get().create(level);
        if (wanderer == null)
            return Component.translatable("block.necromancy.throne.busy");
        wanderer.moveTo(pos.getX() + .5, pos.getY() + 1, pos.getZ() + 5.5, 180, 0);
        wanderer.setForm(2);
        wanderer.setPersistenceRequired();
        level.addFreshEntity(wanderer);
        for (var player : level.players())
            if (player.distanceToSqr(wanderer) < 48 * 48)
                player.sendSystemMessage(Component.translatable("dialogue.necromancy.masked_wanderer.come"));
        return null;
    }
}
