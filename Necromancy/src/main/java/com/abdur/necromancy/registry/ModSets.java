package com.abdur.necromancy.registry;

import static com.abdur.necromancy.registry.ModArsenal.TIER;
import static com.abdur.necromancy.registry.ModArsenal.item;
import static com.abdur.necromancy.registry.ModArsenal.weapon;

import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.arsenal.NecroCrate;
import com.abdur.necromancy.arsenal.NecroItems;
import com.abdur.necromancy.arsenal.Theme;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** The Inferno set and the six Knight sets. Damage, speed and durability are all set here, in the same way as in {@link ModArsenal}. */
public final class ModSets {
    // ---- Inferno ----
    public static final DeferredItem<Item> INFERNO_SWORD = weapon("inferno_sword", null, 6, -2.5f);
    public static final DeferredItem<Item> CUTLASS = weapon("inferno_cutlass", null, 4, -2);
    public static final DeferredItem<Item> INFERNO_HAMMER = weapon("inferno_hammer", null, 10, -3.3f);
    public static final DeferredItem<Item> INFERNO_SPEAR = weapon("inferno_spear", null, 4, -2.2f);
    public static final DeferredItem<Item> INFERNO_TRIDENT = weapon("inferno_trident", null, 6, -2.7f);
    public static final DeferredItem<Item> INFERNO_STAFF = weapon("inferno_staff", null, 4, -2.4f);
    public static final DeferredItem<Item> INFERNO_SCYTHE = weapon("inferno_scythe", null, 7, -2.8f);
    public static final DeferredItem<Item> INFERNO_AXE = axe("inferno_axe", 6, -3.1f);
    public static final DeferredItem<Item> INFERNO_PICKAXE = item("inferno_pickaxe", p -> new NecroItems.Pickaxe("inferno_pickaxe", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, 1, -2.8f))));
    public static final DeferredItem<Item> INFERNO_SHOVEL = item("inferno_shovel", p -> new NecroItems.Shovel("inferno_shovel", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, 1.5f, -3))));
    public static final DeferredItem<Item> INFERNO_HOE = item("inferno_hoe", p -> new NecroItems.Hoe("inferno_hoe", null, TIER, p.attributes(DiggerItem.createAttributes(TIER, -4, 0))));
    public static final DeferredItem<Item> INFERNO_ROD = item("inferno_fishing_rod", p -> new NecroItems.Rod("inferno_fishing_rod", p.durability(256)));
    public static final DeferredItem<Item> INFERNO_BOW = item("inferno_bow", p -> new NecroItems.Bow("inferno_bow", null, p.durability(768)));
    public static final DeferredItem<Item> INFERNO_CROSSBOW = item("inferno_crossbow", p -> new NecroItems.Crossbow("inferno_crossbow", null, p.durability(768)));
    public static final DeferredItem<Item> INFERNO_SHIELD = shield(Theme.INFERNO);
    public static final DeferredItem<Item> EMBER_CORE = item("inferno_ember_core", p -> new NecroItems.Trophy("inferno_ember_core", p));
    public static final List<DeferredItem<Item>> INFERNO_ARMOR = armor(Theme.INFERNO);
    public static final DeferredBlock<NecroCrate> INFERNO_CRATE = crate("inferno_crate", 3);
    /** Twice the room of a crate. */
    public static final DeferredBlock<NecroCrate> INFERNO_CHEST = crate("inferno_chest", 6);
    public static final Supplier<BlockEntityType<NecroCrate.Storage>> INFERNO_CRATE_ENTITY = storage("inferno_crate", INFERNO_CRATE);
    public static final Supplier<BlockEntityType<NecroCrate.Storage>> INFERNO_CHEST_ENTITY = storage("inferno_chest", INFERNO_CHEST);

    // ---- Knights ----
    public static final DeferredItem<Item> SHADOW_SWORD = weapon("shadow_sword", null, 5, -2.4f);
    public static final DeferredItem<Item> CRIMSON_SWORD = weapon("crimson_sword", null, 5, -2.4f);
    public static final DeferredItem<Item> FROST_SWORD = weapon("frost_sword", null, 5, -2.4f);
    public static final DeferredItem<Item> VENOM_SWORD = weapon("venom_sword", null, 5, -2.4f);
    public static final DeferredItem<Item> ROYAL_SWORD = weapon("royal_sword", null, 5, -2.4f);
    public static final DeferredItem<Item> SHADOW_AXE = axe("shadow_axe", 5, -3);
    public static final DeferredItem<Item> CRIMSON_AXE = axe("crimson_axe", 7, -3.2f);
    public static final DeferredItem<Item> FROST_AXE = axe("frost_axe", 5, -3);
    public static final DeferredItem<Item> ROYAL_AXE = axe("royal_axe", 6, -3.1f);
    public static final DeferredItem<Item> MACE = weapon("shadow_mace", null, 8, -3);
    public static final DeferredItem<Item> SHADOW_SCYTHE = weapon("shadow_scythe", null, 7, -2.8f);
    public static final DeferredItem<Item> STAR = item("royal_star", p -> new NecroItems.Star("royal_star", p.durability(512)));
    public static final DeferredItem<Item> SERAPH_BOW = item("seraph_bow", p -> new NecroItems.Bow("seraph_bow", null, p.durability(768)));
    public static final DeferredItem<Item> SERAPH_ARROW = item("seraph_arrow", p -> new NecroItems.HolyArrow("seraph_arrow", p));
    public static final List<DeferredItem<Item>> SHIELDS = List.of(shield(Theme.SHADOW), shield(Theme.CRIMSON), shield(Theme.FROST), shield(Theme.VENOM), shield(Theme.ROYAL), shield(Theme.SERAPH));
    public static final List<List<DeferredItem<Item>>> ARMORS = List.of(armor(Theme.SHADOW), armor(Theme.CRIMSON), armor(Theme.FROST), armor(Theme.VENOM), armor(Theme.ROYAL), armor(Theme.SERAPH));
    // Two-coloured wings count for both sets
    public static final DeferredItem<Item> DEMON_WINGS = wings("shadow_demon_wings", Theme.SHADOW, Theme.CRIMSON);
    public static final DeferredItem<Item> FROST_WINGS = wings("frost_wings", Theme.FROST, Theme.FROST);
    public static final DeferredItem<Item> GRIFFIN_WINGS = wings("venom_griffin_wings", Theme.VENOM, Theme.ROYAL);
    public static final DeferredItem<Item> SERAPH_WINGS = wings("seraph_wings", Theme.SERAPH, Theme.SERAPH);

    private ModSets() {
    }

    /** Called once by {@link ModArsenal#register}, so everything above is registered after the Necro items. */
    static void load() {
    }

    private static DeferredItem<Item> axe(String name, float damage, float speed) {
        return item(name, p -> new NecroItems.Axe(name, null, TIER, p.attributes(AxeItem.createAttributes(TIER, damage, speed))));
    }

    private static DeferredItem<Item> shield(Theme theme) {
        String name = theme.id() + "_shield";
        return item(name, p -> new NecroItems.Shield(name, p.durability(672)));
    }

    private static List<DeferredItem<Item>> armor(Theme theme) {
        return List.of(armor(theme, "helmet", ArmorItem.Type.HELMET), armor(theme, "chestplate", ArmorItem.Type.CHESTPLATE), armor(theme, "leggings", ArmorItem.Type.LEGGINGS), armor(theme, "boots", ArmorItem.Type.BOOTS));
    }

    private static DeferredItem<Item> armor(Theme theme, String piece, ArmorItem.Type type) {
        return item(theme.id() + "_" + piece, p -> new NecroArmor(ModArsenal.NECRO_ARMOR, type, theme, p.durability(type.getDurability(37))));
    }

    private static DeferredItem<Item> wings(String name, Theme first, Theme second) {
        return item(name, p -> new NecroArmor.Wings(ModArsenal.WINGS, name, first, second, p.durability(432)));
    }

    private static DeferredBlock<NecroCrate> crate(String name, int rows) {
        DeferredBlock<NecroCrate> block = ModArsenal.BLOCKS.registerBlock(name, p -> new NecroCrate(p, name, rows),
                BlockBehaviour.Properties.of().strength(2.5f, 6).sound(SoundType.DEEPSLATE).noOcclusion().lightLevel(state -> 9));
        item(name, p -> new NecroCrate.CrateItem(block.get(), p));
        return block;
    }

    private static Supplier<BlockEntityType<NecroCrate.Storage>> storage(String name, DeferredBlock<NecroCrate> block) {
        return ModArsenal.BLOCK_ENTITIES.register(name, () -> BlockEntityType.Builder.of(NecroCrate.Storage::new, block.get()).build(null));
    }
}
