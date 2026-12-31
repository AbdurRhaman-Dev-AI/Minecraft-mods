package com.abdur.necromancy.gametest;

import com.abdur.necromancy.giants.GiantCreature;
import com.abdur.necromancy.giants.ModGiants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class GiantsTests {
    @GameTest(template = "empty", batch = "giants")
    public static void sizesAndRebirth(GameTestHelper helper) {
        GiantCreature leviathan = helper.spawn(ModGiants.LEVIATHAN.get(), new BlockPos(2, 2, 2));
        GiantCreature kraken = helper.spawn(ModGiants.JELLYKRAKEN.get(), new BlockPos(2, 2, 2));
        GiantCreature phoenix = helper.spawn(ModGiants.PHOENIX.get(), new BlockPos(2, 2, 2));
        helper.assertTrue(leviathan.getBbHeight() >= 3 && leviathan.getBbHeight() <= 5, "Leviathan height");
        helper.assertTrue(kraken.getBbHeight() >= 5 && kraken.getBbHeight() <= 7, "Kraken height");
        helper.assertTrue(phoenix.getBbHeight() == 3, "Phoenix height");
        phoenix.rebirthChance = 1;
        phoenix.setHealth(0);
        phoenix.die(phoenix.damageSources().generic());
        helper.assertTrue(phoenix.getHealth() > 0, "Phoenix failed to revive");
        CompoundTag saved = new CompoundTag();
        phoenix.addAdditionalSaveData(saved);
        helper.assertTrue(saved.getBoolean("Reborn"), "Rebirth was not saved");
        phoenix.setHealth(0);
        phoenix.die(phoenix.damageSources().generic());
        helper.assertTrue(phoenix.isDeadOrDying(), "Phoenix revived twice");
        leviathan.discard();
        kraken.discard();
        phoenix.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "giants")
    public static void krakenCanGrabAndShock(GameTestHelper helper) {
        GiantCreature kraken = helper.spawn(ModGiants.JELLYKRAKEN.get(), new BlockPos(2, 2, 2));
        GiantCreature phoenix = helper.spawn(ModGiants.PHOENIX.get(), new BlockPos(4, 2, 2));
        float health = phoenix.getHealth();
        kraken.executeAbility(helper.getLevel(), phoenix, 1);
        helper.assertTrue(phoenix.getHealth() < health, "Grab did not damage");
        kraken.executeAbility(helper.getLevel(), phoenix, 2);
        helper.assertTrue(phoenix.getDeltaMovement().lengthSqr() > 0, "Shock did not move victim");
        kraken.discard();
        phoenix.discard();
        helper.succeed();
    }
}
