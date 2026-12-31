package com.abdur.necromancy.mobs;

import com.abdur.necromancy.people.RealmVillager;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/** A creature of the temple realm: the shared realm creature with its own moves and longer falls. */
public class AncientCreature extends RealmCreature {
    /** How long after the animation starts the move lands. */
    private static final int WINDUP = 12;

    public record Move(String animation, double range, BiConsumer<AncientCreature, LivingEntity> effect) {
        public void land(AncientCreature self, LivingEntity target) {
            effect.accept(self, target);
        }
    }

    private static final Map<String, List<Move>> MOVES = Map.of(
            "moss_sentinel", List.of(
                    new Move("slam", 5, (s, t) -> burst(s, s.position(), 5, 1.2f, .6, slow(60, 1))),
                    new Move("stomp", 8, (s, t) -> burst(s, s.position(), 8, .6f, .3, new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3))),
                    new Move("shield", 12, (s, t) -> aid(s, s, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100, 1))),
                    new Move("pulse", 14, (s, t) -> mend(s, 8, 6))),
            "ancestral_spirit", List.of(
                    new Move("attack", 16, (s, t) -> beam(s, t, 1f, null, ParticleTypes.SOUL_FIRE_FLAME)),
                    new Move("cast", 14, (s, t) -> beam(s, t, .4f, slow(50, 5), ParticleTypes.HAPPY_VILLAGER)),
                    new Move("wail", 7, (s, t) -> burst(s, s.position(), 7, .5f, 0, new MobEffectInstance(MobEffects.DARKNESS, 80))),
                    new Move("phase", 16, (s, t) -> blink(s, t))),
            "thorn_stalker", List.of(
                    new Move("attack", 8, (s, t) -> pull(s, t)),
                    new Move("cast", 14, (s, t) -> burst(s, t.position(), 3, 1.1f, 0, new MobEffectInstance(MobEffects.POISON, 80))),
                    new Move("ambush", 10, (s, t) -> leap(s, t, 1.4f)),
                    new Move("guard", 14, (s, t) -> aid(s, s, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 2)))),
            "crystal_shardling", List.of(
                    new Move("cast", 14, (s, t) -> beam(s, t, 1.2f, s.form() == 2 ? new MobEffectInstance(MobEffects.LEVITATION, 25) : null,
                            ParticleTypes.END_ROD)),
                    new Move("roll", 10, (s, t) -> leap(s, t, 1f)),
                    new Move("burst", 4, (s, t) -> burst(s, s.position(), 4, 1.4f, .5, null))),
            "blossom_stag", List.of(
                    new Move("attack", 3, (s, t) -> strike(s, t, 1.3f, 1)),
                    new Move("leap", 10, (s, t) -> leap(s, t, 1.2f)),
                    new Move("bloom", 24, (s, t) -> bloom(s))));

    private int cooldown = 60, windup;
    @Nullable
    private Move pending;

    public AncientCreature(EntityType<? extends RealmCreature> type, Level level) {
        super(type, level);
    }

    /** Void Shardlings are only met where the Void has got in, so none turns up on its own. */
    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType how,
            @Nullable SpawnGroupData data) {
        SpawnGroupData made = super.finalizeSpawn(level, difficulty, how, data);
        if (form() == 2 && kind().id().equals("crystal_shardling")
                && (how == MobSpawnType.NATURAL || how == MobSpawnType.CHUNK_GENERATION))
            setForm(1);
        return made;
    }

    public static List<Move> moves(String kind) {
        return MOVES.getOrDefault(kind, List.of());
    }

    @Override
    @Nullable
    public Item treat() {
        return kind().id().equals("blossom_stag") ? Items.GLOW_BERRIES : null;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive())
            return;
        LivingEntity target = getTarget();
        if (windup > 0) {
            if (--windup == 0 && target != null && target.isAlive())
                pending.land(this, target);
            return;
        }
        if (--cooldown > 0 || target == null || !target.isAlive() || sitting())
            return;
        double distance = distanceTo(target) - getBbWidth() / 2;
        List<Move> ready = moves(kind().id()).stream().filter(m -> distance <= m.range()).toList();
        if (ready.isEmpty())
            return;
        pending = ready.get(random.nextInt(ready.size()));
        windup = WINDUP;
        cooldown = 70 + random.nextInt(60) - form() * 15;
        triggerAnim("action", pending.animation());
        getNavigation().stop();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Old stone turns part of every blow
        if (kind().id().equals("moss_sentinel"))
            amount *= .8f;
        return super.hurt(source, amount);
    }

    /** Long enough for each falling animation to play out. */
    public int fallTicks() {
        return switch (kind().id()) {
            case "moss_sentinel", "ancestral_spirit" -> 52;
            case "blossom_stag" -> 48;
            case "thorn_stalker" -> 36;
            default -> 28;
        };
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= fallTicks() && !level().isClientSide && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String id = "animation." + BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + "walk"),
                death = RawAnimation.begin().thenPlayAndHold(id + "death");
        controllers.add(new AnimationController<>(this, "move", 5, state ->
                state.setAndContinue(isDeadOrDying() ? death : state.isMoving() && !sitting() ? walk : idle)));
        AnimationController<AncientCreature> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        action.triggerableAnim("attack", RawAnimation.begin().thenPlay(id + "attack"));
        for (Move move : moves(kind().id()))
            if (!move.animation().equals("attack"))
                action.triggerableAnim(move.animation(), RawAnimation.begin().thenPlay(id + move.animation()));
        controllers.add(action);
    }

    // ------------------------------------------------------------------ what the moves do

    private static boolean foe(AncientCreature self, LivingEntity other) {
        if (other == self || !other.isAlive() || other.getUUID().equals(self.owner()))
            return false;
        if (other == self.getTarget())
            return true;
        if (self.owner() != null)
            return other instanceof RealmCreature c && c.owner() == null && c.kind().temper() == CreatureKind.Temper.HOSTILE;
        if (self.kind().temper() != CreatureKind.Temper.HOSTILE)
            return false;
        return other instanceof Player player ? !player.isCreative() && !player.isSpectator() : other instanceof RealmVillager;
    }

    private static MobEffectInstance slow(int ticks, int level) {
        return new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, level);
    }

    private static void hit(AncientCreature self, LivingEntity victim, float factor, @Nullable MobEffectInstance effect) {
        if (!victim.hurt(self.damageSources().mobAttack(self), self.damage() * factor))
            return;
        if (effect != null)
            victim.addEffect(new MobEffectInstance(effect), self);
        // A Void Shardling leaves violet decay behind
        if (self.form() == 2 && self.kind().id().equals("crystal_shardling"))
            victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 60), self);
    }

    private static void strike(AncientCreature self, LivingEntity target, float factor, double push) {
        if (self.distanceTo(target) > 5 + self.getBbWidth() / 2)
            return;
        hit(self, target, factor, null);
        target.knockback(push, self.getX() - target.getX(), self.getZ() - target.getZ());
    }

    private static void burst(AncientCreature self, Vec3 centre, double radius, float factor, double push, @Nullable MobEffectInstance effect) {
        for (LivingEntity victim : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(radius + 12),
                other -> foe(self, other) && other.position().distanceTo(centre) <= radius)) {
            hit(self, victim, factor, effect);
            if (push > 0)
                victim.knockback(push, centre.x - victim.getX(), centre.z - victim.getZ());
        }
        ServerLevel level = (ServerLevel) self.level();
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState()),
                    centre.x + Math.cos(a) * radius, centre.y + .3, centre.z + Math.sin(a) * radius, 3, .2, .3, .2, .05);
        }
        sound(self, SoundEvents.ROOTED_DIRT_BREAK, .6f);
    }

    private static void beam(AncientCreature self, LivingEntity target, float factor, @Nullable MobEffectInstance effect, ParticleOptions look) {
        if (!self.hasLineOfSight(target) || self.distanceTo(target) > 20)
            return;
        Vec3 from = self.position().add(0, self.getBbHeight() * .7, 0), to = target.position().add(0, target.getBbHeight() * .5, 0);
        for (int i = 0; i <= 24; i++)
            sparks(self, from.lerp(to, i / 24.0), look, 1, .02);
        hit(self, target, factor, effect);
        sound(self, SoundEvents.AMETHYST_CLUSTER_BREAK, .8f);
    }

    private static void pull(AncientCreature self, LivingEntity target) {
        if (!self.hasLineOfSight(target) || self.distanceTo(target) > 10)
            return;
        hit(self, target, .9f, null);
        Vec3 way = self.position().subtract(target.position()).normalize();
        target.setDeltaMovement(way.x * .8, .25, way.z * .8);
        target.hurtMarked = true;
        for (int i = 0; i <= 16; i++)
            sparks(self, self.getEyePosition().lerp(target.position().add(0, 1, 0), i / 16.0), ParticleTypes.COMPOSTER, 2, .05);
        sound(self, SoundEvents.PLAYER_ATTACK_SWEEP, .7f);
    }

    private static void leap(AncientCreature self, LivingEntity target, float factor) {
        Vec3 way = target.position().subtract(self.position()).multiply(1, 0, 1).normalize();
        self.setDeltaMovement(way.x * 1.1, .4, way.z * 1.1);
        self.hurtMarked = true;
        if (self.distanceTo(target) < 6)
            hit(self, target, factor, slow(30, 0));
        sparks(self, self.position().add(0, .5, 0), ParticleTypes.CLOUD, 12, .4);
    }

    private static void blink(AncientCreature self, LivingEntity target) {
        Vec3 away = self.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(3);
        Vec3 spot = target.position().add(away).add(0, .5, 0);
        sparks(self, self.position().add(0, 1, 0), ParticleTypes.SOUL, 20, .5);
        self.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30));
        if (self.level().noCollision(self, self.getBoundingBox().move(spot.subtract(self.position()))))
            self.teleportTo(spot.x, spot.y, spot.z);
        sound(self, SoundEvents.ENDERMAN_TELEPORT, .7f);
    }

    private static void aid(AncientCreature self, LivingEntity whom, MobEffectInstance effect) {
        whom.addEffect(effect, self);
        sparks(self, whom.position().add(0, 1.5, 0), ParticleTypes.HAPPY_VILLAGER, 25, 1);
        sound(self, SoundEvents.AMETHYST_BLOCK_CHIME, .7f);
    }

    /** Mends the wild creatures around it, itself among them. */
    private static void mend(AncientCreature self, double radius, float amount) {
        for (RealmCreature other : self.level().getEntitiesOfClass(RealmCreature.class, self.getBoundingBox().inflate(radius),
                c -> c.isAlive() && c.owner() == null && c.kind().temper() == CreatureKind.Temper.HOSTILE)) {
            other.heal(amount);
            sparks(self, other.position().add(0, 1, 0), ParticleTypes.HEART, 3, .5);
        }
        sound(self, SoundEvents.BEACON_ACTIVATE, 1.4f);
    }

    /** The stag's gift: whoever it follows is mended and cleansed of poison and slowness. */
    private static void bloom(AncientCreature self) {
        LivingEntity guarded = self.owner() == null ? self : self.level().getPlayerByUUID(self.owner());
        if (guarded == null || guarded.distanceTo(self) > 24)
            return;
        guarded.removeEffect(MobEffects.POISON);
        guarded.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
        guarded.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1), self);
        guarded.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200), self);
        sparks(self, guarded.position().add(0, 1, 0), ParticleTypes.CHERRY_LEAVES, 60, 1.2);
        sound(self, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f);
    }

    private static void sparks(AncientCreature self, Vec3 at, ParticleOptions particle, int count, double spread) {
        ((ServerLevel) self.level()).sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, .02);
    }

    private static void sound(AncientCreature self, SoundEvent sound, float pitch) {
        self.playSound(sound, 1, pitch);
    }
}
