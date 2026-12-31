package com.abdur.necromancy.mobs;

import com.abdur.necromancy.people.RealmVillager;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** The special moves of the frost creatures. Each has a short windup with its animation, then lands. */
public final class Abilities {
    /** How long after the animation starts the move lands. */
    public static final int WINDUP = 10;

    public record Ability(String name, String animation, double range, BiConsumer<RealmCreature, LivingEntity> effect) {
        public void land(RealmCreature self, LivingEntity target) {
            effect.accept(self, target);
        }
    }

    private static final Map<String, List<Ability>> MOVES = new java.util.HashMap<>(Map.of(
            "frost_golem", List.of(
                    new Ability("ice_smash", "ground_slam", 5, (self, target) -> burst(self, self.position(), 5, 1.2f, .5, slow(60, 1))),
                    new Ability("frost_punch", "sweep_punch", 4, (self, target) -> strike(self, target, 1.4f, 1.2, slow(60, 1))),
                    new Ability("blizzard_burst", "cast", 8, (self, target) -> burst(self, self.position(), 8, .7f, .2, slow(100, 1))),
                    new Ability("ice_prison", "cast", 14, (self, target) -> imprison(self, target))),
            "frost_wisp", List.of(
                    new Ability("frost_bolt", "cast", 16, (self, target) -> beam(self, target, 1f, slow(60, 1))),
                    new Ability("frozen_touch", "attack", 3, (self, target) -> strike(self, target, 1f, .3, slow(80, 2))),
                    new Ability("ice_blink", "dash", 16, (self, target) -> blink(self, target)),
                    new Ability("blizzard_spin", "spin", 4, (self, target) -> burst(self, self.position(), 4, 1f, .6, slow(60, 0)))),
            "frost_pales", List.of(
                    new Ability("frost_lance", "cast", 14, (self, target) -> beam(self, target, 1.3f, slow(40, 1))),
                    new Ability("tail_sweep", "attack", 4, (self, target) -> burst(self, self.position(), 4, 1f, 1.1, null)),
                    new Ability("blizzard_howl", "cast", 9, (self, target) -> burst(self, self.position(), 9, .3f, 0,
                            new MobEffectInstance(MobEffects.WEAKNESS, 100))),
                    new Ability("shard_rain", "cast", 16, (self, target) -> rain(self, target))),
            "snow_spirit", List.of(
                    new Ability("snow_orb", "orb", 16, (self, target) -> beam(self, target, 1.2f, new MobEffectInstance(MobEffects.BLINDNESS, 40))),
                    new Ability("frost_ring", "ring", 6, (self, target) -> burst(self, self.position(), 6, 1f, .8, slow(60, 1)))),
            "ice_deer", List.of(
                    new Ability("frost_dash", "leap", 10, (self, target) -> dash(self, target)),
                    new Ability("frost_kick", "attack", 3, (self, target) -> strike(self, target, 1.3f, 1, slow(40, 0))),
                    new Ability("crystal_shield", "magic", 24, (self, target) -> shield(self, MobEffects.ABSORPTION))),
            "frost_cacel", List.of(
                    new Ability("crystal_beam", "cast", 16, (self, target) -> beam(self, target, 1.5f, slow(60, 1))),
                    new Ability("glacial_dash", "run", 10, (self, target) -> dash(self, target)),
                    new Ability("crystal_storm", "cast", 8, (self, target) -> burst(self, self.position(), 8, 1f, .4, slow(60, 0))),
                    new Ability("guardian_shield", "cast", 24, (self, target) -> shield(self, MobEffects.DAMAGE_RESISTANCE)))));

    private Abilities() {
    }

    /** Lets another act give its creatures their moves. */
    public static void add(String kind, List<Ability> moves) {
        MOVES.put(kind, moves);
    }

    public static List<Ability> of(String kind) {
        return MOVES.getOrDefault(kind, List.of());
    }

