package com.abdur.necromancy.water;

import com.abdur.necromancy.boss.BossEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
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
 * A pack hunter of the frozen waters. It steers itself: it follows the oldest of its kind nearby in formation, rings
 * its prey before striking and brings the whole group along when one of them is attacked.
 */
public abstract class AbyssSwimmer extends WaterAnimal implements GeoEntity {
    /** How far a lost one looks for its group. */
    private static final double SEARCH = 64;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private List<AbyssSwimmer> pack = List.of();
    @Nullable
    private Vec3 wander;
    private int hunting, stranded, lunge;
    protected int fleeing;

    protected AbyssSwimmer(EntityType<? extends AbyssSwimmer> type, Level level) {
        super(type, level);
        lookControl = new LookControl(this) {
            @Override
            public void tick() {
                // The body is pointed by the swimming itself
            }
        };
    }

    /** The id of the model and of its animations. */
    public abstract String kind();

    protected abstract int groupMin();

    protected abstract int groupMax();

    protected abstract double sight();

    protected abstract double cruise();

    /** Degrees it can turn in one tick. */
    protected abstract float agility();

    /** One tick of fighting; the default movement rings the target and darts in. */
    protected abstract void fight(LivingEntity target);

    /** A bite that reaches its target. */
    public abstract boolean bite(LivingEntity target);

    @Override
    protected int getBaseExperienceReward() {
        return xpReward;
    }

