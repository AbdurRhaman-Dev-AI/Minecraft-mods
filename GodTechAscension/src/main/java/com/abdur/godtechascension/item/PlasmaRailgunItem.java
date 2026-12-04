package com.abdur.godtechascension.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Cyberpunk Plasma Pistol:
 * - Left-Click: Fires a piercing 36-block blue plasma attack dealing 30 attack damage.
 * - Right-Click: Blinds struck/aimed targets for 10 seconds (200 ticks) with a plasma flash.
 */
public class PlasmaRailgunItem extends Item {

    public static final double RANGE = 36.0D;
    public static final float PLASMA_DAMAGE = 30.0F;
    public static final int BLINDNESS_TICKS = 200; // 10 seconds (10 * 20)
    public static final int FIRE_COOLDOWN_TICKS = 12;
    public static final int FLASH_COOLDOWN_TICKS = 20;

    private static final DustParticleOptions PLASMA_BLUE_BEAM =
            new DustParticleOptions(new Vector3f(0.05F, 0.72F, 1.0F), 1.15F);

    public PlasmaRailgunItem(Properties properties) {
        super(properties);
    }

    /**
     * Left-Click primary attack: fires a piercing electric-blue plasma bolt dealing 30 damage.
     */
    public static void firePlasmaAttack(ServerPlayer player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        Level level = player.level();
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 end = eye.add(look.scale(RANGE));
        BlockHitResult blockHit = level.clip(new ClipContext(
                eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDist = blockHit.getType() == HitResult.Type.BLOCK
                ? eye.distanceTo(blockHit.getLocation())
                : RANGE;

        Set<LivingEntity> hitEntities = new HashSet<>();
        for (double d = 0.8D; d <= maxDist; d += 0.55D) {
            Vec3 point = eye.add(look.scale(d));
            serverLevel.sendParticles(PLASMA_BLUE_BEAM, point.x, point.y, point.z, 2, 0.03D, 0.03D, 0.03D, 0.0D);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z, 1, 0.02D, 0.02D, 0.02D, 0.02D);

            AABB box = new AABB(point, point).inflate(0.75D);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                hitEntities.add(target);
            }
        }

        Vec3 impactPoint = eye.add(look.scale(maxDist));
        serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, impactPoint.x, impactPoint.y, impactPoint.z,
                10, 0.2D, 0.2D, 0.2D, 0.05D);
        serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK, impactPoint.x, impactPoint.y, impactPoint.z,
                16, 0.25D, 0.25D, 0.25D, 0.14D);

        for (LivingEntity target : hitEntities) {
            target.hurt(level.damageSources().playerAttack(player), PLASMA_DAMAGE);
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    14, 0.3D, 0.3D, 0.3D, 0.12D);
        }

        level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.45F, 1.9F);
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.40F, 1.9F);
        player.getCooldowns().addCooldown(stack.getItem(), FIRE_COOLDOWN_TICKS);
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, net.minecraft.world.entity.Entity entity) {
        if (player instanceof ServerPlayer sp) {
            firePlasmaAttack(sp, stack);
        }
        return true; // Handled via plasma attack
    }

    /**
     * Right-Click directly on someone: inflicts 10 seconds (200 ticks) of Blindness.
     */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!player.level().isClientSide && player.level() instanceof ServerLevel sl) {
            applyBlindnessFlash(sl, player, target);
            player.getCooldowns().addCooldown(this, FLASH_COOLDOWN_TICKS);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /**
     * Right-Click at range: sends a plasma flash ray up to 30 blocks and blinds anyone hit for 10 seconds.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle().normalize();
            Vec3 end = eye.add(look.scale(30.0D));
            BlockHitResult blockHit = level.clip(new ClipContext(
                    eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double maxDist = blockHit.getType() == HitResult.Type.BLOCK
                    ? eye.distanceTo(blockHit.getLocation())
                    : 30.0D;

            Set<LivingEntity> blinded = new HashSet<>();
            for (double d = 1.0D; d <= maxDist; d += 0.65D) {
                Vec3 point = eye.add(look.scale(d));
                serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        point.x, point.y, point.z, 1, 0.03D, 0.03D, 0.03D, 0.03D);

                AABB box = new AABB(point, point).inflate(0.95D);
                for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != player && e.isAlive())) {
                    blinded.add(target);
                }
            }

            if (blinded.isEmpty()) {
                Vec3 tip = eye.add(look.scale(Math.min(maxDist, 10.0D)));
                serverLevel.sendParticles(ParticleTypes.FLASH, tip.x, tip.y, tip.z, 1, 0, 0, 0, 0);
            } else {
                for (LivingEntity target : blinded) {
                    applyBlindnessFlash(serverLevel, player, target);
                }
            }

            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.9F, 1.8F);
            player.getCooldowns().addCooldown(this, FLASH_COOLDOWN_TICKS);
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    public static void applyBlindnessFlash(ServerLevel serverLevel, Player attacker, LivingEntity target) {
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, BLINDNESS_TICKS, 0));
        serverLevel.sendParticles(ParticleTypes.FLASH,
                target.getX(), target.getEyeY(), target.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
        serverLevel.sendParticles(PLASMA_BLUE_BEAM,
                target.getX(), target.getEyeY(), target.getZ(), 16, 0.35D, 0.35D, 0.35D, 0.06D);
        serverLevel.playSound(null, target.blockPosition(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.7F, 1.7F);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.godtechascension.plasma_railgun").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
