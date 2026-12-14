package com.abdur.godtechascension.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import org.joml.Vector3f;

import java.util.List;

/**
 * 3D Toxic-Bio Delta Axe: inflicts 8 seconds of Poison on hit, carries built-in
 * Efficiency V / Silk Touch / Unbreaking III, swings at 2x Diamond Axe speed,
 * and repairs with Titanium Ingots.
 */
public class DeltaAxeItem extends GodTechAxeItem {

    public static final int POISON_TICKS = 160; // 8 seconds (8 * 20)
    public static final int POISON_AMPLIFIER = 1; // Poison II

    private static final DustParticleOptions TOXIC_GREEN_DUST =
            new DustParticleOptions(new Vector3f(0.18F, 0.96F, 0.25F), 1.35F);

    public DeltaAxeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        applyPoisonEffect(target);
        if (!target.level().isClientSide && target.level() instanceof ServerLevel sl) {
            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.55D;
            double cz = target.getZ();
            sl.sendParticles(TOXIC_GREEN_DUST, cx, cy, cz, 14, 0.35D, 0.4D, 0.35D, 0.04D);
            sl.sendParticles(ParticleTypes.ITEM_SLIME, cx, cy, cz, 10, 0.35D, 0.35D, 0.35D, 0.08D);
            sl.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 8, 0.3D, 0.35D, 0.3D, 0.05D);
            sl.playSound(null, target.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.PLAYERS, 0.85F, 1.35F);
        }
        return hit;
    }

    /**
     * Inflicts an 8-second (160 tick) Poison effect on struck targets.
     */
    public static void applyPoisonEffect(LivingEntity target) {
        if (target == null) {
            return;
        }
        target.addEffect(new MobEffectInstance(MobEffects.POISON, POISON_TICKS, POISON_AMPLIFIER));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.godtechascension.delta_axe").withStyle(ChatFormatting.GREEN));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
