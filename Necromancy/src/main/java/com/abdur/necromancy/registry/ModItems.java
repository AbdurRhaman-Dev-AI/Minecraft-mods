package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.item.NecromancyScytheItem;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers items and tiers for the Necromancy mod.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final Tier NECROMANCY_TIER = new SimpleTier(
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            3000,
            9.0F,
            9.0F,
            22,
            () -> Ingredient.of(Items.NETHERITE_INGOT)
    );

    public static final DeferredItem<SwordItem> NECROMANCY_SCYTHE = ITEMS.register(
            "necromancy_scythe",
            () -> new NecromancyScytheItem(
                    NECROMANCY_TIER,
                    new Item.Properties()
                            .stacksTo(1)
                            .rarity(Rarity.EPIC)
                            .fireResistant()
                            .attributes(SwordItem.createAttributes(NECROMANCY_TIER, 3, -2.6F))
            )
    );

    private ModItems() {
    }
}
