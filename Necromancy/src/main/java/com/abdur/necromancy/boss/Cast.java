package com.abdur.necromancy.boss;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One use of an ability: a timeline of actions, the warning markers and the damage it deals. The script of an ability
 * fills the timeline once; the boss then ticks it. Projectiles and lasting zones keep a reference and report their hits
 * here too.
 */
public final class Cast {
    private record Event(int from, int to, int step, IntConsumer action) {
    }

    private record Mark(Shape shape, int from, int until) {
    }

    public final BossEntity boss;
    public final ServerLevel level;
    public final BossTuning.Move t;
    public final RandomSource random;
    @Nullable
    public final LivingEntity target;
    /** Where the boss stood, where the target stood (both on the ground) and the flat direction between them. */
    public final Vec3 origin, aim, dir;

    private final List<Event> events = new ArrayList<>();
    private final List<Mark> marks = new ArrayList<>();
    private final long start;
    private int age, end, pending;
    private boolean cancelled;
    private int firstWarning = -1, firstHarm = -1, hits;

    Cast(BossEntity boss, BossTuning.Move move, @Nullable LivingEntity target) {
        this.boss = boss;
        this.level = (ServerLevel) boss.level();
        this.t = move;
        this.random = boss.getRandom();
        this.target = target;
        this.start = level.getGameTime();
        this.origin = boss.ground(boss.getX(), boss.getY(), boss.getZ());
        Vec3 there = target == null ? origin.add(Vec3.directionFromRotation(0, boss.getYRot()).scale(8)) : boss.ground(target.getX(), target.getY(), target.getZ());
        this.aim = there;
        Vec3 flat = new Vec3(there.x - origin.x, 0, there.z - origin.z);
        this.dir = flat.lengthSqr() < .01 ? Vec3.directionFromRotation(0, boss.getYRot()) : flat.normalize();
    }

    // ------------------------------------------------------------------ timeline

    void tick() {
        if (cancelled)
            return;
        int now = age++;
        for (int i = events.size() - 1; i >= 0; i--) {
            Event e = events.get(i);
            if (now > e.to)
                events.remove(i);
        }
        for (int i = 0; i < events.size(); i++) {
            Event e = events.get(i);
            if (now >= e.from && now <= e.to && (now - e.from) % e.step == 0)
                e.action.accept(now - e.from);
            if (cancelled)
                return;
        }
        marks.removeIf(mark -> now > mark.until);
        for (Mark mark : marks)
            if (now >= mark.from && now <= mark.until && ((now - mark.from) % 6 == 0 || now == mark.until - 2))
                draw(mark.shape, mark.until - now <= 8);
    }

    boolean done() {
        return cancelled || age > end;
    }

    /** True once nothing of this cast is left in the world: timeline over, no projectiles and no zones. */
    public boolean settled() {
        return done() && pending <= 0;
    }

    public void cancel() {
        cancelled = true;
    }

    public boolean cancelled() {
        return cancelled;
    }

    public int age() {
        return age;
    }

    public void at(int tick, Runnable action) {
        every(tick, tick, 1, i -> action.run());
    }

    /** Runs from {@code from} to {@code to} every {@code step} ticks; the action gets the ticks since {@code from}. */
    public void every(int from, int to, int step, IntConsumer action) {
        events.add(new Event(from, to, step, action));
        hold(to);
    }

    /** Keeps the boss busy at least until this tick. */
    public void hold(int tick) {
        end = Math.max(end, tick);
    }

    void follow() {
        pending++;
    }

    void release() {
        pending--;
    }

    // ------------------------------------------------------------------ warnings

    /** Draws the outline on the ground from one tick to another. Nothing is damaged by this. */
    public void mark(Shape shape, int from, int until) {
        marks.add(new Mark(shape, from, until));
        hold(until);
        warned((int) (level.getGameTime() - start) + Math.max(0, from - age));
    }

    private void warned(int tick) {
        firstWarning = firstWarning < 0 ? tick : Math.min(firstWarning, tick);
    }

    /** One warning outline right now, for things that move (a chasing eye, a tornado). */
    public void draw(Shape shape, boolean imminent) {
        warned((int) (level.getGameTime() - start));
        double perimeter = Math.max(1, shape.reach() * 7);
        double step = Math.max(imminent ? 1.5 : 1.8, perimeter / 32);
        double y = shape.center().y;
        ParticleOptions particle = imminent ? boss.imminentMarker() : boss.marker();
        double[] lastY = {boss.groundY(shape.center().x, y, shape.center().z)};
        int[] counter = {0};
        shape.outline(step, (x, z) -> {
            if ((counter[0]++ & 1) == 0)
                lastY[0] = boss.groundY(x, y, z);
            boss.particle(particle, x, lastY[0] + .15, z, 1, 0, 0);
        });
    }

    /** Warns until {@code tick}, then hits everyone inside. */
    public void strike(int tick, Shape shape, float damage, DamageKind kind) {
        strike(tick, shape, damage, kind, null);
    }

