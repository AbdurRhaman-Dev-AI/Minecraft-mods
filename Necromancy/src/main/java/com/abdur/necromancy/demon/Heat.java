package com.abdur.necromancy.demon;

import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.arsenal.Theme;
import com.abdur.necromancy.boss.DamageKind;
import com.abdur.necromancy.registry.ModPrep;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The furnace around the Demon General on his own ground: without frost armour or a cinder ward it wears you down. */
public final class Heat {
    /** How much harder his blows land on someone with no protection at all. */
    public static final float EXPOSED_DAMAGE = 1.7f;
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Heat() {
    }

    /** 0 for none, 1 for complete protection; each piece of frost armour gives a quarter. */
    public static float coolness(LivingEntity wearer) {
        if (wearer.hasEffect(ModPrep.CINDER_WARD))
            return 1;
        int pieces = 0;
        for (EquipmentSlot slot : ARMOR_SLOTS)
            if (wearer.getItemBySlot(slot).getItem() instanceof NecroArmor armor && armor.theme() == Theme.FROST)
                pieces++;
        return pieces / 4f;
    }

    public static float damageFactor(LivingEntity victim) {
        return 1 + (EXPOSED_DAMAGE - 1) * (1 - coolness(victim));
    }

    /** Called once a second for those near him. It passes armour and fire resistance: only real cold helps. */
    public static void sear(net.minecraft.world.entity.Entity source, LivingEntity victim) {
        float cool = coolness(victim);
        if (cool >= 1)
            return;
        if (victim.hurt(DamageKind.SOUL.source(source, null), 2 * (1 - cool)) && victim.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.FLAME, victim.getX(), victim.getY(.6), victim.getZ(), 8, .3, .5, .3, .01);
    }
}
