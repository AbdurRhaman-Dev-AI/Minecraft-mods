package com.abdur.necromancy.boss;

import com.abdur.necromancy.registry.ModBosses;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * What a boss summons, for now the Frost Queen's ice mirrors. They belong to one
 * boss, vanish when it is gone or after a while, drop nothing and are never written to the world save.
 */
public class BossMinion extends Monster {
    @Nullable
    private UUID owner;
    @Nullable
    private Cast source;
    private int life = BossTuning.MINION_LIFETIME;
    @Nullable
    private Vec3 strikeAt;
    private int strikeIn;

    public BossMinion(EntityType<? extends BossMinion> type, Level level) {
        super(type, level);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes(float health, float damage, double speed) {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.KNOCKBACK_RESISTANCE, speed == 0 ? 1 : .3)
                .add(Attributes.STEP_HEIGHT, 1)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    /** Mirrors stay where they appear. */
    public boolean rooted() {
        return getType() == ModBosses.ICE_MIRROR.get();
    }

    void serve(BossEntity boss, Cast cast) {
        owner = boss.getUUID();
        source = cast;
        setTarget(boss.getTarget());
    }

    public void setLife(int ticks) {
        life = ticks;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new FloatGoal(this));
        if (!rooted())
            goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, true));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 24));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Entity found = owner == null ? null : ((ServerLevel) level()).getEntity(owner);
        if (!(found instanceof BossEntity boss) || !boss.isAlive() || --life < 0) {
            particle(12);
            discard();
            return;
        }
        LivingEntity target = getTarget();
        if ((target == null || !target.isAlive() || !boss.isFoe(target)) && tickCount % 10 == 0) {
            List<LivingEntity> foes = boss.foes(boss.arena() + 8);
            setTarget(foes.stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null));
        }
        if (getType() == ModBosses.ICE_MIRROR.get())
            mirror(boss);
    }

    /** Shows its aim for a second, then fires a shard of ice. */
    private void mirror(BossEntity boss) {
        LivingEntity target = getTarget();
        if (source == null || target == null)
            return;
        if (strikeIn > 0) {
            Vec3 from = getEyePosition();
            if (--strikeIn % 4 == 0 && strikeAt != null)
                line(from, strikeAt);
            if (strikeIn == 0 && strikeAt != null) {
                source.shoot(BossProjectile.Look.ICE_SHARD, from, strikeAt.subtract(from).normalize().scale(1.3), BossTuning.ICE_MIRROR_DAMAGE, DamageKind.FROST).life(40);
                playSound(SoundEvents.GLASS_HIT, 1.5f, 1.5f);
            }
        } else if (tickCount % 50 == 20 && hasLineOfSight(target)) {
            strikeAt = target.position().add(0, target.getBbHeight() * .5, 0);
            strikeIn = 20;
        }
    }

    private void line(Vec3 from, Vec3 to) {
        if (source != null) {
            Vec3 way = to.subtract(from);
            int n = (int) Math.min(30, way.length() * 1.5);
            for (int i = 1; i <= n; i++) {
                Vec3 p = from.add(way.scale((double) i / n));
                source.boss.particle(source.boss.marker(), p.x, p.y, p.z, 1, 0, 0);
            }
        }
    }

    private void particle(int count) {
        if (level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.POOF, getX(), getY(.5), getZ(), count, .4, .5, .4, .03);
    }

    @Override
    public boolean hurt(DamageSource damage, float amount) {
        if (damage.getEntity() instanceof BossEntity || damage.getEntity() instanceof BossMinion)
            return false;
        // An ice mirror sends arrows back where they came from
        if (getType() == ModBosses.ICE_MIRROR.get() && damage.getDirectEntity() instanceof Projectile && damage.getEntity() instanceof LivingEntity shooter) {
            if (!level().isClientSide && source != null && source.boss.isAlive()) {
                Vec3 from = getEyePosition();
                source.shoot(BossProjectile.Look.ICE_SHARD, from, shooter.getEyePosition().subtract(from).normalize().scale(1.2), BossTuning.ICE_MIRROR_DAMAGE, DamageKind.FROST).life(40);
                playSound(SoundEvents.SHIELD_BLOCK, 1, 1.8f);
            }
            return false;
        }
        return super.hurt(damage, amount);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    @Override
    public boolean isPushable() {
        return !rooted() && super.isPushable();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean canChangeDimensions(Level from, Level to) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource damage) {
        return damage.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || super.isInvulnerableTo(damage);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damage) {
        return rooted() ? SoundEvents.GLASS_HIT : SoundEvents.STONE_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return rooted() ? SoundEvents.GLASS_BREAK : SoundEvents.STONE_BREAK;
    }
}
