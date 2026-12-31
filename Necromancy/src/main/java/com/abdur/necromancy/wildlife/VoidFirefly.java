package com.abdur.necromancy.wildlife;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

/** An orange firefly: it keeps low and in company, and at night one of a group may become a beacon for the rest. */
public class VoidFirefly extends VoidFlyer {
    private static final double SHY = 2.5, GROUP = 12;
    private int burstCooldown, beaconCooldown;
    @org.jetbrains.annotations.Nullable
    private VoidFirefly cachedBeacon;

    public VoidFirefly(EntityType<? extends VoidFirefly> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return flyer(5, .45);
    }

    @Override
    protected void think() {
        if (burstCooldown > 0)
            burstCooldown--;
        if (beaconCooldown > 0)
            beaconCooldown--;
        boolean night = isNight(level());
        if ((tickCount + getId()) % 5 == 0) {
            Player near = playerWithin(SHY);
            if (near != null) {
                perch = null;
                lightBurst();
                if (mode() != FLEE || getNavigation().isDone()) {
                    setMode(FLEE, 30);
                    flee(near.position(), 6, 1.5);
                }
                return;
            }
        }
        if (mode() == FLEE) {
            if (modeTicks <= 0)
                setMode(IDLE, 10);
            return;
        }
        if (mode() == BEACON) {
            shine();
            return;
        }
        if (cachedBeacon != null && (!cachedBeacon.isAlive() || cachedBeacon.mode() != BEACON
                || distanceToSqr(cachedBeacon) > GROUP * GROUP))
            cachedBeacon = null;
        if (night && (tickCount + getId()) % 30 == 0) {
            cachedBeacon = beaconNear();
            if (cachedBeacon == null && beaconCooldown == 0 && random.nextInt(8) == 0 && group().size() >= 2) {
                becomeBeacon();
                return;
            }
        }
        VoidFirefly beacon = night ? cachedBeacon : null;
        if (beacon != null) {
            perch = null;
            orbit(beacon);
            return;
        }
        if (perch != null) {
            perching(night ? 30 + random.nextInt(60) : 100 + random.nextInt(160));
            return;
        }
        if (modeTicks > 0 || !getNavigation().isDone())
            return;
        choose(night);
    }

    private void choose(boolean night) {
        int roll = random.nextInt(10);
        setMode(IDLE, night ? 40 + random.nextInt(60) : 40 + random.nextInt(60));
        if (roll == 0 || !night && roll == 1) {
            BlockPos branch = find(PERCHES, 8, 6);
            if (branch != null && level().isEmptyBlock(branch.above())) {
                perch = Vec3.atBottomCenterOf(branch.above());
                setMode(FLY, 200);
                return;
            }
        }
        Vec3 spot = null;
        List<VoidFirefly> friends = group();
        VoidFirefly leader = this;
        for (VoidFirefly friend : friends)
            if (friend.getId() < leader.getId())
                leader = friend;
        if (night && roll < 4) {
            // Gathering about a void tree
            BlockPos tree = find(PERCHES, 12, 6);
            if (tree != null)
                spot = Vec3.atCenterOf(tree).add(random.nextDouble() * 5 - 2.5, random.nextDouble() * 2 - 1, random.nextDouble() * 5 - 2.5);
        }
        if (spot == null && leader != this && roll < 8)
            spot = leader.position().add(random.nextDouble() * 3 - 1.5, random.nextDouble() - .3, random.nextDouble() * 3 - 1.5);
        if (spot == null)
            spot = darkest();
        if (spot != null) {
            setMode(FLY, modeTicks);
            goTo(spot, night ? 1.2 : .9);
        }
    }

    /** The darkest of a few places near the ground. */
    private Vec3 darkest() {
        Vec3 best = null;
        int light = 16;
        for (int i = 0; i < 4; i++) {
            Vec3 spot = airSpot(8, .4, 1.8);
            if (spot == null)
                continue;
            int here = level().getBrightness(LightLayer.BLOCK, BlockPos.containing(spot));
            if (here < light) {
                light = here;
                best = spot;
            }
        }
        return best;
    }

    private List<VoidFirefly> group() {
        return level().getEntitiesOfClass(VoidFirefly.class, getBoundingBox().inflate(GROUP), other -> other != this && other.isAlive());
    }

