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
 * 3D Volcanic-Cryo Empire Axe: inflicts 5 seconds of instant freezing on hit, carries built-in
 * Efficiency V / Silk Touch / Unbreaking III, swings at 2x Diamond Axe speed,
 * and repairs with Titanium Ingots.
 */
public class EmpireAxeItem extends GodTechAxeItem {

    public static final int FREEZE_TICKS = 100; // 5 seconds (5 * 20)
    public static final int SLOWDOWN_AMPLIFIER = 2;

    private static final DustParticleOptions CRYO_ICE_DUST =
            new DustParticleOptions(new Vector3f(0.28F, 0.90F, 1.0F), 1.3F);

    public EmpireAxeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        applyInstantFreezeEffect(target);
        if (!target.level().isClientSide && target.level() instanceof ServerLevel sl) {
            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.55D;
            double cz = target.getZ();
            sl.sendParticles(ParticleTypes.SNOWFLAKE, cx, cy, cz, 16, 0.38D, 0.45D, 0.38D, 0.05D);
            sl.sendParticles(CRYO_ICE_DUST, cx, cy, cz, 10, 0.35D, 0.4D, 0.35D, 0.03D);
            sl.sendParticles(ParticleTypes.FLAME, cx, cy, cz, 8, 0.3D, 0.35D, 0.3D, 0.04D);
            sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.95F, 1.15F);
        }
        return hit;
    }

    /**
     * Immediately freezes the target in full powdered-snow frost for 5 seconds (100 ticks)
     * plus Cryo-Slowdown.
     */
    public static void applyInstantFreezeEffect(LivingEntity target) {
        if (target == null) {
            return;
        }
        int baseFreeze = Math.max(target.getTicksRequiredToFreeze(), 140);
        target.setTicksFrozen(Math.max(target.getTicksFrozen(), baseFreeze + FREEZE_TICKS));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FREEZE_TICKS, SLOWDOWN_AMPLIFIER));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.godtechascension.empire_axe").withStyle(ChatFormatting.GOLD));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
