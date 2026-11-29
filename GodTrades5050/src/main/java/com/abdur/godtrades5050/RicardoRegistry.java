package com.abdur.godtrades5050;

import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/**
 * Registers the Ricardo Milos wandering trader entity, DotA theme sound & JukeboxSong,
 * Red Head Bandana helmet, USA Flag Shorts leggings, and Creative tab.
 */
public final class RicardoRegistry {

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, GodTrades5050.MODID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, GodTrades5050.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, GodTrades5050.MODID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(GodTrades5050.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GodTrades5050.MODID);

    public static final ResourceKey<JukeboxSong> DOTA_SONG_KEY = ResourceKey.create(
            Registries.JUKEBOX_SONG,
            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "dota")
    );

    public static final DeferredHolder<SoundEvent, SoundEvent> RICARDO_DOTA = SOUND_EVENTS.register(
            "ricardo_dota",
            () -> SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "ricardo_dota")
            )
    );

    public static final Holder<ArmorMaterial> RED_BANDANA_MATERIAL = ARMOR_MATERIALS.register(
            "red_bandana",
            () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), map -> map.put(ArmorItem.Type.HELMET, 3)),
                    10,
                    SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(Items.DIAMOND),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "red_bandana")
                    )),
                    2.0F,
                    0.0F
            )
    );

    public static final Holder<ArmorMaterial> USA_SHORTS_MATERIAL = ARMOR_MATERIALS.register(
            "usa_shorts",
            () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), map -> map.put(ArmorItem.Type.LEGGINGS, 6)),
                    10,
                    SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(Items.DIAMOND),
                    List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(GodTrades5050.MODID, "usa_shorts")
                    )),
                    2.0F,
                    0.0F
            )
    );

    public static final DeferredHolder<EntityType<?>, EntityType<RicardoEntity>> RICARDO_MILOS =
            ENTITY_TYPES.register(
                    "ricardo_milos",
                    () -> EntityType.Builder.of(RicardoEntity::new, MobCategory.CREATURE)
                            .sized(0.85F, 2.3F)
                            .fireImmune()
                            .clientTrackingRange(10)
                            .build("ricardo_milos")
            );

    public static final DeferredItem<Item> RED_BANDANA = ITEMS.register(
            "red_bandana",
            () -> new ArmorItem(
                    RED_BANDANA_MATERIAL,
                    ArmorItem.Type.HELMET,
                    new Item.Properties().durability(ArmorItem.Type.HELMET.getDurability(33))
            )
    );

    public static final DeferredItem<Item> USA_SHORTS = ITEMS.register(
            "usa_shorts",
            () -> new ArmorItem(
                    USA_SHORTS_MATERIAL,
                    ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(33))
            )
    );

    public static final DeferredItem<Item> DOTA_MUSIC_DISC = ITEMS.register(
            "dota_music_disc",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .rarity(Rarity.RARE)
                    .jukeboxPlayable(DOTA_SONG_KEY))
    );

    public static final DeferredItem<Item> RICARDO_SPAWN_EGG = ITEMS.register(
            "ricardo_spawn_egg",
            () -> new DeferredSpawnEggItem(
                    RICARDO_MILOS,
                    0xCC1824,
                    0x2048C8,
                    new Item.Properties()
            )
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> GOD_TRADES_TAB = CREATIVE_TABS.register(
            "god_trades_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.godtrades5050"))
                    .icon(() -> new ItemStack(RED_BANDANA.get()))
                    .displayItems((params, output) -> {
                        output.accept(RED_BANDANA.get());
                        output.accept(USA_SHORTS.get());
                        output.accept(DOTA_MUSIC_DISC.get());
                        output.accept(RICARDO_SPAWN_EGG.get());
                    })
                    .build()
    );

    private RicardoRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        SOUND_EVENTS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
        modEventBus.addListener(RicardoRegistry::onEntityAttributes);
    }

    private static void onEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(RICARDO_MILOS.get(), RicardoEntity.createAttributes().build());
    }
}
