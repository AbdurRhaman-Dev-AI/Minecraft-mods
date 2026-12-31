package com.abdur.necromancy.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/** A creature that stays on the wing and sits down now and then. */
public abstract class VoidFlyer extends VoidBug {
    /** Where it sits, or means to. */
    @Nullable
    protected Vec3 perch;

    protected VoidFlyer(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        takeToTheAir();
    }

    protected static AttributeSupplier.Builder flyer(double health, double speed) {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.FLYING_SPEED, speed)
                .add(Attributes.MOVEMENT_SPEED, .2).add(Attributes.FOLLOW_RANGE, 20);
    }

    /** Heads for a perch and settles on it. True while it has one. */
    protected boolean perching(int stay) {
        if (perch == null)
            return false;
        if (mode() == REST) {
            setDeltaMovement(perch.subtract(position()).scale(.3));
            if (modeTicks <= 0 || level().getBlockState(BlockPos.containing(perch.x, perch.y - .15, perch.z)).isAir())
                leavePerch();
        } else if (close(perch, .7)) {
            getNavigation().stop();
            setMode(REST, stay);
        } else if (modeTicks <= 0) {
            leavePerch();
        } else if (close(perch, 2)) {
            getMoveControl().setWantedPosition(perch.x, perch.y, perch.z, .8);
        } else if (getNavigation().isDone()) {
            goTo(perch.add(0, .4, 0), 1);
        }
        return perch != null;
    }

    protected void leavePerch() {
        perch = null;
        setMode(IDLE, 10);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation." + EntityType.getKey(getType()).getPath() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), fly = RawAnimation.begin().thenLoop(id + "fly"),
                rest = RawAnimation.begin().thenLoop(id + "rest"), walk = RawAnimation.begin().thenLoop(id + "walk");
        controllers.add(new AnimationController<>(this, "move", 4, state -> state.setAndContinue(
                mode() == REST ? rest : onGround() ? walk : drifting() ? fly : idle)));
    }
}
