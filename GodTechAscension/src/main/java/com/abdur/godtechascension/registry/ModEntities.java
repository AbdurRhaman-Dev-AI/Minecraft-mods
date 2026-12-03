package com.abdur.godtechascension.registry;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.entity.VerticalCarpetEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers custom entities for GodTech: Ascension.
 */
public final class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, GodTechAscension.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<VerticalCarpetEntity>> VERTICAL_CARPET =
            ENTITY_TYPES.register(
                    "vertical_carpet",
                    () -> EntityType.Builder.<VerticalCarpetEntity>of(VerticalCarpetEntity::new, MobCategory.MISC)
                            .sized(0.5F, 0.5F)
                            .eyeHeight(0.0F)
                            .clientTrackingRange(10)
                            .updateInterval(Integer.MAX_VALUE)
                            .build("vertical_carpet")
            );

    private ModEntities() {
    }
}
