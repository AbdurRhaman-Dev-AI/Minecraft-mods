package com.abdur.necromancy.boss;

import com.abdur.necromancy.registry.ModBosses;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Everything a boss throws: rocks, thorns, ice, blades, meteors and void orbs. Never written to the world save. */
public class BossProjectile extends Entity {
    public enum Look {
        ROCK(Blocks.MOSSY_COBBLESTONE, null), THORN(null, Items.POINTED_DRIPSTONE), ICE_LANCE(Blocks.PACKED_ICE, null),
        ICE_SHARD(null, Items.PRISMARINE_SHARD), CRYSTAL(null, Items.AMETHYST_SHARD), BLADE(null, Items.NETHERITE_SWORD),
        METEOR(Blocks.MAGMA_BLOCK, null), VOID_ORB(Blocks.CRYING_OBSIDIAN, null), ICICLE(null, Items.PRISMARINE_CRYSTALS);

        @Nullable
        public final Block block;
        @Nullable
        public final Item item;
        public final ItemStack stack;

        Look(@Nullable Block block, @Nullable Item item) {
            this.block = block;
            this.item = item;
            this.stack = item == null ? ItemStack.EMPTY : new ItemStack(item);
        }
    }

    private static final Look[] LOOKS = Look.values();
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(BossProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(BossProjectile.class, EntityDataSerializers.FLOAT);

    @Nullable
    private Cast cast;
    private float damage;
    private DamageKind kind = DamageKind.STRIKE;
    private double gravity, turn;
    @Nullable
    private LivingEntity homing;
    private boolean pierce;
    private int life = 120;
    @Nullable
    private Consumer<Vec3> onImpact;
    @Nullable
    private Consumer<LivingEntity> onHit;
    @Nullable
    private ParticleOptions trail;
    private final Set<Integer> struck = new HashSet<>();

    public BossProjectile(EntityType<? extends BossProjectile> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    BossProjectile(Cast cast, Look look, Vec3 from, Vec3 velocity, float damage, DamageKind kind) {
        this(ModBosses.PROJECTILE.get(), cast.level);
        this.cast = cast;
        this.damage = damage;
        this.kind = kind;
        setPos(from.x, from.y, from.z);
        setDeltaMovement(velocity);
        entityData.set(LOOK, look.ordinal());
        entityData.set(SIZE, .8f);
        cast.follow();
    }

    public BossProjectile size(float size) {
        entityData.set(SIZE, size);
        return this;
    }

    public BossProjectile gravity(double gravity) {
        this.gravity = gravity;
        return this;
    }

    /** Steers toward a target; {@code turn} is how much of the direction changes each tick. */
    public BossProjectile homing(@Nullable LivingEntity target, double turn) {
        this.homing = target;
        this.turn = turn;
        return this;
    }

    public BossProjectile pierce() {
        pierce = true;
        return this;
    }

    public BossProjectile life(int ticks) {
        life = ticks;
        return this;
    }

    public BossProjectile trail(ParticleOptions particle) {
        trail = particle;
        return this;
    }

    public BossProjectile onImpact(Consumer<Vec3> action) {
        onImpact = action;
        return this;
    }

    public BossProjectile onHit(Consumer<LivingEntity> action) {
        onHit = action;
        return this;
    }

    public Look look() {
        return LOOKS[entityData.get(LOOK)];
    }

    public float size() {
        return entityData.get(SIZE);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 velocity = getDeltaMovement();
        if (level().isClientSide) {
            setPos(position().add(velocity));
            return;
        }
        if (cast == null || !cast.boss.isAlive() || --life < 0) {
            discard();
            return;
        }
        if (homing != null && homing.isAlive()) {
            double speed = velocity.length();
            Vec3 to = homing.getEyePosition().subtract(0, .5, 0).subtract(position()).normalize();
            velocity = velocity.normalize().scale(1 - turn).add(to.scale(turn)).normalize().scale(speed);
            hasImpulse = true;
        }
        velocity = velocity.add(0, -gravity, 0);
        Vec3 from = position(), to = from.add(velocity);
        BlockHitResult wall = cast.boss.clip(from, to);
        Vec3 end = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation();
        double half = size() * .5;
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(half + .5), cast.boss::isFoe)) {
            AABB box = victim.getBoundingBox().inflate(half * .7);
            if ((box.clip(from, end).isPresent() || box.contains(end) || box.contains(from)) && struck.add(victim.getId())) {
                if (cast.hurt(victim, damage, kind, this) && onHit != null)
                    onHit.accept(victim);
                if (!pierce) {
                    impact(end);
                    return;
                }
            }
        }
        if (wall.getType() != HitResult.Type.MISS) {
            impact(end);
            return;
        }
        if (trail != null && tickCount % 2 == 0)
            cast.boss.particle(trail, getX(), getY(), getZ(), 1, .1, .01);
        setDeltaMovement(velocity);
        setPos(to);
    }

    private void impact(Vec3 at) {
        if (onImpact != null)
            onImpact.accept(at);
        discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (cast != null && !isRemoved())
            cast.release();
        super.remove(reason);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(LOOK, 0);
        builder.define(SIZE, .8f);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
