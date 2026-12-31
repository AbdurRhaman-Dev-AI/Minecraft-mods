package com.abdur.necromancy.wildlife;

import com.abdur.necromancy.NecromancyMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/** What the three small creatures share: a mood shown to the client, ways to look for blocks and to move about. */
public abstract class VoidBug extends PathfinderMob implements GeoEntity {
    public static final int IDLE = 0, FLY = 1, REST = 2, FLEE = 3, BEACON = 4, CLEAN = 5, HIDE = 6, CHARGE = 7, MINE = 8, CIRCLE = 9;

    public static final TagKey<Block> FLOWERS = tag("wildlife_flowers"), PERCHES = tag("wildlife_perches"), PLANTS = tag("wildlife_plants"),
            CRYSTALS = tag("wildlife_crystals"), SMALL_CRYSTALS = tag("wildlife_small_crystals"), MUSHROOMS = tag("wildlife_mushrooms");

    private static final EntityDataAccessor<Integer> MODE = SynchedEntityData.defineId(VoidBug.class, EntityDataSerializers.INT);
    protected static final byte BURST_EVENT = 70;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Ticks the present mood still lasts, on the server. */
    protected int modeTicks;
    /** Ticks a flash still shows, on the client. */
    protected int burst;

    protected VoidBug(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        xpReward = 1;
    }

    /** For the two that live in the air. */
    protected void takeToTheAir() {
        moveControl = new FlyingMoveControl(this, 20, true);
        FlyingPathNavigation flying = new FlyingPathNavigation(this, level());
        flying.setCanFloat(true);
        flying.setCanOpenDoors(false);
        navigation = flying;
        setNoGravity(true);
    }

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, name));
    }

    /** The realm's sky stands still, so night is read from the fixed hour where there is one. */
    public static boolean isNight(Level level) {
        long time = level.dimensionType().fixedTime().orElse(level.getDayTime()) % 24000;
        return time >= 13000 && time < 23000;
    }

    public static boolean maySpawn(EntityType<? extends VoidBug> type, ServerLevelAccessor level, BlockPos pos, int cap) {
        if (!level.getBlockState(pos.below()).isSolid() || !level.getFluidState(pos).isEmpty())
            return false;
        // While a chunk is being made the world cannot be searched
        return !(level instanceof ServerLevel world)
                || world.getEntities(type, new AABB(pos).inflate(48), bug -> true).size() < cap;
    }

    public int mode() {
        return entityData.get(MODE);
    }

    public void setMode(int mode, int ticks) {
        entityData.set(MODE, mode);
        modeTicks = ticks;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MODE, IDLE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (modeTicks > 0)
            modeTicks--;
        think();
    }

    /** Decides what to do, every server tick. */
    protected abstract void think();

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide) {
            if (burst > 0)
                burst--;
            if (isAlive())
                sparkle();
        }
    }

    /** Client particles. */
    protected abstract void sparkle();

    /** How strongly the glow layer shines, 0 to 1. */
    public abstract float glow(float partialTick);

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BURST_EVENT)
            burst = 20;
        else
            super.handleEntityEvent(id);
    }

    /** True on the client while it moves across or through the air. */
    public boolean drifting() {
        double dx = getX() - xo, dz = getZ() - zo;
        return dx * dx + dz * dz > 4.0E-5;
    }

    protected void mote(ParticleOptions look, int every, double spread, double rise) {
        if (random.nextInt(every) == 0)
            level().addParticle(look, getRandomX(spread), getY() + random.nextDouble() * getBbHeight(), getRandomZ(spread),
                    (random.nextDouble() - .5) * .01, rise, (random.nextDouble() - .5) * .01);
    }

    protected void puff(ParticleOptions look, Vec3 at, int count, double spread) {
        ((ServerLevel) level()).sendParticles(look, at.x, at.y, at.z, count, spread, spread, spread, .03);
    }

    /** One of the tagged blocks close by, sampled randomly to avoid large 3D volume scans, or null. */
    @Nullable
    protected BlockPos find(TagKey<Block> tag, int across, int up) {
        BlockPos here = blockPosition();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int width = across * 2 + 1;
        int height = up * 2 + 1;
        for (int i = 0; i < 36; i++) {
            probe.set(here.getX() + random.nextInt(width) - across,
                    here.getY() + random.nextInt(height) - up,
                    here.getZ() + random.nextInt(width) - across);
            if (level().isLoaded(probe) && level().getBlockState(probe).is(tag))
                return probe.immutable();
        }
        return null;
    }

    /** A spot in open air a little way off, at the given height over whatever is below it; null if there is none. */
    @Nullable
    protected Vec3 airSpot(double across, double low, double high) {
        double x = getX() + (random.nextDouble() * 2 - 1) * across, z = getZ() + (random.nextDouble() * 2 - 1) * across;
        BlockPos.MutableBlockPos pos = BlockPos.containing(x, getY() + 3, z).mutable();
        for (int drop = 0; drop < 12; drop++, pos.move(0, -1, 0))
            if (!level().getBlockState(pos).isAir()) {
                Vec3 spot = new Vec3(x, pos.getY() + 1 + Mth.lerp(random.nextDouble(), low, high), z);
                return level().getBlockState(BlockPos.containing(spot)).isAir() ? spot : null;
            }
        // Nothing underneath: not over the open void
        return null;
    }

    protected void goTo(Vec3 spot, double speed) {
        getNavigation().moveTo(spot.x, spot.y, spot.z, speed);
    }

    protected boolean close(Vec3 spot, double within) {
        return position().distanceToSqr(spot) < within * within;
    }

    protected void flee(Vec3 from, double far, double speed) {
        Vec3 away = position().subtract(from).multiply(1, 0, 1);
        if (away.lengthSqr() < .01)
            away = new Vec3(random.nextDouble() - .5, 0, random.nextDouble() - .5);
        goTo(position().add(away.normalize().scale(far)).add(0, .5 + random.nextDouble(), 0), speed);
    }

    @Nullable
    protected Player playerWithin(double range) {
        return level().getNearestPlayer(getX(), getY(), getZ(), range, EntitySelector.NO_SPECTATORS);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected float getSoundVolume() {
        return .35f;
    }
}
