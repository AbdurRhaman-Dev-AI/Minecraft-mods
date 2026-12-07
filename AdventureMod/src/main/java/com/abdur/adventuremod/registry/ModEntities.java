package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.AbyssalStalkerEntity;
import com.abdur.adventuremod.entity.ForestStagEntity;
import com.abdur.adventuremod.entity.SkyFalconEntity;
import com.abdur.adventuremod.entity.TrenchBruteEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers lightweight deep ocean monsters and ambient wildlife for Adventure Mod.
 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, AdventureMod.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalStalkerEntity>> ABYSSAL_STALKER =
            ENTITY_TYPES.register("abyssal_stalker", () ->
                    EntityType.Builder.of(AbyssalStalkerEntity::new, MobCategory.WATER_CREATURE)
                            .sized(0.95F, 0.75F)
                            .clientTrackingRange(8)
                            .build("abyssal_stalker"));

    public static final DeferredHolder<EntityType<?>, EntityType<TrenchBruteEntity>> TRENCH_BRUTE =
            ENTITY_TYPES.register("trench_brute", () ->
                    EntityType.Builder.of(TrenchBruteEntity::new, MobCategory.WATER_CREATURE)
                            .sized(1.45F, 1.15F)
                            .clientTrackingRange(8)
                            .build("trench_brute"));

    public static final DeferredHolder<EntityType<?>, EntityType<SkyFalconEntity>> SKY_FALCON =
            ENTITY_TYPES.register("sky_falcon", () ->
                    EntityType.Builder.of(SkyFalconEntity::new, MobCategory.CREATURE)
                            .sized(0.55F, 0.65F)
                            .clientTrackingRange(8)
                            .build("sky_falcon"));

    public static final DeferredHolder<EntityType<?>, EntityType<ForestStagEntity>> FOREST_STAG =
            ENTITY_TYPES.register("forest_stag", () ->
                    EntityType.Builder.of(ForestStagEntity::new, MobCategory.CREATURE)
                            .sized(1.05F, 1.45F)
                            .clientTrackingRange(8)
                            .build("forest_stag"));

    private ModEntities() {
    }
}
