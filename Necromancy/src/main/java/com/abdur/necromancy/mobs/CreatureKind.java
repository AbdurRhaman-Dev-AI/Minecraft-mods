package com.abdur.necromancy.mobs;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What makes one realm creature differ from another. Health, damage and size are those of the common form; the two
 * rarer, stronger forms are scaled from them.
 *
 * @param onHit  what its blow leaves on the victim
 * @param gift   what a peaceful one grants players standing near it
 * @param flying whether it floats instead of walking
 */
public record CreatureKind(String id, float health, float damage, double speed, float width, float height, Temper temper,
        boolean flying, @Nullable Supplier<MobEffectInstance> onHit, @Nullable Supplier<MobEffectInstance> gift,
        Supplier<List<ItemStack>> drops) {

    public enum Temper {
        /** Attacks players and villagers. */
        HOSTILE,
        /** Leaves everyone alone until hurt. */
        WARY,
        /** Fights the hostile creatures and helps players. */
        GUARDIAN,
        /** Never fights; runs when hurt. */
        PEACEFUL
    }
}
