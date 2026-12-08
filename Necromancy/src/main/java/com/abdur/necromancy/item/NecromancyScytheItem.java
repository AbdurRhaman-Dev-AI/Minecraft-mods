package com.abdur.necromancy.item;

import com.abdur.necromancy.registry.ModParticles;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Shadow-forged Necromancy Scythe: 7 Attack Damage, inflicts Wither IV (4x Wither Skeleton),
 * and bursts with fullbright glowing purple smoke & violet sparks on hit.
 */
public class NecromancyScytheItem extends SwordItem {

    public static final int WITHER_DURATION_TICKS = 200; // 10 seconds (matches Wither Skeleton)
    public static final int WITHER_AMPLIFIER = 3; // Wither IV (4x stronger than Wither Skeleton's Wither I)

    public NecromancyScytheItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, WITHER_DURATION_TICKS, WITHER_AMPLIFIER));
        if (!target.level().isClientSide && target.level() instanceof ServerLevel sl) {
            double cx = target.getX();
            double cy = target.getY() + target.getBbHeight() * 0.55D;
            double cz = target.getZ();
            sl.sendParticles(ModParticles.PURPLE_SMOKE.get(), cx, cy, cz, 14, 0.35D, 0.40D, 0.35D, 0.04D);
            sl.sendParticles(ModParticles.PURPLE_SPARK.get(), cx, cy, cz, 12, 0.35D, 0.40D, 0.35D, 0.06D);
            sl.sendParticles(ParticleTypes.WITCH, cx, cy, cz, 12, 0.35D, 0.40D, 0.35D, 0.07D);
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, cx, cy, cz, 6, 0.28D, 0.32D, 0.28D, 0.04D);
            sl.playSound(null, target.blockPosition(), SoundEvents.WITHER_HURT, SoundSource.PLAYERS, 0.45F, 1.35F);
        }
        return hit;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        tooltipComponents.add(Component.translatable("tooltip.necromancy.scythe.lore_1")
                .withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
        tooltipComponents.add(Component.translatable("tooltip.necromancy.scythe.lore_2")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
