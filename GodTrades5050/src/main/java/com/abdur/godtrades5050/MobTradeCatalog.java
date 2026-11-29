package com.abdur.godtrades5050;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Data-driven trade catalog generating themed + random + 50/50 bonus offers
 * for every Minecraft mob (plus a universal fallback for modded/unlisted mobs).
 */
public final class MobTradeCatalog {

    private static final List<Item> MUSIC_DISCS = List.of(
            Items.MUSIC_DISC_13, Items.MUSIC_DISC_CAT, Items.MUSIC_DISC_BLOCKS,
            Items.MUSIC_DISC_CHIRP, Items.MUSIC_DISC_FAR, Items.MUSIC_DISC_MALL,
            Items.MUSIC_DISC_STAL, Items.MUSIC_DISC_WARD, Items.MUSIC_DISC_WAIT,
            Items.MUSIC_DISC_OTHERSIDE, Items.MUSIC_DISC_PIGSTEP, Items.MUSIC_DISC_RELIC
    );

    private static final List<Item> HORSE_ARMORS = List.of(
            Items.LEATHER_HORSE_ARMOR, Items.IRON_HORSE_ARMOR,
            Items.GOLDEN_HORSE_ARMOR, Items.DIAMOND_HORSE_ARMOR
    );

    private MobTradeCatalog() {
    }

    public static MerchantOffers generateOffers(Mob mob, HolderLookup.Provider registries, RandomSource random) {
        DyeColor sheepColor = mob instanceof Sheep sheep ? sheep.getColor() : null;
        return generateOffers(mob.getType(), sheepColor, registries, random);
    }

