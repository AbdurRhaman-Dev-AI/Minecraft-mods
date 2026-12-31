package com.abdur.necromancy.voidvillage;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A void village's guards and its golem: they walk a round, and whoever spots trouble calls the others. */
public class VillageDefender extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final List<BlockPos> route = new ArrayList<>();
    private int leg;

    public VillageDefender(EntityType<? extends VillageDefender> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder guardAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    public static AttributeSupplier.Builder golemAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.ARMOR, 10)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, .25)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1);
    }

    public void patrol(List<BlockPos> points) {
        route.clear();
        route.addAll(points);
    }

    public List<BlockPos> route() {
        return route;
    }

    private boolean golem() {
        return getType() == VVEntities.GOLEM.get();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new Patrol());
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, VVEntities::hostile));
    }

    /** A village never turns on its visitors. */
    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target instanceof Player) && !(target instanceof Folk) && !(target instanceof VillageDefender) && super.canAttack(target);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        updateSwingTime();
        if (level().isClientSide || (tickCount + getId()) % 30 != 0)
            return;
        LivingEntity threat = getTarget();
        if (threat != null && threat.isAlive())
            for (VillageDefender other : level().getEntitiesOfClass(VillageDefender.class, getBoundingBox().inflate(48)))
                if (other != this && other.getTarget() == null)
                    other.setTarget(threat);
        if (threat == null && getHealth() < getMaxHealth())
            heal(2);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("action", "attack");
        return super.doHurtTarget(target);
    }

    @Override
    public int getMaxFallDistance() {
        return 1;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return golem() ? SoundEvents.IRON_GOLEM_HURT : SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return golem() ? SoundEvents.IRON_GOLEM_DEATH : SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putLongArray("Route", route.stream().mapToLong(BlockPos::asLong).toArray());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        route.clear();
        for (long point : tag.getLongArray("Route"))
            route.add(BlockPos.of(point));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation." + net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + "walk");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(state.isMoving() ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
                .triggerableAnim("attack", RawAnimation.begin().thenPlay(id + "attack")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    private final class Patrol extends Goal {
        private int wait;

        private Patrol() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !route.isEmpty() && getTarget() == null;
        }

        @Override
        public void tick() {
            if (wait-- > 0)
                return;
            wait = 20;
            BlockPos to = route.get(leg % route.size());
            if (to.distToCenterSqr(position()) < 6) {
                leg++;
                wait = 60;
            } else if (getNavigation().isDone() && !getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, .85))
                leg++;
        }
    }
}
