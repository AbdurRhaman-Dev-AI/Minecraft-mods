package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.entity.HellWolfEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers entities for the Necromancy mod.
 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<HellWolfEntity>> HELL_WOLF =
            ENTITY_TYPES.register(
                    "hell_wolf",
                    () -> EntityType.Builder.of(HellWolfEntity::new, MobCategory.CREATURE)
                            .sized(0.9F, 1.05F)
                            .fireImmune()
                            .clientTrackingRange(10)
                            .build("hell_wolf")
            );

    private ModEntities() {
    }
}
