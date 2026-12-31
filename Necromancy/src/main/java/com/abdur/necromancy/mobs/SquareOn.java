package com.abdur.necromancy.mobs;

import java.util.function.BooleanSupplier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

/**
 * Keeps the body under the head while a mob is fighting. The vanilla control lets a standing body lag far behind,
 * which makes a fighter seem to look past its enemy.
 */
public class SquareOn extends BodyRotationControl {
    private final Mob mob;
    private final BooleanSupplier fighting;

    public SquareOn(Mob mob, BooleanSupplier fighting) {
        super(mob);
        this.mob = mob;
        this.fighting = fighting;
    }

    @Override
    public void clientTick() {
        if (fighting.getAsBoolean())
            mob.yBodyRot = Mth.approachDegrees(mob.yBodyRot, mob.yHeadRot, 30);
        else
            super.clientTick();
    }

    /** Turns the whole mob towards a point, at most {@code step} degrees. */
    public static void turn(Mob mob, double x, double z, float step) {
        if (x * x + z * z < .0001)
            return;
        float yaw = Mth.approachDegrees(mob.getYRot(), (float) (Mth.atan2(z, x) * Mth.RAD_TO_DEG) - 90, step);
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.yHeadRot = yaw;
    }
}
