package com.abdur.godtechascension.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

import java.util.List;

/**
 * Endgame Devil-class greatsword with Charged Creeper lightning aura,
 * 8-second freeze on hit, movement glow light, and AoE energy shockwave on right-click.
 */
public class GodSwordItem extends SwordItem {

    private static final int COOLDOWN_TICKS = 60;
    private static final double SHOCKWAVE_RADIUS = 5.0D;
    private static final float SHOCKWAVE_DAMAGE = 12.0F;
    public static final int FREEZE_TICKS = 160; // 8 seconds (8 * 20)

    private static final DustParticleOptions ICE_BLUE_DUST =
            new DustParticleOptions(new Vector3f(0.22F, 0.88F, 1.0F), 1.0F);

    public GodSwordItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean hit = super.hurtEnemy(stack, target, attacker);
        applyFreezeEffect(target);
        if (!target.level().isClientSide && target.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    14, 0.35D, 0.4D, 0.35D, 0.04D);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    10, 0.35D, 0.4D, 0.35D, 0.08D);
            sl.sendParticles(ICE_BLUE_DUST, target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    8, 0.3D, 0.3D, 0.3D, 0.02D);
            sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.85F, 1.25F);
        }
        return hit;
    }

    /**
     * Inflicts an 8-second (160 tick) Freeze + Cryo-Slowdown on any struck target.
     */
    public static void applyFreezeEffect(LivingEntity target) {
        if (target == null) {
            return;
        }
        int baseFreeze = Math.max(target.getTicksRequiredToFreeze(), 140);
        target.setTicksFrozen(Math.max(target.getTicksFrozen(), baseFreeze + FREEZE_TICKS));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, FREEZE_TICKS, 2));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            AABB area = player.getBoundingBox().inflate(SHOCKWAVE_RADIUS);
            List<LivingEntity> targets = level.getEntitiesOfClass(
                    LivingEntity.class,
                    area,
                    entity -> entity != player && entity instanceof Enemy
            );

            for (LivingEntity target : targets) {
                target.hurt(level.damageSources().playerAttack(player), SHOCKWAVE_DAMAGE);
                applyFreezeEffect(target);
                target.knockback(0.8D, player.getX() - target.getX(), player.getZ() - target.getZ());
            }

            serverLevel.sendParticles(
                    ParticleTypes.SONIC_BOOM,
                    player.getX(),
                    player.getY() + 1.0D,
                    player.getZ(),
                    1,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D
            );
            serverLevel.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    player.getX(),
                    player.getY() + 1.0D,
                    player.getZ(),
                    28,
                    1.4D,
                    0.6D,
                    1.4D,
                    0.12D
            );
            level.playSound(
                    null,
                    player.blockPosition(),
                    SoundEvents.WARDEN_SONIC_BOOM,
                    SoundSource.PLAYERS,
                    0.75F,
                    1.35F
            );
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.godtechascension.god_sword").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