    private static MobEffectInstance slow(int ticks, int level) {
        return new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, level);
    }

    /** Who a creature's moves may hurt: wild ones hunt players and villagers, pets and guardians their owner's enemies. */
    static boolean foe(RealmCreature self, LivingEntity other) {
        if (other == self || !other.isAlive() || other.getUUID().equals(self.owner()))
            return false;
        if (other == self.getTarget())
            return true;
        boolean hostileOther = other instanceof RealmCreature c && c.kind().temper() == CreatureKind.Temper.HOSTILE && c.owner() == null;
        if (self.owner() != null || self.kind().temper() == CreatureKind.Temper.GUARDIAN)
            return hostileOther;
        if (self.kind().temper() != CreatureKind.Temper.HOSTILE)
            return false;
        return other instanceof Player player ? !player.isCreative() && !player.isSpectator() : other instanceof RealmVillager;
    }

    private static void hit(RealmCreature self, LivingEntity victim, float factor, MobEffectInstance effect) {
        if (victim.hurt(self.damageSources().mobAttack(self), self.damage() * factor) && effect != null)
            victim.addEffect(new MobEffectInstance(effect), self);
    }

    private static void strike(RealmCreature self, LivingEntity target, float factor, double push, MobEffectInstance effect) {
        if (self.distanceTo(target) > 5 + self.getBbWidth() / 2)
            return;
        hit(self, target, factor, effect);
        target.knockback(push, self.getX() - target.getX(), self.getZ() - target.getZ());
        sparks(self, target.position().add(0, target.getBbHeight() / 2, 0), ParticleTypes.SNOWFLAKE, 24, .4);
        sound(self, SoundEvents.PLAYER_HURT_FREEZE, .8f);
    }

    private static void burst(RealmCreature self, Vec3 centre, double radius, float factor, double push, MobEffectInstance effect) {
        for (LivingEntity victim : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(radius),
                other -> foe(self, other) && other.position().distanceTo(centre) <= radius)) {
            hit(self, victim, factor, effect);
            if (push > 0)
                victim.knockback(push, centre.x - victim.getX(), centre.z - victim.getZ());
        }
        ServerLevel level = (ServerLevel) self.level();
        for (int i = 0; i < 48; i++) {
            double angle = i / 48.0 * Math.PI * 2;
            level.sendParticles(ParticleTypes.SNOWFLAKE, centre.x + Math.cos(angle) * radius, centre.y + .3,
                    centre.z + Math.sin(angle) * radius, 2, .2, .3, .2, .02);
        }
        sound(self, SoundEvents.GLASS_BREAK, .6f);
    }

    private static void beam(RealmCreature self, LivingEntity target, float factor, MobEffectInstance effect) {
        if (!self.hasLineOfSight(target) || self.distanceTo(target) > 20)
            return;
        Vec3 from = self.position().add(0, self.getBbHeight() * .7, 0), to = target.position().add(0, target.getBbHeight() * .5, 0);
        for (int i = 0; i <= 24; i++)
            sparks(self, from.lerp(to, i / 24.0), ParticleTypes.END_ROD, 1, .02);
        hit(self, target, factor, effect);
        sound(self, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2f);
    }

    private static void rain(RealmCreature self, LivingEntity target) {
        Vec3 spot = target.position();
        sparks(self, spot.add(0, 4, 0), ParticleTypes.SNOWFLAKE, 90, 1.5);
        burst(self, spot, 3.5, 1.1f, 0, slow(60, 0));
    }

    private static void imprison(RealmCreature self, LivingEntity target) {
        if (!self.hasLineOfSight(target))
            return;
        hit(self, target, .5f, slow(50, 6));
        target.setTicksFrozen(target.getTicksRequiredToFreeze() + 60);
        sparks(self, target.position().add(0, 1, 0), ParticleTypes.SNOWFLAKE, 80, .6);
        sound(self, SoundEvents.PLAYER_HURT_FREEZE, .5f);
    }

    private static void blink(RealmCreature self, LivingEntity target) {
        Vec3 away = self.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(2.5);
        Vec3 spot = target.position().add(away).add(0, .5, 0);
        sparks(self, self.position().add(0, 1, 0), ParticleTypes.SNOWFLAKE, 30, .5);
        if (self.level().noCollision(self, self.getBoundingBox().move(spot.subtract(self.position()))))
            self.teleportTo(spot.x, spot.y, spot.z);
        sound(self, SoundEvents.ENDERMAN_TELEPORT, 1.5f);
    }

    private static void dash(RealmCreature self, LivingEntity target) {
        Vec3 way = target.position().subtract(self.position()).multiply(1, 0, 1).normalize();
        self.setDeltaMovement(way.x * 1.2, .35, way.z * 1.2);
        self.hurtMarked = true;
        if (self.distanceTo(target) < 5)
            hit(self, target, 1f, slow(40, 0));
        sparks(self, self.position().add(0, .5, 0), ParticleTypes.SNOWFLAKE, 30, .5);
    }

    /** A pet guards its owner; a wild one only itself. */
    private static void shield(RealmCreature self, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        LivingEntity guarded = self.owner() == null ? self : self.level().getPlayerByUUID(self.owner());
        if (guarded == null || guarded.distanceTo(self) > 24)
            return;
        guarded.addEffect(new MobEffectInstance(effect, 120), self);
        sparks(self, guarded.position().add(0, 1, 0), ParticleTypes.END_ROD, 30, .7);
        sound(self, SoundEvents.AMETHYST_BLOCK_CHIME, 1f);
    }

    private static void sparks(RealmCreature self, Vec3 at, ParticleOptions particle, int count, double spread) {
        ((ServerLevel) self.level()).sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, .02);
    }

    private static void sound(RealmCreature self, SoundEvent sound, float pitch) {
        self.playSound(sound, 1, pitch);
    }
}
