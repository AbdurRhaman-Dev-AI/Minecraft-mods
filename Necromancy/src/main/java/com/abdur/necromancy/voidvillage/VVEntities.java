package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.people.VillagerKind;
import com.abdur.necromancy.people.VillagerKind.Trade;
import com.abdur.necromancy.registry.ModVoid;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.level.ItemLike;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The people of the void village, what they sell, and its defenders. */
public final class VVEntities {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();
    public static final List<DeferredHolder<EntityType<?>, EntityType<RealmVillager>>> FOLK = new ArrayList<>();

    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> FARMER = folk("vv_farmer", () -> List.of(
            trade(Items.EMERALD, 1, Items.BREAD, 6, 12), trade(Items.WHEAT, 18, Items.EMERALD, 1, 12),
            trade(Items.EMERALD, 1, Items.WHEAT_SEEDS, 12, 12), trade(Items.EMERALD, 2, Items.CARROT, 8, 8),
            trade(Items.EMERALD, 2, ModVoid.VOID_BLOOM.get(), 4, 8)), 0x3A6B3A, 0xD8C060);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> BLACKSMITH = folk("vv_blacksmith", () -> List.of(
            trade(Items.EMERALD, 3, Items.IRON_INGOT, 3, 8), trade(Items.EMERALD, 5, Items.IRON_PICKAXE, 1, 3),
            trade(Items.EMERALD, 4, Items.IRON_SWORD, 1, 3), trade(Items.EMERALD, 8, Items.IRON_CHESTPLATE, 1, 2),
            trade(Items.EMERALD, 4, Items.ANVIL, 1, 2), trade(Items.COAL, 16, Items.EMERALD, 1, 12)), 0x3A3A44, 0xFF8030);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> MERCHANT = folk("vv_merchant", () -> List.of(
            trade(Items.EMERALD, 5, ModVoid.VOID_CRYSTAL.get(), 2, 6), trade(Items.EMERALD, 2, VVBlocks.PLANKS.block().get(), 16, 8),
            trade(Items.EMERALD, 2, VVBlocks.LANTERN_PURPLE.get(), 4, 8), trade(Items.EMERALD, 3, VVBlocks.CRYSTAL_CYAN.get(), 4, 8),
            trade(Items.EMERALD, 3, VVBlocks.CRYSTAL_PINK.get(), 4, 8), trade(ModVoid.VOID_CRYSTAL.get(), 2, Items.EMERALD, 3, 8)),
            0x5A2A7A, 0x7FF0FF);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> LIBRARIAN = folk("vv_librarian", () -> List.of(
            trade(Items.PAPER, 20, Items.EMERALD, 1, 12), trade(Items.EMERALD, 3, Items.BOOK, 3, 8),
            trade(Items.EMERALD, 4, Items.MAP, 1, 6), trade(Items.EMERALD, 5, Items.COMPASS, 1, 4),
            trade(Items.EMERALD, 3, Items.EXPERIENCE_BOTTLE, 4, 8)), 0x6A1F2A, 0xF0E0B0);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> MILLER = folk("vv_miller", () -> List.of(
            trade(Items.WHEAT, 16, Items.EMERALD, 1, 12), trade(Items.EMERALD, 2, Items.BREAD, 10, 12),
            trade(Items.EMERALD, 2, Items.HAY_BLOCK, 3, 8), trade(Items.EMERALD, 1, Items.BONE_MEAL, 8, 12),
            trade(Items.EMERALD, 3, Items.PUMPKIN_PIE, 6, 8)), 0xC8B890, 0x8A5A30);
    public static final DeferredHolder<EntityType<?>, EntityType<RealmVillager>> VILLAGER = folk("vv_villager", () -> List.of(
            trade(ModVoid.VOID_BLOOM.get(), 8, Items.EMERALD, 1, 8), trade(Items.EMERALD, 1, Items.TORCH, 12, 12),
            trade(Items.STRING, 12, Items.EMERALD, 1, 8)), 0x2A3A6A, 0xC090E0);

    public static final DeferredHolder<EntityType<?>, EntityType<VillageDefender>> GUARD = defender("vv_guard", .6f, 1.95f, 0x20243C, 0x60E0FF);
    public static final DeferredHolder<EntityType<?>, EntityType<VillageDefender>> GOLEM = defender("vv_golem", 1.4f, 2.7f, 0x2C2440, 0xC070FF);

    private VVEntities() {
    }

    /** What the village defends itself against. */
    public static boolean hostile(LivingEntity entity) {
        return entity.isAlive() && (entity instanceof Enemy
                || entity instanceof RealmCreature c && c.kind().temper() == CreatureKind.Temper.HOSTILE);
    }

    private static Trade trade(ItemLike pay, int count, ItemLike sold, int amount, int uses) {
        return new Trade(new ItemCost(pay, count), new ItemStack(sold, amount), uses);
    }

    private static DeferredHolder<EntityType<?>, EntityType<RealmVillager>> folk(String id, Supplier<List<Trade>> trades, int shell, int spots) {
        var type = ENTITIES.register(id, () -> {
            EntityType<RealmVillager> built = EntityType.Builder.<RealmVillager>of(Folk::new, MobCategory.MISC)
                    .sized(.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10).build(id);
            RealmVillager.define(built, new VillagerKind(id, trades));
            return built;
        });
        FOLK.add(type);
        egg(id, type, shell, spots);
        return type;
    }

    private static DeferredHolder<EntityType<?>, EntityType<VillageDefender>> defender(String id, float width, float height, int shell, int spots) {
        var type = ENTITIES.register(id, () -> EntityType.Builder.<VillageDefender>of(VillageDefender::new, MobCategory.MISC)
                .sized(width, height).clientTrackingRange(10).build(id));
        egg(id, type, shell, spots);
        return type;
    }

    private static void egg(String id, Supplier<? extends EntityType<? extends net.minecraft.world.entity.Mob>> type, int shell, int spots) {
        TAB_ITEMS.add(ITEMS.register(id + "_spawn_egg", () -> new DeferredSpawnEggItem(type, shell, spots, new Item.Properties())));
    }

    static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent event) -> {
            for (var type : FOLK)
                event.put(type.get(), Folk.folkAttributes().build());
            event.put(GUARD.get(), VillageDefender.guardAttributes().build());
            event.put(GOLEM.get(), VillageDefender.golemAttributes().build());
        });
    }
}
