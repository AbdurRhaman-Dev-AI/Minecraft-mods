package com.abdur.adventuremod.event;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.AbyssalStalkerEntity;
import com.abdur.adventuremod.entity.ForestStagEntity;
import com.abdur.adventuremod.entity.SkyFalconEntity;
import com.abdur.adventuremod.entity.TrenchBruteEntity;
import com.abdur.adventuremod.registry.ModEntities;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Registers mob attributes, lightweight spawn placements, and zero-FPS hotbar block auto-refill.
 */
@EventBusSubscriber(modid = AdventureMod.MODID)
public final class AdventureEvents {

    private AdventureEvents() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Player player = event.getEntity();
        if (player.getAbilities().instabuild) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack.getCount() == 1 && stack.getItem() instanceof BlockItem) {
            Item targetItem = stack.getItem();
            InteractionHand hand = event.getHand();
            var server = event.getLevel().getServer();
            if (server != null) {
                server.execute(() -> {
                    if (!player.isAlive() || !player.getItemInHand(hand).isEmpty()) {
                        return;
                    }
                    var inv = player.getInventory();
                    for (int i = 0; i < inv.items.size(); i++) {
                        ItemStack candidate = inv.items.get(i);
                        if (!candidate.isEmpty() && candidate.is(targetItem)) {
                            player.setItemInHand(hand, candidate.copy());
                            inv.items.set(i, ItemStack.EMPTY);
                            break;
                        }
                    }
                });
            }
        }
    }

    @EventBusSubscriber(modid = AdventureMod.MODID)
    public static final class ModBusEvents {
        private ModBusEvents() {
        }

        @SubscribeEvent
        public static void onEntityAttributes(EntityAttributeCreationEvent event) {
            event.put(ModEntities.ABYSSAL_STALKER.get(), AbyssalStalkerEntity.createAttributes().build());
            event.put(ModEntities.TRENCH_BRUTE.get(), TrenchBruteEntity.createAttributes().build());
            event.put(ModEntities.SKY_FALCON.get(), SkyFalconEntity.createAttributes().build());
            event.put(ModEntities.FOREST_STAG.get(), ForestStagEntity.createAttributes().build());
        }

        @SubscribeEvent
        public static void onRegisterSpawnPlacements(RegisterSpawnPlacementsEvent event) {
            event.register(
                    ModEntities.ABYSSAL_STALKER.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    AbyssalStalkerEntity::checkDeepOceanSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            event.register(
                    ModEntities.TRENCH_BRUTE.get(),
                    SpawnPlacementTypes.IN_WATER,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    TrenchBruteEntity::checkTrenchSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            event.register(
                    ModEntities.SKY_FALCON.get(),
                    SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
            event.register(
                    ModEntities.FOREST_STAG.get(),
                    SpawnPlacementTypes.ON_GROUND,
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Animal::checkAnimalSpawnRules,
                    RegisterSpawnPlacementsEvent.Operation.REPLACE
            );
        }
    }
}
