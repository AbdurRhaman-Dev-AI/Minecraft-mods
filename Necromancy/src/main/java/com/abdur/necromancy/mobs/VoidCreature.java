package com.abdur.necromancy.mobs;

import com.abdur.necromancy.boss.BossEntity;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.realm.VoidSites;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * A creature of the void realm. The two lesser Leviathans are mini-bosses: a boss bar, four powers that warn before
 * they land, an aura, and, when woken at their arena's altar, a step of the story.
 */
public class VoidCreature extends RealmCreature {
    /** How long after the animation starts a move lands; the serpents warn longer. */
    private static final int WINDUP = 12, SERPENT_WINDUP = 24;
    /** Ticks an arena serpent waits with nobody about before it sinks away again. */
    private static final int LONELY = 600;
    private static final double LONELY_RANGE = 64;
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1, .82f, .2f), 1.6f),
            CRIMSON = new DustParticleOptions(new Vector3f(.8f, .05f, .12f), 1.6f);

    public record Move(String id, String animation, double range, BiConsumer<VoidCreature, LivingEntity> effect) {
        public void land(VoidCreature self, LivingEntity target) {
            effect.accept(self, target);
        }
    }

    private static final Map<String, List<Move>> MOVES = Map.of(
            "rift_stalker", List.of(
                    new Move("pounce", "attack", 10, (s, t) -> dash(s, t, 1.2f, null, ParticleTypes.PORTAL)),
                    new Move("rift_step", "cast", 16, (s, t) -> blink(s, t)),
                    new Move("howl", "cast", 7, (s, t) -> burst(s, s.position(), 7, .5f, 0, effect(MobEffects.DARKNESS, 80, 0), ParticleTypes.SOUL))),
            "void_jelly", List.of(
                    new Move("sting", "attack", 4, (s, t) -> strike(s, t, 1, effect(MobEffects.POISON, 60, 0))),
                    new Move("lift", "cast", 16, (s, t) -> beam(s, t, .5f, effect(MobEffects.LEVITATION, 40, 0), ParticleTypes.END_ROD)),
                    new Move("pulse", "cast", 6, (s, t) -> burst(s, s.position(), 6, .8f, .8, null, ParticleTypes.REVERSE_PORTAL))),
            "shard_sentinel", List.of(
                    new Move("smash", "attack", 6, (s, t) -> burst(s, s.position(), 6, 1.1f, .7, effect(MobEffects.MOVEMENT_SLOWDOWN, 60, 1),
                            ParticleTypes.CRIT)),
                    new Move("shard_lance", "cast", 18, (s, t) -> beam(s, t, .9f, null, ParticleTypes.END_ROD)),
                    new Move("harden", "cast", 14, (s, t) -> ward(s, effect(MobEffects.DAMAGE_RESISTANCE, 100, 1), ParticleTypes.ENCHANT))),
            "star_moth", List.of(
                    new Move("dust", "cast", 6, (s, t) -> burst(s, s.position(), 6, .5f, .6, effect(MobEffects.GLOWING, 100, 0),
                            ParticleTypes.END_ROD))),
            "golden_leviathan", List.of(
                    new Move("golden_bite", "attack", 5, (s, t) -> strike(s, t, 1.3f, null)),
                    new Move("radiant_dash", "attack", 18, (s, t) -> dash(s, t, 1.1f, effect(MobEffects.GLOWING, 100, 0), GOLD)),
                    new Move("divine_shield", "spin", 24, (s, t) -> ward(s, effect(MobEffects.DAMAGE_RESISTANCE, 80, 2), GOLD)),
                    new Move("solar_burst", "spin", 9, (s, t) -> burst(s, s.position(), 10, 1.2f, .7, effect(MobEffects.BLINDNESS, 30, 0), GOLD))),
            "red_leviathan", List.of(
                    new Move("blood_bite", "attack", 5, (s, t) -> {
                        strike(s, t, 1.1f, effect(MobEffects.WITHER, 60, 0));
                        if (s.distanceTo(t) <= 5 + s.getBbWidth() / 2)
                            t.igniteForSeconds(3);
                    }),
                    new Move("crimson_dash", "attack", 18, (s, t) -> dash(s, t, 1.1f, null, CRIMSON)),
                    new Move("hellfire_tail", "spin", 8, (s, t) -> {
                        burning(s, 9, 3);
                        burst(s, s.position(), 9, 1, .9, null, ParticleTypes.FLAME);
                        sparks(s, s.position().add(0, 1, 0), ParticleTypes.EXPLOSION, 8, 3);
                    }),
                    new Move("bloodstorm_burst", "spin", 10, (s, t) -> {
                        burst(s, s.position(), 11, 1.1f, .4, effect(MobEffects.WITHER, 60, 0), CRIMSON);
                        s.heal(6);
                    })));

    @Nullable
    private ServerBossEvent bar;
    private int cooldown = 60, windup, lonely;
    @Nullable
    private Move pending;
    /** Woken at an arena's altar, so that its fall counts for the story. */
    private boolean ofTheArena;

    public VoidCreature(EntityType<? extends RealmCreature> type, Level level) {
        super(type, level);
        if (serpent()) {
            bar = new ServerBossEvent(Component.translatable("entity.necromancy." + kind().id()),
                    red() ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_6);
            xpReward = 0;
            // A serpent turns on any boss, or the other serpent, before it bothers with a player
            targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false,
                    other -> other instanceof BossEntity
                            || other instanceof VoidCreature rival && rival.serpent() && rival.getType() != getType()));
        }
    }

    public static List<Move> moves(String kind) {
        return MOVES.getOrDefault(kind, List.of());
    }

    /** One of the two mini-boss serpents. */
    public boolean serpent() {
        return kind().id().endsWith("_leviathan");
    }

    private boolean red() {
        return kind().id().equals("red_leviathan");
    }

    /** Marks this one as the serpent of its arena. */
    public void claimForArena() {
        ofTheArena = true;
        setPersistenceRequired();
    }

    @Override
    @Nullable
    public Item treat() {
        return kind().id().equals("star_moth") ? Items.CHORUS_FRUIT : null;
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType how, @Nullable SpawnGroupData data) {
        SpawnGroupData made = super.finalizeSpawn(level, difficulty, how, data);
        // A serpent has one form
        if (serpent()) {
            setForm(0);
            setPersistenceRequired();
        }
        return made;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive())
            return;
        if (bar != null) {
            bar.setProgress(getHealth() / getMaxHealth());
            aura();
            if (ofTheArena && tickCount % 20 == 0) {
                lonely = level().getNearestPlayer(this, LONELY_RANGE) == null ? lonely + 20 : 0;
                if (lonely >= LONELY) {
                    discard();
                    return;
                }
            }
        }
        LivingEntity target = getTarget();
        if (windup > 0) {
            if (bar != null && windup % 6 == 0 && pending != null)
                ring(Math.min(pending.range() + 1, 11), red() ? CRIMSON : GOLD);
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
        windup = bar != null ? SERPENT_WINDUP : WINDUP;
        cooldown = 70 + random.nextInt(60) - form() * 15;
        triggerAnim("action", pending.animation());
        getNavigation().stop();
    }

    /** The golden one shines; the crimson one scorches whoever stands close. */
    private void aura() {
        if (tickCount % 5 == 0)
            ((ServerLevel) level()).sendParticles(red() ? CRIMSON : GOLD, getX(), getY(.5), getZ(), 6, 2.4, 3, 2.4, 0);
        if (red() && tickCount % 20 == 0)
            burning(this, 4, 2);
    }

    private void ring(double radius, ParticleOptions look) {
        for (int i = 0; i < 36; i++) {
            double a = i / 36.0 * Math.PI * 2;
            sparks(this, position().add(Math.cos(a) * radius, .2, Math.sin(a) * radius), look, 1, 0);
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (bar != null)
            bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        if (bar != null)
            bar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !isRemoved() && !dead;
        super.die(source);
        if (!first || !serpent() || !(level() instanceof ServerLevel server))
            return;
        if (bar != null)
            bar.setProgress(0);
        Player winner = server.getNearestPlayer(this, 64);
        ExperienceOrb.award(server, (winner != null ? winner.position() : position()).add(0, .5, 0), red() ? 150 : 250);
        if (ofTheArena && VoidSites.beaten(server, red() ? 1 : 2))
            for (ServerPlayer player : server.players())
                if (player.distanceToSqr(this) < LONELY_RANGE * LONELY_RANGE)
                    player.sendSystemMessage(Component.translatable("dialogue.necromancy.arena." + (red() ? "red" : "golden") + "_won")
                            .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        if (!serpent()) {
            super.dropCustomDeathLoot(level, source, recentlyHit);
            return;
        }
        for (ItemStack stack : kind().drops().get()) {
            ItemEntity drop = spawnAtLocation(stack);
            if (drop != null) {
                drop.setUnlimitedLifetime();
                drop.setGlowingTag(true);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Arena", ofTheArena);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        ofTheArena = tag.getBoolean("Arena");
    }

    /** Long enough for each falling animation to play out. */
    public int fallTicks() {
        return serpent() ? 48 : 36;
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
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath(), id = "animation." + path + ".";
        boolean serpent = path.endsWith("_leviathan");
        RawAnimation idle = RawAnimation.begin().thenLoop(id + "idle"), walk = RawAnimation.begin().thenLoop(id + (serpent ? "move" : "walk")),
                run = serpent ? RawAnimation.begin().thenLoop(id + "run") : walk, death = RawAnimation.begin().thenPlayAndHold(id + "death");
        controllers.add(new AnimationController<>(this, "move", 5, state -> state.setAndContinue(
                isDeadOrDying() ? death : !state.isMoving() || sitting() ? idle : isAggressive() ? run : walk)));
        AnimationController<VoidCreature> action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        action.triggerableAnim("attack", RawAnimation.begin().thenPlay(id + "attack"));
        String other = serpent ? "spin" : "cast";
        action.triggerableAnim(other, RawAnimation.begin().thenPlay(id + other));
        controllers.add(action);
    }

    // ------------------------------------------------------------------ what the moves do

    private static boolean foe(VoidCreature self, LivingEntity other) {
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

    private static List<LivingEntity> near(VoidCreature self, Vec3 centre, double radius) {
        return self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(radius + 12),
                other -> foe(self, other) && other.position().distanceTo(centre) <= radius);
    }

    private static MobEffectInstance effect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks, int level) {
        return new MobEffectInstance(effect, ticks, level);
    }

    private static void hit(VoidCreature self, LivingEntity victim, float factor, @Nullable MobEffectInstance effect) {
        if (victim.hurt(self.damageSources().mobAttack(self), self.damage() * factor) && effect != null)
            victim.addEffect(new MobEffectInstance(effect), self);
    }

    private static void strike(VoidCreature self, LivingEntity target, float factor, @Nullable MobEffectInstance effect) {
        if (self.distanceTo(target) > 5 + self.getBbWidth() / 2)
            return;
        hit(self, target, factor, effect);
        sound(self, SoundEvents.PLAYER_ATTACK_SWEEP, .6f);
    }

    private static void burst(VoidCreature self, Vec3 centre, double radius, float factor, double push, @Nullable MobEffectInstance effect,
            ParticleOptions look) {
        for (LivingEntity victim : near(self, centre, radius)) {
            hit(self, victim, factor, effect);
            if (push > 0)
                victim.knockback(push, centre.x - victim.getX(), centre.z - victim.getZ());
        }
        for (int i = 0; i < 40; i++) {
            double a = i / 40.0 * Math.PI * 2;
            sparks(self, centre.add(Math.cos(a) * radius, .4, Math.sin(a) * radius), look, 2, .2);
        }
        sound(self, SoundEvents.AMETHYST_BLOCK_CHIME, .6f);
    }

    private static void burning(VoidCreature self, double radius, int seconds) {
        for (LivingEntity victim : near(self, self.position(), radius))
            victim.igniteForSeconds(seconds);
    }

    private static void beam(VoidCreature self, LivingEntity target, float factor, @Nullable MobEffectInstance effect, ParticleOptions look) {
        if (!self.hasLineOfSight(target) || self.distanceTo(target) > 22)
            return;
        Vec3 from = self.position().add(0, self.getBbHeight() * .7, 0), to = target.position().add(0, target.getBbHeight() * .5, 0);
        for (int i = 0; i <= 24; i++)
            sparks(self, from.lerp(to, i / 24.0), look, 1, .02);
        hit(self, target, factor, effect);
        sound(self, SoundEvents.AMETHYST_CLUSTER_BREAK, .8f);
    }

    private static void dash(VoidCreature self, LivingEntity target, float factor, @Nullable MobEffectInstance effect, ParticleOptions look) {
        Vec3 from = self.position(), way = target.position().subtract(from).multiply(1, 0, 1).normalize();
        self.setDeltaMovement(way.x * 1.4, .25, way.z * 1.4);
        self.hurtMarked = true;
        for (int i = 0; i <= 12; i++)
            sparks(self, from.lerp(target.position(), i / 12.0).add(0, 1, 0), look, 4, .3);
        if (self.distanceTo(target) < 6 + self.getBbWidth() / 2)
            hit(self, target, factor, effect);
        sound(self, SoundEvents.ENDER_DRAGON_FLAP, 1.2f);
    }

    private static void blink(VoidCreature self, LivingEntity target) {
        Vec3 away = self.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(3);
        Vec3 spot = target.position().add(away).add(0, .5, 0);
        sparks(self, self.position().add(0, 1, 0), ParticleTypes.PORTAL, 30, .5);
        if (self.level().noCollision(self, self.getBoundingBox().move(spot.subtract(self.position()))))
            self.teleportTo(spot.x, spot.y, spot.z);
        sound(self, SoundEvents.ENDERMAN_TELEPORT, .7f);
    }

    private static void ward(VoidCreature self, MobEffectInstance effect, ParticleOptions look) {
        self.addEffect(effect);
        sparks(self, self.position().add(0, 2, 0), look, 60, 1.5);
        sound(self, SoundEvents.BEACON_ACTIVATE, 1.2f);
    }

    private static void sparks(VoidCreature self, Vec3 at, ParticleOptions particle, int count, double spread) {
        ((ServerLevel) self.level()).sendParticles(particle, at.x, at.y, at.z, count, spread, spread, spread, .02);
    }

    private static void sound(VoidCreature self, SoundEvent sound, float pitch) {
        self.playSound(sound, 1, pitch);
    }
}
