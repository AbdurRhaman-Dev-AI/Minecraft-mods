package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.arsenal.SetBonus;
import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.boss.Cold;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.registry.ModSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The road to a boss: ores, potions, armour, the cold and the crypt. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class PrepTests {

    @GameTest(template = "empty", batch = "prep")
    public static void oresSmeltBrewAndGenerate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var features = level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        for (String name : new String[] {"ember_ore", "frost_crystal_ore"})
            helper.assertTrue(features.containsKey(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name)), "No ore feature " + name);
        helper.assertTrue(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "ember_ingot_from_smelting")).isPresent(),
                "Raw ember cannot be smelted");
        var brewing = level.potionBrewing();
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.AWKWARD);
        helper.assertTrue(brewing.hasMix(awkward, new ItemStack(ModPrep.RAW_EMBER.get())), "Warmth cannot be brewed");
        helper.assertTrue(brewing.hasMix(awkward, new ItemStack(Items.AMETHYST_SHARD)), "Sundering cannot be brewed");
        BlockPos at = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(at, ModPrep.EMBER_ORE.get().defaultBlockState());
        var drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(at), level, at, null, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.stream().anyMatch(s -> s.is(ModPrep.RAW_EMBER.get())), "Ember ore drops " + drops);
        level.removeBlock(at, false);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prep")
    public static void fireArmourAndWarmthKeepTheColdOut(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(Cold.damageFactor(player) == Cold.EXPOSED_DAMAGE, "Unprotected factor " + Cold.damageFactor(player));
        for (int i = 0; i < 100; i++)
            Cold.bite(player);
        helper.assertTrue(player.isFullyFrozen(), "The cold never bit");
        player.setTicksFrozen(0);
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (int i = 0; i < 4; i++)
            player.setItemSlot(slots[i], new ItemStack(ModSets.INFERNO_ARMOR.get(i).get()));
        SetBonus.apply(player, Theme.INFERNO);
        helper.assertTrue(player.hasEffect(MobEffects.REGENERATION) && player.hasEffect(MobEffects.FIRE_RESISTANCE), "The fire set gives too little");
        helper.assertTrue(Cold.damageFactor(player) == 1, "Fire armour does not stop the cold");
        for (EquipmentSlot slot : slots)
            player.setItemSlot(slot, ItemStack.EMPTY);
        player.addEffect(new MobEffectInstance(ModPrep.WARMTH, 200));
        helper.assertTrue(Cold.damageFactor(player) == 1, "The potion does not stop the cold");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "prep")
    public static void theShadeIsWeakerAndStaysFallen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FrostQueen queen = ModBosses.FROST_QUEEN.get().create(level);
        queen.makeShade();
        queen.appear(1);
        helper.assertTrue(queen.getMaxHealth() < 500, "The shade has " + queen.getMaxHealth() + " health");
        FrostQueen again = ModBosses.FROST_QUEEN.get().create(level);
        again.load(queen.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        helper.assertTrue(again.isShade(), "The shade was not saved");
        helper.assertTrue(ModPrep.SUNDERED.get() != null && queen.canBeAffected(new MobEffectInstance(ModPrep.SUNDERED, 100)), "She cannot be sundered");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "castle2", timeoutTicks = 6000)
    public static void theCryptHoldsItsSealAndTheSeamItsCrystal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RealmSites.ensure(level, Act.FROST);
        BlockPos seal = RealmSites.crypt(level, Act.FROST), seam = RealmSites.deposit(level, Act.FROST);
        helper.assertTrue(level.getBlockState(seal).is(ModRealm.CRYPT_SEAL.get()), "No seal in the crypt");
        for (int ahead = 1; ahead <= 10; ahead++)
            helper.assertTrue(level.getBlockState(seal.offset(0, 0, ahead)).isAir(), "The crypt is filled in at " + ahead);
        int ore = 0;
        for (BlockPos pos : BlockPos.betweenClosed(seam.offset(-3, -2, -3), seam.offset(3, 1, 3)))
            if (level.getBlockState(pos).is(ModPrep.FROST_CRYSTAL_ORE.get()))
                ore++;
        helper.assertTrue(ore >= 20, "Only " + ore + " crystal ore in the seam");
        helper.succeed();
    }
}
