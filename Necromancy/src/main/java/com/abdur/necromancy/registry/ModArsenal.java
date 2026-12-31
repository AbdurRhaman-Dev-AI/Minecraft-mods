package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.Ability;
import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.arsenal.NecroCrate;
import com.abdur.necromancy.arsenal.NecroItems;
import com.abdur.necromancy.arsenal.Theme;
import java.util.EnumMap;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SimpleTier;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/** The Necro arsenal: weapons, tools, armor, skull and crate. Damage, speed and durability are all set here. */
public final class ModArsenal {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NecromancyMod.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, NecromancyMod.MODID);

    /** Netherite strength, repaired with Black Bones. */
    public static final Tier TIER = new SimpleTier(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 2031, 9, 4, 18, () -> Ingredient.of(ModItems.BLACK_BONE.get()));

    // The number after the ability is extra damage: the tooltip shows it plus 5 (4 from the tier, 1 from the hand).
    public static final DeferredItem<Item> SWORD = weapon("necro_sword", Ability.SOUL_DRAIN, 5, -2.4f);
    public static final DeferredItem<Item> HAMMER = weapon("necro_hammer", Ability.BONE_BURST, 10, -3.3f);
    public static final DeferredItem<Item> SPEAR = weapon("necro_spear", Ability.TERROR, 4, -2.2f);
    public static final DeferredItem<Item> HORNED_STAFF = weapon("necro_horned_staff", Ability.GRAVE_CALL, 4, -2.4f);
    public static final DeferredItem<Item> CLAW_TRIDENT = weapon("necro_claw_trident", Ability.GRAVE_GRIP, 6, -2.7f);
    public static final DeferredItem<Item> SCYTHE = weapon("necro_scythe", Ability.ROT_CURSE, 7, -2.8f);
    public static final DeferredItem<Item> PICKAXE = item("necro_pickaxe", p -> new NecroItems.Pickaxe("necro_pickaxe", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, 1, -2.8f))));
    public static final DeferredItem<Item> AXE = item("necro_axe", p -> new NecroItems.Axe("necro_axe", Ability.TERROR, TIER, p.attributes(AxeItem.createAttributes(TIER, 5, -3))));
    public static final DeferredItem<Item> SHOVEL = item("necro_shovel", p -> new NecroItems.Shovel("necro_shovel", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, 1.5f, -3))));
    public static final DeferredItem<Item> HOE = item("necro_hoe", p -> new NecroItems.Hoe("necro_hoe", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, -4, 0))));
    public static final DeferredItem<Item> FISHING_ROD = item("necro_fishing_rod", p -> new NecroItems.Rod("necro_fishing_rod", p.durability(256)));
    public static final DeferredItem<Item> BOW = item("necro_bow", p -> new NecroItems.Bow("necro_bow", Ability.SOUL_DRAIN, p.durability(768)));
    public static final DeferredItem<Item> CROSSBOW = item("necro_crossbow", p -> new NecroItems.Crossbow("necro_crossbow", Ability.BONE_BURST, p.durability(768)));
    public static final DeferredItem<Item> SHIELD = item("necro_shield", p -> new NecroItems.Shield("necro_shield", p.durability(672)));
    public static final DeferredItem<Item> SKULL = item("necro_skull", p -> new NecroItems.Trophy("necro_skull", p));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> NECRO_ARMOR = ARMOR.register("necro", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
                map.put(ArmorItem.Type.HELMET, 3);
                map.put(ArmorItem.Type.CHESTPLATE, 8);
                map.put(ArmorItem.Type.LEGGINGS, 6);
                map.put(ArmorItem.Type.BOOTS, 3);
                map.put(ArmorItem.Type.BODY, 11);
            }), 18, ModSounds.ARMOR_EQUIP, () -> Ingredient.of(ModItems.BLACK_BONE.get()), List.of(), 3, .1f));
    /** Wings protect less than a chestplate, but they can glide. */
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> WINGS = ARMOR.register("wings", () -> new ArmorMaterial(
            Util.make(new EnumMap<>(ArmorItem.Type.class), map -> map.put(ArmorItem.Type.CHESTPLATE, 4)), 18, ModSounds.ARMOR_EQUIP, () -> Ingredient.of(ModItems.BLACK_BONE.get()), List.of(), 1, 0));
    public static final DeferredItem<Item> HELMET = armor("necro_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<Item> CHESTPLATE = armor("necro_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<Item> LEGGINGS = armor("necro_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<Item> BOOTS = armor("necro_boots", ArmorItem.Type.BOOTS);

    public static final DeferredBlock<NecroCrate> CRATE = BLOCKS.registerBlock("necro_crate", NecroCrate::new,
            BlockBehaviour.Properties.of().strength(2.5f, 6).sound(SoundType.DEEPSLATE).noOcclusion().lightLevel(state -> 7));
    public static final DeferredItem<Item> CRATE_ITEM = item("necro_crate", p -> new NecroCrate.CrateItem(CRATE.get(), p));
    public static final Supplier<BlockEntityType<NecroCrate.Storage>> CRATE_ENTITY = BLOCK_ENTITIES.register("necro_crate",
            () -> BlockEntityType.Builder.of(NecroCrate.Storage::new, CRATE.get()).build(null));

    private ModArsenal() {
    }

    public static void register(IEventBus bus) {
        ModSets.load();
        for (DeferredRegister<?> register : List.of(ARMOR, BLOCKS, ITEMS, BLOCK_ENTITIES))
            register.register(bus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, path);
    }

    static DeferredItem<Item> item(String name, Function<Item.Properties, Item> factory) {
        return ITEMS.register(name, () -> factory.apply(new Item.Properties().fireResistant().rarity(Rarity.RARE)));
    }

    static DeferredItem<Item> weapon(String name, @Nullable Ability favourite, int damage, float speed) {
        return item(name, p -> new NecroItems.Sword(name, favourite, TIER, p.attributes(SwordItem.createAttributes(TIER, damage, speed))));
    }

    private static DeferredItem<Item> armor(String name, ArmorItem.Type type) {
        return item(name, p -> new NecroArmor(NECRO_ARMOR, type, Theme.NECRO, p.durability(type.getDurability(37))));
    }
}
