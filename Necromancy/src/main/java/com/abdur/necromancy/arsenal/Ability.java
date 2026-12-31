package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModAttachments;
import com.abdur.necromancy.registry.ModEffects;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/** The soul abilities. Each set has six: five shared ones and its own signature. A hit rolls one at random. Everything here runs on the server. */
public enum Ability {
    /** Holds the target for a random 0.5 to 2 seconds. */
    GRAVE_GRIP {
        @Override
        public boolean usable(ServerPlayer user, LivingEntity target) {
            return canGrip(target);
        }

        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            grip(target, user, theme);
        }
    },
    /** Steals 1 to 3 hearts. */
    SOUL_DRAIN {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            float before = target.getHealth();
            hurt(user, target, 2 + user.getRandom().nextInt(5));
            user.heal(Math.max(0, before - target.getHealth()));
            Vec3 from = target.position().add(0, target.getBbHeight() * .6, 0), to = user.position().add(0, user.getBbHeight() * .6, 0);
            for (int i = 0; i <= 10; i++) {
                Vec3 p = from.lerp(to, i / 10.0);
                user.serverLevel().sendParticles(i % 2 == 0 ? theme.smoke() : theme.spark(), p.x, p.y, p.z, 1, .06, .06, .06, .01);
            }
            ModSounds.play(target, ModSounds.SOUL_DRAIN, .8f);
        }
    },
    /** Bone spikes around the target. */
    BONE_BURST {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            ServerLevel level = user.serverLevel();
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3, 1, 3), e -> e == target || foe(user, e))) {
                hurt(user, foe, 4 + user.getRandom().nextInt(3));
                foe.push(0, .35 * (1 - Math.min(1, foe.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE))), 0);
                foe.hurtMarked = true;
            }
            BlockParticleOption bone = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6, r = i % 2 == 0 ? 2.6 : 1.5, x = target.getX() + Math.cos(a) * r, z = target.getZ() + Math.sin(a) * r;
                level.sendParticles(bone, x, target.getY() + .5, z, 5, .1, .45, .1, .1);
                level.sendParticles(theme.spark(), x, target.getY() + .7, z, 1, .1, .4, .1, .05);
            }
            ModSounds.play(target, ModSounds.BONE_BURST, .9f);
        }
    },
    /** Wither II and halved healing for 5 seconds. */
    ROT_CURSE {
        @Override
        public boolean usable(ServerPlayer user, LivingEntity target) {
            return target.canBeAffected(new MobEffectInstance(MobEffects.WITHER, 100, 1));
        }

        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            target.setData(ModAttachments.THEME, theme);
            target.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1), user);
            target.addEffect(new MobEffectInstance(ModEffects.ROT_CURSE, 100), user);
            ModSounds.play(target, ModSounds.ROT_CURSE, .8f);
        }
    },
    /** Mobs flee for 4 seconds. Players get darkness and slowness for 3. */
    TERROR {
        @Override
        public boolean usable(ServerPlayer user, LivingEntity target) {
            return !target.getType().is(Tags.EntityTypes.BOSSES);
        }

        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            target.setData(ModAttachments.THEME, theme);
            if (target instanceof PathfinderMob mob) {
                mob.setLastHurtByMob(user);
                mob.addEffect(new MobEffectInstance(ModEffects.TERROR, 80), user);
            } else {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60), user);
                if (target instanceof Player)
                    target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60), user);
            }
            user.serverLevel().sendParticles(theme.ghost(), target.getX(), target.getEyeY() + .5, target.getZ(), 1, 0, 0, 0, 0);
            ModSounds.play(target, ModSounds.TERROR, .7f);
        }
    },
    // ---- signature abilities, one per set ----
    /** A skeleton servant, two per player at most. */
    GRAVE_CALL {
        @Override
        public boolean usable(ServerPlayer user, LivingEntity target) {
            return user.serverLevel().getEntitiesOfClass(GraveServant.class, user.getBoundingBox().inflate(32), s -> s.isOwnedBy(user)).size() < 2;
        }

        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            GraveServant servant = ModEntities.GRAVE_SERVANT.get().create(user.serverLevel());
            if (servant == null)
                return;
            servant.rise(user, target);
            ModSounds.play(servant, ModSounds.GRAVE_CALL, .9f);
        }
    },
    /** Inferno: fire on the target and every enemy next to it. */
    HELLFIRE {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            for (LivingEntity foe : around(user, target, 3)) {
                hurt(user, foe, 3);
                foe.igniteForSeconds(5);
            }
            user.serverLevel().sendParticles(ParticleTypes.FLAME, target.getX(), target.getY(.4), target.getZ(), 40, .9, .5, .9, .06);
            burst(user, target, theme, ModSounds.HELLFIRE);
        }
    },
    /** Shadow: drags enemies to the target and weakens them. */
    VOID_PULL {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            for (LivingEntity foe : around(user, target, 6)) {
                hurt(user, foe, 2);
                foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100), user);
                if (foe != target && !foe.getType().is(Tags.EntityTypes.BOSSES)) {
                    Vec3 way = target.position().subtract(foe.position());
                    foe.setDeltaMovement(way.scale(.22).add(0, .25, 0));
                    foe.hurtMarked = true;
                }
            }
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                user.serverLevel().sendParticles(theme.smoke(), target.getX() + Math.cos(a) * 2.4, target.getY(.4), target.getZ() + Math.sin(a) * 2.4, 0, -Math.cos(a), .05, -Math.sin(a), .16);
            }
            burst(user, target, theme, ModSounds.VOID_PULL);
        }
    },
    /** Crimson: the attacker becomes stronger and faster. */
    BLOOD_RAGE {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            user.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120));
            user.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120));
            hurt(user, target, 3);
            user.serverLevel().sendParticles(theme.smoke(), user.getX(), user.getY(.5), user.getZ(), 14, .4, .6, .4, .02);
            burst(user, target, theme, ModSounds.BLOOD_RAGE);
        }
    },
    /** Frost: ice slows the target and keeps hurting for a moment. */
    DEEP_FREEZE {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            hurt(user, target, 3);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 3), user);
            if (target.canFreeze())
                target.setTicksFrozen(target.getTicksRequiredToFreeze() + 120);
            user.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()), target.getX(), target.getY(.5), target.getZ(), 30, .4, .6, .4, .05);
            user.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE, target.getX(), target.getY(.6), target.getZ(), 16, .5, .6, .5, .03);
            burst(user, target, theme, ModSounds.DEEP_FREEZE);
        }
    },
    /** Venom: poison in a small area. The undead can't be poisoned, so they take the damage at once. */
    VENOM_CLOUD {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            for (LivingEntity foe : around(user, target, 3)) {
                MobEffectInstance poison = new MobEffectInstance(MobEffects.POISON, 100, 1);
                if (foe.canBeAffected(poison))
                    foe.addEffect(poison, user);
                else
                    hurt(user, foe, 5);
            }
            user.serverLevel().sendParticles(theme.smoke(), target.getX(), target.getY(.3), target.getZ(), 30, 1.2, .4, 1.2, .01);
            burst(user, target, theme, ModSounds.VENOM_CLOUD);
        }
    },
    /** Royal: a golden lightning strike. It doesn't start fires. */
    ROYAL_SMITE {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(user.serverLevel());
            if (bolt != null) {
                bolt.moveTo(target.position());
                bolt.setVisualOnly(true);
                bolt.setSilent(true);
                user.serverLevel().addFreshEntity(bolt);
            }
            hurt(user, target, 6 + user.getRandom().nextInt(4));
            burst(user, target, theme, ModSounds.ROYAL_SMITE);
        }
    },
    /** Seraph: heals the attacker, washes bad effects away and adds a short shield. */
    BLESSING {
        @Override
        public void trigger(ServerPlayer user, LivingEntity target, Theme theme) {
            for (MobEffectInstance effect : List.copyOf(user.getActiveEffects()))
                if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                    user.removeEffect(effect.getEffect());
            user.heal(6);
            user.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 160));
            user.serverLevel().sendParticles(theme.spark(), user.getX(), user.getY(.6), user.getZ(), 24, .5, .7, .5, .04);
            burst(user, target, theme, ModSounds.BLESSING);
        }
    };

    /** How many of the abilities above belong to every set. */
    private static final int SHARED = 5;

    public abstract void trigger(ServerPlayer user, LivingEntity target, Theme theme);

    public void trigger(ServerPlayer user, LivingEntity target) {
        trigger(user, target, Theme.NECRO);
    }

    /** The five shared abilities plus the signature ability of the set. */
    public static List<Ability> pool(Theme theme) {
        return Stream.of(values()).filter(ability -> ability.ordinal() < SHARED || ability == theme.signature()).toList();
    }

    /** False when the ability would do nothing to this target. The roll then picks another one. */
    public boolean usable(ServerPlayer user, LivingEntity target) {
        return true;
    }

    public Component title() {
        return Component.translatable("ability.necromancy." + name().toLowerCase(Locale.ROOT));
    }

    /** Picks a usable ability. The weapon's favourite is three times as likely as each of the others. */
    public static Ability roll(ServerPlayer user, LivingEntity target, @Nullable Ability favourite) {
        return roll(user, target, favourite, Theme.NECRO);
    }

    public static Ability roll(ServerPlayer user, LivingEntity target, @Nullable Ability favourite, Theme theme) {
        List<Ability> pool = new ArrayList<>();
        for (Ability ability : pool(theme))
            if (ability.usable(user, target))
                for (int i = ability == favourite ? 3 : 1; i > 0; i--)
                    pool.add(ability);
        RandomSource random = user.getRandom();
        return pool.get(random.nextInt(pool.size())); // SOUL_DRAIN is always usable, so the pool is never empty
    }

    public static boolean canGrip(LivingEntity target) {
        return !target.getType().is(Tags.EntityTypes.BOSSES) && target.level().getGameTime() >= target.getData(ModAttachments.GRIP_IMMUNE_UNTIL);
    }

    /** Holds the target for 10 to 40 ticks, then makes it immune for 6 seconds so nobody can be locked in place. */
    public static void grip(LivingEntity target, LivingEntity source, Theme theme) {
        target.setData(ModAttachments.THEME, theme);
        int ticks = 10 + target.getRandom().nextInt(31);
        if (!target.addEffect(new MobEffectInstance(ModEffects.GRAVE_GRIP, ticks), source))
            return;
        target.setData(ModAttachments.GRIP_IMMUNE_UNTIL, target.level().getGameTime() + ticks + 120);
        target.setDeltaMovement(0, Math.min(0, target.getDeltaMovement().y), 0);
        target.hurtMarked = true;
        ModSounds.play(target, ModSounds.GRAVE_GRIP, .9f);
    }

    private static List<LivingEntity> around(ServerPlayer user, LivingEntity target, double range) {
        return user.serverLevel().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(range, 1.5, range), e -> e == target || foe(user, e));
    }

    private static void burst(ServerPlayer user, LivingEntity target, Theme theme, DeferredHolder<SoundEvent, SoundEvent> sound) {
        user.serverLevel().sendParticles(theme.spark(), target.getX(), target.getY(.6), target.getZ(), 14, .4, .5, .4, .06);
        ModSounds.play(target, sound, .8f);
    }

    /** Extra damage right after a normal hit. Without the reset, the short protection after a hit would swallow it. */
    static void hurt(ServerPlayer user, LivingEntity target, float amount) {
        int protection = target.invulnerableTime;
        target.invulnerableTime = 0;
        target.hurt(user.damageSources().indirectMagic(user, user), amount);
        target.invulnerableTime = protection;
    }

    /** Who area effects may hit: hostile mobs, mobs that attack the user, and players when PvP allows it. Never pets or allies. */
    public static boolean foe(ServerPlayer user, LivingEntity other) {
        if (other == user || !other.isAlive() || other instanceof ArmorStand || other.isAlliedTo(user))
            return false;
        if (other instanceof OwnableEntity pet && user.getUUID().equals(pet.getOwnerUUID()))
            return false;
        if (other instanceof Player player)
            return !player.isSpectator() && !player.isCreative() && user.canHarmPlayer(player);
        return other instanceof Enemy || other instanceof Mob mob && mob.getTarget() == user;
    }
}