    @Override
    public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) {
        return false;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return groupMax();
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = getYRot();
                yHeadRot = getYRot();
            }
        };
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType how, @Nullable SpawnGroupData data) {
        SpawnGroupData made = super.finalizeSpawn(level, difficulty, how, data);
        if (how == MobSpawnType.NATURAL || how == MobSpawnType.CHUNK_GENERATION)
            gather(level, difficulty, groupMin() + random.nextInt(groupMax() - groupMin() + 1) - 1);
        return made;
    }

    /** Brings the rest of the group into the water around this one. */
    private void gather(ServerLevelAccessor level, DifficultyInstance difficulty, int wanted) {
        for (int attempt = 0, made = 0; attempt < wanted * 24 && made < wanted; attempt++) {
            double x = getX() + random.nextInt(9) - 4, y = getY() + random.nextInt(3) - 1, z = getZ() + random.nextInt(9) - 4;
            if (!level.getFluidState(BlockPos.containing(x, y, z)).is(FluidTags.WATER)
                    || !level.noCollision(getType().getSpawnAABB(x, y, z)))
                continue;
            if (getType().create(level.getLevel()) instanceof AbyssSwimmer mate) {
                mate.moveTo(x, y, z, random.nextFloat() * 360, 0);
                mate.finalizeSpawn(level, difficulty, MobSpawnType.EVENT, null);
                level.addFreshEntity(mate);
                made++;
            }
        }
    }

    /** Others of this kind within a distance, this one included, oldest first. */
    public List<AbyssSwimmer> group(double range) {
        List<AbyssSwimmer> found = level().getEntitiesOfClass(AbyssSwimmer.class, getBoundingBox().inflate(range),
                other -> other.getType() == getType() && other.isAlive());
        found.sort(Comparator.comparingInt(AbyssSwimmer::getId));
        return found;
    }

    /** Whether this is something the group would hunt. */
    public boolean isPrey(LivingEntity other) {
        return other != this && other.isAlive() && !(other instanceof AbyssSwimmer) && !(other instanceof ArmorStand)
                && !(other instanceof BossEntity) && !(other instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !(other instanceof com.abdur.necromancy.mobs.RealmCreature creature && creature.owner() != null)
                && other.canBeSeenAsEnemy();
    }

    /** Sets the whole group within reach on one target. Those already fighting keep theirs. */
    public void rally(LivingEntity enemy, double range) {
        if (enemy instanceof AbyssSwimmer || !enemy.canBeSeenAsEnemy())
            return;
        for (AbyssSwimmer mate : group(range))
            if (mate.getTarget() == null || !mate.getTarget().isAlive() || mate == this)
                mate.setTarget(enemy);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker)
            rally(attacker, 32);
        return hurt;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if ((tickCount + getId()) % 40 == 0 || pack.isEmpty())
            pack = group(32);
        LivingEntity target = getTarget();
        if (target != null) {
            stranded = target.isInWaterOrBubble() ? 0 : stranded + 1;
            if (!target.isAlive() || !target.canBeSeenAsEnemy() || distanceToSqr(target) > 40 * 40 || stranded > 100) {
                setTarget(null);
                target = null;
                stranded = 0;
            }
        } else if ((tickCount + getId()) % 20 == 0) {
            List<LivingEntity> candidates = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(sight()),
                    other -> isPrey(other) && other.isInWaterOrBubble());
            candidates.sort(Comparator.comparingDouble(this::distanceToSqr));
            LivingEntity found = null;
            for (LivingEntity candidate : candidates) {
                if (hasLineOfSight(candidate)) {
                    found = candidate;
                    break;
                }
            }
            if (found != null) {
                rally(found, 24);
                target = found;
            }
        }
        if (!isInWater()) {
            if (onGround() && tickCount % 15 == 0)
                setDeltaMovement(random.nextFloat() * .3 - .15, .35, random.nextFloat() * .3 - .15);
            return;
        }
        if (fleeing > 0) {
            fleeing--;
            steer(position().add(getLookAngle().x * 6, -6, getLookAngle().z * 6), cruise() * 3);
        } else if (target != null) {
            fight(target);
        } else {
            hunting = 0;
            roam();
        }
    }

    /**
     * Circles the prey, each at its own place in the ring, then darts in to bite. Returns true while darting.
     */
    protected boolean ringAndStrike(LivingEntity target, double radius, int every) {
        int place = Math.max(0, pack.indexOf(this)), size = Math.max(1, pack.size());
        hunting++;
        // Nobody strikes until the ring has had time to close; after that they take turns
        boolean turn = hunting > 40 && (hunting + place * every / size) % every < every / 3;
        if (turn || lunge > 0) {
            Vec3 at = target.position().add(0, target.getBbHeight() * .5 - getBbHeight() * .5, 0);
            steer(at, cruise() * 2.6);
            double reach = getBbWidth() * .5 + target.getBbWidth() * .5 + 1;
            if (lunge > 0) {
                lunge--;
            } else if (at.distanceTo(position()) <= reach && bite(target)) {
                triggerAnim("action", "attack");
                lunge = 8;
                hunting += every / 3;
            }
            return true;
        }
        double angle = place * Math.PI * 2 / size + tickCount * .05;
        steer(target.position().add(Math.cos(angle) * radius, Math.sin(tickCount * .07 + place) * 1.2, Math.sin(angle) * radius),
                cruise() * 1.8);
        return false;
    }

    /** Peaceful swimming: the leader picks the way, the others hold their place behind it. */
    private void roam() {
        AbyssSwimmer leader = pack.isEmpty() || !pack.get(0).isAlive() ? this : pack.get(0);
        if (pack.size() <= 1 && tickCount % 100 == 1) {
            AbyssSwimmer lost = group(SEARCH).stream().filter(m -> m != this)
                    .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (lost != null)
                wander = lost.position();
        }
        if (leader != this) {
            int place = pack.indexOf(this);
            double back = ((place + 1) / 2) * (getBbWidth() + 1.6), side = (place % 2 == 0 ? 1 : -1) * back * .8;
            float yaw = leader.getYRot() * Mth.DEG_TO_RAD;
            double fx = -Mth.sin(yaw), fz = Mth.cos(yaw);
            Vec3 slot = leader.position().add(-fx * back + fz * side, Math.sin(place * 2.1) * .8, -fz * back - fx * side);
            double far = slot.distanceTo(position());
            steer(slot, cruise() * (far > 6 ? 2 : far > 2 ? 1.3 : 1));
            return;
        }
        if (wander == null || wander.distanceToSqr(position()) < 4 || random.nextInt(200) == 0) {
            int reach = patrolRange();
            wander = null;
            for (int i = 0; i < 12 && wander == null; i++) {
                Vec3 spot = position().add(random.nextInt(reach * 2 + 1) - reach, random.nextInt(9) - 4, random.nextInt(reach * 2 + 1) - reach);
                if (isWater(spot) && isWater(spot.add(0, 1, 0)))
                    wander = spot;
            }
        }
        if (wander != null)
            steer(wander, cruise());
        else
            setDeltaMovement(getDeltaMovement().scale(.9));
    }

    protected int patrolRange() {
        return 10;
    }

    protected boolean isWater(Vec3 point) {
        return level().getFluidState(BlockPos.containing(point)).is(FluidTags.WATER);
    }

    public boolean isNightTime() {
        long time = level().getDayTime() % 24000;
        return time > 13000 && time < 23000;
    }

    /** Turns and swims toward a point, keeping clear of walls, ice and the others. */
    protected void steer(Vec3 point, double speed) {
        Vec3 to = point.subtract(position());
        double distance = to.length();
        Vec3 want = distance < .3 ? Vec3.ZERO : to.scale(Math.min(speed, distance * .25) / distance);
        for (AbyssSwimmer mate : pack)
            if (mate != this && mate.isAlive()) {
                Vec3 away = position().subtract(mate.position());
                double gap = away.length(), room = getBbWidth() + .4;
                if (gap < room && gap > .01)
                    want = want.add(away.scale(.06 * (room - gap) / gap));
            }
        want = avoid(want);
        setDeltaMovement(getDeltaMovement().lerp(want, .2));
        if (want.horizontalDistanceSqr() > 1.0E-4) {
            float yaw = (float) (Mth.atan2(want.z, want.x) * Mth.RAD_TO_DEG) - 90;
            float pitch = (float) (-Mth.atan2(want.y, want.horizontalDistance()) * Mth.RAD_TO_DEG);
            setYRot(Mth.approachDegrees(getYRot(), yaw, agility()));
            setXRot(Mth.approachDegrees(getXRot(), Mth.clamp(pitch, -70, 70), agility()));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
    }

    private Vec3 avoid(Vec3 want) {
        double speed = want.length();
        if (speed < .01)
            return want;
        Vec3 heading = want.scale(1 / speed), middle = position().add(0, getBbHeight() * .5, 0);
        double feeler = getBbWidth() * .5 + 1.5;
        if (isWater(middle.add(heading.scale(feeler))))
            return want;
        for (float turn : new float[] {.8f, -.8f, 1.6f, -1.6f, 2.4f, -2.4f}) {
            Vec3 other = heading.yRot(turn);
            if (isWater(middle.add(other.scale(feeler))))
                return other.scale(speed);
        }
        for (int up : new int[] {-1, 1})
            if (isWater(middle.add(0, up * feeler, 0)))
                return new Vec3(0, up * speed, 0);
        return heading.scale(-speed);
    }

    @Override
    public void travel(Vec3 input) {
        if (isEffectiveAi() && isInWater()) {
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(.96));
            calculateEntityAnimation(false);
        } else {
            super.travel(input);
        }
    }

    /** Hurts and throws back everything around that is not one of the group. */
    public int wave(double radius, float damage, double push, ParticleOptions particle) {
        int hit = 0;
        for (LivingEntity other : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                other -> (other == getTarget() || isPrey(other)) && distanceTo(other) <= radius + getBbWidth() * .5)) {
            if (!other.hurt(damageSources().mobAttack(this), damage))
                continue;
            Vec3 away = other.position().subtract(position()).normalize().scale(push);
            other.push(away.x, away.y + .2, away.z);
            other.hurtMarked = true;
            hit++;
        }
        if (level() instanceof ServerLevel server)
            for (double r = 2.0; r <= radius; r += 2.0) {
                int count = Math.max(8, (int) (r * 4));
                for (int i = 0; i < count; i++) {
                    double a = i * (Math.PI * 2 / count);
                    server.sendParticles(particle, getX() + Math.cos(a) * r, getY() + getBbHeight() * .5, getZ() + Math.sin(a) * r, 1, 0, .1, 0, 0);
                }
            }
        return hit;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation swim = loop("swim"), idle = loop("idle");
        controllers.add(new AnimationController<>(this, "move", 8, state -> state.setAndContinue(
                state.getAnimatable().position().distanceToSqr(xOld, yOld, zOld) > .002 ? swim : idle)));
        AnimationController<AbyssSwimmer> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String name : actions())
            action.triggerableAnim(name, RawAnimation.begin().thenPlay("animation." + kind() + "." + name));
        controllers.add(action);
    }

    private RawAnimation loop(String name) {
        return RawAnimation.begin().thenLoop("animation." + kind() + "." + name);
    }

    protected String[] actions() {
        return new String[] {"attack"};
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Never pushed about by a bump the way a small mob is. */
    @Override
    protected void doPush(net.minecraft.world.entity.Entity other) {
        if (!(other instanceof Mob mob && mob.getType() == getType()))
            super.doPush(other);
    }
}
