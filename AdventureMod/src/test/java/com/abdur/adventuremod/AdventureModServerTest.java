package com.abdur.adventuremod;

import com.abdur.adventuremod.entity.AbyssalStalkerEntity;
import com.abdur.adventuremod.entity.TrenchBruteEntity;
import com.abdur.adventuremod.registry.ModBlocks;
import com.abdur.adventuremod.registry.ModEntities;
import com.abdur.adventuremod.registry.ModFeatures;
import com.abdur.adventuremod.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EphemeralTestServerProvider.class)
class AdventureModServerTest {

    @Test
    void testBlocksItemsEntitiesBiomesAndDepthAggro(MinecraftServer server) {
        assertNotNull(ModBlocks.ABYSSAL_STONE.get());
        assertNotNull(ModBlocks.ABYSSAL_VENT_CRYSTAL.get());
        assertNotNull(ModBlocks.EXPLORER_LANTERN.get());
        assertNotNull(ModBlocks.CLIMBING_ROPE.get());
        assertNotNull(ModBlocks.ADVENTURE_CRATE.get());

        assertNotNull(ModItems.ABYSSAL_SPEAR.get());
        assertNotNull(ModItems.ABYSSAL_SCALE.get());
        assertNotNull(ModItems.ABYSSAL_CORE.get());
        assertNotNull(ModFeatures.DEEP_TRENCH_CARVER.get());

        var biomeReg = server.registryAccess().registryOrThrow(Registries.BIOME);
        assertTrue(biomeReg.containsKey(ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "abyssal_trench")));
        assertTrue(biomeReg.containsKey(ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "emerald_highlands")));
        assertTrue(biomeReg.containsKey(ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "mystic_grove")));

        assertNotNull(ModEntities.ABYSSAL_STALKER.get());
        assertNotNull(ModEntities.TRENCH_BRUTE.get());
        assertNotNull(ModEntities.SKY_FALCON.get());
        assertNotNull(ModEntities.FOREST_STAG.get());
        assertNotNull(AbyssalStalkerEntity.createAttributes().build());
        assertNotNull(TrenchBruteEntity.createAttributes().build());

        assertFalse(AbyssalStalkerEntity.isDeepWaterTarget(null));
        assertFalse(TrenchBruteEntity.isDeepTrenchTarget(null));
        assertTrue(new ItemStack(ModItems.ABYSSAL_SPEAR.get()).is(ModItems.ABYSSAL_SPEAR.get()));

        assertNotNull(server.getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "abyssal_spear")).orElse(null));
        assertNotNull(server.getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "climbing_rope")).orElse(null));
    }
}