    public void strike(int tick, Shape shape, float damage, DamageKind kind, @Nullable Consumer<LivingEntity> then) {
        mark(shape, Math.max(0, tick - (tick <= t.windup() ? tick : Math.min(t.windup(), 30))), tick);
        at(tick, () -> {
            burst(shape);
            harm(shape, damage, kind, then);
        });
    }

    /** Impact particles spread over the shape. */
    public void burst(Shape shape) {
        burst(shape, boss.impactParticle());
    }

    public void burst(Shape shape, ParticleOptions particle) {
        Vec3 c = shape.center();
        double reach = shape.reach();
        int wanted = (int) Math.min(18, 6 + reach * 1.2), made = 0;
        double baseY = boss.groundY(c.x, c.y, c.z);
        for (int i = 0; i < wanted * 4 && made < wanted; i++) {
            double x = c.x + (random.nextDouble() * 2 - 1) * reach, z = c.z + (random.nextDouble() * 2 - 1) * reach;
            if (!shape.contains(x, z, 0))
                continue;
            made++;
            boss.particle(particle, x, baseY + .2, z, 2, .35, .05);
        }
    }

    public void sound(SoundEvent sound, float volume, float pitch) {
        boss.sound(sound, volume, pitch);
    }

    // ------------------------------------------------------------------ damage

    /** Hits every foe inside the shape and returns those actually hurt. */
    public List<LivingEntity> harm(Shape shape, float damage, DamageKind kind, @Nullable Consumer<LivingEntity> then) {
        List<LivingEntity> hurt = new ArrayList<>();
        for (LivingEntity victim : boss.foesIn(shape)) {
            if (hurt(victim, damage, kind, null)) {
                hurt.add(victim);
                if (then != null)
                    then.accept(victim);
            }
        }
        return hurt;
    }

    /** As {@link #harm}, but jumping over it avoids it. */
    public void harmGrounded(Shape shape, float damage, DamageKind kind, @Nullable Consumer<LivingEntity> then) {
        for (LivingEntity victim : boss.foesIn(shape))
            if (!boss.airborne(victim) && hurt(victim, damage, kind, null) && then != null)
                then.accept(victim);
    }

    public boolean hurt(LivingEntity victim, float damage, DamageKind kind, @Nullable Entity direct) {
        if (!boss.isAlive() || damage <= 0)
            return false;
        float dealt = damage * boss.damageScale() * boss.damageAgainst(victim);
        if (!victim.hurt(kind.source(boss, direct), dealt))
            return false;
        hits++;
        if (firstHarm < 0)
            firstHarm = (int) (level.getGameTime() - start);
        return true;
    }

    /** Line of sight from a point to the victim: walls are cover. */
    public boolean sees(Vec3 from, LivingEntity victim) {
        return boss.clip(from, victim.getEyePosition()).getType() == HitResult.Type.MISS
                || boss.clip(from, victim.position().add(0, .3, 0)).getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ projectiles and zones

    public BossProjectile shoot(BossProjectile.Look look, Vec3 from, Vec3 velocity, float damage, DamageKind kind) {
        BossProjectile p = new BossProjectile(this, look, from, velocity, damage, kind);
        level.addFreshEntity(p);
        boss.track(p);
        return p;
    }

    /** A patch that stays after the cast and hurts whoever stands in it every {@code interval} ticks. */
    public Zone zone(Shape shape, int duration, int interval, float damage, DamageKind kind, ParticleOptions particle, @Nullable Consumer<LivingEntity> then) {
        Zone zone = new Zone(this, shape, duration, interval, damage, kind, particle, then);
        boss.addZone(zone);
        return zone;
    }

    // ------------------------------------------------------------------ geometry helpers

    public Vec3 ahead(double distance) {
        return origin.add(dir.x * distance, 0, dir.z * distance);
    }

    /** The cast direction turned by some degrees. */
    public Vec3 turned(double degrees) {
        return turn(dir, degrees);
    }

    public static Vec3 turn(Vec3 v, double degrees) {
        double a = Math.toRadians(degrees), cos = Math.cos(a), sin = Math.sin(a);
        return new Vec3(v.x * cos - v.z * sin, 0, v.x * sin + v.z * cos);
    }

    /** A random point on the ground within {@code radius} of {@code around}. */
    public Vec3 scatter(Vec3 around, double radius) {
        double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * radius;
        return boss.ground(around.x + Math.cos(a) * r, around.y, around.z + Math.sin(a) * r);
    }

    public Vec3 ground(Vec3 p) {
        return boss.ground(p.x, p.y, p.z);
    }

    public void smoke(Vec3 p, int count, double spread) {
        boss.particle(ParticleTypes.LARGE_SMOKE, p.x, p.y, p.z, count, spread, .02);
    }

    // ------------------------------------------------------------------ what happened, for tests

    /** Tick of the first warning, or -1. */
    public int firstWarning() {
        return firstWarning;
    }

    /** Tick of the first damage, or -1. */
    public int firstHarm() {
        return firstHarm;
    }

    public int hits() {
        return hits;
    }
}
