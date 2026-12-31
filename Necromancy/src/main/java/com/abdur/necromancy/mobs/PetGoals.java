package com.abdur.necromancy.mobs;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;

/** How a tamed creature behaves: stays when told, follows otherwise, and takes its owner's fights. */
final class PetGoals {
    private PetGoals() {
    }

    static final class Stay extends Goal {
        private final RealmCreature pet;

        Stay(RealmCreature pet) {
            this.pet = pet;
            setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return pet.sitting();
        }

        @Override
        public void start() {
            pet.getNavigation().stop();
            pet.setTarget(null);
        }
    }

    static final class Follow extends Goal {
        private final RealmCreature pet;

        Follow(RealmCreature pet) {
            this.pet = pet;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private Player owner() {
            return pet.owner() == null || pet.sitting() ? null : pet.level().getPlayerByUUID(pet.owner());
        }

        @Override
        public boolean canUse() {
            Player owner = owner();
            return owner != null && pet.getTarget() == null && pet.distanceToSqr(owner) > 49;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = owner();
            return owner != null && pet.getTarget() == null && pet.distanceToSqr(owner) > 12;
        }

        @Override
        public void tick() {
            Player owner = owner();
            if (owner == null)
                return;
            if (pet.distanceToSqr(owner) > 400 && owner.onGround())
                pet.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            else if (pet.tickCount % 10 == 0 || pet.getNavigation().isDone())
                pet.getNavigation().moveTo(owner, 1.2);
        }
    }

    static final class Defend extends TargetGoal {
        private final RealmCreature pet;
        private LivingEntity enemy;

        Defend(RealmCreature pet) {
            super(pet, false);
            this.pet = pet;
        }

        @Override
        public boolean canUse() {
            Player owner = pet.owner() == null || pet.sitting() ? null : pet.level().getPlayerByUUID(pet.owner());
            if (owner == null)
                return false;
            enemy = owner.getLastHurtByMob();
            if (enemy == null)
                enemy = owner.getLastHurtMob();
            // Never another player, the owner's own animals or the people of the village
            return enemy != null && !(enemy instanceof Player) && !(enemy instanceof com.abdur.necromancy.people.RealmVillager)
                    && !(enemy instanceof RealmCreature c && c.owner() != null) && canAttack(enemy, TargetingConditions.DEFAULT);
        }

        @Override
        public void start() {
            pet.setTarget(enemy);
            super.start();
        }
    }
}
