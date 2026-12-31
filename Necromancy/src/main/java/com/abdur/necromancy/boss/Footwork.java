package com.abdur.necromancy.boss;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/** The vanilla control with a brisk sideways step: its own strafing is a crawl. */
public class Footwork extends MoveControl {
    public Footwork(Mob mob) {
        super(mob);
    }

    public void circle(float forward, float side, double speed) {
        strafe(forward, side);
        speedModifier = speed;
    }
}
