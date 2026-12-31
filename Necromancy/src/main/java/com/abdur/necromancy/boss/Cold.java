package com.abdur.necromancy.boss;

import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.registry.ModPrep;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The deep cold around the Frost Queen on her own ground: without fire armour or a warming potion it kills. */
public final class Cold {
    /** How much harder her blows land on someone with no protection at all. */
    public static final float EXPOSED_DAMAGE = 1.7f;
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Cold() {
    }

    /** 0 for none, 1 for complete protection; each piece of fire armour gives a quarter. */
    public static float warmth(LivingEntity wearer) {
        if (wearer.hasEffect(ModPrep.WARMTH))
            return 1;
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS)
            if (wearer.getItemBySlot(slot).getItem() instanceof com.abdur.necromancy.arsenal.NecroArmor armor && armor.theme() == Theme.INFERNO)
                pieces++;
        return pieces / 4f;
    }

    public static float damageFactor(LivingEntity victim) {
        return 1 + (EXPOSED_DAMAGE - 1) * (1 - warmth(victim));
    }

    /** Called every tick for those near her: the unprotected slowly freeze through. */
    public static void bite(LivingEntity victim) {
        float warm = warmth(victim);
        if (warm >= 1 || !victim.canFreeze())
            return;
        // Vanilla thaws two ticks a tick, so this climbs to frozen in about ten seconds with no protection
        int full = victim.getTicksRequiredToFreeze() + 4;
        int gain = warm >= .5f ? 2 : 3;
        victim.setTicksFrozen(Math.min(full, victim.getTicksFrozen() + gain));
    }
}