    private VoidFirefly beaconNear() {
        List<VoidFirefly> beacons = level().getEntitiesOfClass(VoidFirefly.class, getBoundingBox().inflate(GROUP),
                other -> other != this && other.isAlive() && other.mode() == BEACON);
        return beacons.isEmpty() ? null : beacons.get(0);
    }

    /** Night Beacon: hangs in the air and calls the others around it. */
    public void becomeBeacon() {
        perch = null;
        getNavigation().stop();
        setMode(BEACON, 240);
        beaconCooldown = 900;
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, .5f, 1.6f);
    }

    private void shine() {
        if (modeTicks <= 0) {
            setMode(IDLE, 20);
            return;
        }
        if (modeTicks % 40 != 0)
            return;
        // Its light draws the other small creatures of the void
        for (VoidBug other : level().getEntitiesOfClass(VoidBug.class, getBoundingBox().inflate(12),
                other -> !(other instanceof VoidFirefly) && other.mode() == IDLE))
            other.getNavigation().moveTo(getX() + random.nextDouble() * 2 - 1, getY(), getZ() + random.nextDouble() * 2 - 1, .9);
    }

    private void orbit(VoidFirefly beacon) {
        setMode(FLY, 0);
        double angle = tickCount * .07 + getId() * 2.4, radius = 1.1 + Math.floorMod(getId(), 3) * .55;
        Vec3 spot = beacon.position().add(Math.cos(angle) * radius, Math.sin(angle * 1.7 + getId()) * .7, Math.sin(angle) * radius);
        if (close(spot, 3)) {
            getNavigation().stop();
            getMoveControl().setWantedPosition(spot.x, spot.y, spot.z, 1.2);
        } else if (getNavigation().isDone()) {
            goTo(spot, 1.3);
        }
    }

    /** Light Burst: a bright orange flash. */
    public boolean lightBurst() {
        if (burstCooldown > 0)
            return false;
        burstCooldown = 120;
        puff(Wildlife.AMBER_FLASH.get(), position().add(0, .2, 0), 1, 0);
        puff(Wildlife.FIREFLY_SPARK.get(), position().add(0, .2, 0), 18, .3);
        level().broadcastEntityEvent(this, BURST_EVENT);
        playSound(SoundEvents.FIRECHARGE_USE, .25f, 1.9f);
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && source.getEntity() != null) {
            perch = null;
            lightBurst();
            setMode(FLEE, 40);
            flee(source.getEntity().position(), 7, 1.6);
        }
        return hit;
    }

    @Override
    protected void sparkle() {
        if (level().getNearestPlayer(this, 32) == null)
            return;
        double tail = .2;
        float yaw = yBodyRot * Mth.DEG_TO_RAD;
        double x = getX() + Mth.sin(yaw) * tail, z = getZ() - Mth.cos(yaw) * tail, y = getY() + .12;
        // A short orange trail on night flights, loose sparks otherwise
        if (isNight(level()) && drifting() && tickCount % 2 == 0)
            level().addParticle(Wildlife.FIREFLY_SPARK.get(), x, y, z, 0, 0, 0);
        if (random.nextInt(mode() == BEACON ? 2 : 10) == 0)
            level().addParticle(Wildlife.FIREFLY_SPARK.get(), x, y, z, (random.nextDouble() - .5) * .02, -.012,
                    (random.nextDouble() - .5) * .02);
        // Firefly Glow: warm light about the body
        if (tickCount % 12 == 0)
            mote(Wildlife.FIREFLY_SPARK.get(), 1, 1.6, .003);
    }

    @Override
    public float glow(float partialTick) {
        if (burst > 0 || mode() == BEACON)
            return 1;
        float t = (tickCount + partialTick + getId() * 17) % 50;
        float blink = t < 10 ? .15f + .85f * Math.abs(t - 5) / 5 : 1;
        return blink * (isNight(level()) ? 1 : .6f);
    }

    @Override
    protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel level, DamageSource source, boolean recentlyHit) {
        if (random.nextBoolean())
            spawnAtLocation(new ItemStack(Items.GLOWSTONE_DUST));
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BAT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.AMETHYST_BLOCK_CHIME;
    }
}
