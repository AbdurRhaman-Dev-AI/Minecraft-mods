package com.abdur.necromancy.demon;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

/** The demon steel blades: they set what they cut alight, and the General's own also drinks a little. */
public class KatanaItem extends SwordItem {
    private final int fire;
    private final float drink;

    public KatanaItem(Tier tier, Properties properties, int fire, float drink) {
        super(tier, properties);
        this.fire = fire;
        this.drink = drink;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.igniteForSeconds(fire);
        attacker.heal(drink);
        return super.hurtEnemy(stack, target, attacker);
    }
}
