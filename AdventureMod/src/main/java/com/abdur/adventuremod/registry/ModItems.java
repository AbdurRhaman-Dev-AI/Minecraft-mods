package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.item.AbyssalSpearItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers Adventure Mod items, tools, deep-sea trophies, and mob spawn eggs.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AdventureMod.MODID);

    public static final Tier ABYSSAL_TIER = new SimpleTier(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1561,
            8.0F,
            3.0F,
            16,
            () -> Ingredient.of(ModItems.ABYSSAL_SCALE.get())
    );

    public static final DeferredItem<BlockItem> ABYSSAL_STONE = ITEMS.registerSimpleBlockItem(ModBlocks.ABYSSAL_STONE);
    public static final DeferredItem<BlockItem> ABYSSAL_VENT_CRYSTAL = ITEMS.registerSimpleBlockItem(ModBlocks.ABYSSAL_VENT_CRYSTAL);
    public static final DeferredItem<BlockItem> EXPLORER_LANTERN = ITEMS.registerSimpleBlockItem(ModBlocks.EXPLORER_LANTERN);
    public static final DeferredItem<BlockItem> CLIMBING_ROPE = ITEMS.registerSimpleBlockItem(ModBlocks.CLIMBING_ROPE);
    public static final DeferredItem<BlockItem> ADVENTURE_CRATE = ITEMS.registerSimpleBlockItem(ModBlocks.ADVENTURE_CRATE);

    public static final DeferredItem<Item> ABYSSAL_SCALE = ITEMS.registerSimpleItem(
            "abyssal_scale", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> ABYSSAL_CORE = ITEMS.registerSimpleItem(
            "abyssal_core", new Item.Properties().rarity(Rarity.RARE));

    public static final DeferredItem<Item> ABYSSAL_SPEAR = ITEMS.register(
            "abyssal_spear",
            () -> new AbyssalSpearItem(
                    ABYSSAL_TIER,
                    new Item.Properties()
                            .stacksTo(1)
                            .rarity(Rarity.RARE)
                            .attributes(SwordItem.createAttributes(ABYSSAL_TIER, 4, -2.2F)
                                    .withModifierAdded(
                                            Attributes.ENTITY_INTERACTION_RANGE,
                                            new AttributeModifier(
                                                    ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "spear_reach"),
                                                    1.5D,
                                                    AttributeModifier.Operation.ADD_VALUE
                                            ),
                                            EquipmentSlotGroup.MAINHAND
                                    ))
            )
    );

    public static final DeferredItem<Item> ABYSSAL_STALKER_SPAWN_EGG = ITEMS.register(
            "abyssal_stalker_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.ABYSSAL_STALKER, 0x0B243B, 0x1CF2FF, new Item.Properties())
    );
    public static final DeferredItem<Item> TRENCH_BRUTE_SPAWN_EGG = ITEMS.register(
            "trench_brute_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.TRENCH_BRUTE, 0x160E2E, 0xFF5A24, new Item.Properties())
    );
    public static final DeferredItem<Item> SKY_FALCON_SPAWN_EGG = ITEMS.register(
            "sky_falcon_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.SKY_FALCON, 0x5E3E26, 0xF5D78A, new Item.Properties())
    );
    public static final DeferredItem<Item> FOREST_STAG_SPAWN_EGG = ITEMS.register(
            "forest_stag_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.FOREST_STAG, 0x7A4B2A, 0xE6D3B3, new Item.Properties())
    );

    private ModItems() {
    }
}
