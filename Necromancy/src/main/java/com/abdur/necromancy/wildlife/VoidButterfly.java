package com.abdur.necromancy.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A purple butterfly that keeps to the flowers, seeks crystals at night and blinks away when frightened. */
public class VoidButterfly extends VoidFlyer {
    private static final double SHY = 4, FRIGHT = 2;
    private int blinkCooldown, circle;
    @Nullable
    private Vec3 centre;
    private boolean pollinated;

    public VoidButterfly(EntityType<? extends VoidButterfly> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return flyer(6, .5);
    }

    @Override
    protected void think() {
        if (blinkCooldown > 0)
            blinkCooldown--;
        boolean night = isNight(level());
        if ((tickCount + getId()) % 5 == 0) {
            Player near = playerWithin(SHY);
            if (near != null) {
                perch = null;
                if (near.isSprinting() || distanceTo(near) < FRIGHT)
                    blink();
                if (mode() != FLEE || getNavigation().isDone()) {
                    setMode(FLEE, 30);
                    flee(near.position(), 7, 1.4);
                }
                return;
            }
        }
        if (mode() == FLEE) {
            if (modeTicks <= 0)
                setMode(IDLE, 10);
            return;
        }
        if (mode() == CIRCLE) {
            circling();
            return;
        }
        if (perch != null) {
            perching(night ? 60 + random.nextInt(60) : 100 + random.nextInt(140));
            if (mode() == REST && !pollinated && modeTicks < 50) {
                pollinated = true;
                BlockPos flower = BlockPos.containing(perch.x, perch.y - .2, perch.z);
                if (random.nextInt(4) == 0)
                    pollinate(flower);
            }
            return;
        }
        if (modeTicks > 0 || !getNavigation().isDone())
            return;
        choose(night);
    }

    private void choose(boolean night) {
        int roll = random.nextInt(10);
        // Busier at night
        int pause = night ? 40 + random.nextInt(60) : 40 + random.nextInt(60);
        setMode(IDLE, pause);
        if (roll < 3) {
            BlockPos flower = find(FLOWERS, 10, 4);
            if (flower != null && level().getBlockState(flower.above()).isAir()) {
                Vec3 shift = level().getBlockState(flower).getOffset(level(), flower);
                perch = new Vec3(flower.getX() + .5 + shift.x, flower.getY() + .62, flower.getZ() + .5 + shift.z);
                pollinated = false;
                setMode(FLY, 200);
                return;
            }
        }
        if (roll == 3) {
            centre = position().add(0, .3, 0);
            circle = random.nextInt(628);
            setMode(CIRCLE, 80 + random.nextInt(80));
            return;
        }
        BlockPos draw = night && roll < 7 ? find(CRYSTALS, 12, 5) : roll < 7 ? find(PLANTS, 10, 4) : null;
        Vec3 spot = draw != null
                ? Vec3.atCenterOf(draw).add((random.nextDouble() - .5) * 3, 1 + random.nextDouble(), (random.nextDouble() - .5) * 3)
                : airSpot(8, .8, 3);
        if (spot != null) {
            setMode(FLY, pause);
            goTo(spot, night ? 1.2 : .9);
        }
    }

    private void circling() {
        if (modeTicks <= 0 || centre == null || horizontalCollision) {
            setMode(IDLE, 20);
            return;
        }
        circle += 1;
        double angle = circle * .09;
        getMoveControl().setWantedPosition(centre.x + Math.cos(angle) * 1.8, centre.y + Math.sin(angle * .5) * .4,
                centre.z + Math.sin(angle) * 1.8, 1);
    }

    /** Void Blink: a short jump to open air, leaving purple light behind. */
    public boolean blink() {
        if (blinkCooldown > 0)
            return false;
        for (int attempt = 0; attempt < 12; attempt++) {
            Vec3 spot = airSpot(6, .8, 2.5);
            if (spot == null || close(spot, 3) || !level().noCollision(this, getBoundingBox().move(spot.subtract(position()))))
                continue;
            puff(Wildlife.VOID_DUST.get(), position().add(0, .2, 0), 14, .2);
            puff(ParticleTypes.PORTAL, position(), 16, .2);
            getNavigation().stop();
            teleportTo(spot.x, spot.y, spot.z);
            puff(Wildlife.VOID_DUST.get(), spot.add(0, .2, 0), 10, .2);
            playSound(SoundEvents.ENDERMAN_TELEPORT, .3f, 1.8f);
            blinkCooldown = 100;
            return true;
        }
        return false;
    }

    /** Flower Blessing: a pollinated bloom may seed another beside it. */
    public boolean pollinate(BlockPos flower) {
        BlockState bloom = level().getBlockState(flower);
        if (!bloom.is(FLOWERS))
            return false;
        puff(ParticleTypes.HAPPY_VILLAGER, Vec3.atCenterOf(flower), 6, .3);
        if (!level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))
            return false;
        int crowd = 0;
        for (BlockPos pos : BlockPos.betweenClosed(flower.offset(-4, -1, -4), flower.offset(4, 1, 4)))
            if (level().getBlockState(pos).is(FLOWERS))
                crowd++;
        if (crowd >= 6)
            return false;
        for (int attempt = 0; attempt < 12; attempt++) {
            BlockPos seed = flower.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
            if (level().isEmptyBlock(seed) && bloom.canSurvive(level(), seed)) {
                level().setBlockAndUpdate(seed, bloom);
                puff(Wildlife.VOID_GLIMMER.get(), Vec3.atCenterOf(seed), 8, .25);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && isAlive() && source.getEntity() != null) {
            perch = null;
            blink();
            setMode(FLEE, 40);
            flee(source.getEntity().position(), 8, 1.5);
        }
        return hit;
    }

    @Override
    protected void sparkle() {
        if (level().getNearestPlayer(this, 32) == null)
            return;
        boolean night = isNight(level());
        mote(Wildlife.VOID_DUST.get(), drifting() ? 3 : 14, .8, -.008);
        if (night) {
            mote(Wildlife.VOID_GLIMMER.get(), 8, 1, .005);
            // Glow Aura: a slow ring of purple light
            if (tickCount % 4 == 0) {
                double angle = tickCount * .17;
                level().addParticle(Wildlife.VOID_DUST.get(), getX() + Math.cos(angle) * .55, getY() + .2,
                        getZ() + Math.sin(angle) * .55, 0, .002, 0);
            }
        }
    }

    @Override
    public float glow(float partialTick) {
        float pulse = Mth.sin((tickCount + partialTick) * .12f);
        return isNight(level()) ? .88f + .12f * pulse : .4f + .08f * pulse;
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
