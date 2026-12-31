package com.abdur.necromancy.water;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The six-block deep-water pack hunter with a lantern on a stalk. */
public class AbyssalLanternfish extends AbyssSwimmer {
    private int burst = 80, summon = 40, dash = 60, dashing;
    private BlockPos lastGlowPos;

    public AbyssalLanternfish(EntityType<? extends AbyssSwimmer> type, Level level) {
        super(type, level);
        xpReward = 25;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 80).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.ARMOR, 6).add(Attributes.KNOCKBACK_RESISTANCE, .8);
    }

    @Override
    public String kind() {
        return "abyssal_lanternfish";
    }

    @Override
    protected int groupMin() {
        return 3;
    }

    @Override
    protected int groupMax() {
        return 6;
    }

    @Override
    protected double sight() {
        return 18;
    }

    @Override
    protected double cruise() {
        return .11;
    }

    @Override
    protected float agility() {
        return 8;
    }

    @Override
    protected int patrolRange() {
        return isNightTime() ? 22 : 12;
    }

    @Override
    protected String[] actions() {
        return new String[] {"attack", "burst", "gape"};
    }

    /** Where the lantern hangs, ahead of and above the head. */
    public Vec3 lantern() {
        Vec3 ahead = Vec3.directionFromRotation(getXRot(), getYRot());
        return position().add(ahead.scale(2.8)).add(0, 1.8, 0);
    }

    /** Abyssal bite. */
    @Override
    public boolean bite(LivingEntity target) {
        if (!target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE)))
            return false;
        playSound(SoundEvents.RAVAGER_ATTACK, 1, .7f);
        return true;
    }

    /** Phantom burst: the energy wave. */
    public void phantomBurst() {
        triggerAnim("action", "burst");
        playSound(SoundEvents.ELDER_GUARDIAN_CURSE, .8f, 1.6f);
        wave(7, 8, 1.1, ParticleTypes.SOUL_FIRE_FLAME);
    }

    /** Minion summon: every other lanternfish that can hear joins in. */
    public void call(LivingEntity target) {
        triggerAnim("action", "gape");
        playSound(SoundEvents.ELDER_GUARDIAN_AMBIENT, 1.5f, .6f);
        rally(target, 48);
    }

    /** Deepwater dash. */
    public void dash(LivingEntity target) {
        Vec3 way = target.position().subtract(position()).normalize();
        setDeltaMovement(way.scale(1.1));
        dashing = 14;
        playSound(SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, .8f);
    }

    @Override
    protected void fight(LivingEntity target) {
        double distance = distanceTo(target);
        if (dashing > 0) {
            dashing--;
            if (distance <= getBbWidth() * .5 + target.getBbWidth() * .5 + 1.5 && bite(target)) {
                triggerAnim("action", "attack");
                dashing = 0;
            }
            return;
        }
        boolean striking = ringAndStrike(target, 6, 80);
        if (--summon <= 0) {
            summon = 300;
            call(target);
        }
        if (--burst <= 0 && distance < 6) {
            burst = 180 + random.nextInt(100);
            phantomBurst();
        }
        if (--dash <= 0 && !striking && distance > 6 && distance < 20 && hasLineOfSight(target)) {
            dash = 100 + random.nextInt(80);
            dash(target);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (!isInWater() || level().getNearestPlayer(this, 32) == null)
                return;
            Vec3 light = lantern();
            if (random.nextInt(4) == 0)
                level().addParticle(ParticleTypes.WAX_ON, light.x + random.nextGaussian() * .4, light.y, light.z + random.nextGaussian() * .4, 0, 0, 0);
            if (isNightTime() && random.nextInt(3) == 0)
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getRandomX(1), getRandomY(), getRandomZ(1), 0, .005, 0);
            return;
        }
        if (!isAlive() || isNoAi())
            return;
        if ((tickCount + getId()) % 15 == 0)
            shine();
        if (getTarget() == null) {
            if ((tickCount + getId()) % 15 == 0)
                lure();
            if (random.nextInt(300) == 0)
                triggerAnim("action", "gape");
        }
    }

    /** The lantern draws small creatures in toward the jaws. */
    public void lure() {
        Vec3 light = lantern();
        for (Mob prey : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(14), m -> isPrey(m) && m.isInWaterOrBubble()
                && m.getBbWidth() < 1.5 && m.distanceToSqr(light) > 4)) {
            Vec3 pull = light.subtract(prey.position()).normalize().scale(.04);
            prey.push(pull.x, pull.y, pull.z);
        }
    }

    /** Leaves a short-lived light in the water where the lantern is, only when a player is close by. */
    private void shine() {
        if (level().getNearestPlayer(this, 24) == null)
            return;
        BlockPos at = BlockPos.containing(lantern());
        if (!level().isLoaded(at))
            return;
        BlockState there = level().getBlockState(at);
        if (!at.equals(lastGlowPos) && there.is(Blocks.WATER) && there.getFluidState().isSource()) {
            level().setBlock(at, WaterLife.GLOW.get().defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            lastGlowPos = at;
            level().scheduleTick(at, WaterLife.GLOW.get(), 35);
        } else if (there.is(WaterLife.GLOW.get())) {
            level().scheduleTick(at, WaterLife.GLOW.get(), 35);
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.GUARDIAN_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ELDER_GUARDIAN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ELDER_GUARDIAN_DEATH;
    }

    @Override
    protected float getSoundVolume() {
        return 1.4f;
    }
}
