package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModAttachments;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class Effects {
    private static final int GREEN = 0x39FF14;

    private Effects() {
    }

    /** Bone hands: no walking, no jumping, no knockback. The game syncs these attributes, so a held player doesn't jitter. */
    public static class GraveGrip extends MobEffect {
        public GraveGrip() {
            super(MobEffectCategory.HARMFUL, GREEN);
            addAttributeModifier(Attributes.MOVEMENT_SPEED, ModArsenal.id("grave_grip_speed"), -1, Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.FLYING_SPEED, ModArsenal.id("grave_grip_flying"), -1, Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.JUMP_STRENGTH, ModArsenal.id("grave_grip_jump"), -1, Operation.ADD_MULTIPLIED_TOTAL);
            addAttributeModifier(Attributes.KNOCKBACK_RESISTANCE, ModArsenal.id("grave_grip_knockback"), 1, Operation.ADD_VALUE);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 4 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.level() instanceof ServerLevel level) {
                double w = entity.getBbWidth() * .6;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()), entity.getX(), entity.getY() + .15, entity.getZ(), 12, w, .25, w, 0);
                level.sendParticles(entity.getData(ModAttachments.THEME).spark(), entity.getX(), entity.getY() + .35, entity.getZ(), 7, w, .3, w, .03);
                level.sendParticles(entity.getData(ModAttachments.THEME).smoke(), entity.getX(), entity.getY() + .1, entity.getZ(), 3, w, .05, w, .01);
            }
            return true;
        }
    }

    /** Healing is halved in {@link SoulCombat}. The damage comes from the normal Wither effect next to it. */
    public static class RotCurse extends MobEffect {
        public RotCurse() {
            super(MobEffectCategory.HARMFUL, 0x5A7A1E);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity.level() instanceof ServerLevel level)
                level.sendParticles(entity.getData(ModAttachments.THEME).smoke(), entity.getX(), entity.getY(.6), entity.getZ(), 3, entity.getBbWidth() * .4, entity.getBbHeight() * .25, entity.getBbWidth() * .4, .01);
            return true;
        }
    }

    /** Mobs forget their target and run away from whoever hurt them. */
    public static class Terror extends MobEffect {
        public Terror() {
            super(MobEffectCategory.HARMFUL, GREEN);
        }

        @Override
        public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
            return duration % 10 == 0;
        }

        @Override
        public boolean applyEffectTick(LivingEntity entity, int amplifier) {
            if (entity instanceof PathfinderMob mob && mob.level() instanceof ServerLevel level) {
                mob.setTarget(null);
                LivingEntity feared = mob.getLastHurtByMob();
                if (feared != null) {
                    Vec3 to = DefaultRandomPos.getPosAway(mob, 14, 6, feared.position());
                    if (to != null)
                        mob.getNavigation().moveTo(to.x, to.y, to.z, 1.4);
                }
                level.sendParticles(mob.getData(ModAttachments.THEME).smoke(), mob.getX(), mob.getEyeY() + .3, mob.getZ(), 2, .2, .1, .2, .01);
            }
            return true;
        }
    }

    /** Lucky mining: every level adds 25% block breaking speed, and nothing else. */
    public static class GraveHaste extends MobEffect {
        public GraveHaste() {
            super(MobEffectCategory.BENEFICIAL, GREEN);
            addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, ModArsenal.id("grave_haste"), .25, Operation.ADD_MULTIPLIED_TOTAL);
        }
    }
}
