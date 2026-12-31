package com.abdur.necromancy.boss;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Attack shapes that more than one boss uses, each with its own numbers. */
public final class Patterns {
    private Patterns() {
    }

    /** Something falls on a marked circle and hits it {@code land} ticks into the cast. The visible body is only for show. */
    public static void falling(Cast c, Vec3 spot, int land, double radius, float damage, DamageKind kind, BossProjectile.Look look, float size,
            @Nullable Consumer<LivingEntity> then) {
        Shape.Circle circle = new Shape.Circle(spot, radius);
        c.strike(land, circle, damage, kind, then);
        int flight = Math.min(land, 30);
        c.at(land - flight, () -> {
            double height = 18;
            c.shoot(look, spot.add(0, height, 0), new Vec3(0, -height / flight, 0), 0, kind).size(size).life(flight);
        });
    }

    /** A ring that runs outward along the ground. Jumping over it avoids it; each victim is hit once. */
    public static void wave(Cast c, Vec3 center, double from, double to, int start, double blocksPerTick, float damage, DamageKind kind,
            @Nullable Consumer<LivingEntity> then) {
        Set<LivingEntity> done = new HashSet<>();
        int ticks = (int) Math.ceil((to - from) / blocksPerTick);
        c.every(start, start + ticks, 1, i -> {
            double r = from + i * blocksPerTick;
            Shape.Ring ring = new Shape.Ring(center, Math.max(0, r - 1), r);
            if (i % 4 == 0) {
                c.burst(ring);
                c.draw(new Shape.Circle(center, r + 2), true);
            }
            if ((i & 1) == 0)
                for (LivingEntity victim : c.boss.foesIn(ring))
                    if (!c.boss.airborne(victim) && !done.contains(victim) && c.hurt(victim, damage, kind, null)) {
                        done.add(victim);
                        if (then != null)
                            then.accept(victim);
                    }
        });
    }

    /** A beam that sweeps from one side to the other. Blocks stop it, so they are cover. */
    public static void sweepBeam(Cast c, double halfAngle, double length, int start, int duration, int every, float damage, DamageKind kind,
            ParticleOptions particle, double mouthForward, double mouthUp, @Nullable Consumer<LivingEntity> then) {
        c.mark(new Shape.Sector(c.origin, c.dir, length, halfAngle, 0), 0, start);
        c.mark(new Shape.Strip(c.origin, c.turned(-halfAngle), length, 1.1), 0, start);
        c.every(start, start + duration, 1, i -> {
            Vec3 d = c.turned(-halfAngle + 2 * halfAngle * i / duration);
            // The beam reaches as far as the first block at chest height
            Vec3 from = c.origin.add(0, 1.2, 0), end = from.add(d.scale(length));
            Vec3 hit = c.boss.clip(from, end).getLocation();
            double reach = hit.distanceTo(from);
            if (i % 4 == 0) {
                Vec3 mouth = c.origin.add(d.scale(mouthForward)).add(0, mouthUp, 0), tip = c.origin.add(d.scale(reach)).add(0, .6, 0);
                line(c.boss, particle, mouth, tip, 1.5);
                c.draw(new Shape.Strip(c.origin, d, reach, 1.1), true);
            }
            if (i % every == 0)
                c.harm(new Shape.Strip(c.origin, d, reach, 1.1), damage, kind, then);
        });
    }

    public static void line(BossEntity boss, ParticleOptions particle, Vec3 from, Vec3 to, double step) {
        Vec3 way = to.subtract(from);
        int n = (int) Math.min(48, Math.ceil(way.length() / step));
        for (int i = 0; i <= n; i++) {
            Vec3 p = from.add(way.scale((double) i / Math.max(1, n)));
            boss.particle(particle, p.x, p.y, p.z, 1, 0, 0);
        }
    }

    /** Fires one projectile at a point, from a spot on the boss. */
    public static BossProjectile fire(Cast c, BossProjectile.Look look, Vec3 from, Vec3 at, double speed, float damage, DamageKind kind) {
        return c.shoot(look, from, at.subtract(from).normalize().scale(speed), damage, kind);
    }

    /** A point on the boss: so many blocks ahead in the cast direction, to the side and up. */
    public static Vec3 point(Cast c, double forward, double side, double up) {
        Vec3 right = new Vec3(-c.dir.z, 0, c.dir.x);
        return c.boss.position().add(c.dir.scale(forward)).add(right.scale(side)).add(0, up, 0);
    }

    /** Ground spots at random places in the arena, the first ones right under the foes. */
    public static List<Vec3> rain(Cast c, int count, double radius) {
        List<Vec3> spots = new ArrayList<>();
        for (LivingEntity foe : c.boss.foes(radius)) {
            if (spots.size() >= Math.min(4, count))
                break;
            spots.add(c.boss.ground(foe.getX(), foe.getY(), foe.getZ()));
        }
        while (spots.size() < count)
            spots.add(c.scatter(c.origin, radius));
        return spots;
    }

    /** Circles that no foe stands in right now: players have to move to reach them. */
    public static List<Shape.Circle> safeSpots(BossEntity boss, Vec3 center, int count, double distance, double radius, double startAngle) {
        List<Shape.Circle> spots = new ArrayList<>();
        List<LivingEntity> foes = boss.foes(boss.arena());
        for (int i = 0; spots.size() < count && i < count * 6; i++) {
            double a = startAngle + Math.PI * 2 * i / count + (i / count) * .5;
            Vec3 p = boss.ground(center.x + Math.cos(a) * distance, center.y, center.z + Math.sin(a) * distance);
            Shape.Circle spot = new Shape.Circle(p, radius);
            if (foes.stream().noneMatch(f -> spot.contains(f.getX(), f.getZ(), 1)))
                spots.add(spot);
        }
        return spots;
    }

    /** Warns at the places, then brings minions there, up to {@code limit} of the given kinds together. */
    public static void summon(Cast c, List<Vec3> places, int at, int limit, int life, List<EntityType<? extends BossMinion>> kinds) {
        for (Vec3 place : places)
            c.mark(new Shape.Circle(place, 1.2), 0, at);
        c.at(at, () -> {
            for (int i = 0; i < places.size(); i++) {
                int alive = 0;
                for (EntityType<? extends BossMinion> kind : kinds)
                    alive += c.boss.summonCount(kind);
                if (alive >= limit)
                    return;
                BossMinion minion = c.boss.summonMinion(c, kinds.get(i % kinds.size()), places.get(i), limit);
                if (minion != null)
                    minion.setLife(life);
            }
        });
    }

    /** Spots on a circle around a point, the first one in the direction of the cast. */
    public static List<Vec3> around(Cast c, Vec3 center, int count, double radius, double offsetDegrees) {
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Vec3 d = c.turned(offsetDegrees + 360.0 * i / count);
            spots.add(c.boss.ground(center.x + d.x * radius, center.y, center.z + d.z * radius));
        }
        return spots;
    }
}
