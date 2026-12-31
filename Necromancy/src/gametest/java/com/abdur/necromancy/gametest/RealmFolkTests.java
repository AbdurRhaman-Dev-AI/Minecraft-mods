package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.registry.ModFrost;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The creatures and village people of the Frost realm. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class RealmFolkTests {

    @GameTest(template = "empty", batch = "folk")
    public static void everyCreatureHasThreeForms(GameTestHelper helper) {
        for (int i = 0; i < ModFrost.CREATURES.size(); i++) {
            RealmCreature creature = ModFrost.CREATURES.get(i).get().create(helper.getLevel());
            float common = ModFrost.KINDS.get(i).health();
            creature.setForm(0);
            double small = creature.getBbHeight();
            helper.assertTrue(creature.getMaxHealth() == common, "Common health is " + creature.getMaxHealth());
            creature.setForm(2);
            helper.assertTrue(creature.getMaxHealth() > common * 2 && creature.getBbHeight() > small, "The rare form is no stronger");
            net.minecraft.nbt.CompoundTag saved = creature.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            RealmCreature again = ModFrost.CREATURES.get(i).get().create(helper.getLevel());
            again.load(saved);
            helper.assertTrue(again.form() == 2 && again.getMaxHealth() == creature.getMaxHealth(), "The form was not saved");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "folk")
    public static void villagersHaveSomethingToSell(GameTestHelper helper) {
        for (var type : ModFrost.VILLAGERS) {
            RealmVillager villager = type.get().create(helper.getLevel());
            helper.assertTrue(villager.getOffers().size() >= 4, type.getId() + " sells only " + villager.getOffers().size() + " things");
            helper.assertTrue(villager.getOffers().stream().noneMatch(offer -> offer.getResult().getItem() instanceof net.minecraft.world.item.ArmorItem),
                    type.getId() + " sells armour");
            villager.live(new BlockPos(3, 70, 4));
            RealmVillager again = type.get().create(helper.getLevel());
            again.load(villager.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
            helper.assertTrue(again.getRestrictCenter().equals(new BlockPos(3, 70, 4)), "Home was not saved");
        }
        helper.succeed();
    }
}
