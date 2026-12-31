package com.abdur.necromancy.boss;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * The damage types of the bosses (data/necromancy/damage_type). Which ones a shield stops, or fire resistance, is set
 * by the damage type tags in data/minecraft/tags/damage_type.
 */
public enum DamageKind {
    /** Blades, fists, roars: armor and shields work. */
    STRIKE("boss_strike"),
    /** Comes out of the ground or falls on an area: a shield does not help, move out of it. */
    ERUPTION("boss_eruption"),
    FROST("boss_frost"),
    /** Burning ground: fire resistance works against it. */
    BURN("boss_burn"),
    VOID("boss_void"),
    /** Draining life: goes through armor. */
    SOUL("boss_soul");

    private final ResourceKey<DamageType> key;

    DamageKind(String name) {
        key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name));
    }

    public DamageSource source(Entity boss, @Nullable Entity direct) {
        return new DamageSource(boss.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), direct == null ? boss : direct, boss);
    }
}
