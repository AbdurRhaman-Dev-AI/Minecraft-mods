package com.abdur.necromancy.mobs;

import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.RealmSites;
import com.abdur.necromancy.registry.ModPrep;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A creature of a realm, in one of three forms: common, strong and rare. */
public class RealmCreature extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> FORM = SynchedEntityData.defineId(RealmCreature.class, EntityDataSerializers.INT);
    private static final float[] HEALTH = {1, 1.6f, 2.5f}, DAMAGE = {1, 1.25f, 1.6f}, SIZE = {1, 1.15f, 1.3f};
    private static final Map<EntityType<?>, CreatureKind> KINDS = new HashMap<>();
    private static final Map<String, SoundEvent> SOUND_CACHE = new java.util.concurrent.ConcurrentHashMap<>();
    private static final int FALL_TICKS = 40;

    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(RealmCreature.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    @Nullable
    private UUID owner;
    private int cooldown = 60, windup;
    @Nullable
    private Abilities.Ability pending;
    private boolean revealedCached;
    private long revealedCheckedAt = -100;
    private BlockPos revealedCheckedPos;

    /** Caches expensive 567-block soul-lantern reveal checks for 20 ticks unless the creature moved > 1 block. */
    boolean checkRevealed(java.util.function.BooleanSupplier scan) {
        long now = level().getGameTime();
        BlockPos pos = blockPosition();
        if (revealedCheckedPos == null || now - revealedCheckedAt >= 20 || pos.distManhattan(revealedCheckedPos) > 1) {
            revealedCached = scan.getAsBoolean();
            revealedCheckedAt = now;
            revealedCheckedPos = pos.immutable();
        }
        return revealedCached;
    }

    /** What an animal of this kind is won over with, or null when it cannot be tamed. */
    @Nullable
    public Item treat() {
        return switch (kind().id()) {
            case "ice_deer" -> Items.SWEET_BERRIES;
            case "frost_cacel" -> ModPrep.FROST_CRYSTAL.get();
            default -> null;
        };
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public boolean sitting() {
        return entityData.get(SITTING);
    }

    public void tame(Player player) {
        owner = player.getUUID();
        setPersistenceRequired();
        setTarget(null);
        setHealth(getMaxHealth());
    }

    public float damage() {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        Item treat = treat();
        if (treat == null || hand != InteractionHand.MAIN_HAND && !held.is(treat))
            return super.mobInteract(player, hand);
        boolean mine = player.getUUID().equals(owner);
        if (owner != null && !mine)
            return InteractionResult.PASS;
        if (held.is(treat) && (owner == null || getHealth() < getMaxHealth())) {
            if (!level().isClientSide) {
                held.consume(1, player);
                if (mine)
                    heal(8);
                else if (random.nextInt(treat == Items.SWEET_BERRIES ? 3 : 4) == 0)
                    tame(player);
                ((ServerLevel) level()).sendParticles(owner == null ? ParticleTypes.SMOKE : ParticleTypes.HEART,
                        getX(), getY(1), getZ(), 7, .5, .3, .5, .02);
                if (owner != null && !mine)
                    player.displayClientMessage(Component.translatable("pet.necromancy.tamed", getDisplayName()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (mine && held.isEmpty()) {
            if (!level().isClientSide) {
                entityData.set(SITTING, !sitting());
                getNavigation().stop();
                player.displayClientMessage(Component.translatable(sitting() ? "pet.necromancy.stay" : "pet.necromancy.follow",
                        getDisplayName()), true);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    /** Stays turned to its enemy whenever it is not walking somewhere, moves included. */
    private void square() {
        LivingEntity target = getTarget();
        boolean fighting = target != null && target.isAlive() && !sitting();
        setAggressive(fighting);
        if (fighting && getNavigation().isDone() && distanceToSqr(target) < 24 * 24)
            SquareOn.turn(this, target.getX() - getX(), target.getZ() - getZ(), 25);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new SquareOn(this, this::isAggressive);
    }

    /** Uses a special move on the target now and then. */
    private void fight() {
        LivingEntity target = getTarget();
        if (windup > 0) {
            if (--windup == 0 && target != null && target.isAlive())
                pending.land(this, target);
            return;
        }
        if (--cooldown > 0 || target == null || !target.isAlive() || sitting())
            return;
        double distance = distanceTo(target) - getBbWidth() / 2;
        List<Abilities.Ability> all = Abilities.of(kind().id());
        Abilities.Ability chosen = null;
        int readyCount = 0;
        for (int i = 0; i < all.size(); i++) {
            Abilities.Ability a = all.get(i);
            if (distance <= a.range()) {
                readyCount++;
                if (random.nextInt(readyCount) == 0) {
                    chosen = a;
                }
            }
        }
        if (chosen == null)
            return;
        use(chosen);
    }

    /** Starts a move: the animation now, its effect shortly after. */
    public void use(Abilities.Ability ability) {
        pending = ability;
        windup = Abilities.WINDUP;
        cooldown = 80 + random.nextInt(60) - form() * 15;
        triggerAnim("action", ability.animation());
        getNavigation().stop();
    }

    public RealmCreature(EntityType<? extends RealmCreature> type, Level level) {
        super(type, level);
        xpReward = kind().temper() == CreatureKind.Temper.HOSTILE ? 12 : 4;
        if (kind().flying()) {
            moveControl = new FlyingMoveControl(this, 20, true);
            navigation = new FlyingPathNavigation(this, level);
        }
        // Goals depend on the kind, which is not known yet when the parent class asks for them
        addGoals();
    }

    public static void define(EntityType<?> type, CreatureKind kind) {
        KINDS.put(type, kind);
    }

    public CreatureKind kind() {
        return KINDS.get(getType());
    }

    /** 0 common, 1 strong, 2 rare. */
    public int form() {
        return entityData.get(FORM);
    }

    public void setForm(int form) {
        CreatureKind kind = kind();
        entityData.set(FORM, form);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health() * HEALTH[form]);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(kind.damage() * DAMAGE[form]);
        setHealth(getMaxHealth());
        refreshDimensions();
    }

    public static AttributeSupplier.Builder attributes(CreatureKind kind) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, kind.health())
                .add(Attributes.ATTACK_DAMAGE, kind.damage())
                .add(Attributes.MOVEMENT_SPEED, kind.speed())
                .add(Attributes.FLYING_SPEED, kind.speed() * 1.6)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, 28);
    }

    /** Where a creature may appear on its own: on open ground, away from the village and the landing. */
    public static boolean maySpawn(EntityType<RealmCreature> type, ServerLevelAccessor level, MobSpawnType how, BlockPos pos, RandomSource random) {
        if (KINDS.get(type).temper() == CreatureKind.Temper.HOSTILE && level.getDifficulty() == Difficulty.PEACEFUL)
            return false;
        if (!checkMobSpawnRules(type, level, how, pos, random))
            return false;
        // Saved data may only be read on the server thread: a creature made with its chunk is checked on its first tick
        if (level instanceof ServerLevel world && RealmSites.safeGround(world, pos))
            return false;
        // Every creature costs a lot to draw, so only a few may be about at once. (While a chunk is being made
        // the world cannot be searched; those are rare, and any extra are thinned out later.)
        return !(level instanceof ServerLevel world) || crowd(world, KINDS.get(type), new AABB(pos), c -> true)
                < cap(KINDS.get(type));
    }

    /** Marks one made with its chunk that has not yet been checked against the safe ground. */
    private static final String UNCHECKED = "necromancy_unchecked_spawn";

    /** How far around a creature its own sort is counted, and how many of them there may be. */
    private static final int CROWD_RANGE = 64;

    private static int cap(CreatureKind kind) {
        return kind.temper() == CreatureKind.Temper.HOSTILE ? 5 : 4;
    }

    private static int crowd(Level world, CreatureKind kind, AABB around, Predicate<RealmCreature> also) {
        boolean hostile = kind.temper() == CreatureKind.Temper.HOSTILE;
        return world.getEntitiesOfClass(RealmCreature.class, around.inflate(CROWD_RANGE), c -> c.isAlive() && c.owner == null
                && hostile == (c.kind().temper() == CreatureKind.Temper.HOSTILE) && also.test(c)).size();
    }

    /** Removes one that is surplus, never a pet, a named or penned one, or one somebody is close to. */
    private void thin() {
        if (owner == null && !isPersistenceRequired() && !hasCustomName() && getTarget() == null
                && crowd(level(), kind(), getBoundingBox(), c -> c.getId() < getId()) >= cap(kind())
                && level().getNearestPlayer(this, 16) == null)
            discard();
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType how, @Nullable SpawnGroupData data) {
        int roll = random.nextInt(100);
        setForm(roll < 5 ? 2 : roll < 25 ? 1 : 0);
        if (how == MobSpawnType.CHUNK_GENERATION)
            getPersistentData().putBoolean(UNCHECKED, true);
        return super.finalizeSpawn(level, difficulty, how, data);
    }

    @Override
    protected void registerGoals() {
    }

    private void addGoals() {
        if (level() == null || level().isClientSide)
            return;
        CreatureKind kind = kind();
        goalSelector.addGoal(0, new FloatGoal(this));
        if (treat() != null) {
            goalSelector.addGoal(1, new PetGoals.Stay(this));
            goalSelector.addGoal(3, new PetGoals.Follow(this));
            goalSelector.addGoal(4, new TemptGoal(this, 1, Ingredient.of(treat()), false) {
                @Override
                public boolean canUse() {
                    return owner == null && super.canUse();
                }
            });
            targetSelector.addGoal(0, new PetGoals.Defend(this));
        }
        if (kind.temper() == CreatureKind.Temper.PEACEFUL)
            goalSelector.addGoal(1, new PanicGoal(this, 1.5) {
                @Override
                public boolean canUse() {
                    return owner == null && super.canUse();
                }
            });
        else
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // A peaceful one only ever has a target once it is somebody's pet
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        if (kind.temper() == CreatureKind.Temper.HOSTILE) {
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
            targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, RealmVillager.class, true));
            targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                    other -> Feuds.enemy(this, other)));
        }
        if (kind.temper() == CreatureKind.Temper.GUARDIAN)
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, RealmCreature.class, 10, true, false,
                    other -> other instanceof RealmCreature c && c.kind().temper() == CreatureKind.Temper.HOSTILE));
        // Nobody strolls off in the middle of a fight
        goalSelector.addGoal(5, kind.flying() ? new WaterAvoidingRandomFlyingGoal(this, 1) {
            @Override
            public boolean canUse() {
                return getTarget() == null && super.canUse();
            }
        } : new WaterAvoidingRandomStrollGoal(this, .8) {
            @Override
            public boolean canUse() {
                return getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel world && getPersistentData().contains(UNCHECKED)) {
            getPersistentData().remove(UNCHECKED);
            if (owner == null && RealmSites.safeGround(world, blockPosition())) {
                discard();
                return;
            }
        }
        CreatureKind kind = kind();
        if (kind.flying()) {
            fallDistance = 0;
            if (!onGround() && getDeltaMovement().y < 0)
                setDeltaMovement(getDeltaMovement().multiply(1, .6, 1));
        }
        if (!level().isClientSide && isAlive()) {
            fight();
            square();
            DemonMoves.passive(this);
            if ((tickCount + getId()) % 200 == 0)
                thin();
            // The cold that hangs about the wild ones
            if (tickCount % 20 == 0 && kind.temper() == CreatureKind.Temper.HOSTILE && kind.id().startsWith("frost_"))
                for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(2.5),
                        p -> !p.isCreative() && !p.isSpectator()))
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30), this);
        }
        if (!level().isClientSide && isAlive() && kind.gift() != null && tickCount % 40 == 0)
            for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(7))) {
                player.addEffect(kind.gift().get(), this);
                ((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(.5), player.getZ(), 4, .4, .5, .4, .01);
            }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("action", "attack");
        playSound(sound("attack"), getSoundVolume(), getVoicePitch());
        boolean hit = super.doHurtTarget(target);
        if (hit && kind().onHit() != null && target instanceof LivingEntity victim)
            victim.addEffect(kind().onHit().get(), this);
        return hit;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Bosses do not wear down the creatures of their own realm
        if (source.getEntity() instanceof BossEntity && !(this instanceof VoidCreature serpent && serpent.serpent()))
            return false;
        // An owner's stray swing does not hurt their own animal
        if (owner != null && source.getEntity() != null && owner.equals(source.getEntity().getUUID()))
            return false;
        // Frozen armour: the golem shrugs off a quarter of everything but fire
        if (kind().id().equals("frost_golem"))
            amount *= source.is(DamageTypeTags.IS_FIRE) ? 1.25f : .75f;
        entityData.set(SITTING, false);
        amount = DemonMoves.guard(this, source, amount);
        if (amount <= 0)
            return false;
        return super.hurt(source, amount);
    }

    @Override
    protected void tickDeath() {
        // Long enough for the falling animation and its sound
        if (++deathTime >= FALL_TICKS && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        for (ItemStack stack : kind().drops().get())
            if (random.nextInt(3) <= form())
                spawnAtLocation(stack);
    }

    private SoundEvent sound(String what) {
        ResourceLocation name = BuiltInRegistries.ENTITY_TYPE.getKey(getType());
        String key = name.getPath() + "_" + what;
        return SOUND_CACHE.computeIfAbsent(key, k -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(name.getNamespace(), k)));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return sound("idle");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return sound("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return sound("death");
    }

    @Override
    public int getAmbientSoundInterval() {
        return 200;
    }

    @Override
    public float getVoicePitch() {
        return (form() == 2 ? .8f : form() == 1 ? .9f : 1) + (random.nextFloat() - .5f) * .1f;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return owner == null;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return kind().temper() == CreatureKind.Temper.HOSTILE;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(pose).scale(SIZE[form()]);
    }

    @Override
    public boolean checkSpawnRules(LevelAccessor level, MobSpawnType how) {
        return true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FORM, 0);
        builder.define(SITTING, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (FORM.equals(key))
            refreshDimensions();
        super.onSyncedDataUpdated(key);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Form", form());
        if (owner != null)
            tag.putUUID("Owner", owner);
        tag.putBoolean("Sitting", sitting());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FORM, Math.max(0, Math.min(2, tag.getInt("Form"))));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        entityData.set(SITTING, tag.getBoolean("Sitting"));
        refreshDimensions();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + "walk"),
                death = RawAnimation.begin().thenPlayAndHold(id + "death"), attack = RawAnimation.begin().thenPlay(id + "attack"),
                sit = RawAnimation.begin().thenLoop(id + (kind().id().equals("frost_cacel") ? "sit" : "idle"));
        controllers.add(new AnimationController<>(this, "move", 5, state ->
                state.setAndContinue(isDeadOrDying() ? death : sitting() ? sit : state.isMoving() ? walk : idle)));
        AnimationController<RealmCreature> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        action.triggerableAnim("attack", attack);
        for (Abilities.Ability ability : Abilities.of(kind().id()))
            if (!ability.animation().equals("attack"))
                action.triggerableAnim(ability.animation(), RawAnimation.begin().thenPlay(id + ability.animation()));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
