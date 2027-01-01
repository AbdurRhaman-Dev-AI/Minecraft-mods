package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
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

    // Green particles of the Necro arsenal
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUL_SMOKE =
            PARTICLE_TYPES.register("soul_smoke", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUL_SPARK =
            PARTICLE_TYPES.register("soul_spark", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SOUL_GHOST =
            PARTICLE_TYPES.register("soul_ghost", () -> new SimpleParticleType(false));

    // The same shapes in white: the server sends the colour of the item set along
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GLOW_SMOKE = tinted("glow_smoke");
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GLOW_SPARK = tinted("glow_spark");
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> GLOW_GHOST = tinted("glow_ghost");

    // Ambient falling leaf tinted dynamically per biome / leaf texture
    public static final DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> FALLING_LEAF = tinted("falling_leaf");

    private static DeferredHolder<ParticleType<?>, ParticleType<ColorParticleOption>> tinted(String name) {
        return PARTICLE_TYPES.register(name, () -> new ParticleType<>(false) {
            @Override
            public MapCodec<ColorParticleOption> codec() {
                return ColorParticleOption.codec(this);
            }

            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, ColorParticleOption> streamCodec() {
                return ColorParticleOption.streamCodec(this);
            }
        });
    }

    private ModParticles() {
    }
}
