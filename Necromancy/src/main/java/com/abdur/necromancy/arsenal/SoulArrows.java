package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Arrows that bend toward the nearest enemy in front of them. Only tracked arrows cost any time. */
public final class SoulArrows {
    public static final float CHANCE = .25f;
    private static final int MAX_AGE = 100;
    private static final double RANGE = 16;
    private static final List<Tracked> ACTIVE = new ArrayList<>();

    private SoulArrows() {
    }

    private static final class Tracked {
        final AbstractArrow arrow;
        @Nullable
        LivingEntity target;

        final Theme theme;

        Tracked(AbstractArrow arrow, Theme theme) {
            this.arrow = arrow;
            this.theme = theme;
        }
    }

    static AbstractArrow maybeTrack(AbstractArrow arrow, Theme theme) {
        if (arrow.getOwner() instanceof ServerPlayer player && player.getRandom().nextFloat() < CHANCE)
            track(arrow, theme);
        return arrow;
    }

    public static void track(AbstractArrow arrow) {
        track(arrow, Theme.NECRO);
    }

    public static void track(AbstractArrow arrow, Theme theme) {
        for (Tracked tracked : ACTIVE)
            if (tracked.arrow == arrow)
                return;
        ACTIVE.add(new Tracked(arrow, theme));
        if (arrow.getOwner() != null)
            ModSounds.play(arrow.getOwner(), ModSounds.SOUL_ARROW, .6f);
    }

    static void clear() {
        ACTIVE.clear();
    }

    static void tick() {
        if (!ACTIVE.isEmpty())
            ACTIVE.removeIf(tracked -> !steer(tracked));
    }

    /** Returns false when the arrow is finished. */
    private static boolean steer(Tracked tracked) {
        AbstractArrow arrow = tracked.arrow;
        Vec3 motion = arrow.getDeltaMovement();
        if (arrow.isRemoved() || arrow.tickCount > MAX_AGE || !(arrow.level() instanceof ServerLevel level) || !(arrow.getOwner() instanceof ServerPlayer user))
            return false;
        if (arrow.tickCount == 0)
            return true;
        double speed = motion.length();
        if (speed < .1)
            return false;
        Vec3 ahead = motion.scale(1 / speed);
        if (tracked.target == null || !tracked.target.isAlive())
            if (arrow.tickCount % 3 == 1)
                tracked.target = find(arrow, user, ahead);
        if (tracked.target != null) {
            Vec3 want = tracked.target.position().add(0, tracked.target.getBbHeight() * .6, 0).subtract(arrow.position()).normalize();
            arrow.setDeltaMovement(ahead.lerp(want, .35).normalize().scale(Math.max(speed, 1.2)));
            arrow.hurtMarked = true;
        }
        level.sendParticles(tracked.theme.spark(), arrow.getX(), arrow.getY(), arrow.getZ(), 2, .05, .05, .05, .01);
        return true;
    }

    @Nullable
    private static LivingEntity find(AbstractArrow arrow, ServerPlayer user, Vec3 ahead) {
        LivingEntity best = null;
        double closest = RANGE * RANGE;
        for (LivingEntity foe : arrow.level().getEntitiesOfClass(LivingEntity.class, arrow.getBoundingBox().inflate(RANGE), e -> Ability.foe(user, e))) {
            Vec3 to = foe.position().add(0, foe.getBbHeight() * .6, 0).subtract(arrow.position());
            double distance = to.lengthSqr();
            if (distance < closest && to.normalize().dot(ahead) > .5 && foe.hasLineOfSight(arrow)) {
                closest = distance;
                best = foe;
            }
        }
        return best;
    }
}
