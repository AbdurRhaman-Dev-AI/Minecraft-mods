package com.abdur.necromancy.boss;

import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A dangerous patch of ground that outlives the cast that made it. Its border stays drawn while it lasts. */
public final class Zone {
    private final Cast cast;
    private final Shape shape;
    private final int duration, interval;
    private final float damage;
    private final DamageKind kind;
    private final ParticleOptions particle;
    @Nullable
    private final Consumer<LivingEntity> then;
    private int age;
    private boolean closed, silent;
    @Nullable
    private IntConsumer pulse;

    Zone(Cast cast, Shape shape, int duration, int interval, float damage, DamageKind kind, ParticleOptions particle, @Nullable Consumer<LivingEntity> then) {
        this.cast = cast;
        this.shape = shape;
        this.duration = duration;
        this.interval = Math.max(1, interval);
        this.damage = damage;
        this.kind = kind;
        this.particle = particle;
        this.then = then;
        cast.follow();
    }

    /** Extra work every tick; gets the age of the zone. */
    public Zone pulse(IntConsumer action) {
        pulse = action;
        return this;
    }

    /** For zones that move or draw themselves: no outline of the shape. */
    public Zone silent() {
        silent = true;
        return this;
    }

    /** False when it is over. */
    boolean tick() {
        BossEntity boss = cast.boss;
        if (pulse != null)
            pulse.accept(age);
        if (!silent && age % 10 == 0) {
            cast.draw(shape, false);
            Vec3 c = shape.center();
            double reach = shape.reach();
            double baseY = boss.groundY(c.x, c.y, c.z);
            for (int i = 0, n = (int) Math.min(10, 3 + reach * .6); i < n; i++) {
                double x = c.x + (boss.getRandom().nextDouble() * 2 - 1) * reach, z = c.z + (boss.getRandom().nextDouble() * 2 - 1) * reach;
                if (shape.contains(x, z, 0))
                    boss.particle(particle, x, baseY + .3, z, 1, .15, .02);
            }
        }
        // The first damage comes one interval after the zone appears
        if (age > 0 && age % interval == 0) {
            if (damage > 0)
                cast.harm(shape, damage, kind, then);
            else if (then != null)
                boss.foesIn(shape).forEach(then);
        }
        return ++age <= duration;
    }

    boolean closed() {
        return closed;
    }

    void close() {
        if (!closed) {
            closed = true;
            cast.release();
        }
    }
}
