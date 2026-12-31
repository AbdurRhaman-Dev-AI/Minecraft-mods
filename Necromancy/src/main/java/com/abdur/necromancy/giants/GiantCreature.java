package com.abdur.necromancy.giants;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public class GiantCreature extends PathfinderMob implements GeoEntity {
    public enum Kind {
        LEVIATHAN, KRAKEN, PHOENIX, JELLY
    }

    private final Kind kind;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Vec3 destination;
    private int cooldown = 40, windup, move, flightTicks, perchTicks, lifetime, chargeTicks, vortexTicks;
    private boolean reborn;
    /** Chance that a fallen phoenix rises once. */
    public float rebirthChance = .2F;
    private UUID summoner;
    private LivingEntity castTarget;
    private GiantCreature cachedCompanion;
    private static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(.1F, .8F, 1), 1.4F);
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(.65F, .12F, 1), 1.6F);
    private static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(.15F, 1, .35F), 1.5F);
    private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1, .2F, .05F), 1.5F);
    private static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(.05F, .5F, 1), 1.5F);
    /** Flame colour of a phoenix: 0 green, 1 red, 2 blue. */
    private static final EntityDataAccessor<Integer> VARIANT = SynchedEntityData.defineId(GiantCreature.class, EntityDataSerializers.INT);

    public GiantCreature(EntityType<? extends GiantCreature> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        xpReward = kind == Kind.JELLY ? 1 : 25;
    }

    public Kind kind() { return kind; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(VARIANT, 0);
    }

    public int variant() { return entityData.get(VARIANT); }

    public void setVariant(int variant) { entityData.set(VARIANT, Mth.clamp(variant, 0, 2)); }

    private DustParticleOptions flame() {
        return variant() == 1 ? RED : variant() == 2 ? BLUE : GREEN;
    }

    public boolean isNight() {
        long time = level().getDayTime() % 24000L;
        return time >= 13000 && time < 23000;
    }

    @Override public int getMaxSpawnClusterSize() {
        return kind == Kind.LEVIATHAN ? 5 : 1;
    }

    public static AttributeSupplier.Builder attributes(Kind kind) {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, switch (kind) {
            case LEVIATHAN -> 140;
            case KRAKEN -> 230;
            case PHOENIX -> 100;
            case JELLY -> 12;
        }).add(Attributes.ATTACK_DAMAGE, kind == Kind.JELLY ? 4 : 15)
                .add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.FLYING_SPEED, .4)
                .add(Attributes.FOLLOW_RANGE, 40).add(Attributes.KNOCKBACK_RESISTANCE, kind == Kind.JELLY ? 0 : .8);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, SpawnGroupData data) {
        if (kind == Kind.LEVIATHAN || kind == Kind.KRAKEN) {
            double height = kind == Kind.LEVIATHAN ? 3 + random.nextDouble() * 2 : 5 + random.nextDouble() * 2;
            getAttribute(Attributes.SCALE).setBaseValue(height / (kind == Kind.LEVIATHAN ? 4 : 6));
        }
        // Only wild ones vary; summoned and egg-born birds stay the classic green
        if (kind == Kind.PHOENIX && (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION)) {
            int roll = level.getRandom().nextInt(10);
            setVariant(roll < 6 ? 0 : roll < 8 ? 1 : 2);
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** The swimmers are born inside water, which the usual rule for mobs refuses. */
    @Override public boolean checkSpawnObstruction(net.minecraft.world.level.LevelReader level) {
        if (kind == Kind.LEVIATHAN || kind == Kind.KRAKEN) return level.isUnobstructed(this);
        return super.checkSpawnObstruction(level);
    }

    @Override public boolean canDrownInFluidType(net.neoforged.neoforge.fluids.FluidType type) { return kind == Kind.PHOENIX && super.canDrownInFluidType(type); }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean isNoGravity() { return kind == Kind.PHOENIX || isInWater(); }

    private boolean enemy(LivingEntity candidate) {
        if (candidate == this || !candidate.isAlive() || candidate.isSpectator() || candidate instanceof Player p && p.isCreative())
            return false;
        if (kind == Kind.PHOENIX && candidate instanceof com.abdur.necromancy.mobs.RealmCreature creature
                && (creature.owner() != null
                        || creature.kind().temper() != com.abdur.necromancy.mobs.CreatureKind.Temper.HOSTILE))
            return false;
        if (kind == Kind.PHOENIX) return candidate instanceof Enemy || candidate instanceof GiantCreature g && g.kind != Kind.PHOENIX;
        if (candidate instanceof GiantCreature g)
            return g.kind == Kind.PHOENIX;
        return candidate.isInWater() || kind == Kind.JELLY;
    }

    private List<GiantCreature> pack() {
        return level().getEntitiesOfClass(GiantCreature.class, getBoundingBox().inflate(48),
                g -> g != this && g.kind == Kind.LEVIATHAN && g.isAlive());
    }

    private List<LivingEntity> victims(double range) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range), this::enemy);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (isAlive() && level().getNearestPlayer(this, 48) != null) {
                boolean night = isNight();
                if (tickCount % (night ? 3 : 8) == 0) {
                    DustParticleOptions color = kind == Kind.PHOENIX ? flame() : kind == Kind.LEVIATHAN ? CYAN : PURPLE;
                    int count = night ? 4 : 2;
                    for (int i = 0; i < count; i++)
                        level().addParticle(color, getRandomX(.7), getRandomY(), getRandomZ(.7),
                                (random.nextDouble() - .5) * .04, .02, (random.nextDouble() - .5) * .04);
                }
                if (kind == Kind.PHOENIX && getDeltaMovement().lengthSqr() > .02 && tickCount % 5 == 0) {
                    Vec3 trail = position().subtract(getDeltaMovement().normalize().scale(2));
                    level().addParticle(flame(), trail.x, trail.y + 1, trail.z, 0, .03, 0);
                }
            }
            return;
        }
        if (!(level() instanceof ServerLevel server) || isDeadOrDying() || isNoAi()) return;
        if (kind != Kind.PHOENIX && server.getDifficulty() == Difficulty.PEACEFUL) {
            discard();
            return;
        }
        if (kind == Kind.JELLY && ++lifetime > 600) {
            discard();
            return;
        }
        boolean night = isNight();
        if ((tickCount + getId()) % 20 == 0) {
            LivingEntity target = getTarget();
            if (target == null || !enemy(target) || distanceTo(target) > 42) {
                List<LivingEntity> list = victims(night ? 34 : 24);
                list.sort(Comparator.comparingDouble(this::distanceToSqr));
                target = null;
                for (LivingEntity candidate : list) {
                    if (hasLineOfSight(candidate)) {
                        target = candidate;
                        break;
                    }
                }
                if (kind == Kind.LEVIATHAN && target == null)
                    for (GiantCreature member : pack())
                        if (member.getTarget() != null && enemy(member.getTarget()) && distanceTo(member.getTarget()) < 40) {
                            target = member.getTarget();
                            break;
                        }
                setTarget(target);
            }
            if (kind == Kind.JELLY && summoner != null && server.getEntity(summoner) instanceof GiantCreature owner)
                setTarget(owner.getTarget());
        }
        LivingEntity target = getTarget();
        setAggressive(target != null);
        if (vortexTicks > 0 && --vortexTicks % 4 == 0)
            for (LivingEntity victim : victims(12)) pull(victim, -.28);
        if (chargeTicks > 0) {
            chargeTicks--;
            if (castTarget != null && castTarget.isAlive()) {
                Vec3 aim = castTarget.position().subtract(position());
                if (aim.length() < getBbWidth() * .5 + castTarget.getBbWidth() * .5 + 1) {
                    hit(castTarget, kind == Kind.PHOENIX ? 24 : 18);
                    chargeTicks = 0;
                } else {
                    setDeltaMovement(aim.normalize().scale(kind == Kind.PHOENIX ? 1.15 : .85));
                }
            }
        } else if (windup > 0) {
            if (kind == Kind.PHOENIX && move == 1 && castTarget != null)
                steer(castTarget.position().add(0, 9, 0), .65);
            if (--windup == 0 && castTarget != null && castTarget.isAlive()) executeAbility(server, castTarget, move);
        } else {
            steerBrain(server, target, night);
            if (--cooldown <= 0 && target != null && distanceTo(target) < 18) {
                move = random.nextInt(kind == Kind.JELLY ? 1 : kind == Kind.PHOENIX ? 4 : 5);
                windup = move == 1 && kind == Kind.PHOENIX ? 24 : 12;
                castTarget = target;
                cooldown = getHealth() < getMaxHealth() / 3 || night ? 42 : 70;
                triggerAnim("action", "attack");
            }
        }
        if (kind == Kind.PHOENIX && getDeltaMovement().lengthSqr() > .02 && tickCount % 10 == 0) {
            Vec3 trail = position().subtract(getDeltaMovement().normalize().scale(2));
            for (LivingEntity victim : victims(3))
                if (victim.position().distanceTo(trail) < 2.5) victim.igniteForSeconds(3);
        }
        if (kind == Kind.PHOENIX && tickCount % 260 == 0)
            playSound(SoundEvents.PHANTOM_AMBIENT, 2, 1.4F);
    }

    private void steerBrain(ServerLevel server, LivingEntity target, boolean night) {
        if (target != null) {
            Vec3 goal = target.position().add(0, target.getBbHeight() / 2.0 - getBbHeight() / 2.0, 0);
            if (kind == Kind.LEVIATHAN && distanceTo(target) > 7) {
                double angle = getId() * 2.4 + tickCount * .025;
                goal = goal.add(Math.cos(angle) * 4, 0, Math.sin(angle) * 4);
            }
            steer(goal, kind == Kind.PHOENIX ? .45 : .32);
            if (distanceTo(target) < (getBbWidth() + target.getBbWidth()) * .5 + 1 && tickCount % 22 == 0) {
                doHurtTarget(target);
                triggerAnim("action", "attack");
            }
            if (kind == Kind.PHOENIX && tickCount % 12 == 0)
                for (LivingEntity victim : victims(3)) victim.igniteForSeconds(3);
            return;
        }
        if (kind == Kind.PHOENIX) {
            if (perchTicks > 0 && --perchTicks > 0) {
                setDeltaMovement(Vec3.ZERO);
                return;
            }
            // Steering keeps it from ever pressing down onto a branch, so being just above one counts as landed
            if (++flightTicks > 450 && (onGround() || !level().noCollision(this, getBoundingBox().move(0, -.7, 0)))) {
                setDeltaMovement(Vec3.ZERO);
                perchTicks = 100;
                flightTicks = 0;
                return;
            }
        }
        if (kind == Kind.LEVIATHAN) {
            if ((tickCount + getId()) % 30 == 0 || (cachedCompanion != null && !cachedCompanion.isAlive()))
                cachedCompanion = pack().stream().filter(g -> g.getId() < getId())
                        .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (cachedCompanion != null && distanceToSqr(cachedCompanion) > 9 * 9) {
                steer(cachedCompanion.position(), .24);
                return;
            }
        }
        if (kind == Kind.KRAKEN) {
            if ((tickCount + getId()) % 30 == 0 || (cachedCompanion != null && !cachedCompanion.isAlive()))
                cachedCompanion = level().getEntitiesOfClass(GiantCreature.class, getBoundingBox().inflate(20),
                        g -> g != this && g.kind == Kind.KRAKEN && g.isAlive()).stream()
                        .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (cachedCompanion != null && distanceToSqr(cachedCompanion) < 20 * 20) {
                steer(position().add(position().subtract(cachedCompanion.position()).normalize().scale(8)), .22);
                return;
            }
        }
        if (destination == null || tickCount % 65 == 0 || position().distanceTo(destination) < 2 || horizontalCollision) {
            int radius = night ? 20 : 12;
            BlockPos sample = blockPosition().offset(random.nextInt(radius * 2 + 1) - radius, random.nextInt(11) - 5,
                    random.nextInt(radius * 2 + 1) - radius);
            if (kind == Kind.PHOENIX) {
                int floor = server.getHeight(Heightmap.Types.MOTION_BLOCKING, sample.getX(), sample.getZ());
                sample = new BlockPos(sample.getX(), floor + (flightTicks > 450 ? 0 : 5 + random.nextInt(13)), sample.getZ());
                destination = Vec3.atBottomCenterOf(sample);
            } else if (server.getFluidState(sample).is(FluidTags.WATER)) {
                destination = Vec3.atCenterOf(sample);
            }
        }
        if (destination != null) steer(destination, night ? .23 : .15);
        if (kind == Kind.LEVIATHAN && isInWater() && tickCount % 180 == 0 &&
                !server.getFluidState(blockPosition().above((int)getBbHeight())).is(FluidTags.WATER))
            setDeltaMovement(getDeltaMovement().add(0, .65, 0));
    }

    private void steer(Vec3 goal, double speed) {
        Vec3 direction = goal.subtract(position());
        if (direction.lengthSqr() < .5) {
            setDeltaMovement(getDeltaMovement().scale(.65));
            return;
        }
        Vec3 velocity = direction.normalize().scale(speed);
        if (kind != Kind.PHOENIX && !level().getFluidState(BlockPos.containing(position().add(velocity))).is(FluidTags.WATER))
            velocity = new Vec3(velocity.x, Math.min(0, velocity.y), velocity.z);
        if (!level().noCollision(this, getBoundingBox().move(velocity))) {
            destination = null;
            velocity = new Vec3(-velocity.z, kind == Kind.PHOENIX ? .2 : -.12, velocity.x);
        }
        setDeltaMovement(getDeltaMovement().scale(.65).add(velocity.scale(.35)));
        float yaw = (float)(Math.atan2(-velocity.x, velocity.z) * Mth.RAD_TO_DEG);
        setYRot(Mth.rotLerp(.22F, getYRot(), yaw));
        yBodyRot = getYRot();
        setYHeadRot(getYRot());
    }

    public void executeAbility(ServerLevel server, LivingEntity target, int ability) {
        double distance = distanceTo(target);
        if (kind == Kind.LEVIATHAN) {
            switch (ability) {
                case 0 -> { if (distance < 8) hit(target, 24); }
                case 1 -> pulse(server, 9, 8, 1.5, CYAN);
                case 2 -> { castTarget = target; chargeTicks = 22; }
                case 3 -> pulse(server, 5, 12, .45, PURPLE);
                case 4 -> {
                    playSound(SoundEvents.RAVAGER_ROAR, 2, .65F);
                    for (LivingEntity victim : victims(13)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                }
            }
        } else if (kind == Kind.KRAKEN) {
            switch (ability) {
                case 0 -> { pulse(server, 12, 6, -.6, CYAN); vortexTicks = 60; }
                case 1 -> { if (distance < 16) { pull(target, -1.5); hit(target, 10); } }
                case 2 -> pulse(server, 10, 15, .4, PURPLE);
                case 3 -> {
                    // Never more than a handful of its own about at once
                    int alive = server.getEntitiesOfClass(GiantCreature.class, getBoundingBox().inflate(32),
                            g -> g.isAlive() && getUUID().equals(g.summoner)).size();
                    int count = Math.min(2 + random.nextInt(3), 6 - alive);
                    for (int i = 0; i < count; i++) {
                        GiantCreature jelly = ModGiants.JELLY.get().create(server);
                        if (jelly == null) continue;
                        jelly.setPos(getX() + Math.cos(i * 2.4) * 3, getY() + 1, getZ() + Math.sin(i * 2.4) * 3);
                        jelly.summoner = getUUID();
                        jelly.setTarget(target);
                        if (server.noCollision(jelly)) server.addFreshEntity(jelly);
                    }
                }
                case 4 -> { if (distance < 10) hit(target, 30); pulse(server, 6, 10, .8, PURPLE); }
            }
        } else if (kind == Kind.PHOENIX) {
            switch (ability) {
                case 0 -> {
                    Vec3 origin = position().add(0, getBbHeight() * .6, 0);
                    var fireball = new net.minecraft.world.entity.projectile.LargeFireball(server, this,
                            target.getEyePosition().subtract(origin).normalize(), 2);
                    fireball.setPos(origin.x, origin.y, origin.z);
                    server.addFreshEntity(fireball);
                }
                case 1 -> { castTarget = target; chargeTicks = 30; }
                case 2 -> pulse(server, 8, 14, .5, flame());
                case 3 -> { for (LivingEntity victim : victims(8)) { victim.igniteForSeconds(6); hit(victim, 8); } }
            }
        } else if (distance < 3) hit(target, 5);
    }

    private void hit(LivingEntity victim, float damage) {
        victim.hurt(damageSources().mobAttack(this), damage);
        if (kind == Kind.PHOENIX) victim.igniteForSeconds(4);
    }

    private void pull(LivingEntity victim, double force) {
        Vec3 vector = victim.position().subtract(position()).normalize().scale(force);
        victim.push(vector.x, vector.y + .12, vector.z);
    }

    private void pulse(ServerLevel server, double range, float damage, double force, DustParticleOptions color) {
        for (LivingEntity victim : victims(range)) {
            hit(victim, damage);
            pull(victim, force);
        }
        for (int i = 0; i < 16; i++) {
            double angle = i * (Math.PI / 8);
            server.sendParticles(color, getX() + Math.cos(angle) * range, getY(.4), getZ() + Math.sin(angle) * range,
                    3, .45, .25, .45, .02);
        }
    }

    @Override
    public void die(DamageSource source) {
        if (kind == Kind.PHOENIX && !reborn && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && level() instanceof ServerLevel server && random.nextFloat() < rebirthChance) {
            reborn = true;
            setHealth(getMaxHealth() * .45F);
            pulse(server, 12, 20, 1.6, flame());
            server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY(.5), getZ(), 1, 0, 0, 0, 0);
            return;
        }
        super.die(source);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Reborn", reborn);
        if (kind == Kind.PHOENIX) tag.putInt("Variant", variant());
        tag.putInt("JellyLifetime", lifetime);
        if (summoner != null) tag.putUUID("Summoner", summoner);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        reborn = tag.getBoolean("Reborn");
        if (kind == Kind.PHOENIX) setVariant(tag.getInt("Variant"));
        lifetime = tag.getInt("JellyLifetime");
        summoner = tag.hasUUID("Summoner") ? tag.getUUID("Summoner") : null;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation move = RawAnimation.begin().thenLoop(prefix + "move");
        RawAnimation idle = RawAnimation.begin().thenLoop(prefix + "idle");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(
                position().distanceToSqr(xOld, yOld, zOld) > .002 ? move : idle)));
        controllers.add(new AnimationController<>(this, "action", 2, state -> PlayState.STOP)
                .triggerableAnim("attack", RawAnimation.begin().thenPlay(prefix + "attack")));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
