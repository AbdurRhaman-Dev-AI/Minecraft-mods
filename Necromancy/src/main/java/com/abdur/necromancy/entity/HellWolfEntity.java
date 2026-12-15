package com.abdur.necromancy.entity;

import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NonTameRandomTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;

import java.util.UUID;

/**
 * Nether-born Hell Wolf: 50 hearts (100 HP), fire & lava proof, Wither immune,
 * normal Wolf attack damage (4.0) with brief fiery bite, and tamed/healed/bred using Black Bones.
 */
public class HellWolfEntity extends TamableAnimal {

    public static final double MAX_HEALTH = 250.0D; // 125 hearts
    public static final double ATTACK_DAMAGE = 4.0D; // Same attack damage as a normal wolf
    public static final double MOVEMENT_SPEED = 0.34D;

    public HellWolfEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
        super(entityType, level);
        this.setTame(false, false);
        this.setPathfindingMalus(PathType.LAVA, 0.0F);
        this.setPathfindingMalus(PathType.DANGER_FIRE, 0.0F);
        this.setPathfindingMalus(PathType.DAMAGE_FIRE, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MOVEMENT_SPEED, MOVEMENT_SPEED)
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4F));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(5, new FollowOwnerGoal(this, 1.1D, 10.0F, 2.0F));
        this.goalSelector.addGoal(6, new BreedGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(4, new NonTameRandomTargetGoal<>(this, AbstractSkeleton.class, false, null));
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 5.0F;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return !this.isTame() && !this.hasCustomName();
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effectInstance) {
        if (effectInstance.is(MobEffects.WITHER)) {
            return false;
        }
        return super.canBeAffected(effectInstance);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hurt = super.doHurtTarget(target);
        if (hurt && !target.fireImmune()) {
            target.igniteForSeconds(3.0F);
        }
        return hurt;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean isBlackBone = stack.is(ModItems.BLACK_BONE.get());
        boolean isMeat = stack.is(ItemTags.MEAT);

        if (this.level().isClientSide) {
            boolean canHeal = this.isTame() && (isBlackBone || isMeat) && this.getHealth() < this.getMaxHealth();
            boolean willConsume = canHeal
                    || (this.isTame() && this.isOwnedBy(player))
                    || (isBlackBone && !this.isTame());
            return willConsume ? InteractionResult.CONSUME : InteractionResult.PASS;
        }

        if (this.isTame()) {
            boolean canHeal = (isBlackBone || isMeat) && this.getHealth() < this.getMaxHealth();
            if (canHeal) {
                stack.consume(1, player);
                this.heal(20.0F);
                this.playSound(SoundEvents.GENERIC_EAT, 0.85F, 0.9F);
                return InteractionResult.SUCCESS;
            }
            if (isBlackBone && this.isOwnedBy(player) && this.canFallInLove() && !this.isBaby() && this.getAge() == 0) {
                stack.consume(1, player);
                this.setInLove(player);
                return InteractionResult.SUCCESS;
            }
            if (this.isOwnedBy(player)) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.jumping = false;
                this.navigation.stop();
                this.setTarget(null);
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }

        if (isBlackBone) {
            stack.consume(1, player);
            if (this.random.nextInt(3) == 0) {
                this.tame(player);
                this.navigation.stop();
                this.setTarget(null);
                this.setOrderedToSit(true);
                this.setHealth(this.getMaxHealth());
                this.level().broadcastEntityEvent(this, (byte) 7);
                this.playSound(SoundEvents.WOLF_HOWL, 0.85F, 0.85F);
            } else {
                this.level().broadcastEntityEvent(this, (byte) 6);
                this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 0.95F);
            }
            return InteractionResult.SUCCESS;
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(ModItems.BLACK_BONE.get());
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        HellWolfEntity pup = ModEntities.HELL_WOLF.get().create(level);
        if (pup != null) {
            UUID ownerUuid = this.getOwnerUUID();
            if (ownerUuid != null) {
                pup.setOwnerUUID(ownerUuid);
                pup.setTame(true, true);
            }
        }
        return pup;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.tickCount % 10 == 0) {
            Player nearest = this.level().getNearestPlayer(this, 32.0D);
            if (nearest != null) {
                LivingEntity owner = this.getOwner();
                boolean scytheSynergy = owner != null
                        && this.distanceToSqr(owner) <= 12.0D * 12.0D
                        && (owner.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())
                                || owner.getOffhandItem().is(ModItems.NECROMANCY_SCYTHE.get()));
                double px = this.getX() + (this.random.nextDouble() - 0.5D) * 0.65D;
                double py = this.getY() + 0.35D + this.random.nextDouble() * 0.55D;
                double pz = this.getZ() + (this.random.nextDouble() - 0.5D) * 0.65D;
                this.level().addParticle(
                        scytheSynergy ? ModParticles.PURPLE_SPARK.get() : ParticleTypes.FLAME,
                        px, py, pz, 0.0D, 0.025D, 0.0D
                );
            }
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        if (this.getTarget() != null) {
            return SoundEvents.WOLF_GROWL;
        }
        return SoundEvents.WOLF_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.72F + (this.random.nextFloat() - this.random.nextFloat()) * 0.1F;
    }

    public static boolean checkHellWolfSpawnRules(
            EntityType<HellWolfEntity> entityType,
            LevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random
    ) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                && level.getBlockState(pos).getFluidState().isEmpty();
    }
}
