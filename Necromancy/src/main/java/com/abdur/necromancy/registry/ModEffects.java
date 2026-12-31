package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.Effects;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Potion effects used by the soul abilities. They are synced by the game, so players see the icon and the timer. */
public final class ModEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NecromancyMod.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> GRAVE_GRIP = EFFECTS.register("grave_grip", Effects.GraveGrip::new);
    public static final DeferredHolder<MobEffect, MobEffect> ROT_CURSE = EFFECTS.register("rot_curse", Effects.RotCurse::new);
    public static final DeferredHolder<MobEffect, MobEffect> TERROR = EFFECTS.register("terror", Effects.Terror::new);
    public static final DeferredHolder<MobEffect, MobEffect> GRAVE_HASTE = EFFECTS.register("grave_haste", Effects.GraveHaste::new);

    private ModEffects() {
    }
}
