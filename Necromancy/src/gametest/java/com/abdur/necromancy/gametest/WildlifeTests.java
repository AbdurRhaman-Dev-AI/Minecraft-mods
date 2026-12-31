package com.abdur.necromancy.gametest;

import com.abdur.necromancy.wildlife.VoidBeetle;
import com.abdur.necromancy.wildlife.VoidBug;
import com.abdur.necromancy.wildlife.VoidButterfly;
import com.abdur.necromancy.wildlife.VoidFirefly;
import com.abdur.necromancy.wildlife.Wildlife;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The small wildlife of the void: shell, charge, flash, mining and the flyers' tricks. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class WildlifeTests {
    @GameTest(template = "empty", batch = "wildlife")
    public static void theBeetleShellTurnsWeakBlows(GameTestHelper helper) {
        VoidBeetle beetle = helper.spawn(Wildlife.BEETLE.get(), new BlockPos(2, 2, 2));
        Husk husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(5, 2, 2));
        helper.assertFalse(beetle.hurt(beetle.damageSources().mobAttack(husk), 2), "A weak blow went through");
        helper.assertTrue(beetle.getHealth() == beetle.getMaxHealth(), "Health was lost");
        helper.assertTrue(beetle.mode() == VoidBug.CHARGE, "It did not charge its attacker");
        beetle.invulnerableTime = 0;
        helper.assertTrue(beetle.hurt(beetle.damageSources().mobAttack(husk), 9), "A heavy blow did nothing");
        husk.discard();
        beetle.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wildlife")
    public static void theBeetleFlashesAndMines(GameTestHelper helper) {
        VoidBeetle beetle = helper.spawn(Wildlife.BEETLE.get(), new BlockPos(2, 2, 2));
        Husk husk = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(4, 2, 2));
        husk.setTarget(beetle);
        helper.assertTrue(beetle.greenFlash(), "No flash");
        helper.assertTrue(husk.getTarget() == null, "The predator was not scared off");
        husk.discard();
        BlockPos crystal = new BlockPos(2, 2, 4);
        helper.setBlock(crystal.below(), Blocks.STONE);
        helper.setBlock(crystal, Blocks.AMETHYST_CLUSTER);
        helper.assertTrue(beetle.mine(helper.absolutePos(crystal)), "Nothing mined");
        helper.assertTrue(beetle.fragments() == 1, "No fragment kept");
        helper.assertBlockPresent(Blocks.AIR, crystal);
        beetle.discard();
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "wildlife")
    public static void theFlyersBlinkAndBurst(GameTestHelper helper) {
        for (int x = 0; x <= 8; x++)
            for (int z = 0; z <= 8; z++)
                helper.setBlock(new BlockPos(x, 1, z), Blocks.END_STONE);
        VoidButterfly butterfly = helper.spawn(Wildlife.BUTTERFLY.get(), new BlockPos(4, 3, 4));
        var before = butterfly.position();
        boolean jumped = false;
        for (int i = 0; i < 20 && !jumped; i++)
            jumped = butterfly.blink();
        helper.assertTrue(jumped && butterfly.position().distanceTo(before) >= 3, "The butterfly did not blink");
        VoidFirefly firefly = helper.spawn(Wildlife.FIREFLY.get(), new BlockPos(2, 3, 2));
        helper.assertTrue(firefly.lightBurst(), "No light burst");
        helper.assertFalse(firefly.lightBurst(), "The burst has no rest");
        firefly.becomeBeacon();
        helper.assertTrue(firefly.mode() == VoidBug.BEACON, "Not a beacon");
        butterfly.discard();
        firefly.discard();
        helper.succeed();
    }
}
