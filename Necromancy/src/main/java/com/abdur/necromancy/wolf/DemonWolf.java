package com.abdur.necromancy.wolf;

import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModParticles;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A wolf of purple hellfire, three blocks wide and two tall. Wild ones roam in small packs and only fight back;
 * a tamed one follows, sits, wears a collar and armour, and takes its owner's fights.
 */
public class DemonWolf extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Integer> COLLAR = SynchedEntityData.defineId(DemonWolf.class, EntityDataSerializers.INT);
    private static final int BITE_WAIT = 100, DASH_WAIT = 160, HOWL_WAIT = 400, DASH_TICKS = 12;
    /** A hostile with no more health than this counts as weak enough to be frightened off. */
    private static final float WEAK = 30;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Set<Integer> dashed = new HashSet<>();
    private final List<Mob> scared = new ArrayList<>();
    private int biteWait, dashWait = 40, howlWait = 60, dashTicks, scaredTicks, swings;
    private Vec3 dashWay = Vec3.ZERO;

    public DemonWolf(EntityType<? extends DemonWolf> type, Level level) {
        super(type, level);
        xpReward = 15;
        setPathfindingMalus(PathType.WATER, 0);
        setPathfindingMalus(PathType.LAVA, 0);
        setPathfindingMalus(PathType.DANGER_FIRE, 0);
        setPathfindingMalus(PathType.DAMAGE_FIRE, 0);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 120)
                .add(Attributes.ATTACK_DAMAGE, 9)
                .add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, .32)
                .add(Attributes.KNOCKBACK_RESISTANCE, .5)
                .add(Attributes.STEP_HEIGHT, 1.25)
                .add(Attributes.FOLLOW_RANGE, 32);
    }

    public static boolean maySpawn(EntityType<DemonWolf> type, ServerLevelAccessor level, MobSpawnType how, BlockPos pos,
            RandomSource random) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isValidSpawn(level, below, type) && level.getFluidState(pos).isEmpty()
                // Saved data may only be read on the server thread: one made with its chunk is checked on its first tick
                && !(level instanceof ServerLevel world && RealmSites.safeGround(world, pos));
    }

    /** Marks one made with its chunk that has not yet been checked against the safe ground. */
    private static final String UNCHECKED = "necromancy_unchecked_spawn";

    @Override
    @Nullable
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, MobSpawnType how,
            @Nullable net.minecraft.world.entity.SpawnGroupData data) {
        if (how == MobSpawnType.CHUNK_GENERATION)
            getPersistentData().putBoolean(UNCHECKED, true);
        return super.finalizeSpawn(level, difficulty, how, data);
    }

    /** The realm is always dark, so the usual liking of animals for light and grass does not apply. */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.25, true));
        goalSelector.addGoal(4, new FollowOwnerGoal(this, 1.15, 9, 4));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, .8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        targetSelector.addGoal(3, new HurtByTargetGoal(this).setAlertOthers());
        // At night a pet also watches over the ground around its owner
        targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Monster.class, 10, true, false,
                other -> !(other instanceof Creeper) && getOwner() != null && other.distanceToSqr(getOwner()) < 12 * 12) {
            @Override
            public boolean canUse() {
                return isTame() && !isOrderedToSit() && night() && super.canUse();
            }
        });
    }

    private boolean night() {
        float time = level().dimensionType().timeOfDay(level().getDayTime());
        return time > .25f && time < .75f;
    }

    // ------------------------------------------------------------------ loyalty

    /** The owner, the owner's other animals and the village people are never enemies. */
    private boolean friend(LivingEntity other) {
        if (other == this || other instanceof RealmVillager || other instanceof ArmorStand)
            return true;
        if (getOwnerUUID() == null)
            return false;
        if (getOwnerUUID().equals(other.getUUID()))
            return true;
        if (other instanceof OwnableEntity pet && getOwnerUUID().equals(pet.getOwnerUUID()))
            return true;
        if (other instanceof com.abdur.necromancy.mobs.RealmCreature creature && creature.owner() != null)
            return true;
        return other instanceof Player player && getOwner() instanceof Player owner && !owner.canHarmPlayer(player);
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return !friend(target) && super.canAttack(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target != null && (friend(target) || isOrderedToSit()) ? null : target);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return !friend(target);
    }

    // ------------------------------------------------------------------ the owner's hand

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean bone = held.is(ModWolf.DEMON_BONE.get());
        if (!isTame()) {
            if (!bone)
                return InteractionResult.PASS;
            if (!level().isClientSide) {
                held.consume(1, player);
                if (random.nextInt(3) == 0)
                    tameBy(player);
                else
                    level().broadcastEntityEvent(this, (byte) 6);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if ((bone || held.is(ItemTags.MEAT)) && getHealth() < getMaxHealth()) {
            if (!level().isClientSide) {
                held.consume(1, player);
                heal(bone ? 30 : 12);
                playSound(SoundEvents.GENERIC_EAT, 1, .7f);
                puff(ParticleTypes.HEART, 7, .9);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!isOwnedBy(player))
            return InteractionResult.PASS;
        if (held.getItem() instanceof DyeItem dye) {
            if (dye.getDyeColor() == collar())
                return InteractionResult.PASS;
            if (!level().isClientSide) {
                setCollar(dye.getDyeColor());
                held.consume(1, player);
            }
        } else if (held.is(ModWolf.DEMON_WOLF_ARMOR.get()) && !armoured()) {
            if (!level().isClientSide) {
                setBodyArmorItem(held.copyWithCount(1));
                setGuaranteedDrop(EquipmentSlot.BODY);
                held.consume(1, player);
                playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1, .8f);
            }
        } else if (held.is(Items.SHEARS) && armoured()) {
            if (!level().isClientSide) {
                spawnAtLocation(getBodyArmorItem().copy(), 1);
                setBodyArmorItem(ItemStack.EMPTY);
                held.hurtAndBreak(1, player, getSlotForHand(hand));
                playSound(SoundEvents.ITEM_PICKUP, 1, .8f);
            }
        } else if (!level().isClientSide) {
            setOrderedToSit(!isOrderedToSit());
            setInSittingPose(isOrderedToSit());
            getNavigation().stop();
            setTarget(null);
            dashTicks = 0;
            player.displayClientMessage(Component.translatable(isOrderedToSit() ? "pet.necromancy.stay" : "pet.necromancy.follow",
                    getDisplayName()), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Becomes the player's for good. */
    public void tameBy(Player player) {
        tame(player);
        setTarget(null);
        getNavigation().stop();
        setPersistenceRequired();
        setHealth(getMaxHealth());
        level().broadcastEntityEvent(this, (byte) 7);
        howl();
    }

    public DyeColor collar() {
        return DyeColor.byId(entityData.get(COLLAR));
    }

    public void setCollar(DyeColor color) {
        entityData.set(COLLAR, color.getId());
    }

    public boolean armoured() {
        return getBodyArmorItem().is(ModWolf.DEMON_WOLF_ARMOR.get());
    }

    // ------------------------------------------------------------------ combat

    @Override
    public boolean hurt(DamageSource source, float amount) {
        Entity by = source.getEntity();
        if (by != null && by.getUUID().equals(getOwnerUUID()))
            return false;
        if (armoured() && !source.is(DamageTypeTags.BYPASSES_ARMOR))
            amount *= .5f;
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide) {
            setOrderedToSit(false);
            setInSittingPose(false);
        }
        return hurt;
    }

    /** Teeth and claws take turns; every so often the jaws close for a Demon Bite. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean bite = biteWait <= 0;
        boolean claws = !bite && ++swings % 2 == 0;
        triggerAnim("action", claws ? "claw" : "attack");
        playSound(SoundEvents.WOLF_GROWL, 1, .6f);
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (bite ? 1.8f : 1);
        boolean hit = target.hurt(damageSources().mobAttack(this), damage);
        if (!hit)
            return false;
        if (bite)
            biteWait = BITE_WAIT;
        if (claws) {
            target.igniteForSeconds(4);
            target.invulnerableTime = 0;
            target.hurt(damageSources().onFire(), 4);
        }
        if (target instanceof LivingEntity victim) {
            if (victim.getBbWidth() < 1.4f)
                victim.knockback(bite ? 1.1 : .6, getX() - victim.getX(), getZ() - victim.getZ());
            if (level() instanceof ServerLevel world)
                world.sendParticles(ModParticles.PURPLE_SPARK.get(), victim.getX(), victim.getY(.6), victim.getZ(), bite ? 18 : 8,
                        .3, .3, .3, .05);
            setLastHurtMob(victim);
        }
        return true;
    }

    /** Charges at the target, burning everything in the way. */
    public void dash(LivingEntity target) {
        Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
        if (way.lengthSqr() < .01)
            return;
        dashWay = way.normalize();
        dashTicks = DASH_TICKS;
        dashWait = DASH_WAIT;
        dashed.clear();
        getNavigation().stop();
        triggerAnim("action", "dash");
        playSound(SoundEvents.BLAZE_SHOOT, 1.2f, .6f);
    }

    private void dashStep(ServerLevel world) {
        dashTicks--;
        float yaw = (float) (Math.atan2(dashWay.z, dashWay.x) * 180 / Math.PI) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        setDeltaMovement(dashWay.x, getDeltaMovement().y, dashWay.z);
        hurtMarked = true;
        world.sendParticles(ModParticles.PURPLE_SMOKE.get(), getX(), getY() + .4, getZ(), 6, .8, .3, .8, .01);
        world.sendParticles(ModParticles.PURPLE_SPARK.get(), getX(), getY() + .8, getZ(), 10, .9, .5, .9, .02);
        for (LivingEntity other : world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(.6),
                e -> e.isAlive() && e != this && (e == getTarget() || e instanceof Enemy) && !friend(e))) {
            if (!dashed.add(other.getId()))
                continue;
            if (other.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.3f)) {
                other.igniteForSeconds(3);
                other.knockback(.8, -dashWay.x, -dashWay.z);
            }
        }
        if (dashTicks == 0 || horizontalCollision) {
            dashTicks = 0;
            setDeltaMovement(getDeltaMovement().multiply(.2, 1, .2));
        }
    }

    private void howl() {
        triggerAnim("action", "howl");
        playSound(SoundEvents.WOLF_HOWL, 1.6f, .65f);
        puff(ModParticles.PURPLE_SPARK.get(), 30, 1.8);
    }

    /** Weak hostile mobs close by lose heart and run. */
    public void demonHowl() {
        howlWait = HOWL_WAIT;
        howl();
        scared.clear();
        for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(9),
                m -> m.isAlive() && m instanceof Enemy && m.getMaxHealth() <= WEAK && !friend(m))) {
            mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120), this);
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80), this);
            scared.add(mob);
        }
        scaredTicks = 80;
    }

    private void drive() {
        scaredTicks--;
        for (Mob mob : scared) {
            if (!mob.isAlive())
                continue;
            mob.setTarget(null);
            if (scaredTicks % 10 == 9) {
                Vec3 away = mob.position().subtract(position()).multiply(1, 0, 1).normalize().scale(10).add(mob.position());
                mob.getNavigation().moveTo(away.x, away.y, away.z, 1.2);
            }
        }
        if (scaredTicks <= 0)
            scared.clear();
    }

    private void fight(ServerLevel world) {
        LivingEntity target = getTarget();
        if (dashTicks > 0) {
            dashStep(world);
            return;
        }
        if (target == null || !target.isAlive() || isOrderedToSit())
            return;
        if (howlWait <= 0 && (tickCount + getId()) % 20 == 0 && world.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(9),
                m -> m instanceof Enemy && m.getMaxHealth() <= WEAK && !friend(m)).size() >= 2) {
            demonHowl();
            return;
        }
        double gap = distanceTo(target);
        if (dashWait <= 0 && onGround() && gap > 5 && gap < 16 && getSensing().hasLineOfSight(target))
            dash(target);
    }

    /** An owner under attack is run to at once, without waiting for the next dash. */
    private void protect() {
        LivingEntity owner = getOwner();
        if (owner == null || isOrderedToSit() || owner.tickCount - owner.getLastHurtByMobTimestamp() > 2)
            return;
        LivingEntity enemy = owner.getLastHurtByMob();
        if (enemy == null || !enemy.isAlive() || !canAttack(enemy))
            return;
        setTarget(enemy);
        if (dashTicks == 0 && dashWait < DASH_WAIT - 40 && distanceTo(enemy) > 4)
            dash(enemy);
    }

    // ------------------------------------------------------------------ living

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            flames();
            return;
        }
        if (!isAlive())
            return;
        ServerLevel world = (ServerLevel) level();
        if (getPersistentData().contains(UNCHECKED)) {
            getPersistentData().remove(UNCHECKED);
            if (getOwnerUUID() == null && RealmSites.safeGround(world, blockPosition())) {
                discard();
                return;
            }
        }
        biteWait--;
        dashWait--;
        howlWait--;
        if (scaredTicks > 0)
            drive();
        protect();
        fight(world);
        setAggressive(getTarget() != null && !isOrderedToSit());
        LivingEntity owner = getOwner();
        boolean catchingUp = owner != null && !isOrderedToSit() && getTarget() == null && !getNavigation().isDone()
                && distanceToSqr(owner) > 12 * 12;
        setSprinting(catchingUp);
        if (getTarget() == null && !isOrderedToSit() && getNavigation().isDone())
            idle(world);
    }

    private void idle(ServerLevel world) {
        if (tickCount % 80 == 0 && !isTame() && !world.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(8)).isEmpty())
            playSound(SoundEvents.WOLF_GROWL, 1, .55f);
        if (random.nextInt(night() ? 1800 : 3600) == 0)
            howl();
        else if (random.nextInt(900) == 0)
            triggerAnim("action", random.nextBoolean() ? "stretch" : "lie");
    }

    /** The fire that never goes out: livelier by night. */
    private void flames() {
        if (level().getNearestPlayer(this, 32) == null || random.nextInt(night() ? 2 : 4) != 0)
            return;
        ParticleOptions kind = random.nextInt(3) == 0 ? ModParticles.PURPLE_SMOKE.get() : ModParticles.PURPLE_SPARK.get();
        float yaw = yBodyRot * (float) Math.PI / 180;
        double along = random.nextDouble() * 4 - 2.4, side = random.nextDouble() - .5;
        level().addParticle(kind, getX() - Math.sin(yaw) * along + Math.cos(yaw) * side,
                getY() + (isInSittingPose() ? 1 : 1.6) + random.nextDouble(),
                getZ() + Math.cos(yaw) * along + Math.sin(yaw) * side, 0, .02, 0);
    }

    private void puff(ParticleOptions kind, int count, double spread) {
        if (level() instanceof ServerLevel world)
            world.sendParticles(kind, getX(), getY(.9), getZ(), count, spread * .6, .5, spread * .6, .05);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return distance > 8 && super.causeFallDamage(distance - 8, multiplier, source);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    @Nullable
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return getTarget() != null ? SoundEvents.WOLF_GROWL : SoundEvents.WOLF_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WOLF_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WOLF_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return .62f + (random.nextFloat() - .5f) * .1f;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COLLAR, DyeColor.RED.getId());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("CollarColor", (byte) collar().getId());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CollarColor"))
            setCollar(DyeColor.byId(tag.getByte("CollarColor")));
    }

    // ------------------------------------------------------------------ animation

    private static RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation.demon_wolf." + name);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = loop("idle"), walk = loop("walk"), run = loop("run"), sit = loop("sit"), flicker = loop("flicker"),
                death = RawAnimation.begin().thenPlayAndHold("animation.demon_wolf.death");
        controllers.add(new AnimationController<>(this, "move", 6, state -> {
            if (isDeadOrDying())
                return state.setAndContinue(death);
            if (isInSittingPose())
                return state.setAndContinue(sit);
            if (state.isMoving())
                return state.setAndContinue(isSprinting() || isAggressive() ? run : walk);
            return state.setAndContinue(idle);
        }));
        controllers.add(new AnimationController<>(this, "flames", 0, state -> state.setAndContinue(flicker)));
        AnimationController<DemonWolf> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String name : new String[] {"attack", "claw", "dash", "howl", "stretch", "lie"})
            action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation.demon_wolf." + name));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
