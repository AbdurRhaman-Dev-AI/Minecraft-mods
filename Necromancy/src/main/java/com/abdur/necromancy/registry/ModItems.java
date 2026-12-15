package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.item.NecromancyScytheItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/**
 * Registers items and tiers for the Necromancy mod.
 */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);

    public static final Tier NECROMANCY_TIER = new SimpleTier(
            BlockTags.INCORRECT_FOR_NETHERITE_TOOL,
            3000,
            9.0F,
            3.0F,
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

    public static final DeferredItem<Item> BLACK_BONE = ITEMS.register(
            "black_bone",
            () -> new Item(new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.necromancy.black_bone")
                            .withStyle(ChatFormatting.DARK_PURPLE));
                }
            }
    );

    public static final DeferredItem<Item> HELL_WOLF_SPAWN_EGG = ITEMS.register(
            "hell_wolf_spawn_egg",
            () -> new DeferredSpawnEggItem(
                    ModEntities.HELL_WOLF,
                    0x1A1519,
                    0xFF5A14,
                    new Item.Properties()
            )
    );

    private ModItems() {
    }
}