    public static MerchantOffers generateOffers(
            EntityType<?> type,
            @Nullable DyeColor sheepColor,
            HolderLookup.Provider registries,
            RandomSource random
    ) {
        MerchantOffers offers = new MerchantOffers();
        HolderLookup.RegistryLookup<Enchantment> enchants = registries.lookupOrThrow(Registries.ENCHANTMENT);

        if (type == EntityType.COW) {
            addCowOffers(offers, random);
            addFiftyFiftyOffer(offers, Items.WHEAT, 10, enchants, random, Items.GOLDEN_APPLE, Items.EMERALD_BLOCK);
        } else if (type == EntityType.MOOSHROOM) {
            addCowOffers(offers, random);
            offers.add(offer(Items.WHEAT, 4, Items.MUSHROOM_STEW, 1, 16, 4));
            offers.add(offer(Items.WHEAT, 3, random.nextBoolean() ? Items.RED_MUSHROOM : Items.BROWN_MUSHROOM, 4, 16, 3));
            addFiftyFiftyOffer(offers, Items.WHEAT, 10, enchants, random, Items.SUSPICIOUS_STEW, Items.MYCELIUM);
        } else if (type == EntityType.SHEEP) {
            DyeColor color = sheepColor != null ? sheepColor : DyeColor.WHITE;
            Item wool = woolForColor(color);
            Item carpet = carpetForColor(color);
            offers.add(offer(Items.WHEAT, 2, wool, 4, 32, 2));
            offers.add(offer(Items.WHEAT, 3, Items.MUTTON, 2, 32, 2));
            offers.add(offer(Items.WHEAT, 4, Items.COOKED_MUTTON, 2, 32, 3));
            offers.add(offer(Items.WHEAT, 3, Items.STRING, 4, 24, 3));
            offers.add(offer(Items.WHEAT, 4, pickRandom(random, new ItemStack(carpet, 8), new ItemStack(Items.SHEARS), new ItemStack(Items.WHITE_BED)), 16, 4));
            addFiftyFiftyOffer(offers, Items.WHEAT, 10, enchants, random, Items.WHITE_WOOL, Items.LEAD);
        } else if (type == EntityType.PIG) {
            offers.add(offer(Items.CARROT, 3, Items.PORKCHOP, 2, 32, 2));
            offers.add(offer(Items.CARROT, 4, Items.COOKED_PORKCHOP, 2, 32, 3));
            offers.add(offer(Items.POTATO, 4, Items.COOKED_PORKCHOP, 2, 32, 3));
            offers.add(offer(Items.CARROT, 8, Items.SADDLE, 1, 8, 5));
            addFiftyFiftyOffer(offers, Items.CARROT, 10, enchants, random, Items.GOLDEN_CARROT, Items.CARROT_ON_A_STICK);
        } else if (type == EntityType.CHICKEN) {
            offers.add(offer(Items.WHEAT_SEEDS, 4, Items.FEATHER, 4, 32, 2));
            offers.add(offer(Items.WHEAT_SEEDS, 4, Items.EGG, 4, 32, 2));
            offers.add(offer(Items.WHEAT_SEEDS, 3, Items.CHICKEN, 2, 32, 2));
            offers.add(offer(Items.WHEAT_SEEDS, 4, Items.COOKED_CHICKEN, 2, 32, 3));
            addFiftyFiftyOffer(offers, Items.WHEAT_SEEDS, 12, enchants, random, Items.PHANTOM_MEMBRANE, Items.CAKE);
        } else if (type == EntityType.RABBIT) {
            offers.add(offer(Items.CARROT, 3, Items.RABBIT_HIDE, 3, 24, 2));
            offers.add(offer(Items.CARROT, 4, Items.COOKED_RABBIT, 2, 24, 3));
            offers.add(offer(Items.CARROT, 6, Items.RABBIT_FOOT, 1, 16, 5));
            offers.add(offer(Items.DANDELION, 6, Items.RABBIT_STEW, 1, 12, 4));
            addFiftyFiftyOffer(offers, Items.CARROT, 10, enchants, random, Items.RABBIT_FOOT, Items.GOLDEN_CARROT);
        } else if (type == EntityType.HORSE || type == EntityType.DONKEY || type == EntityType.MULE
                || type == EntityType.CAMEL || type == EntityType.SKELETON_HORSE || type == EntityType.ZOMBIE_HORSE) {
            offers.add(offer(Items.WHEAT, 4, Items.LEATHER, 4, 24, 3));
            offers.add(offer(Items.WHEAT, 10, Items.SADDLE, 1, 8, 5));
            offers.add(offer(Items.APPLE, 6, Items.LEAD, 2, 16, 4));
            Item armor = HORSE_ARMORS.get(random.nextInt(HORSE_ARMORS.size()));
            offers.add(offer(Items.HAY_BLOCK, 3, armor, 1, 8, 6));
            addFiftyFiftyOffer(offers, Items.WHEAT, 12, enchants, random, Items.DIAMOND_HORSE_ARMOR, Items.GOLDEN_APPLE);
        } else if (type == EntityType.LLAMA || type == EntityType.TRADER_LLAMA) {
            offers.add(offer(Items.WHEAT, 4, Items.LEATHER, 3, 24, 2));
            offers.add(offer(Items.HAY_BLOCK, 2, Items.WHITE_CARPET, 8, 16, 3));
            offers.add(offer(Items.WHEAT, 6, Items.LEAD, 2, 16, 4));
            offers.add(offer(Items.WHEAT, 8, Items.CHEST, 2, 16, 4));
            addFiftyFiftyOffer(offers, Items.WHEAT, 10, enchants, random, Items.EMERALD_BLOCK, Items.NAME_TAG);
        } else if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK) {
            offers.add(offer(Items.ROTTEN_FLESH, 2, Items.ROTTEN_FLESH, 3, 64, 1));
            offers.add(offer(Items.ROTTEN_FLESH, 6, Items.IRON_INGOT, 2, 24, 4));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.BAKED_POTATO, 4, 24, 3));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.CARROT, 4, 24, 3));
            ItemStack randDrop = pickRandom(random,
                    new ItemStack(Items.COAL, 6),
                    new ItemStack(Items.COPPER_INGOT, 4),
                    new ItemStack(Items.GOLD_INGOT, 2),
                    new ItemStack(Items.IRON_SWORD, 1),
                    new ItemStack(Items.EXPERIENCE_BOTTLE, 4),
                    new ItemStack(Items.NAME_TAG, 1),
                    new ItemStack(Items.EMERALD, 3)
            );
            offers.add(offer(Items.ROTTEN_FLESH, 8, randDrop, 16, 5));
            addFiftyFiftyOffer(offers, Items.ROTTEN_FLESH, 12, enchants, random, Items.DIAMOND, Items.IRON_BLOCK);
        } else if (type == EntityType.DROWNED) {
            offers.add(offer(Items.ROTTEN_FLESH, 2, Items.ROTTEN_FLESH, 3, 64, 1));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.COPPER_INGOT, 4, 24, 3));
            offers.add(offer(Items.ROTTEN_FLESH, 10, Items.NAUTILUS_SHELL, 1, 12, 6));
            offers.add(offer(Items.ROTTEN_FLESH, 6, Items.SEA_LANTERN, 2, 16, 4));
            ItemStack drownedRand = pickRandom(random,
                    new ItemStack(Items.TRIDENT, 1),
                    new ItemStack(Items.HEART_OF_THE_SEA, 1),
                    new ItemStack(Items.PRISMARINE_CRYSTALS, 6),
                    new ItemStack(Items.GOLD_INGOT, 3)
            );
            offers.add(offer(Items.ROTTEN_FLESH, 16, drownedRand, 8, 8));
            addFiftyFiftyOffer(offers, Items.ROTTEN_FLESH, 14, enchants, random, Items.TRIDENT, Items.NAUTILUS_SHELL);
        } else if (type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.BOGGED) {
            offers.add(offer(Items.BONE, 2, Items.ARROW, 8, 32, 2));
            offers.add(offer(Items.BONE, 4, Items.BONE_MEAL, 12, 32, 2));
            offers.add(offer(Items.BONE, 8, Items.BOW, 1, 12, 4));
            Holder<Potion> tip = type == EntityType.BOGGED ? Potions.POISON : Potions.SLOWNESS;
            ItemStack tippedArrows = PotionContents.createItemStack(Items.TIPPED_ARROW, tip);
            tippedArrows.setCount(8);
            offers.add(offer(Items.BONE, 5, tippedArrows, 16, 4));
            addFiftyFiftyOffer(offers, Items.BONE, 12, enchants, random, Items.SKELETON_SKULL, Items.SPECTRAL_ARROW);
        } else if (type == EntityType.WITHER_SKELETON) {
            offers.add(offer(Items.BONE, 4, Items.COAL, 6, 32, 3));
            offers.add(offer(Items.COAL, 6, Items.BLAZE_POWDER, 2, 24, 4));
            offers.add(offer(Items.BONE, 12, Items.WITHER_ROSE, 2, 16, 5));
            offers.add(new MerchantOffer(
                    new ItemCost(Items.BONE, 24),
                    Optional.of(new ItemCost(Items.COAL, 16)),
                    new ItemStack(Items.WITHER_SKELETON_SKULL, 1),
                    4, 15, 0.05F
            ));
            addFiftyFiftyOffer(offers, Items.BONE, 16, enchants, random, Items.WITHER_SKELETON_SKULL, Items.NETHERITE_SCRAP);
        } else if (type == EntityType.CREEPER) {
            offers.add(offer(Items.GUNPOWDER, 4, Items.TNT, 2, 24, 3));
            offers.add(offer(Items.GUNPOWDER, 4, Items.FIREWORK_ROCKET, 8, 24, 3));
            offers.add(offer(Items.GUNPOWDER, 6, Items.FIRE_CHARGE, 3, 24, 4));
            Item disc = MUSIC_DISCS.get(random.nextInt(MUSIC_DISCS.size()));
            offers.add(offer(Items.GUNPOWDER, 12, disc, 1, 8, 8));
            addFiftyFiftyOffer(offers, Items.GUNPOWDER, 12, enchants, random, Items.CREEPER_HEAD, Items.TNT);
        } else if (type == EntityType.SPIDER || type == EntityType.CAVE_SPIDER) {
            offers.add(offer(Items.STRING, 3, Items.STRING, 5, 32, 1));
            offers.add(offer(Items.STRING, 4, Items.COBWEB, 2, 24, 3));
            offers.add(offer(Items.SPIDER_EYE, 2, Items.FERMENTED_SPIDER_EYE, 2, 24, 4));
            offers.add(offer(Items.SPIDER_EYE, 4, Items.EMERALD, 3, 24, 4));
            addFiftyFiftyOffer(offers, Items.STRING, 12, enchants, random, Items.COBWEB, Items.POTION);
        } else if (type == EntityType.ENDERMAN || type == EntityType.ENDERMITE) {
            offers.add(offer(Items.ENDER_PEARL, 2, Items.ENDER_EYE, 1, 16, 5));
            offers.add(offer(Items.ENDER_PEARL, 4, Items.OBSIDIAN, 6, 24, 4));
            offers.add(offer(Items.ENDER_PEARL, 4, Items.CHORUS_FRUIT, 6, 24, 3));
            offers.add(offer(Items.ENDER_PEARL, 6, Items.ENDER_CHEST, 1, 8, 6));
            addFiftyFiftyOffer(offers, Items.ENDER_PEARL, 8, enchants, random, Items.SHULKER_SHELL, Items.DRAGON_BREATH);
        } else if (type == EntityType.BLAZE) {
            offers.add(offer(Items.BLAZE_ROD, 2, Items.BLAZE_POWDER, 6, 32, 3));
            offers.add(offer(Items.COAL, 8, Items.BLAZE_ROD, 2, 24, 4));
            offers.add(offer(Items.BLAZE_ROD, 3, Items.FIRE_CHARGE, 6, 24, 3));
            offers.add(offer(Items.BLAZE_ROD, 4, Items.MAGMA_CREAM, 4, 24, 4));
            addFiftyFiftyOffer(offers, Items.BLAZE_ROD, 8, enchants, random, Items.GLOWSTONE, Items.DIAMOND);
        } else if (type == EntityType.GHAST) {
            offers.add(offer(Items.GUNPOWDER, 4, Items.GHAST_TEAR, 2, 16, 5));
            offers.add(offer(Items.GHAST_TEAR, 2, Items.END_CRYSTAL, 1, 8, 8));
            offers.add(offer(Items.GUNPOWDER, 6, Items.FIRE_CHARGE, 6, 24, 3));
            addFiftyFiftyOffer(offers, Items.GUNPOWDER, 12, enchants, random, Items.GHAST_TEAR, Items.END_CRYSTAL);
        } else if (type == EntityType.PIGLIN || type == EntityType.PIGLIN_BRUTE || type == EntityType.ZOMBIFIED_PIGLIN) {
            offers.add(offer(Items.GOLD_INGOT, 2, Items.ENDER_PEARL, 4, 24, 4));
            offers.add(offer(Items.GOLD_INGOT, 2, Items.CRYING_OBSIDIAN, 4, 24, 4));
            offers.add(offer(Items.GOLD_INGOT, 4, Items.SPECTRAL_ARROW, 12, 24, 3));
            offers.add(offer(Items.GOLD_INGOT, 10, Items.NETHERITE_SCRAP, 1, 8, 8));
            if (type == EntityType.ZOMBIFIED_PIGLIN) {
                offers.add(offer(Items.ROTTEN_FLESH, 4, Items.GOLD_NUGGET, 6, 32, 2));
            }
            addFiftyFiftyOffer(offers, Items.GOLD_INGOT, 8, enchants, random, Items.NETHERITE_SCRAP, Items.MUSIC_DISC_PIGSTEP);
        } else if (type == EntityType.HOGLIN || type == EntityType.ZOGLIN) {
            offers.add(offer(Items.CRIMSON_FUNGUS, 4, Items.PORKCHOP, 4, 24, 3));
            offers.add(offer(Items.CRIMSON_FUNGUS, 4, Items.LEATHER, 4, 24, 3));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.COOKED_PORKCHOP, 3, 24, 3));
            addFiftyFiftyOffer(offers, Items.CRIMSON_FUNGUS, 8, enchants, random, Items.NETHERITE_SCRAP, Items.SHROOMLIGHT);
        } else if (type == EntityType.WITCH) {
            offers.add(offer(Items.GLASS_BOTTLE, 4, PotionContents.createItemStack(Items.POTION, Potions.STRONG_HEALING), 16, 4));
            offers.add(offer(Items.GLASS_BOTTLE, 4, PotionContents.createItemStack(Items.POTION, Potions.FIRE_RESISTANCE), 16, 4));
            offers.add(offer(Items.REDSTONE, 4, Items.GLOWSTONE_DUST, 6, 24, 3));
            offers.add(offer(Items.SUGAR, 6, Items.REDSTONE, 6, 24, 3));
            offers.add(offer(Items.SPIDER_EYE, 4, Items.EXPERIENCE_BOTTLE, 4, 24, 4));
            addFiftyFiftyOffer(offers, Items.GLASS_BOTTLE, 12, enchants, random, Items.TOTEM_OF_UNDYING, Items.BREWING_STAND);
        } else if (type == EntityType.SLIME || type == EntityType.MAGMA_CUBE) {
            if (type == EntityType.SLIME) {
                offers.add(offer(Items.SLIME_BALL, 4, Items.SLIME_BLOCK, 1, 24, 3));
                offers.add(offer(Items.SLIME_BALL, 4, Items.STICKY_PISTON, 2, 16, 4));
                offers.add(offer(Items.SLIME_BALL, 6, Items.LEAD, 2, 16, 3));
                addFiftyFiftyOffer(offers, Items.SLIME_BALL, 10, enchants, random, Items.SLIME_BLOCK, Items.DIAMOND);
            } else {
                offers.add(offer(Items.MAGMA_CREAM, 4, Items.MAGMA_BLOCK, 4, 24, 3));
                offers.add(offer(Items.MAGMA_CREAM, 4, Items.FROGSPAWN, 1, 8, 5));
                offers.add(offer(Items.MAGMA_CREAM, 6, Items.BLAZE_POWDER, 4, 24, 4));
                addFiftyFiftyOffer(offers, Items.MAGMA_CREAM, 10, enchants, random, Items.NETHERITE_SCRAP, Items.OCHRE_FROGLIGHT);
            }
        } else if (type == EntityType.SQUID || type == EntityType.GLOW_SQUID || type == EntityType.COD
                || type == EntityType.SALMON || type == EntityType.PUFFERFISH || type == EntityType.TROPICAL_FISH
                || type == EntityType.AXOLOTL || type == EntityType.TURTLE || type == EntityType.FROG
                || type == EntityType.TADPOLE || type == EntityType.DOLPHIN) {
            Item primary = (type == EntityType.GLOW_SQUID) ? Items.GLOW_INK_SAC
                    : (type == EntityType.TURTLE) ? Items.TURTLE_SCUTE
                    : (type == EntityType.FROG) ? Items.PEARLESCENT_FROGLIGHT
                    : Items.INK_SAC;
            offers.add(offer(Items.KELP, 4, primary, 3, 24, 3));
            offers.add(offer(Items.KELP, 4, Items.COD, 4, 24, 2));
            offers.add(offer(Items.KELP, 4, Items.SALMON, 4, 24, 2));
            offers.add(offer(Items.KELP, 6, Items.PRISMARINE_SHARD, 4, 24, 4));
            addFiftyFiftyOffer(offers, Items.KELP, 12, enchants, random, Items.HEART_OF_THE_SEA, Items.NAUTILUS_SHELL);
        } else if (type == EntityType.BEE) {
            offers.add(offer(Items.DANDELION, 4, Items.HONEYCOMB, 4, 24, 3));
            offers.add(offer(Items.POPPY, 4, Items.HONEY_BOTTLE, 2, 24, 3));
            offers.add(offer(Items.DANDELION, 8, Items.BEEHIVE, 1, 8, 5));
            addFiftyFiftyOffer(offers, Items.DANDELION, 12, enchants, random, Items.HONEY_BLOCK, Items.GOLDEN_APPLE);
        } else if (type == EntityType.WOLF || type == EntityType.CAT || type == EntityType.OCELOT
                || type == EntityType.FOX || type == EntityType.PARROT || type == EntityType.PANDA
                || type == EntityType.POLAR_BEAR || type == EntityType.GOAT || type == EntityType.ALLAY
                || type == EntityType.SNIFFER || type == EntityType.ARMADILLO || type == EntityType.STRIDER) {
            addCompanionAndWildOffers(type, offers, random);
            addFiftyFiftyOffer(offers, Items.EMERALD, 4, enchants, random, Items.TOTEM_OF_UNDYING, Items.DIAMOND);
        } else if (type == EntityType.IRON_GOLEM || type == EntityType.SNOW_GOLEM) {
            if (type == EntityType.IRON_GOLEM) {
                offers.add(offer(Items.POPPY, 4, Items.IRON_INGOT, 4, 24, 4));
                offers.add(offer(Items.POPPY, 16, Items.IRON_BLOCK, 2, 12, 6));
                addFiftyFiftyOffer(offers, Items.POPPY, 16, enchants, random, Items.IRON_BLOCK, Items.DIAMOND_BLOCK);
            } else {
                offers.add(offer(Items.SNOWBALL, 8, Items.PACKED_ICE, 4, 24, 3));
                offers.add(offer(Items.SNOWBALL, 12, Items.BLUE_ICE, 2, 16, 4));
                offers.add(offer(Items.SNOWBALL, 4, Items.CARVED_PUMPKIN, 2, 16, 2));
                addFiftyFiftyOffer(offers, Items.SNOWBALL, 16, enchants, random, Items.BLUE_ICE, Items.DIAMOND);
            }
        } else if (type == EntityType.EVOKER || type == EntityType.PILLAGER || type == EntityType.VINDICATOR
                || type == EntityType.RAVAGER || type == EntityType.VEX) {
            offers.add(offer(Items.EMERALD, 4, Items.CROSSBOW, 1, 12, 4));
            offers.add(offer(Items.EMERALD, 4, Items.EXPERIENCE_BOTTLE, 4, 24, 4));
            if (type == EntityType.EVOKER) {
                offers.add(offer(Items.EMERALD, 12, Items.TOTEM_OF_UNDYING, 1, 8, 10));
            } else if (type == EntityType.RAVAGER) {
                offers.add(offer(Items.EMERALD, 6, Items.SADDLE, 1, 8, 6));
            }
            addFiftyFiftyOffer(offers, Items.EMERALD, 8, enchants, random, Items.TOTEM_OF_UNDYING, Items.EMERALD_BLOCK);
        } else if (type == EntityType.BREEZE) {
            offers.add(offer(Items.WIND_CHARGE, 4, Items.BREEZE_ROD, 2, 24, 4));
            offers.add(offer(Items.BREEZE_ROD, 4, Items.WIND_CHARGE, 12, 24, 3));
            offers.add(offer(Items.BREEZE_ROD, 12, Items.HEAVY_CORE, 1, 4, 15));
            addFiftyFiftyOffer(offers, Items.WIND_CHARGE, 8, enchants, random, Items.HEAVY_CORE, Items.BREEZE_ROD);
        } else if (type == EntityType.GUARDIAN || type == EntityType.ELDER_GUARDIAN) {
            offers.add(offer(Items.COD, 4, Items.PRISMARINE_SHARD, 6, 24, 3));
            offers.add(offer(Items.COD, 4, Items.PRISMARINE_CRYSTALS, 4, 24, 3));
            offers.add(offer(Items.COD, 8, Items.SPONGE, 2, 12, 6));
            addFiftyFiftyOffer(offers, Items.COD, 12, enchants, random, Items.HEART_OF_THE_SEA, Items.TRIDENT);
        } else if (type == EntityType.SHULKER) {
            offers.add(offer(Items.CHORUS_FRUIT, 6, Items.SHULKER_SHELL, 2, 16, 6));
            offers.add(offer(Items.POPPED_CHORUS_FRUIT, 4, Items.PURPUR_BLOCK, 12, 24, 3));
            addFiftyFiftyOffer(offers, Items.CHORUS_FRUIT, 12, enchants, random, Items.SHULKER_BOX, Items.ELYTRA);
        } else if (type == EntityType.PHANTOM) {
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.PHANTOM_MEMBRANE, 2, 24, 4));
            offers.add(offer(Items.PHANTOM_MEMBRANE, 2, PotionContents.createItemStack(Items.POTION, Potions.SLOW_FALLING), 12, 5));
            addFiftyFiftyOffer(offers, Items.PHANTOM_MEMBRANE, 6, enchants, random, Items.ELYTRA, Items.EXPERIENCE_BOTTLE);
        } else if (type == EntityType.WARDEN) {
            offers.add(offer(Items.SCULK, 4, Items.ECHO_SHARD, 2, 16, 6));
            offers.add(offer(Items.AMETHYST_SHARD, 6, Items.RECOVERY_COMPASS, 1, 8, 8));
            offers.add(offer(Items.SCULK, 12, Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE, 1, 4, 15));
            addFiftyFiftyOffer(offers, Items.SCULK, 12, enchants, random, Items.NETHER_STAR, Items.ENCHANTED_GOLDEN_APPLE);
        } else {
            // Universal fallback for Silverfish, Bat, Villager-like, Bosses, and ANY modded mob
            offers.add(offer(Items.WHEAT, 4, Items.BREAD, 4, 32, 2));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.IRON_INGOT, 2, 24, 4));
            offers.add(offer(Items.BONE, 4, Items.COAL, 6, 24, 3));
            offers.add(offer(Items.EMERALD, 2, pickRandom(random,
                    new ItemStack(Items.DIAMOND, 1),
                    new ItemStack(Items.GOLDEN_APPLE, 2),
                    new ItemStack(Items.EXPERIENCE_BOTTLE, 6),
                    new ItemStack(Items.AMETHYST_SHARD, 6)
            ), 16, 5));
            addFiftyFiftyOffer(offers, Items.EMERALD, 4, enchants, random, Items.ENCHANTED_GOLDEN_APPLE, Items.NETHERITE_SCRAP);
        }

        return offers;
    }

    private static void addCowOffers(MerchantOffers offers, RandomSource random) {
        offers.add(offer(Items.WHEAT, 2, Items.LEATHER, 2, 32, 2));
        offers.add(offer(Items.WHEAT, 6, Items.MILK_BUCKET, 1, 16, 4));
        offers.add(offer(Items.WHEAT, 3, Items.BEEF, 2, 32, 2));
        offers.add(offer(Items.WHEAT, 4, Items.COOKED_BEEF, 2, 32, 3));
        offers.add(offer(Items.WHEAT, 6, pickRandom(random,
                new ItemStack(Items.COOKED_BEEF, 5),
                new ItemStack(Items.LEATHER, 6),
                new ItemStack(Items.HAY_BLOCK, 2),
                new ItemStack(Items.BONE_MEAL, 8)
        ), 16, 4));
    }

    private static void addCompanionAndWildOffers(EntityType<?> type, MerchantOffers offers, RandomSource random) {
        if (type == EntityType.WOLF) {
            offers.add(offer(Items.BONE, 4, Items.EMERALD, 2, 24, 3));
            offers.add(offer(Items.ROTTEN_FLESH, 4, Items.BEEF, 2, 24, 2));
        } else if (type == EntityType.CAT || type == EntityType.OCELOT) {
            offers.add(offer(Items.COD, 4, Items.PHANTOM_MEMBRANE, 2, 16, 4));
            offers.add(offer(Items.SALMON, 4, Items.STRING, 6, 24, 2));
        } else if (type == EntityType.FOX) {
            offers.add(offer(Items.SWEET_BERRIES, 4, Items.EMERALD, 2, 24, 3));
            offers.add(offer(Items.SWEET_BERRIES, 6, Items.FEATHER, 6, 24, 2));
        } else if (type == EntityType.PARROT) {
            offers.add(offer(Items.WHEAT_SEEDS, 4, Items.FEATHER, 6, 24, 2));
            offers.add(offer(Items.COOKIE, 1, MUSIC_DISCS.get(random.nextInt(MUSIC_DISCS.size())), 1, 8, 8));
        } else if (type == EntityType.PANDA) {
            offers.add(offer(Items.BAMBOO, 6, Items.SLIME_BALL, 2, 16, 4));
            offers.add(offer(Items.BAMBOO, 4, Items.CAKE, 1, 12, 4));
        } else if (type == EntityType.POLAR_BEAR || type == EntityType.GOAT) {
            offers.add(offer(Items.COD, 4, Items.PACKED_ICE, 4, 24, 3));
            offers.add(offer(Items.WHEAT, 4, Items.MILK_BUCKET, 1, 16, 4));
        } else if (type == EntityType.ALLAY) {
            offers.add(offer(Items.AMETHYST_SHARD, 4, Items.ECHO_SHARD, 1, 12, 5));
            offers.add(offer(Items.AMETHYST_SHARD, 2, Items.EXPERIENCE_BOTTLE, 4, 24, 4));
        } else if (type == EntityType.SNIFFER) {
            offers.add(offer(Items.TORCHFLOWER_SEEDS, 4, Items.SNIFFER_EGG, 1, 6, 8));
            offers.add(offer(Items.MOSS_BLOCK, 4, Items.PITCHER_POD, 2, 16, 4));
        } else if (type == EntityType.ARMADILLO) {
            offers.add(offer(Items.SPIDER_EYE, 2, Items.ARMADILLO_SCUTE, 3, 24, 4));
            offers.add(offer(Items.SPIDER_EYE, 4, Items.WOLF_ARMOR, 1, 8, 6));
        } else if (type == EntityType.STRIDER) {
            offers.add(offer(Items.WARPED_FUNGUS, 3, Items.STRING, 6, 24, 3));
            offers.add(offer(Items.WARPED_FUNGUS, 6, Items.MAGMA_CREAM, 4, 24, 3));
        }
    }

    /**
     * Adds one 50/50 lucky bonus offer: half of mobs roll a high-value jackpot,
     * the other half roll a humorous dud.
     */
    private static void addFiftyFiftyOffer(
            MerchantOffers offers,
            Item costItem,
            int costCount,
            HolderLookup.RegistryLookup<Enchantment> enchants,
            RandomSource random,
            Item jackpotA,
            Item jackpotB
    ) {
        ItemStack reward;
        if (random.nextBoolean()) {
            reward = switch (random.nextInt(4)) {
                case 0 -> new ItemStack(jackpotA, 1);
                case 1 -> new ItemStack(jackpotB, 1);
                case 2 -> {
                    ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
                    ItemEnchantments.Mutable builder = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
                    builder.set(enchants.getOrThrow(Enchantments.MENDING), 1);
                    book.set(DataComponents.STORED_ENCHANTMENTS, builder.toImmutable());
                    yield book;
                }
                default -> new ItemStack(Items.DIAMOND, 2);
            };
        } else {
            reward = pickRandom(random,
                    new ItemStack(Items.POISONOUS_POTATO, 1),
                    new ItemStack(Items.DEAD_BUSH, 1),
                    new ItemStack(Items.STICK, 2),
                    new ItemStack(Items.DIRT, 4)
            );
        }
        offers.add(offer(costItem, costCount, reward, 8, 12));
    }

    private static MerchantOffer offer(Item cost, int costCount, Item reward, int rewardCount, int maxUses, int xp) {
        return offer(cost, costCount, new ItemStack(reward, rewardCount), maxUses, xp);
    }

    private static MerchantOffer offer(Item cost, int costCount, ItemStack reward, int maxUses, int xp) {
        return new MerchantOffer(new ItemCost(cost, costCount), reward, maxUses, xp, 0.05F);
    }

    private static ItemStack pickRandom(RandomSource random, ItemStack... choices) {
        return choices[random.nextInt(choices.length)].copy();
    }

    private static Item woolForColor(DyeColor color) {
        return switch (color) {
            case ORANGE -> Items.ORANGE_WOOL;
            case MAGENTA -> Items.MAGENTA_WOOL;
            case LIGHT_BLUE -> Items.LIGHT_BLUE_WOOL;
            case YELLOW -> Items.YELLOW_WOOL;
            case LIME -> Items.LIME_WOOL;
            case PINK -> Items.PINK_WOOL;
            case GRAY -> Items.GRAY_WOOL;
            case LIGHT_GRAY -> Items.LIGHT_GRAY_WOOL;
            case CYAN -> Items.CYAN_WOOL;
            case PURPLE -> Items.PURPLE_WOOL;
            case BLUE -> Items.BLUE_WOOL;
            case BROWN -> Items.BROWN_WOOL;
            case GREEN -> Items.GREEN_WOOL;
            case RED -> Items.RED_WOOL;
            case BLACK -> Items.BLACK_WOOL;
            default -> Items.WHITE_WOOL;
        };
    }

    private static Item carpetForColor(DyeColor color) {
        return switch (color) {
            case ORANGE -> Items.ORANGE_CARPET;
            case MAGENTA -> Items.MAGENTA_CARPET;
            case LIGHT_BLUE -> Items.LIGHT_BLUE_CARPET;
            case YELLOW -> Items.YELLOW_CARPET;
            case LIME -> Items.LIME_CARPET;
            case PINK -> Items.PINK_CARPET;
            case GRAY -> Items.GRAY_CARPET;
            case LIGHT_GRAY -> Items.LIGHT_GRAY_CARPET;
            case CYAN -> Items.CYAN_CARPET;
            case PURPLE -> Items.PURPLE_CARPET;
            case BLUE -> Items.BLUE_CARPET;
            case BROWN -> Items.BROWN_CARPET;
            case GREEN -> Items.GREEN_CARPET;
            case RED -> Items.RED_CARPET;
            case BLACK -> Items.BLACK_CARPET;
            default -> Items.WHITE_CARPET;
        };
    }
}
