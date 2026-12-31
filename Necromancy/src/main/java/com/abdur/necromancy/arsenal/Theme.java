package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModParticles;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;

/** The colour sets. An item belongs to the set its name starts with, for example inferno_sword. */
public enum Theme {
    NECRO(0x39FF14, ChatFormatting.GREEN, ChatFormatting.DARK_GREEN),
    INFERNO(0xFF7A14, ChatFormatting.GOLD, ChatFormatting.RED),
    SHADOW(0xB040FF, ChatFormatting.LIGHT_PURPLE, ChatFormatting.DARK_PURPLE),
    CRIMSON(0xFF3424, ChatFormatting.RED, ChatFormatting.DARK_RED),
    FROST(0x62C4FF, ChatFormatting.AQUA, ChatFormatting.BLUE),
    VENOM(0x4CEB2E, ChatFormatting.GREEN, ChatFormatting.DARK_GREEN),
    ROYAL(0xFFC23A, ChatFormatting.YELLOW, ChatFormatting.GOLD),
    SERAPH(0xE6ECFF, ChatFormatting.WHITE, ChatFormatting.GRAY);

    public final int color;
    public final ChatFormatting bright, dark;

    Theme(int color, ChatFormatting bright, ChatFormatting dark) {
        this.color = color;
        this.bright = bright;
        this.dark = dark;
    }

    public static Theme of(String itemName) {
        for (Theme theme : values())
            if (itemName.startsWith(theme.id()))
                return theme;
        return NECRO;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The ability only this set has. Its weapons trigger it more often than the others. */
    public Ability signature() {
        return switch (this) {
            case NECRO -> Ability.GRAVE_CALL;
            case INFERNO -> Ability.HELLFIRE;
            case SHADOW -> Ability.VOID_PULL;
            case CRIMSON -> Ability.BLOOD_RAGE;
            case FROST -> Ability.DEEP_FREEZE;
            case VENOM -> Ability.VENOM_CLOUD;
            case ROYAL -> Ability.ROYAL_SMITE;
            case SERAPH -> Ability.BLESSING;
        };
    }

    public ParticleOptions smoke() {
        return this == NECRO ? ModParticles.SOUL_SMOKE.get() : ColorParticleOption.create(ModParticles.GLOW_SMOKE.get(), 0xFF000000 | color);
    }

    public ParticleOptions spark() {
        return this == NECRO ? ModParticles.SOUL_SPARK.get() : ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 0xFF000000 | color);
    }

    public ParticleOptions ghost() {
        return this == NECRO ? ModParticles.SOUL_GHOST.get() : ColorParticleOption.create(ModParticles.GLOW_GHOST.get(), 0xFF000000 | color);
    }
}
