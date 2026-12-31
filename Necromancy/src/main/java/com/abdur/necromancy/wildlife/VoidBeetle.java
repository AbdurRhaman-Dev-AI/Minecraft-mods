package com.abdur.necromancy.wildlife;

import com.abdur.necromancy.mobs.CreatureKind;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/** A horned beetle with a crystal-hard shell: a walker that flies only briefly, charges, flashes and mines crystals. */
public class VoidBeetle extends VoidBug {
    /** A blow no stronger than this glances off the shell. */
    private static final float ARMOUR = 4;
    private static final int WINDUP = 15;

    private final PathNavigation walking;
    private final MoveControl stepping;
    private final PathNavigation wings;
    private final MoveControl soaring;
    private boolean airborne;
    private int chargeCooldown, flashCooldown, flightCooldown = 200, mineCooldown = 100, fragments;
    @Nullable
    private BlockPos ore;
    @Nullable
    private Vec3 landing;

    public VoidBeetle(EntityType<? extends VoidBeetle> type, Level level) {
        super(type, level);
        walking = navigation;
        stepping = moveControl;
        takeToTheAir();
        wings = navigation;
        soaring = new FlyingMoveControl(this, 20, false);
        navigation = walking;
        moveControl = stepping;
        setNoGravity(false);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, .18)
                .add(Attributes.FLYING_SPEED, .5).add(Attributes.ARMOR, 6).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.KNOCKBACK_RESISTANCE, .4).add(Attributes.FOLLOW_RANGE, 20);
    }

    public int fragments() {
        return fragments;
    }

    @Override
    protected void think() {
        if (chargeCooldown > 0)
            chargeCooldown--;
        if (flashCooldown > 0)
            flashCooldown--;
        if (flightCooldown > 0)
            flightCooldown--;
        if (mineCooldown > 0)
            mineCooldown--;
        if (mode() == CHARGE) {
            charging();
            return;
        }
        if ((tickCount + getId()) % 10 == 0 && watch())
            return;
        if (airborne) {
            flying();
            return;
        }
        if (mode() == HIDE || mode() == CLEAN) {
            if (mode() == CLEAN)
                getNavigation().stop();
            if (modeTicks <= 0)
                setMode(IDLE, 20);
            return;
        }
        if (mode() == MINE) {
            mining();
            return;
        }
        if (mode() == FLEE) {
            if (modeTicks <= 0 || getNavigation().isDone())
                setMode(HIDE, 100);
            return;
        }
        if (ore != null) {
            approachOre();
            return;
        }
        if (modeTicks > 0 || !getNavigation().isDone())
            return;
        choose(isNight(level()));
    }

    /** A hostile thing; the gentle creatures of the realm are built as monsters too and do not count. */
    private static boolean predator(Mob mob) {
        return mob instanceof Enemy && mob.isAlive()
                && !(mob instanceof RealmCreature creature && creature.kind().temper() != CreatureKind.Temper.HOSTILE);
    }

    /** Looks about for enemies and players. True if it did something about one. */
    private boolean watch() {
        for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(5),
                VoidBeetle::predator)) {
            if (greenFlash())
                return true;
            if (distanceTo(mob) < 4 && charge(mob))
                return true;
        }
        // Its feelers follow whoever comes near
        Player near = playerWithin(6);
        if (near != null && mode() == IDLE)
            getLookControl().setLookAt(near);
        return false;
    }

    private void choose(boolean night) {
        int roll = random.nextInt(12);
        int pause = night ? 20 + random.nextInt(30) : 60 + random.nextInt(80);
        setMode(IDLE, pause);
        if (roll == 0) {
            setMode(CLEAN, 80);
            return;
        }
        if (roll == 1 && flightCooldown == 0) {
            BlockPos glow = find(CRYSTALS, 12, 6);
            Vec3 spot = glow != null ? Vec3.atBottomCenterOf(glow.above()).add(random.nextDouble() * 2 - 1, .5, random.nextDouble() * 2 - 1)
                    : airSpot(8, .2, 1.5);
            if (spot != null) {
                takeOff(spot);
                return;
            }
        }
        if (roll < 5 && mineCooldown == 0) {
            ore = find(SMALL_CRYSTALS, 8, 3);
            if (ore == null)
                ore = find(CRYSTALS, 8, 3);
            if (ore != null) {
                setMode(IDLE, 200);
                return;
            }
        }
        BlockPos draw = night && roll < 8 ? find(MUSHROOMS, 10, 3) : roll < 8 ? find(PERCHES, 8, 3) : null;
        Vec3 spot = draw != null ? Vec3.atBottomCenterOf(draw).add(random.nextInt(3) - 1, 0, random.nextInt(3) - 1) : null;
        if (spot == null)
            spot = airSpot(night ? 10 : 6, 0, 0);
        if (spot != null)
            goTo(spot, night ? 1.1 : .8);
    }

    public void takeOff(Vec3 to) {
        airborne = true;
        landing = to;
        ore = null;
        getNavigation().stop();
        navigation = wings;
        moveControl = soaring;
        setNoGravity(true);
        setDeltaMovement(getDeltaMovement().add(0, .25, 0));
        setMode(FLY, 100);
        goTo(to, 1.1);
        playSound(SoundEvents.ELYTRA_FLYING, .2f, 1.8f);
    }

    private void flying() {
        if (landing == null || modeTicks <= 0 || close(landing, 1.2) || modeTicks < 80 && getNavigation().isDone())
            land();
    }

    private void land() {
        airborne = false;
        landing = null;
        getNavigation().stop();
        navigation = walking;
        moveControl = stepping;
        setNoGravity(false);
        flightCooldown = 500 + random.nextInt(400);
        setMode(IDLE, 30);
    }

    private void approachOre() {
        if (modeTicks <= 0 || !level().getBlockState(ore).is(CRYSTALS)) {
            ore = null;
            mineCooldown = 200;
            return;
        }
        Vec3 at = Vec3.atCenterOf(ore);
        if (at.multiply(1, 0, 1).distanceTo(position().multiply(1, 0, 1)) < 1.6 && Math.abs(at.y - getY()) < 2) {
            getNavigation().stop();
            setMode(MINE, 50);
        } else if (getNavigation().isDone()) {
            getNavigation().moveTo(getNavigation().createPath(ore, 1), 1);
        }
    }

    private void mining() {
        if (ore == null || !level().getBlockState(ore).is(CRYSTALS)) {
            setMode(IDLE, 20);
            ore = null;
            return;
        }
        getLookControl().setLookAt(Vec3.atCenterOf(ore));
        if (modeTicks % 10 == 0 && modeTicks > 0) {
            puff(Wildlife.BEETLE_MOTE.get(), Vec3.atCenterOf(ore), 5, .35);
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, .5f, 1.2f);
        }
        if (modeTicks <= 0) {
            mine(ore);
            ore = null;
            setMode(IDLE, 40);
        }
    }

    /** Crystal Mining: small crystals break, great ones only give up a chip now and then. */
    public boolean mine(BlockPos pos) {
        mineCooldown = 1200;
        boolean small = level().getBlockState(pos).is(SMALL_CRYSTALS);
        if (small) {
            if (!level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))
                return false;
            level().destroyBlock(pos, false, this);
        } else {
            playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, .6f, 1);
            if (random.nextInt(4) != 0)
                return false;
        }
        fragments = Math.min(8, fragments + 1);
        puff(Wildlife.BEETLE_MOTE.get(), position().add(0, .5, 0), 10, .3);
        return true;
    }

    /** Green Flash: blinds and throws back the predators about it. */
    public boolean greenFlash() {
        if (flashCooldown > 0)
            return false;
        flashCooldown = 240;
        puff(Wildlife.GREEN_FLASH.get(), position().add(0, .5, 0), 1, 0);
        puff(Wildlife.BEETLE_MOTE.get(), position().add(0, .5, 0), 30, .8);
        level().broadcastEntityEvent(this, BURST_EVENT);
        playSound(SoundEvents.BEACON_POWER_SELECT, .5f, 1.7f);
        for (Mob mob : level().getEntitiesOfClass(Mob.class, getBoundingBox().inflate(6), VoidBeetle::predator)) {
            mob.setTarget(null);
            mob.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60), this);
            mob.knockback(.8, getX() - mob.getX(), getZ() - mob.getZ());
        }
        return true;
    }

    /** Void Charge: lowers the horn, then runs its enemy down. */
    public boolean charge(LivingEntity enemy) {
        if (chargeCooldown > 0 || enemy instanceof Player player && (player.isCreative() || player.isSpectator()))
            return false;
        if (airborne)
            land();
        ore = null;
        chargeCooldown = 160;
        setTarget(enemy);
        getNavigation().stop();
        setMode(CHARGE, 70);
        playSound(SoundEvents.RAVAGER_STEP, .7f, 1.4f);
        return true;
    }

    private void charging() {
        LivingEntity enemy = getTarget();
        if (enemy == null || !enemy.isAlive() || modeTicks <= 0) {
            setTarget(null);
            setMode(IDLE, 40);
            return;
        }
        getLookControl().setLookAt(enemy, 40, 40);
        if (modeTicks > 70 - WINDUP)
            return;
        if (tickCount % 5 == 0)
            getNavigation().moveTo(enemy, 2.1);
        if (distanceToSqr(enemy) < Mth.square(enemy.getBbWidth() / 2 + 1.1)) {
            if (doHurtTarget(enemy))
                enemy.knockback(.9, getX() - enemy.getX(), getZ() - enemy.getZ());
            puff(ParticleTypes.CRIT, enemy.position().add(0, .5, 0), 10, .3);
            setTarget(null);
            setMode(IDLE, 60);
        }
    }

    private void hide(Vec3 from) {
        ore = null;
        if (airborne)
            land();
        BlockPos plant = find(PLANTS, 8, 4);
        setMode(FLEE, 80);
        if (plant != null) {
            // Under leaves the way down to the ground is what it wants
            BlockPos under = plant;
            for (int i = 0; i < 8 && !level().getBlockState(under.below()).isSolid(); i++)
                under = under.below();
            getNavigation().moveTo(under.getX() + .5, under.getY(), under.getZ() + .5, 1.6);
        } else {
            Vec3 away = position().add(position().subtract(from).multiply(1, 0, 1).normalize().scale(6));
            getNavigation().moveTo(away.x, away.y, away.z, 1.6);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_ARMOR))
            return super.hurt(source, amount);
        boolean glanced = amount <= ARMOUR && source.getDirectEntity() != null;
        boolean hit = !glanced && super.hurt(source, amount);
        if (glanced) {
            // Crystal Armor
            playSound(SoundEvents.AMETHYST_BLOCK_HIT, .8f, .7f);
            puff(ParticleTypes.CRIT, position().add(0, .5, 0), 6, .3);
        }
        if ((hit || glanced) && isAlive() && source.getEntity() instanceof LivingEntity attacker && mode() != CHARGE) {
            boolean weak = getHealth() < getMaxHealth() / 2;
            if (weak || !charge(attacker)) {
                greenFlash();
                hide(attacker.position());
            }
        }
        return hit;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void sparkle() {
        boolean night = isNight(level());
        mote(Wildlife.BEETLE_MOTE.get(), 24, 1, .006);
        if (night && drifting() && tickCount % 3 == 0)
            level().addParticle(Wildlife.BEETLE_MOTE.get(), getX(), getY() + .15, getZ(), 0, .001, 0);
    }

    @Override
    public float glow(float partialTick) {
        if (burst > 0)
            return 1;
        float pulse = Mth.sin((tickCount + partialTick) * .08f);
        return isNight(level()) ? .85f + .15f * pulse : .38f + .07f * pulse;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        int count = fragments + random.nextInt(2);
        if (count > 0)
            spawnAtLocation(new ItemStack(ModVoid.VOID_CRYSTAL.get(), count));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Fragments", fragments);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fragments = tag.getInt("Fragments");
        // Saved in mid flight it would otherwise hang there
        setNoGravity(false);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation.void_beetle.";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + "walk"),
                fly = RawAnimation.begin().thenLoop(id + "fly"), clean = RawAnimation.begin().thenLoop(id + "clean"),
                hide = RawAnimation.begin().thenLoop(id + "hide"), charge = RawAnimation.begin().thenLoop(id + "charge"),
                mine = RawAnimation.begin().thenLoop(id + "mine");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(switch (mode()) {
            case FLY -> fly;
            case CLEAN -> clean;
            case HIDE -> hide;
            case CHARGE -> charge;
            case MINE -> mine;
            default -> drifting() ? walk : idle;
        })));
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SILVERFISH_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.SILVERFISH_DEATH;
    }
}
