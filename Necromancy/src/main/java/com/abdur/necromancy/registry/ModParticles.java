package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers custom fullbright glowing purple smoke and violet spark particle types.
 */
public final class ModParticles {

    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, NecromancyMod.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PURPLE_SMOKE =
            PARTICLE_TYPES.register("purple_smoke", () -> new SimpleParticleType(true));

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> PURPLE_SPARK =
            PARTICLE_TYPES.register("purple_spark", () -> new SimpleParticleType(true));

    private ModParticles() {
    }
}
