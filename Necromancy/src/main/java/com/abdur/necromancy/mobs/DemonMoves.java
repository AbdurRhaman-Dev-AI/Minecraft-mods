package com.abdur.necromancy.mobs;

import com.abdur.necromancy.mobs.Abilities.Ability;
import java.util.List;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** The moves and passives of the demon soldier, golem and spirit, and of the masked wanderer's ghost body. */
public final class DemonMoves {
    public static final String SOLDIER = "demon_soldier", GOLEM = "demon_golem", SPIRIT = "demon_spirit", WANDERER = "masked_wanderer";

    private DemonMoves() {
    }

    public static void register() {
        Abilities.add(SOLDIER, List.of(
                new Ability("crimson_slash", "attack", 3, (self, target) -> strike(self, target, 1.3f, .4, burning())),
                new Ability("demon_charge", "jump", 12, (self, target) -> charge(self, target)),
                new Ability("flame_strike", "special", 5, (self, target) -> burst(self, self.position(), 4.5, 1.1f, .6, 4, ParticleTypes.FLAME, null)),
                new Ability("dark_block", "block", 24, (self, target) -> self.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 2)))));
        Abilities.add(GOLEM, List.of(
                new Ability("infernal_smash", "smash", 6, (self, target) -> burst(self, self.position(), 6, 1.2f, .8, 3, ParticleTypes.LAVA, null)),
                new Ability("lava_fist", "attack", 5, (self, target) -> strike(self, target, 1.4f, 1.4, burning())),
                new Ability("earthquake_stomp", "stomp", 10, (self, target) -> burst(self, self.position(), 10, .7f, .3, 0, ParticleTypes.LARGE_SMOKE,
                        new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2))),
                new Ability("magma_burst", "roar", 16, (self, target) -> burst(self, target.position(), 3.5, 1f, .2, 5, ParticleTypes.LAVA, null))));
        Abilities.add(SPIRIT, List.of(
                new Ability("soul_drain", "cast", 12, (self, target) -> drain(self, target)),
                new Ability("phantom_touch", "attack", 3, (self, target) -> strike(self, target, 1f, .2, new MobEffectInstance(MobEffects.WITHER, 60))),
                new Ability("shadow_teleport", "disappear", 16, (self, target) -> teleport(self, target)),
                new Ability("spirit_flame", "summon", 16, (self, target) -> beam(self, target, 1.2f, ParticleTypes.SOUL_FIRE_FLAME, 3, null))));
        Abilities.add(WANDERER, Abilities.of(SPIRIT));
    }

    /** True in the light of a soul lantern, the only place the Wanderer has a body. */
    private static boolean revealedNow(RealmCreature self) {
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(self.blockPosition().offset(-4, -3, -4), self.blockPosition().offset(4, 3, 4)))
            if (self.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.SOUL_LANTERN))
                return true;
        return false;
    }

    static boolean revealed(RealmCreature self) {
        return self.checkRevealed(() -> revealedNow(self));
    }

    /** What the body itself does to a blow before it lands. */
    static float guard(RealmCreature self, DamageSource source, float amount) {
        switch (self.kind().id()) {
            case GOLEM -> {
                // Molten armour: attackers who touch it burn, and it takes less
                if (source.getDirectEntity() instanceof LivingEntity near && near != self)
                    near.igniteForSeconds(3);
                return amount * .8f;
            }
            case SPIRIT -> {
                // Ghost form: half of all arrows pass through
                if (source.is(DamageTypeTags.IS_PROJECTILE) && self.getRandom().nextBoolean())
                    return 0;
                return amount;
            }
            case WANDERER -> {
                if (revealedNow(self))
                    return amount;
                if (source.getEntity() instanceof net.minecraft.world.entity.player.Player player)
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("dialogue.necromancy.masked_wanderer.hidden"), true);
                return 0;
            }
            default -> {
                return amount;
            }
        }
    }

    /** Blood fury: a badly hurt soldier fights faster and harder. */
    static void passive(RealmCreature self) {
        if ((self.tickCount + self.getId()) % 20 == 0 && self.kind().id().equals(WANDERER) && revealed(self))
            particles(self, self.position().add(0, 2, 0), ParticleTypes.SOUL, 6, .6);
        if (self.tickCount % 20 == 0 && self.kind().id().equals(SOLDIER) && self.getHealth() < self.getMaxHealth() * .3f) {
            self.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1));
            self.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 0));
            particles(self, self.position().add(0, 2, 0), ParticleTypes.ANGRY_VILLAGER, 2, .5);
        }
    }

    private static MobEffectInstance burning() {
        return new MobEffectInstance(MobEffects.WEAKNESS, 40);
    }

    private static void hit(RealmCreature self, LivingEntity victim, float factor, int fire, MobEffectInstance effect) {
        if (!victim.hurt(self.damageSources().mobAttack(self), self.damage() * factor))
            return;
        if (fire > 0)
            victim.igniteForSeconds(fire);
        if (effect != null)
            victim.addEffect(new MobEffectInstance(effect), self);
    }

    private static void strike(RealmCreature self, LivingEntity target, float factor, double push, MobEffectInstance effect) {
        if (self.distanceTo(target) > 5 + self.getBbWidth() / 2)
            return;
        hit(self, target, factor, 3, effect);
        target.knockback(push, self.getX() - target.getX(), self.getZ() - target.getZ());
        particles(self, target.position().add(0, target.getBbHeight() / 2, 0), ParticleTypes.FLAME, 20, .4);
        sound(self, SoundEvents.PLAYER_ATTACK_SWEEP, .7f);
    }

    private static void burst(RealmCreature self, Vec3 centre, double radius, float factor, double push, int fire, ParticleOptions particle,
            MobEffectInstance effect) {
        for (LivingEntity victim : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(radius + 16),
                other -> Abilities.foe(self, other) && other.position().distanceTo(centre) <= radius)) {
            hit(self, victim, factor, fire, effect);
            if (push > 0)
                victim.knockback(push, centre.x - victim.getX(), centre.z - victim.getZ());
        }
        for (int i = 0; i < 16; i++) {
            double angle = i / 16.0 * Math.PI * 2;
            particles(self, centre.add(Math.cos(angle) * radius, .3, Math.sin(angle) * radius), particle, 3, .35);
        }
        sound(self, SoundEvents.FIRECHARGE_USE, .7f);
    }

    private static void charge(RealmCreature self, LivingEntity target) {
        Vec3 way = target.position().subtract(self.position()).multiply(1, 0, 1).normalize();
        self.setDeltaMovement(way.x * 1.3, .4, way.z * 1.3);
        self.hurtMarked = true;
        if (self.distanceTo(target) < 6)
            hit(self, target, 1f, 2, null);
        particles(self, self.position().add(0, .5, 0), ParticleTypes.FLAME, 30, .5);
    }

    private static void beam(RealmCreature self, LivingEntity target, float factor, ParticleOptions particle, int fire, MobEffectInstance effect) {
        if (!self.hasLineOfSight(target) || self.distanceTo(target) > 20)
            return;
        Vec3 from = self.position().add(0, self.getBbHeight() * .7, 0), to = target.position().add(0, target.getBbHeight() * .5, 0);
        for (int i = 0; i <= 24; i++)
            particles(self, from.lerp(to, i / 24.0), particle, 1, .02);
        hit(self, target, factor, fire, effect);
        sound(self, SoundEvents.BLAZE_SHOOT, 1.2f);
    }

    private static void drain(RealmCreature self, LivingEntity target) {
        float before = target.getHealth();
        beam(self, target, .8f, ParticleTypes.SOUL, 0, null);
        self.heal((before - target.getHealth()) * 2);
    }

    private static void teleport(RealmCreature self, LivingEntity target) {
        Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5));
        particles(self, self.position().add(0, 1, 0), ParticleTypes.LARGE_SMOKE, 25, .5);
        if (self.level().noCollision(self, self.getBoundingBox().move(behind.subtract(self.position()))))
            self.teleportTo(behind.x, behind.y, behind.z);
        sound(self, SoundEvents.ENDERMAN_TELEPORT, .7f);
    }

    private static void particles(RealmCreature self, Vec3 at, ParticleOptions particle, int count, double spread) {
        ((ServerLevel) self.level()).sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, .02);
    }

    private static void sound(RealmCreature self, SoundEvent sound, float pitch) {
        self.playSound(sound, 1, pitch);
    }
}
