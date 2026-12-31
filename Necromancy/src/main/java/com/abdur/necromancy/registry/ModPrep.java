package com.abdur.necromancy.registry;

import com.abdur.necromancy.NecromancyMod;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Getting ready for a boss: the ores to mine, what is made from them and the potions. Ember ore of the Overworld arms
 * against the Frost Queen; frost crystal of her realm arms against the Demon General.
 */
public final class ModPrep {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, NecromancyMod.MODID);
    private static final DeferredRegister<Potion> POTIONS = DeferredRegister.create(Registries.POTION, NecromancyMod.MODID);

    // ------------------------------------------------------------------ ores

    public static final DeferredBlock<Block> EMBER_ORE = ore("ember_ore", MapColor.STONE, SoundType.STONE, 3, 7);
    public static final DeferredBlock<Block> DEEPSLATE_EMBER_ORE = ore("deepslate_ember_ore", MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5f, 8);
    public static final DeferredBlock<Block> FROST_CRYSTAL_ORE = ore("frost_crystal_ore", MapColor.ICE, SoundType.STONE, 3, 6);

    // ------------------------------------------------------------------ materials

    public static final DeferredItem<Item> RAW_EMBER = item("raw_ember", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> EMBER_INGOT = item("ember_ingot", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> FROST_CRYSTAL = item("frost_crystal", new Item.Properties());
    /** A ready-made breastplate core: won from the crypt, or found deep down on a lucky day. */
    public static final DeferredItem<Item> EMBER_PLATE = item("ancient_ember_plate", new Item.Properties().rarity(Rarity.RARE).fireResistant());

    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = List.of(
            blockItem("ember_ore", EMBER_ORE), blockItem("deepslate_ember_ore", DEEPSLATE_EMBER_ORE),
            blockItem("frost_crystal_ore", FROST_CRYSTAL_ORE), RAW_EMBER, EMBER_INGOT, FROST_CRYSTAL, EMBER_PLATE);

    // ------------------------------------------------------------------ effects

    /** The cold of the Frost Queen cannot take hold. */
    public static final DeferredHolder<MobEffect, MobEffect> WARMTH = EFFECTS.register("warmth", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xFF9A3C) {
        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            entity.setTicksFrozen(0);
            return true;
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return true;
        }
    });
    /** A boss under it cannot knit its wounds. */
    public static final DeferredHolder<MobEffect, MobEffect> SUNDERED = EFFECTS.register("sundered",
            () -> new MobEffect(MobEffectCategory.HARMFUL, 0x7A2BC2) {
            });
    /** Stronger than fire resistance: fire does nothing and every other blow is a little weaker. */
    public static final DeferredHolder<MobEffect, MobEffect> CINDER_WARD = EFFECTS.register("cinder_ward",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xC8402C) {
            });

    // ------------------------------------------------------------------ potions

    public static final DeferredHolder<Potion, Potion> WARMTH_POTION = potion("warmth", new Effect(WARMTH, 3600, 0));
    public static final DeferredHolder<Potion, Potion> SUNDERING_POTION = potion("sundering", new Effect(SUNDERED, 1200, 0));
    public static final DeferredHolder<Potion, Potion> CINDER_WARD_POTION = potion("cinder_ward", new Effect(CINDER_WARD, 6000, 0));
    public static final DeferredHolder<Potion, Potion> MENDING_POTION = potion("greater_mending",
            new Effect(MobEffects.REGENERATION, 2400, 1), new Effect(MobEffects.ABSORPTION, 2400, 1));
    public static final DeferredHolder<Potion, Potion> WARBANE_POTION = potion("warbane",
            new Effect(MobEffects.DAMAGE_BOOST, 3600, 1), new Effect(MobEffects.MOVEMENT_SPEED, 3600, 0));

    private ModPrep() {
    }

    private record Effect(Holder<MobEffect> effect, int ticks, int level) {
    }

    private static DeferredHolder<Potion, Potion> potion(String name, Effect... effects) {
        return POTIONS.register(name, () -> new Potion(name, java.util.Arrays.stream(effects)
                .map(e -> new MobEffectInstance(e.effect(), e.ticks(), e.level())).toArray(MobEffectInstance[]::new)));
    }

    private static DeferredBlock<Block> ore(String name, MapColor color, SoundType sound, float strength, int experience) {
        return BLOCKS.register(name, () -> new DropExperienceBlock(UniformInt.of(2, experience), BlockBehaviour.Properties.of()
                .mapColor(color).sound(sound).strength(strength, 3).requiresCorrectToolForDrops().lightLevel(state -> 3)));
    }

    private static DeferredItem<Item> item(String name, Item.Properties properties) {
        return ITEMS.register(name, () -> new Item(properties));
    }

    private static DeferredItem<BlockItem> blockItem(String name, DeferredBlock<?> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        EFFECTS.register(bus);
        POTIONS.register(bus);
        NeoForge.EVENT_BUS.addListener(ModPrep::brewing);
        NeoForge.EVENT_BUS.addListener(ModPrep::ward);
    }

    /** All brewed in the Overworld, before setting out. Gunpowder makes any of them a splash potion, as usual. */
    private static void brewing(RegisterBrewingRecipesEvent event) {
        event.getBuilder().addMix(Potions.AWKWARD, RAW_EMBER.get(), WARMTH_POTION);
        event.getBuilder().addMix(Potions.AWKWARD, Items.AMETHYST_SHARD, SUNDERING_POTION);
    }

    private static void ward(LivingIncomingDamageEvent event) {
        if (!event.getEntity().hasEffect(CINDER_WARD))
            return;
        if (event.getSource().is(DamageTypeTags.IS_FIRE))
            event.setCanceled(true);
        else
            event.setAmount(event.getAmount() * .85f);
    }
}
