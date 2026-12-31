package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModParticles;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The skeleton from Grave Call. It fights for its owner for 8 seconds, drops nothing and is never saved. */
public class GraveServant extends AbstractSkeleton implements OwnableEntity {
    public static final int LIFETIME = 160;
    public static final float DAMAGE = 5;
    @Nullable
    private UUID owner;

    public GraveServant(EntityType<? extends GraveServant> type, Level level) {
        super(type, level);
        xpReward = 0;
        setPersistenceRequired();
    }

    /** Puts the servant next to its owner, or on the owner when there is no free spot. */
    public void rise(ServerPlayer user, LivingEntity target) {
        owner = user.getUUID();
        Vec3 spot = user.position();
        for (int i = 0; i < 8; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3 p = user.position().add(Math.cos(angle) * 1.6, 0, Math.sin(angle) * 1.6);
            if (user.level().noCollision(this, getDimensions(getPose()).makeBoundingBox(p))) {
                spot = p;
                break;
            }
        }
        moveTo(spot.x, spot.y, spot.z, user.getYRot(), 0);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModArsenal.SWORD.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        user.level().addFreshEntity(this);
        setTarget(target);
        puff();
    }

    private void puff() {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SOUL_SOIL.defaultBlockState()), getX(), getY() + .1, getZ(), 20, .35, .1, .35, .05);
            level.sendParticles(ModParticles.SOUL_SMOKE.get(), getX(), getY(.5), getZ(), 12, .3, .5, .3, .02);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this)); // AbstractSkeleton adds the sword attack itself
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerPlayer user = getOwner() instanceof ServerPlayer player ? player : null;
        if (tickCount > LIFETIME || user == null || !user.isAlive() || user.level() != level()) {
            puff();
            discard();
        } else if (tickCount % 10 == 0 && (getTarget() == null || !getTarget().isAlive())) {
            LivingEntity next = level().getNearestEntity(level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(10, 4, 10), e -> Ability.foe(user, e)),
                    net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat().range(12), this, getX(), getY(), getZ());
            setTarget(next);
        }
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !(target.getUUID().equals(owner) || target instanceof OwnableEntity pet && owner != null && owner.equals(pet.getOwnerUUID())) && super.canAttack(target);
    }

    /** Fixed damage, so the sword in its hand is only for show. */
    @Override
    public boolean doHurtTarget(Entity target) {
        return target.hurt(damageSources().mobAttack(this), DAMAGE);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return !(source.getEntity() != null && source.getEntity().getUUID().equals(owner)) && super.hurt(source, amount);
    }

    public boolean isOwnedBy(LivingEntity entity) {
        return entity.getUUID().equals(owner);
    }

    @Nullable
    @Override
    public UUID getOwnerUUID() {
        return owner;
    }

    @Override
    protected boolean isSunBurnTick() {
        return false;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SKELETON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SKELETON_DEATH;
    }

    @Override
    protected SoundEvent getStepSound() {
        return SoundEvents.SKELETON_STEP;
    }
}
