package com.abdur.necromancy.water;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** The small glowing hunter of the frozen lakes: it bites with frost, jumps, dives away and never swims alone. */
public class AbyssalFish extends AbyssSwimmer {
    private int shockwave = 60;

    public AbyssalFish(EntityType<? extends AbyssSwimmer> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 40);
    }

    @Override
    public String kind() {
        return "abyssal_fish";
    }

    @Override
    protected int groupMin() {
        return 4;
    }

    @Override
    protected int groupMax() {
        return 8;
    }

    @Override
    protected double sight() {
        return 10;
    }

    @Override
    protected double cruise() {
        return .12;
    }

    @Override
    protected float agility() {
        return 10;
    }

    @Override
    protected String[] actions() {
        return new String[] {"attack", "burst"};
    }

    @Override
    public boolean bite(LivingEntity target) {
        if (!target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE)))
            return false;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0), this);
        playSound(SoundEvents.PHANTOM_BITE, .7f, 1.5f);
        return true;
    }

    /** The underwater shockwave. */
    public void shockwave() {
        triggerAnim("action", "burst");
        playSound(SoundEvents.GUARDIAN_ATTACK, 1, 1.4f);
        wave(4, 3, .6, ParticleTypes.BUBBLE);
    }

    @Override
    protected void fight(LivingEntity target) {
        ringAndStrike(target, 3, 60);
        if (--shockwave <= 0 && distanceTo(target) < 3.5) {
            shockwave = 160 + random.nextInt(80);
            shockwave();
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        // Deep dive: badly hurt, it drops out of the fight for a moment
        if (hurt && !level().isClientSide && getHealth() < getMaxHealth() * .4f)
            fleeing = 60;
        return hurt;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (isInWater() && random.nextInt(20) == 0)
                level().addParticle(ParticleTypes.GLOW, getRandomX(1), getRandomY(), getRandomZ(1), 0, 0, 0);
        } else if (getTarget() == null && fleeing == 0 && !isNoAi() && isInWater() && random.nextInt(600) == 0) {
            leap();
        }
    }

    /** Jumps out of open water; ice or rock above keeps it down. */
    private void leap() {
        BlockPos at = blockPosition();
        for (int up = 1; up <= 3; up++) {
            BlockPos above = at.above(up);
            if (level().getBlockState(above).isAir()) {
                if (level().getBlockState(above.above()).isAir()) {
                    setDeltaMovement(getLookAngle().x * .3, .45 + up * .12, getLookAngle().z * .3);
                    setXRot(-45);
                    playSound(SoundEvents.DOLPHIN_JUMP, .8f, 1.3f);
                }
                return;
            }
            if (!level().getFluidState(above).is(FluidTags.WATER))
                return;
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.TROPICAL_FISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.GUARDIAN_HURT_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.GUARDIAN_DEATH_LAND;
    }
}
