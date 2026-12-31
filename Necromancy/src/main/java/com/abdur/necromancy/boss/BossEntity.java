package com.abdur.necromancy.boss;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.mobs.SquareOn;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.registry.ModBosses;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * What all four bosses share: boss bar, three levels that follow one another (the final one calls the earlier two back), picking abilities by
 * cooldown, distance, sight and phase, warnings before damage, enrage, summons and temporary blocks that are cleaned
 * up, the defeat sequence and the loot. All logic runs on the server.
 */
public abstract class BossEntity extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(BossEntity.class, EntityDataSerializers.INT);
    public static final int TRANSFORMING = 1, ENRAGED = 2, WINGS = 4, ECHO = 8, CASTING = 16;
    /** A fight started at its own place gives up after this long without anyone near (ticks), and how near is near. */
    public static final int ABANDON_AFTER = 1200;
    public static final double ABANDON_RANGE = 96;
    /** How near another boss must be to be fought, what bosses do to each other. */
    private static final double RIVAL_RANGE = 40;
    private static final float RIVAL_DAMAGE = 3, TEAM_RANGE = 64;

    public final BossTuning.Stats stats;
    private final ServerBossEvent bar;
    private final BossPart[] parts;
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, BossAbility> abilities = new LinkedHashMap<>();

    /** Off in tests: no own decisions and no walking, abilities are started by hand. */
    private boolean autonomous = true;
    @Nullable
    private Cast cast;
    private final Map<String, Long> readyAt = new HashMap<>();
    private final Deque<String> recent = new ArrayDeque<>();
    private long nextCastAt, ultimateReadyAt, specialReadyAt;
    private final List<Zone> zones = new ArrayList<>();
    private final List<Entity> summons = new ArrayList<>();
    private final LongLinkedOpenHashSet tempBlocks = new LongLinkedOpenHashSet();
    private final Map<UUID, Float> threat = new HashMap<>();
    private final Map<UUID, Long> snareReadyAt = new HashMap<>();
    private int transforming, staggered, calm, unreachable;
    private long barrierUntil, reflectUntil;
    private float barrierFactor = 1, partFactor = 1;
    @Nullable
    private Cast interruptable;
    private float interruptLeft;
    @Nullable
    private Vec3 home;
    private String barText = "";
    /** Bound to an arena: leaves when everyone has left. */
    private boolean bound;
    private int lonely;
    /** Set on an echo: the final-level boss that called it. */
    @Nullable
    private UUID master;
    /** On the final level: the echoes of level 1 and 2 and how long until each comes back. */
    private final UUID[] echoes = new UUID[2];
    private final int[] echoWait = {BossTuning.ECHO_FIRST, BossTuning.ECHO_FIRST * 2};

    protected BossEntity(EntityType<? extends BossEntity> type, Level level, BossTuning.Stats stats, BossEvent.BossBarColor color, BossPart.Spec... partSpecs) {
        super(type, level);
        this.stats = stats;
        this.bar = new ServerBossEvent(Component.empty(), color, BossEvent.BossBarOverlay.NOTCHED_6);
        this.parts = new BossPart[partSpecs.length];
        for (int i = 0; i < parts.length; i++)
            parts[i] = new BossPart(this, partSpecs[i]);
        this.xpReward = 0;
        this.moveControl = new Footwork(this);
        for (BossAbility ability : createAbilities())
            abilities.put(ability.id(), ability);
    }

    public static AttributeSupplier.Builder attributes(BossTuning.Stats stats) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, BossTuning.LEVEL_HEALTH[0] * stats.damageTaken())
                .add(Attributes.MOVEMENT_SPEED, stats.speed() * BossTuning.PACE)
                .add(Attributes.FOLLOW_RANGE, BossTuning.FOLLOW_RANGE)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.ATTACK_DAMAGE, 10)
                .add(Attributes.STEP_HEIGHT, 2);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new SquareOn(this, () -> true);
    }

    // ------------------------------------------------------------------ what each boss defines

    protected abstract List<BossAbility> createAbilities();

    /** Particle of the warning outlines, and of the last moment before the hit. */
    public abstract ParticleOptions marker();

    /** The bar colour of a level; a boss whose levels look different overrides this. */
    protected BossEvent.BossBarColor barColor(int level) {
        return bar.getColor();
    }

    public ParticleOptions imminentMarker() {
        return ParticleTypes.FLAME;
    }

    public abstract ParticleOptions impactParticle();

    protected abstract SoundEvent cueSound();

    protected abstract SoundEvent defeatSound();

    protected abstract ItemStack signatureDrop();

    /** Animation played while changing into the next phase. */
    protected abstract String transformAnimation();

    /** Arena changes, looks and words of a level as it appears. */
    protected void onPhase(int phase) {
    }

    /** Words and arena changes once the final level has fallen. */
    protected void onFinalDefeat() {
    }

    /** A new, unplaced boss of the same kind, for the next level and for the echoes. */
    @Nullable
    @SuppressWarnings("unchecked")
    protected BossEntity another() {
        return ((EntityType<? extends BossEntity>) getType()).create(level());
    }

    /** Length of the defeat sequence in ticks. */
    public int defeatTicks() {
        return 80;
    }

    /** Server side, every tick of the defeat sequence. */
    protected abstract void defeatEffect(int tick);

    /** Extra damage rule of a boss, for example weak points. */
    protected float partMultiplier(BossPart part) {
        return part.spec.multiplier();
    }

    /** Server side, every tick while alive. */
    protected void bossTick() {
    }

    /** How far the body of a very large boss pushes its ranges and areas out. */
    public double extraReach() {
        return 0;
    }

    /** Radius of the battlefield around the boss. */
    public double arena() {
        return BossTuning.ARENA + extraReach();
    }

    // ------------------------------------------------------------------ state

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
        builder.define(FLAGS, 0);
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    public boolean flag(int flag) {
        return (entityData.get(FLAGS) & flag) != 0;
    }

    public void setFlag(int flag, boolean on) {
        int flags = entityData.get(FLAGS);
        entityData.set(FLAGS, on ? flags | flag : flags & ~flag);
    }

    public Map<String, BossAbility> abilities() {
        return abilities;
    }

    @Nullable
    public Cast currentCast() {
        return cast;
    }

    public void setAutonomous(boolean autonomous) {
        this.autonomous = autonomous;
    }

    public boolean isTransforming() {
        return transforming > 0;
    }

    public boolean isStaggered() {
        return staggered > 0;
    }

    public Vec3 home() {
        return home == null ? position() : home;
    }

    public boolean isEcho() {
        return flag(ECHO);
    }

    /** How hard this boss's attacks hit, compared with the ability table. */
    public float damageScale() {
        return (isEcho() ? BossTuning.ECHO_DAMAGE : 1) * BossTuning.LEVEL_DAMAGE[phase() - 1] * strength();
    }

    public void bind() {
        bound = true;
    }

    /** Health of a level, as the entity counts it (damage reduction included). */
    private float levelHealth(int level) {
        return BossTuning.LEVEL_HEALTH[level - 1] * stats.damageTaken();
    }

    private void applyLevel(int level) {
        bar.setColor(barColor(level));
        entityData.set(PHASE, Mth.clamp(level, 1, 3));
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null)
            health.setBaseValue(levelHealth(phase()) * (isEcho() ? BossTuning.ECHO_HEALTH : 1) * strength());
        setHealth(getMaxHealth());
    }

    /** Brings a level into the fight: its health, a protected entrance, a push back and its words. */
    public void appear(int level) {
        applyLevel(level);
        if (home == null)
            home = position();
        transforming = BossTuning.TRANSFORM_TICKS;
        setFlag(TRANSFORMING, true);
        nextCastAt = level().getGameTime() + BossTuning.TRANSFORM_TICKS;
        String animation = BossAnimations.pick(stats.id(), transformAnimation());
        if (animation != null)
            triggerAnim("action", animation);
        sound(entranceSound(), isEcho() ? 2 : 6, isEcho() ? 1.4f : 1);
        for (LivingEntity near : foes(getBbWidth() + 7 + extraReach()))
            knockAway(near, position(), 1.2, .5);
        if (!isEcho())
            onPhase(phase());
    }

    protected abstract SoundEvent entranceSound();

    protected SoundEvent ultimateSound() {
        return cueSound();
    }

    /**
     * How much harder the boss is to wear down than its bare numbers: it is meant for a group, and grows with every
     * player in the fight.
     */
    public float toughness() {
        int fighters = 0;
        for (Player player : level().players())
            if (player.isAlive() && !player.isCreative() && !player.isSpectator() && player.position().distanceToSqr(home()) < TEAM_RANGE * TEAM_RANGE)
                fighters++;
        return BossTuning.TOUGHNESS * (1 + BossTuning.PER_EXTRA_FIGHTER * Math.max(0, fighters - 1));
    }

    /** Health as shown to players: the damage reduction is already counted in. */
    public float effectiveHealth() {
        return getHealth() / stats.damageTaken();
    }

    /** Sets the level without an entrance. Used by tests and commands, not by the fight. */
    public void setPhaseForTest(int phase) {
        applyLevel(phase);
    }

    // ------------------------------------------------------------------ tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (home == null)
            home = position();
        long now = level.getGameTime();
        // Sideways steps are asked for anew each tick
        setXxa(0);
        travel();
        setFlag(CASTING, cast != null);
        tickZones();
        summons.removeIf(Entity::isRemoved);
        if (now % 100 == 0)
            snareReadyAt.values().removeIf(readyAt -> readyAt <= now);
        bossTick();
        setFlag(ENRAGED, getHealth() < getMaxHealth() * BossTuning.ENRAGE_AT);
        if ((now & 3L) == 0L || transforming > 0)
            updateBar();
        if (isEcho()) {
            Entity caller = master == null ? null : level.getEntity(master);
            if (!(caller instanceof BossEntity boss) || !boss.isAlive()) {
                vanish();
                return;
            }
        } else if (abandoned(level)) {
            discard();
            return;
        }
        if (transforming > 0) {
            transformTick();
            return;
        }
        if (phase() == 3 && !isEcho())
            keepEchoes(level);
        if (autonomous)
            updateTarget(now);
        if (staggered > 0) {
            staggered--;
            if (tickCount % 4 == 0)
                particle(ParticleTypes.CRIT, getX(), getY(.7), getZ(), 8, getBbWidth() * .4, .1);
            return;
        }
        LivingEntity target = getTarget();
        if (cast != null) {
            // Aimed as warned until the blow has landed, then back on the enemy for the rest of a long ability
            if (cast.age() <= cast.t.windup() + 10 || target == null || !target.isAlive())
                face(cast.dir);
            else
                SquareOn.turn(this, target.getX() - getX(), target.getZ() - getZ(), 12);
            if (autonomous && target != null && cast.t.duration() == 0 && cast.age() > cast.t.windup() + 12)
                walk(target);
            cast.tick();
            if (cast != null && cast.done()) {
                cast = null;
                nextCastAt = now + (long) (BossTuning.PAUSE[phase() - 1] * pace() * (isEcho() ? 2 : 1));
                if (autonomous && travelLeft == 0 && random.nextInt(5) == 0 && BossAnimations.has(stats.id(), "taunt")) {
                    triggerAnim("action", "taunt");
                    sound(cueSound(), 3, .8f);
                }
            }
        } else if (target != null && target.isAlive()) {
            SquareOn.turn(this, target.getX() - getX(), target.getZ() - getZ(), 30);
            if (autonomous) {
                if (now >= nextCastAt) {
                    BossAbility next = choose(target);
                    if (next != null)
                        startCast(next, target);
                    else
                        nextCastAt = now + 10;
                }
                if (cast == null)
                    walk(target);
            }
        } else if (autonomous && position().distanceToSqr(home()) > 36) {
            getMoveControl().setWantedPosition(home.x, home.y, home.z, 1);
        }
        if (autonomous) {
            calmDown(target);
            reposition(target);
        }
    }

    /** Footwork between abilities: close in when too far, give ground when crowded, otherwise circle the enemy. */
    private void walk(LivingEntity target) {
        if (travelLeft > 0)
            return;
        double range = stats.preferredRange(), distance = horizontalDistance(target) - extraReach();
        float speed = flag(ENRAGED) ? BossTuning.ENRAGE_SPEED : 1;
        if (distance > range) {
            if (hasLineOfSight(target)) {
                getNavigation().stop();
                getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), speed);
            } else if (getNavigation().isDone() || tickCount % 20 == 0) {
                getNavigation().moveTo(target, speed);
            }
            return;
        }
        getNavigation().stop();
        if (tickCount % 80 == 0 && random.nextBoolean())
            circling = -circling;
        float back = range > 8 && distance < range * .35 ? -.8f : 0, side = .7f * circling;
        if (!footing(back, side)) {
            circling = -circling;
            back = 0;
            side = -side;
            if (!footing(back, side))
                return;
        }
        ((Footwork) getMoveControl()).circle(back, side, speed * .7);
    }

    /** Whether a step this way stays on the ground it fights on: never off a ledge, and never far from its place. */
    private boolean footing(float forward, float side) {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        Vec3 way = new Vec3(side * Mth.cos(yaw) - forward * Mth.sin(yaw), 0, forward * Mth.cos(yaw) + side * Mth.sin(yaw)).normalize();
        Vec3 next = position().add(way.scale(getBbWidth() / 2 + 2));
        if (next.distanceToSqr(home()) > arena() * arena() * .6 && next.distanceToSqr(home()) > position().distanceToSqr(home()))
            return false;
        for (int down = 0; down <= 3; down++) {
            BlockPos under = BlockPos.containing(next.x, getY() - .5 - down, next.z);
            if (!level().getBlockState(under).getCollisionShape(level(), under).isEmpty())
                return true;
        }
        return false;
    }

    private int circling = 1;
    private Vec3 travelFrom = Vec3.ZERO, travelTo = Vec3.ZERO;
    private int travelLeft, travelTicks;
    private double travelHeight;
    @Nullable
    private Runnable arrival;

    public double horizontalDistance(Entity other) {
        return Shape.flat(other.getX() - getX(), other.getZ() - getZ());
    }

    public void face(Vec3 direction) {
        if (direction.x * direction.x + direction.z * direction.z < .0001)
            return;
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void calmDown(@Nullable LivingEntity target) {
        calm = target == null ? calm + 1 : 0;
        if (calm > BossTuning.CALM_AFTER && calm % 20 == 0) {
            clearZones();
            healCapped(getMaxHealth() * BossTuning.CALM_HEAL);
        }
    }

    /** A target that cannot be reached or seen for a long time is leapt upon, so it cannot be cheesed. */
    private void reposition(@Nullable LivingEntity target) {
        if (target == null || cast != null || travelLeft > 0 || horizontalDistance(target) <= BossTuning.REPOSITION_RANGE + extraReach() && hasLineOfSight(target)) {
            unreachable = 0;
        } else if (++unreachable >= BossTuning.REPOSITION_AFTER) {
            unreachable = 0;
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
            Vec3 spot = target.position().add((away.lengthSqr() < 1 ? new Vec3(1, 0, 0) : away.normalize()).scale(stats.preferredRange() + extraReach()));
            leap(spot, 30, 8, null);
        }
    }

    /**
     * Carries the boss to a spot where it can be seen all the way: a high arc for a leap, a low one for a charge.
     * {@code landed} runs when it arrives.
     */
    public void leap(Vec3 wanted, int ticks, double height, @Nullable Runnable landed) {
        travelFrom = position();
        travelTo = safeSpot(wanted);
        travelTicks = travelLeft = Math.max(2, ticks);
        travelHeight = height;
        arrival = landed;
        if (BossAnimations.has(stats.id(), "leap"))
            triggerAnim("action", "leap");
        getNavigation().stop();
        setNoGravity(true);
    }

    public boolean travelling() {
        return travelLeft > 0;
    }

    private void travel() {
        if (travelLeft <= 0)
            return;
        double done = 1 - (double) --travelLeft / travelTicks;
        Vec3 at = travelFrom.lerp(travelTo, done);
        setPos(at.x, at.y + 4 * travelHeight * done * (1 - done), at.z);
        setDeltaMovement(Vec3.ZERO);
        hasImpulse = true;
        if (travelHeight < 2 && tickCount % 2 == 0)
            particle(ParticleTypes.CLOUD, getX(), getY(.1), getZ(), 6, getBbWidth() * .3, .02);
        if (travelLeft > 0)
            return;
        setNoGravity(flag(WINGS));
        particle(ParticleTypes.EXPLOSION, getX(), getY(.05), getZ(), 8, getBbWidth() * .4, 0);
        for (double ring = 1; ring <= 3; ring++)
            Shape.arc(position(), getBbWidth() * .5 + ring * 1.6, 0, Math.PI * 2, .9, (x, z) -> particle(impactParticle(), x, getY() + .25, z, 1, .05, .02));
        Runnable then = arrival;
        arrival = null;
        if (then != null)
            then.run();
    }

    private void stopTravel() {
        travelLeft = 0;
        arrival = null;
    }

    /** The nearest free spot for the whole boss, or where it stands now. */
    public Vec3 safeSpot(Vec3 wanted) {
        double spacing = Math.max(1.5, getBbWidth() * .4);
        for (int ring = 0; ring <= 4; ring++)
            for (int i = 0; i < (ring == 0 ? 1 : 8); i++) {
                double a = Math.PI * i / 4, x = wanted.x + Math.cos(a) * ring * spacing, z = wanted.z + Math.sin(a) * ring * spacing;
                Vec3 p = new Vec3(x, groundY(x, wanted.y, z), z);
                if (level().noCollision(this, getDimensions(getPose()).makeBoundingBox(p).deflate(.05)))
                    return p;
            }
        return position();
    }

    // ------------------------------------------------------------------ targets

    private boolean fair(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator() && player.distanceToSqr(this) <= BossTuning.FOLLOW_RANGE * BossTuning.FOLLOW_RANGE;
    }

    /** Someone a boss turns on before any player: another boss, or a great beast that has struck at it. */
    public boolean rival(LivingEntity e) {
        if (e == this || !e.isAlive())
            return false;
        if (e instanceof BossEntity other)
            return other.getType() != getType();
        if (e instanceof VoidCreature serpent)
            return serpent.serpent();
        return great(e) && (e == getLastHurtByMob() || e instanceof Mob mob && mob.getTarget() == this);
    }

    /** The Warden and the Wither: beasts a player's boss balance was never meant for. */
    public static boolean great(LivingEntity e) {
        return e instanceof net.minecraft.world.entity.monster.warden.Warden
                || e instanceof net.minecraft.world.entity.boss.wither.WitherBoss;
    }

    private static boolean pet(Entity e) {
        return e instanceof OwnableEntity owned && owned.getOwnerUUID() != null;
    }

    private void updateTarget(long now) {
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || target.level() != level() || target instanceof Player p && !fair(p))) {
            setTarget(null);
            target = null;
        }
        if (target != null ? now % 20 != 0 : now % 10 != 0)
            return;
        LivingEntity challenger = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RIVAL_RANGE, 16, RIVAL_RANGE), this::rival)
                .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (challenger != null) {
            setTarget(challenger);
            return;
        }
        threat.replaceAll((id, value) -> value * .9f);
        LivingEntity best = null;
        double bestScore = 0;
        for (Player player : level().players()) {
            if (!fair(player))
                continue;
            double score = threat.getOrDefault(player.getUUID(), 0f) + (BossTuning.FOLLOW_RANGE - distanceTo(player));
            if (player == target)
                score += 8;
            if (best == null || score > bestScore) {
                best = player;
                bestScore = score;
            }
        }
        if (best == null) {
            LivingEntity attacker = getLastHurtByMob();
            if (attacker != null && attacker.isAlive() && !(attacker instanceof Player) && distanceTo(attacker) < BossTuning.FOLLOW_RANGE)
                best = attacker;
            else
                return;
        }
        setTarget(best);
    }

    /** Who the boss's attacks can hurt: players and their pets, its target and whoever fights it. */
    public boolean isFoe(LivingEntity e) {
        if (rival(e))
            return true;
        if (e == this || !e.isAlive() || e instanceof BossEntity || e instanceof BossMinion || e instanceof ArmorStand)
            return false;
        if (e instanceof Player p)
            return !p.isCreative() && !p.isSpectator();
        return e == getTarget() || threat.containsKey(e.getUUID()) || e instanceof OwnableEntity pet && pet.getOwnerUUID() != null
                || e instanceof Mob mob && mob.getTarget() == this;
    }

    public List<LivingEntity> foesIn(Shape shape) {
        Vec3 c = shape.center();
        double r = shape.reach() + 2;
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(c.x - r, c.y - 4, c.z - r, c.x + r, c.y + 8, c.z + r),
                e -> isFoe(e) && shape.contains(e.getX(), e.getZ(), e.getBbWidth() / 2));
    }

    /** Foes within a distance: the target first, then players, then by distance. */
    public List<LivingEntity> foes(double radius) {
        List<LivingEntity> found = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 12, radius),
                e -> isFoe(e) && horizontalDistance(e) <= radius);
        found.sort(Comparator.<LivingEntity>comparingInt(e -> e == getTarget() ? 0 : e instanceof Player ? 1 : 2).thenComparingDouble(this::distanceToSqr));
        return found;
    }

    public boolean airborne(LivingEntity victim) {
        return !victim.onGround() && level().noCollision(victim, victim.getBoundingBox().move(0, -.35, 0));
    }

    // ------------------------------------------------------------------ world helpers

    /** Top of the ground at this column, near height {@code y}. Temporary boss blocks do not count. */
    public double groundY(double x, double y, double z) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y + .5), Mth.floor(z));
        for (int up = 0; up < 3 && solidTop(pos) >= 0; up++)
            pos.move(Direction.UP);
        for (int down = 0; down < 14; down++) {
            double top = solidTop(pos);
            if (top >= 0)
                return pos.getY() + top;
            pos.move(Direction.DOWN);
        }
        return y;
    }

    private double solidTop(BlockPos pos) {
        BlockState state = level().getBlockState(pos);
        if (state.getBlock() instanceof TempBlock)
            return -1;
        VoxelShape shape = state.getCollisionShape(level(), pos);
        return shape.isEmpty() ? -1 : shape.max(Direction.Axis.Y);
    }

    public Vec3 ground(double x, double y, double z) {
        return new Vec3(x, groundY(x, y, z), z);
    }

    public BlockHitResult clip(Vec3 from, Vec3 to) {
        return level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
    }

    public void particle(ParticleOptions particle, double x, double y, double z, int count, double spread, double speed) {
        if (level() instanceof ServerLevel level)
            for (ServerPlayer player : level.players())
                if (player.distanceToSqr(x, y, z) < 128 * 128)
                    level.sendParticles(player, particle, true, x, y, z, count, spread, spread, spread, speed);
    }

    public void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY(.6), getZ(), sound, getSoundSource(), volume, pitch);
    }

    /** Pushes a victim; armor with knockback resistance softens it. */
    public void shove(LivingEntity victim, double x, double y, double z) {
        double keep = 1 - .5 * victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        victim.setDeltaMovement(victim.getDeltaMovement().add(x * keep, y, z * keep));
        victim.hasImpulse = true;
        victim.hurtMarked = true;
    }

    public void knockAway(LivingEntity victim, Vec3 from, double strength, double lift) {
        Vec3 away = victim.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < .01 ? new Vec3(1, 0, 0) : away.normalize();
        shove(victim, away.x * strength, lift, away.z * strength);
    }

    /** Roots a victim in place, unless it got free a moment ago. */
    public boolean snare(LivingEntity victim, int ticks) {
        long now = level().getGameTime();
        if (now < snareReadyAt.getOrDefault(victim.getUUID(), 0L))
            return false;
        snareReadyAt.put(victim.getUUID(), now + ticks + BossTuning.SNARE_IMMUNITY);
        return victim.addEffect(new MobEffectInstance(ModBosses.SNARED, ticks, 0, false, false, true), this);
    }

    public void afflict(LivingEntity victim, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int level) {
        victim.addEffect(new MobEffectInstance(effect, ticks, level, false, true, true), this);
    }

    public void healCapped(float amount) {
        if (isAlive() && getHealth() < getMaxHealth())
            setHealth(Math.min(getMaxHealth(), getHealth() + amount));
    }

    // ------------------------------------------------------------------ temporary blocks and summons

    /**
     * Places a boss block that removes itself again. Only ever into air, so nothing a player built can be lost, never
     * on top of a creature, and not at all when the mobGriefing rule is off.
     */
    public boolean placeTemp(BlockPos pos, Block block, int lifetime) {
        ServerLevel level = (ServerLevel) level();
        if (!EventHooks.canEntityGrief(level, this) || !level.isLoaded(pos) || !level.getBlockState(pos).isAir())
            return false;
        if (tempBlocks.size() >= BossTuning.MAX_TEMP_BLOCKS) {
            tempBlocks.removeIf(packed -> {
                BlockPos existing = BlockPos.of(packed);
                return level.isLoaded(existing) && !(level.getBlockState(existing).getBlock() instanceof TempBlock);
            });
            if (tempBlocks.size() >= BossTuning.MAX_TEMP_BLOCKS)
                return false;
        }
        if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(pos), e -> e != this && e.isAlive()).isEmpty())
            return false;
        if (!level.setBlockAndUpdate(pos, block.defaultBlockState()))
            return false;
        level.scheduleTick(pos, block, Math.max(1, lifetime));
        tempBlocks.add(pos.asLong());
        return true;
    }

    /** A temporary block on the ground at a point, {@code height} blocks up. */
    public boolean placeTemp(Vec3 ground, int height, Block block, int lifetime) {
        return placeTemp(BlockPos.containing(ground.x, ground.y + height + .01, ground.z), block, lifetime);
    }

    public void clearTempBlocks() {
        for (long packed : tempBlocks) {
            BlockPos pos = BlockPos.of(packed);
            if (level().isLoaded(pos) && level().getBlockState(pos).getBlock() instanceof TempBlock)
                level().removeBlock(pos, false);
        }
        tempBlocks.clear();
    }

    public long[] tempBlockPositions() {
        return tempBlocks.toLongArray();
    }

    public int summonCount(EntityType<?> type) {
        int n = 0;
        for (Entity e : summons)
            if (!e.isRemoved() && e.getType() == type)
                n++;
        return n;
    }

    /** A minion at a free spot near {@code wanted}, or null when that kind is already at its limit. */
    @Nullable
    public BossMinion summonMinion(Cast source, EntityType<? extends BossMinion> type, Vec3 wanted, int limit) {
        if (summonCount(type) >= limit)
            return null;
        BossMinion minion = type.create(level());
        if (minion == null)
            return null;
        Vec3 spot = wanted;
        for (int i = 0; i < 12 && !level().noCollision(minion.getDimensions(minion.getPose()).makeBoundingBox(spot)); i++)
            spot = source.scatter(wanted, 1 + i * .5);
        minion.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
        minion.serve(this, source);
        if (!level().addFreshEntity(minion))
            return null;
        summons.add(minion);
        particle(ParticleTypes.POOF, spot.x, spot.y + 1, spot.z, 25, .5, .05);
        return minion;
    }

    public List<BossMinion> minions() {
        return summons.stream().filter(e -> e instanceof BossMinion && !e.isRemoved()).map(e -> (BossMinion) e).toList();
    }

    void track(Entity projectile) {
        summons.add(projectile);
    }

    void addZone(Zone zone) {
        zones.add(zone);
    }

    public int zoneCount() {
        return zones.size();
    }

    private void tickZones() {
        // by index: a zone's damage can start a phase change, which must not break the loop
        for (int i = 0; i < zones.size(); i++)
            if (!zones.get(i).tick())
                zones.get(i).close();
        for (Iterator<Zone> it = zones.iterator(); it.hasNext(); ) {
            Zone zone = it.next();
            if (zone.closed())
                it.remove();
        }
    }

    public void clearZones() {
        zones.forEach(Zone::close);
        zones.clear();
    }

    /** Removes everything the boss made: casts, zones, summons, projectiles and temporary blocks. */
    public void cleanUp() {
        if (cast != null) {
            cast.cancel();
            cast = null;
        }
        clearZones();
        List.copyOf(summons).forEach(Entity::discard);
        summons.clear();
        clearTempBlocks();
        stopTravel();
        if (level() instanceof ServerLevel server)
            for (int i = 0; i < echoes.length; i++) {
                if (echoes[i] != null && server.getEntity(echoes[i]) instanceof BossEntity echo)
                    echo.vanish();
                echoes[i] = null;
            }
        setFlag(WINGS, false);
        setNoGravity(false);
        barrierUntil = reflectUntil = 0;
    }

    // ------------------------------------------------------------------ abilities

    @Nullable
    private BossAbility choose(LivingEntity target) {
        long now = level().getGameTime();
        double distance = Math.max(0, horizontalDistance(target) - extraReach());
        boolean sight = hasLineOfSight(target);
        List<BossAbility> pool = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        int total = 0;
        for (BossAbility ability : abilities.values()) {
            BossTuning.Move move = ability.numbers();
            if (move.phase() > phase() || isEcho() && move.tier() != BossTuning.Tier.NORMAL || now < readyAt.getOrDefault(ability.id(), 0L) || distance < move.min() || distance > move.max())
                continue;
            if (move.tier() == BossTuning.Tier.ULTIMATE && now < ultimateReadyAt || move.tier() == BossTuning.Tier.SPECIAL && now < specialReadyAt)
                continue;
            // Out of sight only things that come from the ground or the sky make sense
            if (!sight && (ability.anim().equals("beam") || ability.anim().equals("attack")))
                continue;
            if (!ability.usable().test(this))
                continue;
            int weight = move.weight() * (move.phase() == phase() ? 2 : 1);
            if (recent.contains(ability.id()))
                weight = Math.max(1, weight / 5);
            pool.add(ability);
            weights.add(weight);
            total += weight;
        }
        if (total == 0)
            return null;
        int roll = random.nextInt(total);
        for (int i = 0; i < pool.size(); i++) {
            roll -= weights.get(i);
            if (roll < 0)
                return pool.get(i);
        }
        return pool.getLast();
    }

    private double pace() {
        return flag(ENRAGED) ? BossTuning.ENRAGE_COOLDOWN : 1;
    }

    public Cast startCast(BossAbility ability, @Nullable LivingEntity target) {
        BossTuning.Move move = ability.numbers();
        long now = level().getGameTime();
        if (target != null)
            face(new Vec3(target.getX() - getX(), 0, target.getZ() - getZ()));
        Cast started = new Cast(this, move, target);
        cast = started;
        ability.script().accept(started);
        sound(move.tier() == BossTuning.Tier.ULTIMATE ? ultimateSound() : cueSound(), move.tier() == BossTuning.Tier.ULTIMATE ? 4 : 2, 1);
        String animation = BossAnimations.pick(stats.id(), ability.anim());
        if (animation != null)
            started.at(Math.max(0, move.windup() - ability.impact()), () -> triggerAnim("action", animation));
        readyAt.put(ability.id(), now + (long) (move.cooldownTicks() * pace()));
        if (move.tier() == BossTuning.Tier.ULTIMATE)
            ultimateReadyAt = now + BossTuning.ULTIMATE_LOCKOUT;
        if (move.tier() == BossTuning.Tier.SPECIAL)
            specialReadyAt = now + BossTuning.SPECIAL_LOCKOUT;
        recent.addLast(ability.id());
        while (recent.size() > 2)
            recent.removeFirst();
        return started;
    }

    /** Starts an ability at once, whatever the cooldown or phase says. Used by tests. */
    public Cast forceCast(String id, LivingEntity target) {
        BossAbility ability = abilities.get(id);
        if (ability == null)
            throw new IllegalArgumentException(stats.id() + " has no ability " + id);
        if (cast != null)
            cast.cancel();
        setTarget(target);
        return startCast(ability, target);
    }

    /** Makes the given cast breakable: that much damage (as shown on the bar) staggers the boss. */
    public void interruptible(Cast source, float effectiveDamage) {
        interruptable = source;
        interruptLeft = effectiveDamage * stats.damageTaken() / toughness();
    }

    public void stagger() {
        if (cast != null) {
            cast.cancel();
            cast = null;
        }
        stopTravel();
        setNoGravity(flag(WINGS));
        staggered = BossTuning.STAGGER_TICKS;
        sound(net.minecraft.sounds.SoundEvents.SHIELD_BREAK, 2, .7f);
        if (BossAnimations.has(stats.id(), "hurt"))
            triggerAnim("action", "hurt");
    }

    /** Takes only a part of the damage for a while. */
    public void barrier(int ticks, float factor) {
        barrierUntil = level().getGameTime() + ticks;
        barrierFactor = factor;
    }

    /** Arrows and other projectiles bounce off for a while. */
    public void reflect(int ticks) {
        reflectUntil = level().getGameTime() + ticks;
    }

    // ------------------------------------------------------------------ levels and echoes

    private void transformTick() {
        transforming--;
        double r = 2 + (BossTuning.TRANSFORM_TICKS - transforming) % 20 * .6;
        if (transforming % 2 == 0)
            Shape.arc(position(), r, 0, Math.PI * 2, 1.4, (x, z) -> particle(impactParticle(), x, getY() + .4, z, 1, .1, .05));
        if (transforming == 0)
            setFlag(TRANSFORMING, false);
    }

    /** The final level keeps calling its earlier selves back while it lives. */
    private void keepEchoes(ServerLevel level) {
        for (int i = 0; i < echoes.length; i++) {
            if (echoes[i] != null) {
                if (level.getEntity(echoes[i]) instanceof BossEntity echo && echo.isAlive())
                    continue;
                echoes[i] = null;
                echoWait[i] = BossTuning.ECHO_RETURN;
            }
            if (--echoWait[i] > 0)
                continue;
            BossEntity echo = another();
            if (echo == null)
                continue;
            Vec3 spot = safeSpot(home().add(i == 0 ? -8 : 8, 0, 3));
            echo.moveTo(spot.x, spot.y, spot.z, getYRot(), 0);
            echo.setFlag(ECHO, true);
            echo.master = getUUID();
            echo.home = spot;
            echo.autonomous = autonomous;
            if (level.addFreshEntity(echo)) {
                echo.appear(i + 1);
                echoes[i] = echo.getUUID();
                particle(ParticleTypes.REVERSE_PORTAL, spot.x, spot.y + 2, spot.z, 80, 1, .1);
            }
        }
    }

    /** The echoes that are in the fight right now. */
    public List<BossEntity> echoes() {
        List<BossEntity> found = new ArrayList<>();
        if (level() instanceof ServerLevel server)
            for (UUID id : echoes)
                if (id != null && server.getEntity(id) instanceof BossEntity echo && echo.isAlive())
                    found.add(echo);
        return found;
    }

    private boolean abandoned(ServerLevel level) {
        if (!bound)
            return false;
        for (ServerPlayer player : level.players())
            if (player.isAlive() && !player.isSpectator() && player.position().distanceToSqr(home()) < ABANDON_RANGE * ABANDON_RANGE) {
                lonely = 0;
                return false;
            }
        return ++lonely >= ABANDON_AFTER;
    }

    private void vanish() {
        particle(ParticleTypes.SNOWFLAKE, getX(), getY(.5), getZ(), 80, getBbWidth() * .6, .08);
        discard();
    }

    // ------------------------------------------------------------------ damage taken

    boolean hurtPart(BossPart part, DamageSource source, float amount) {
        partFactor = partMultiplier(part);
        try {
            return hurt(source, amount);
        } finally {
            partFactor = 1;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurt(source, amount);
        if (transforming > 0 || isDeadOrDying())
            return false;
        Entity attacker = source.getEntity();
        if (attacker == this || attacker instanceof BossMinion)
            return false;
        if (level().getGameTime() < reflectUntil && source.getDirectEntity() instanceof Projectile) {
            sound(net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, 2, 1.3f);
            return false;
        }
        float scaled = amount * stats.damageTaken() * partFactor / toughness();
        if (attacker instanceof BossEntity || attacker instanceof VoidCreature serpent && serpent.serpent())
            scaled *= RIVAL_DAMAGE;
        if (level().getGameTime() < barrierUntil)
            scaled *= barrierFactor;
        if (staggered > 0)
            scaled *= BossTuning.STAGGER_DAMAGE;
        scaled = Math.min(scaled, getMaxHealth() * BossTuning.MAX_HIT_FRACTION);
        if (scaled <= 0)
            return false;
        boolean hit = super.hurt(source, scaled);
        if (hit) {
            if (attacker instanceof LivingEntity living)
                threat.merge(living.getUUID(), scaled, Float::sum);
            if (cast != null && cast == interruptable && (interruptLeft -= scaled) <= 0)
                stagger();
        }
        return hit;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        var type = effect.getEffect();
        if (type.is(com.abdur.necromancy.registry.ModEffects.GRAVE_GRIP.getKey()) || type.is(com.abdur.necromancy.registry.ModEffects.TERROR.getKey())
                || type.is(ModBosses.SNARED.getKey()) || type.equals(MobEffects.MOVEMENT_SLOWDOWN) || type.equals(MobEffects.LEVITATION))
            return false;
        return super.canBeAffected(effect);
    }

    // ------------------------------------------------------------------ hitboxes

    @Override
    public boolean isMultipartEntity() {
        return parts.length > 0;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return parts;
    }

    public BossPart[] parts() {
        return parts;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        if (parts != null)
            for (int i = 0; i < parts.length; i++)
                parts[i].setId(id + i + 1);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        placeParts();
        if (level().isClientSide && isAlive())
            BossAmbience.tick(this);
    }

    private void placeParts() {
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
        for (BossPart part : parts) {
            BossPart.Spec s = part.spec;
            double x = getX() + fx * s.forward() + fz * s.left(), z = getZ() + fz * s.forward() - fx * s.left();
            double y = getY() + s.up() - s.height() / 2;
            Vec3 before = part.position();
            part.setPos(x, y, z);
            part.xo = part.xOld = before.x;
            part.yo = part.yOld = before.y;
            part.zo = part.zOld = before.z;
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return super.getBoundingBoxForCulling().inflate(4, 3, 4);
    }

    // ------------------------------------------------------------------ boss bar

    private void updateBar() {
        bar.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0, 1));
        float tough = toughness();
        String text = getDisplayName().getString() + "  " + Mth.ceil(effectiveHealth() * tough) + " / "
                + Mth.ceil(getMaxHealth() / stats.damageTaken() * tough);
        if (!text.equals(barText)) {
            barText = text;
            bar.setName(Component.literal(text));
        }
        bar.setDarkenScreen(phase() == 3);
        bar.setVisible(!isEcho());
    }

    @Override
    protected Component getTypeName() {
        return phase() == 1 ? super.getTypeName() : Component.translatable(getType().getDescriptionId() + ".level" + phase());
    }

    public Component barName() {
        return bar.getName();
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        updateBar();
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    // ------------------------------------------------------------------ defeat and removal

    @Override
    public void die(DamageSource source) {
        boolean was = dead;
        super.die(source);
        if (was || !dead || level().isClientSide)
            return;
        cleanUp();
        bar.setProgress(0);
        if (!isEcho() && phase() == 3)
            onFinalDefeat();
        sound(defeatSound(), isEcho() ? 2 : 6, 1);
        if (BossAnimations.has(stats.id(), "death"))
            triggerAnim("action", "death");
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (level().isClientSide || isRemoved())
            return;
        if (!isEcho())
            defeatEffect(deathTime);
        if (deathTime >= (isEcho() ? 25 : defeatTicks())) {
            if (!isEcho()) {
                reward();
                if (phase() < 3 && ascends())
                    nextLevel();
            }
            remove(RemovalReason.KILLED);
        }
    }

    /** Loot comes at the end of the defeat sequence, not at the moment of the last hit. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
    }

    private void nextLevel() {
        BossEntity next = another();
        if (next == null)
            return;
        Vec3 spot = safeSpot(home());
        next.moveTo(spot.x, spot.y, spot.z, getYRot(), 0);
        next.home = home();
        next.bound = bound;
        next.autonomous = autonomous;
        if (hasCustomName())
            next.setCustomName(getCustomName());
        if (level().addFreshEntity(next))
            next.appear(phase() + 1);
    }

    /** False for a boss that does not rise again after its first fall. */
    protected boolean ascends() {
        return true;
    }

    /** Scales health and damage, for weaker stand-ins. */
    protected float strength() {
        return 1;
    }

    /** True when this boss was woken from its own throne and may use what its home ground gives it. */
    protected boolean bound() {
        return bound;
    }

    /** How much harder a blow lands on this victim. */
    protected float damageAgainst(LivingEntity victim) {
        return 1;
    }

    /** Every level pays out; the signature drop comes with the last one. */
    private void reward() {
        ServerLevel level = (ServerLevel) level();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))
            return;
        List<ItemStack> loot = new ArrayList<>(levelLoot(phase()));
        if (phase() == 3)
            loot.add(0, signatureDrop());
        for (ItemStack stack : loot) {
            ItemEntity drop = new ItemEntity(level, getX(), getY() + 2, getZ(), stack,
                    (random.nextDouble() - .5) * .15, .35, (random.nextDouble() - .5) * .15);
            drop.setUnlimitedLifetime();
            drop.setGlowingTag(true);
            level.addFreshEntity(drop);
        }
        // The experience appears at the nearest fighter, so none of it is left floating out of reach
        Player winner = level.getNearestPlayer(getX(), getY(), getZ(), 64, EntitySelector.NO_SPECTATORS);
        ExperienceOrb.award(level, (winner != null ? winner.position() : position()).add(0, .5, 0),
                BossTuning.LEVEL_EXPERIENCE[phase() - 1]);
    }

    /** What a level leaves behind besides experience. */
    protected List<ItemStack> levelLoot(int level) {
        return List.of();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            bar.removeAllPlayers();
            if (reason.shouldDestroy())
                cleanUp();
        }
        super.remove(reason);
    }

    // ------------------------------------------------------------------ mob behaviour

    @Override
    public boolean shouldBeSaved() {
        return !isEcho() && super.shouldBeSaved();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    protected float getSoundVolume() {
        return 3;
    }

    // ------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BossPhase", phase());
        if (home != null) {
            tag.putDouble("HomeX", home.x);
            tag.putDouble("HomeY", home.y);
            tag.putDouble("HomeZ", home.z);
        }
        tag.putLongArray("TempBlocks", tempBlocks.toLongArray());
        tag.putBoolean("Bound", bound);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BossPhase"))
            entityData.set(PHASE, Mth.clamp(tag.getInt("BossPhase"), 1, 3));
        if (tag.contains("HomeX"))
            home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        bound = tag.getBoolean("Bound");
        for (long pos : tag.getLongArray("TempBlocks"))
            tempBlocks.add(pos);
    }

    // ------------------------------------------------------------------ animation

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation." + stats.id() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(prefix + "idle");
        RawAnimation walk = RawAnimation.begin().thenLoop(prefix + "walk");
        RawAnimation death = RawAnimation.begin().thenPlayAndHold(prefix + "death");
        controllers.add(new AnimationController<>(this, "base", 5, state -> {
            String name = isDeadOrDying() ? "death" : state.isMoving() ? "walk" : "idle";
            if (!BossAnimations.has(stats.id(), name))
                return PlayState.STOP;
            RawAnimation animation = name.equals("death") ? death : name.equals("walk") ? walk : idle;
            return state.setAndContinue(animation);
        }));
        AnimationController<BossEntity> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String name : BossAnimations.of(stats.id()))
            if (!name.equals("idle") && !name.equals("walk"))
                action.triggerableAnim(name, name.equals("death") ? RawAnimation.begin().thenPlayAndHold(prefix + name) : RawAnimation.begin().thenPlay(prefix + name));
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
