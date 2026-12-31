package com.abdur.necromancy.event;

import com.abdur.necromancy.entity.HellWolfEntity;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Registers Hell Wolf entity attributes, Nether spawn rules, and Wither Skeleton Black Bone drops.
 */
public final class NecromancyEvents {

    public static final float BLACK_BONE_BASE_DROP_CHANCE = 0.35F;

    private NecromancyEvents() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(NecromancyEvents::onEntityAttributes);
        modEventBus.addListener(NecromancyEvents::onRegisterSpawnPlacements);
        NeoForge.EVENT_BUS.addListener(NecromancyEvents::onLivingDrops);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.HELL_WOLF.get(), HellWolfEntity.createAttributes().build());
        event.put(ModEntities.GRAVE_SERVANT.get(), AbstractSkeleton.createAttributes().build());
    }

    private static void onRegisterSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                ModEntities.HELL_WOLF.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                HellWolfEntity::checkHellWolfSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE
        );
    }

    private static void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof WitherSkeleton skeleton)) {
            return;
        }
        int looting = 0;
        if (event.getSource().getEntity() instanceof LivingEntity killer) {
            var enchOpt = skeleton.level().registryAccess().lookup(Registries.ENCHANTMENT);
            if (enchOpt.isPresent()) {
                var lootingHolder = enchOpt.get().get(Enchantments.LOOTING);
                if (lootingHolder.isPresent()) {
                    looting = EnchantmentHelper.getItemEnchantmentLevel(lootingHolder.get(), killer.getMainHandItem());
                }
            }
        }
        float chance = BLACK_BONE_BASE_DROP_CHANCE + looting * 0.10F;
        if (skeleton.getRandom().nextFloat() <= chance) {
            int count = looting >= 2 ? 1 + skeleton.getRandom().nextInt(2) : 1;
            ItemStack boneStack = new ItemStack(ModItems.BLACK_BONE.get(), count);
            event.getDrops().add(new ItemEntity(
                    skeleton.level(),
                    skeleton.getX(),
                    skeleton.getY() + 0.35D,
                    skeleton.getZ(),
                    boneStack
            ));
        }
    }
}
