package com.abdur.necromancy.boss;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Crowd control of the bosses. Attributes are synced by the game, so held players do not jitter. */
public final class BossEffects {
    private BossEffects() {
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name);
    }

    /** Roots, chains and ice: no walking and no jumping. Attacking, blocking and items still work. */
    public static class Snared extends MobEffect {
        public Snared() {
            super(MobEffectCategory.HARMFUL, 0x6FA34A);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, id("snared_speed"), -1, Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.FLYING_SPEED, id("snared_flying"), -1, Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.JUMP_STRENGTH, id("snared_jump"), -1, Operation.ADD_MULTIPLIED_TOTAL);
        }
    }
}
