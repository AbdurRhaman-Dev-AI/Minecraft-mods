package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.GraveServant;
import com.abdur.necromancy.arsenal.ThrownStar;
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
                    () -> EntityType.Builder.of(HellWolfEntity::new, MobCategory.MONSTER)
                            .sized(1.35F, 1.40F)
                            .fireImmune()
                            .clientTrackingRange(10)
                            .build("hell_wolf")
            );

    /** The short-lived skeleton from the Grave Call ability. It is never written to the world save. */
    public static final DeferredHolder<EntityType<?>, EntityType<GraveServant>> GRAVE_SERVANT = ENTITY_TYPES.register(
            "grave_servant",
            () -> EntityType.Builder.of(GraveServant::new, MobCategory.MISC)
                    .sized(0.6F, 1.99F)
                    .eyeHeight(1.74F)
                    .noSave()
                    .noSummon()
                    .clientTrackingRange(8)
                    .build("grave_servant")
    );

    public static final DeferredHolder<EntityType<?>, EntityType<ThrownStar>> THROWN_STAR = ENTITY_TYPES.register(
            "thrown_star",
            () -> EntityType.Builder.<ThrownStar>of(ThrownStar::new, MobCategory.MISC)
                    .sized(0.5F, 0.25F)
                    .noSave()
                    .clientTrackingRange(6)
                    .updateInterval(4)
                    .build("thrown_star")
    );

    private ModEntities() {
    }
}
