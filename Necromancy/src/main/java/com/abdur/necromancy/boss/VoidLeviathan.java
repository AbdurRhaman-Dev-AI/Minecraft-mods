package com.abdur.necromancy.boss;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModVoid;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Void Leviathan, the last enemy of the story: a serpent the height of a tower, always fought alone. It bites and
 * sweeps what is near, pulls and throws down what is far, and in its last level opens its weak heart. Without the Seal
 * of Anchoring a player is dragged about at its will and their blows lose half their force.
 */
public class VoidLeviathan extends BossEntity {
    public static final BossTuning.Stats STATS = new BossTuning.Stats("void_leviathan", 2500, .4f, .18, 14);
    /** How much of a blow gets through, and how much harder it hits, when the player has no seal. */
    public static final float UNSEALED_TAKEN = .5f, UNSEALED_DEALT = 1.25f;
    /** Ticks of quiet after a new level has risen. */
    public static final int BREATHER = 200;
    /** Violet, storm blue, rose red: the three levels. */
    private static final ParticleOptions[] COLOURS = {
            new DustParticleOptions(new Vector3f(.55f, .2f, .95f), 1.8f),
            new DustParticleOptions(new Vector3f(.2f, .6f, 1), 1.8f),
            new DustParticleOptions(new Vector3f(1, .15f, .4f), 1.8f)};
    private static final BossEvent.BossBarColor[] BARS = {
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarColor.BLUE, BossEvent.BossBarColor.RED};
    private static final ChatFormatting[] VOICES = {ChatFormatting.DARK_PURPLE, ChatFormatting.AQUA, ChatFormatting.RED};
    private static final String[] TIERS = {"basic", "medium", "hard"};

    public static final List<String> ABILITIES = List.of("void_bite", "void_tail", "void_pulse", "void_beam", "void_crush",
            "void_tentacles", "void_rift", "void_cosmic_roar", "void_spikes", "void_tear", "void_black_hole", "void_reversal",
            "void_teleport", "void_distortion", "void_regen", "void_event_horizon", "void_devourer", "void_oblivion");

    static {
        //     id                   tier            phase cd  windup min max damage size duration count
        move("void_bite",          BossTuning.Tier.NORMAL,   1,  7,  26,   0, 16,  12,  12,    0,   1);
        move("void_tail",          BossTuning.Tier.NORMAL,   1,  9,  30,   0, 18,  11,  18,   0,   1);
        move("void_pulse",         BossTuning.Tier.NORMAL,   1,  8,  28,   6, 40,   7,  0,    0,   5);
        move("void_beam",          BossTuning.Tier.NORMAL,   1, 15,  32,   8, 36,   8,  32,  40,   1);
        move("void_spikes",        BossTuning.Tier.NORMAL,   1, 11,  32,   0, 34,   9,  2.5,  0,   9);
        move("void_cosmic_roar",   BossTuning.Tier.NORMAL,   1, 22,  32,   0, 20,   6,  20,   0,   1);
        move("void_crush",         BossTuning.Tier.NORMAL,   2, 13,  32,   0, 34,  10,  5,    0,   1);
        move("void_tentacles",     BossTuning.Tier.NORMAL,   2, 13,  32,   0, 32,   8,  2.5, 40,   5);
        move("void_rift",          BossTuning.Tier.NORMAL,   2, 12,  30,   0, 36,  10,  24,   0,   3);
        move("void_tear",          BossTuning.Tier.NORMAL,   2, 18,  32,   0, 34,   3,  5,  100,   2);
        move("void_black_hole",    BossTuning.Tier.SPECIAL,  2, 45,  32,   0, 36,  12,  7,  100,   1);
        move("void_reversal",      BossTuning.Tier.SPECIAL,  2, 40,  32,   0, 36,   0,  36,  30,   1);
        move("void_teleport",      BossTuning.Tier.SPECIAL,  1, 32,  32,   8, 48,  10,  9,    0,   1);
        move("void_distortion",    BossTuning.Tier.SPECIAL,  3, 45,  32,   0, 36,   4,  36,  80,   1);
        move("void_regen",         BossTuning.Tier.SPECIAL,  2, 50,  40,   0, 40,   0,  0,  100,   1);
        move("void_event_horizon", BossTuning.Tier.ULTIMATE, 2, 90,  65,   0, 40,  18,  4.5,  0,   2);
        move("void_devourer",      BossTuning.Tier.ULTIMATE, 3, 85,  45,   0, 40,  16,  34,   0,   1);
        move("void_oblivion",      BossTuning.Tier.ULTIMATE, 3, 95,  36,   0, 40,  10,  3.5,  0,  14);
    }

    private static void move(String id, BossTuning.Tier tier, int phase, int cooldown, int windup, double min, double max, float damage,
            double size, int duration, int count) {
        BossTuning.define(new BossTuning.Move(id, tier, phase, cooldown, windup, min, max, damage, size, duration, count));
    }

    private int breather;

    public VoidLeviathan(net.minecraft.world.entity.EntityType<? extends VoidLeviathan> type, Level level) {
        super(type, level, STATS, BossEvent.BossBarColor.PURPLE,
                //                     name    left up forward width height multiplier
                new BossPart.Spec("head", 0, 16, 8, 6, 5, 1.4f),
                new BossPart.Spec("heart", 0, 7, 4, 5, 5, 1),
                new BossPart.Spec("tail", 0, 0, -14, 6, 4, .7f));
    }

    /** True in the last level of a summoned fight: the moment the story's golden shield is for. */
    public boolean finalLevel() {
        return phase() == 3 && bound() && !isEcho();
    }

    /** The heart lies open only in the last level. */
    @Override
    protected float partMultiplier(BossPart part) {
        return part.spec.name().equals("heart") && phase() == 3 ? 2 : super.partMultiplier(part);
    }

    /** The last level calls no earlier selves back: there is only ever one serpent to fight. */
    @Override
    @Nullable
    protected BossEntity another() {
        return phase() == 3 ? null : super.another();
    }

    /** A new level rises, then waits a little, so that the fighter can eat, drink and take stock. */
    @Override
    public void appear(int level) {
        super.appear(level);
        if (level < 2 || !bound() || !(level() instanceof ServerLevel server))
            return;
        breather = BREATHER;
        setAutonomous(false);
        for (ServerPlayer player : witnesses())
            player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, BREATHER, 1));
        for (int i = 0; i < level - 1; i++) {
            RealmCreature called = ModVoid.VOID_JELLY.get().create(server);
            if (called == null)
                continue;
            Vec3 place = ground(getX() + (i == 0 ? 14 : -14), getY(), getZ());
            called.moveTo(place.x, place.y, place.z, 0, 0);
            called.finalizeSpawn(server, server.getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            if (server.addFreshEntity(called))
                track(called);
        }
    }

    // ------------------------------------------------------------------ looks and sounds

    @Override
    public ParticleOptions marker() {
        return COLOURS[phase() - 1];
    }

    @Override
    protected BossEvent.BossBarColor barColor(int level) {
        return BARS[level - 1];
    }

    @Override
    public ParticleOptions impactParticle() {
        return ParticleTypes.REVERSE_PORTAL;
    }

    @Override
    public double extraReach() {
        return 8;
    }

    private SoundEvent voice(String what) {
        return ModVoid.event("void_leviathan_" + TIERS[phase() - 1] + "_" + what);
    }

    private static SoundEvent effect(String what) {
        return ModVoid.event("void_leviathan_" + what);
    }

    @Override
    protected SoundEvent cueSound() {
        return voice("cast");
    }

    @Override
    protected SoundEvent ultimateSound() {
        return effect("ultimate");
    }

    @Override
    protected SoundEvent entranceSound() {
        return voice("roar");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return voice("hurt");
    }

    @Override
    protected SoundEvent getDeathSound() {
        return voice("death");
    }

    @Override
    protected SoundEvent defeatSound() {
        return voice("death");
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return voice("idle");
    }

    @Override
    public int getAmbientSoundInterval() {
        return 240;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(effect("step"), 1.5f, 1);
    }

    private List<ServerPlayer> witnesses() {
        List<ServerPlayer> near = new ArrayList<>();
        if (level() instanceof ServerLevel server)
            for (ServerPlayer player : server.players())
                if (player.distanceToSqr(this) < ABANDON_RANGE * ABANDON_RANGE)
                    near.add(player);
        return near;
    }

    private void say(String line, ChatFormatting colour) {
        for (ServerPlayer player : witnesses())
            player.sendSystemMessage(Component.translatable("dialogue.necromancy." + line).withStyle(colour));
    }

    @Override
    protected void onPhase(int phase) {
        say("void_leviathan.level" + phase, VOICES[phase - 1]);
    }

    /** The last blow of the whole story. */
    @Override
    protected void onFinalDefeat() {
        say("void_leviathan.defeat", VOICES[2]);
        say("ending.1", ChatFormatting.GRAY);
        say("ending.2", ChatFormatting.GRAY);
        say("ending.3", ChatFormatting.GOLD);
        for (ServerPlayer player : witnesses()) {
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.necromancy.ending")
                    .withStyle(ChatFormatting.GOLD)));
            player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("title.necromancy.ending.sub")));
        }
    }

    @Override
    protected String transformAnimation() {
        return "wave";
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive())
            return;
        if (breather > 0 && --breather == 0)
            setAutonomous(true);
        if (tickCount % 5 == 0)
            particle(marker(), getX(), getY(.4), getZ(), 12, 4, 0);
    }

    // ------------------------------------------------------------------ the seal

    public static boolean unsealed(LivingEntity who) {
        return who instanceof Player player && !player.getInventory().hasAnyMatching(held -> held.is(ModVoid.ANCHOR_SEAL.get()));
    }

    /** The Golden Leviathan's charm takes most of the strength out of the void's pull. */
    public static float grip(LivingEntity who) {
        return who instanceof Player player && player.getInventory().hasAnyMatching(held -> held.is(ModVoid.GOLDEN_CHARM.get())) ? .35f : 1;
    }

    @Override
    protected float damageAgainst(LivingEntity victim) {
        return bound() && unsealed(victim) ? UNSEALED_DEALT : 1;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && bound() && !isTransforming() && source.getEntity() instanceof Player player && unsealed(player)) {
            amount *= UNSEALED_TAKEN;
            player.displayClientMessage(Component.translatable("entity.necromancy.void_leviathan.ward"), true);
        }
        return super.hurt(source, amount);
    }

    /** Gravity takes hold of the unsealed only, and less of one who carries the charm. */
    private void drag(LivingEntity victim, Vec3 to, double strength) {
        if (victim instanceof Player && !unsealed(victim))
            return;
        Vec3 way = to.subtract(victim.position()).multiply(1, 0, 1);
        if (way.lengthSqr() > 1) {
            double pull = strength * grip(victim);
            shove(victim, way.normalize().x * pull, .05, way.normalize().z * pull);
        }
    }

    private void lift(LivingEntity victim, int ticks) {
        if (!(victim instanceof Player) || unsealed(victim))
            afflict(victim, MobEffects.LEVITATION, (int) (ticks * grip(victim)), 2);
    }

    // ------------------------------------------------------------------ rewards and defeat

    @Override
    protected ItemStack signatureDrop() {
        return new ItemStack(ModVoid.VOID_CORE.get());
    }

    @Override
    protected List<ItemStack> levelLoot(int level) {
        return switch (level) {
            case 1 -> List.of(new ItemStack(ModVoid.VOID_CRYSTAL.get(), 8), new ItemStack(Items.DIAMOND, 8), new ItemStack(Items.GOLDEN_APPLE, 4));
            case 2 -> List.of(new ItemStack(ModVoid.VOID_CRYSTAL.get(), 16), new ItemStack(Items.NETHERITE_INGOT, 2),
                    new ItemStack(Items.TOTEM_OF_UNDYING));
            default -> List.of(new ItemStack(Items.ELYTRA), new ItemStack(Items.NETHERITE_INGOT, 6), new ItemStack(Items.NETHER_STAR, 2),
                    new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 4), new ItemStack(Items.DIAMOND_BLOCK, 4));
        };
    }

    @Override
    public int defeatTicks() {
        return 100;
    }

    @Override
    protected void defeatEffect(int tick) {
        particle(marker(), getX(), getY(.9 - tick * .008), getZ(), 40, 4, .2);
        if (tick % 14 == 1)
            sound(SoundEvents.ENDER_DRAGON_HURT, 4, .4f);
        if (tick == defeatTicks()) {
            particle(ParticleTypes.END_ROD, getX(), getY(.3), getZ(), 500, 8, .4);
            sound(SoundEvents.END_PORTAL_SPAWN, 5, .8f);
        }
    }

    // ------------------------------------------------------------------ abilities

    private void spikes(Vec3 base, int height, int lifetime) {
        for (int up = 0; up < height; up++)
            placeTemp(base, up, ModVoid.SPIKES.get(), lifetime);
    }

    private void slam(Cast c) {
        c.sound(effect("strike"), 5, .8f);
    }

    /** A wound in the air running out from the Leviathan, each piece a moment after the last. */
    private void rift(Cast c, Vec3 dir, double length, int start, Set<LivingEntity> done) {
        c.mark(new Shape.Strip(c.origin, dir, length, 1.6), 0, start);
        for (int i = 0; i * 4 < length; i++) {
            Shape.Strip piece = new Shape.Strip(c.origin.add(dir.scale(i * 4)), dir, 4, 1.6);
            c.at(start + i * 2, () -> {
                c.burst(piece);
                for (LivingEntity v : foesIn(piece))
                    if (done.add(v) && c.hurt(v, c.t.damage(), DamageKind.VOID, null))
                        shove(v, 0, .6, 0);
                slam(c);
            });
        }
    }

    @Override
    protected List<BossAbility> createAbilities() {
        List<BossAbility> list = new ArrayList<>();

        // ------------------------------------------------------------ normal
        list.add(new BossAbility("void_bite", "attack", 16, c -> {
            Shape.Sector jaws = new Shape.Sector(c.origin, c.dir, c.t.size() + 6, 35, 0);
            c.strike(c.t.windup(), jaws, c.t.damage(), DamageKind.STRIKE, v -> {
                afflict(v, MobEffects.WITHER, 60, 0);
                knockAway(v, c.origin, 1, .4);
            });
            c.at(c.t.windup(), () -> slam(c));
        }));
        list.add(new BossAbility("void_tail", "smash", 24, c -> {
            Shape.Circle sweep = new Shape.Circle(c.origin, c.t.size());
            c.mark(sweep, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.burst(sweep, ParticleTypes.SWEEP_ATTACK);
                // The tail runs along the ground: jump it
                c.harmGrounded(sweep, c.t.damage(), DamageKind.STRIKE, v -> knockAway(v, c.origin, 1.4, .5));
                slam(c);
            });
        }));
        list.add(new BossAbility("void_pulse", "cast", 22, c -> {
            c.mark(new Shape.Sector(c.origin, c.dir, 34, 35, 0), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(effect("shot"), 4, .8f);
                Vec3 from = Patterns.point(c, 7, 0, 15);
                double far = Math.max(10, Shape.flat(c.aim.x - c.origin.x, c.aim.z - c.origin.z));
                for (int i = 0; i < c.t.count(); i++) {
                    Vec3 to = c.origin.add(c.turned(-28 + 56.0 * i / (c.t.count() - 1)).scale(far)).add(0, 1, 0);
                    // Slow orbs: walk out of their way
                    Patterns.fire(c, BossProjectile.Look.VOID_ORB, from, to, .8, c.t.damage(), DamageKind.VOID).size(2).life(70);
                }
            });
        }));
        list.add(new BossAbility("void_beam", "cast", 22, c -> Patterns.sweepBeam(c, 40, c.t.size(), c.t.windup(), c.t.duration(), 4,
                c.t.damage(), DamageKind.VOID, COLOURS[phase() - 1], 7, 14, null)));
        list.add(new BossAbility("void_spikes", "spike", 24, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 24);
            for (Vec3 spot : spots) {
                c.strike(c.t.windup(), new Shape.Circle(spot, c.t.size()), c.t.damage(), DamageKind.ERUPTION, v -> shove(v, 0, .7, 0));
                c.at(c.t.windup(), () -> spikes(spot, 3, 70));
            }
            c.at(c.t.windup(), () -> slam(c));
        }));
        list.add(new BossAbility("void_cosmic_roar", "wave", 26, c -> {
            c.mark(new Shape.Circle(c.origin, 10), 0, c.t.windup());
            c.at(c.t.windup(), () -> c.sound(voice("roar"), 6, 1));
            Patterns.wave(c, c.origin, 4, c.t.size() + 14, c.t.windup(), .9, c.t.damage(), DamageKind.VOID,
                    v -> afflict(v, MobEffects.DARKNESS, 80, 0));
        }));
        list.add(new BossAbility("void_crush", "smash", 24, c -> {
            Vec3 spot = c.aim;
            Shape.Circle hold = new Shape.Circle(spot, c.t.size());
            c.mark(hold, 0, c.t.windup());
            c.every(0, c.t.windup() - 1, 5, i -> {
                for (LivingEntity v : foesIn(new Shape.Circle(spot, c.t.size() + 3)))
                    drag(v, spot, .12);
            });
            c.strike(c.t.windup(), hold, c.t.damage(), DamageKind.VOID, v -> afflict(v, MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            c.at(c.t.windup(), () -> slam(c));
        }));
        list.add(new BossAbility("void_tentacles", "spike", 24, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 26);
            for (Vec3 spot : spots) {
                Shape.Circle hold = new Shape.Circle(spot, c.t.size());
                c.strike(c.t.windup(), hold, c.t.damage(), DamageKind.ERUPTION, v -> snare(v, c.t.duration()));
                c.every(c.t.windup(), c.t.windup() + 30, 3, i -> particle(ParticleTypes.SQUID_INK, spot.x, spot.y + i * .12, spot.z, 8, .3, .01));
            }
            c.at(c.t.windup(), () -> slam(c));
        }));
        list.add(new BossAbility("void_rift", "attack", 16, c -> {
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 0; i < c.t.count(); i++)
                rift(c, c.turned(-30 + 30 * i), c.t.size(), c.t.windup(), done);
        }));
        list.add(new BossAbility("void_tear", "cast", 22, c -> {
            for (int i = 0; i < c.t.count(); i++) {
                Vec3 spot = i == 0 ? c.aim : c.scatter(c.aim, 12);
                Shape.Circle tear = new Shape.Circle(spot, c.t.size());
                c.mark(tear, 0, c.t.windup());
                c.at(c.t.windup(), () -> c.zone(tear, c.t.duration(), 15, c.t.damage(), DamageKind.VOID, ParticleTypes.PORTAL,
                        v -> drag(v, spot, .3)));
            }
        }));

        // ------------------------------------------------------------ special
        list.add(new BossAbility("void_black_hole", "vortex", 26, c -> {
            Vec3 spot = c.aim;
            Shape.Circle heart = new Shape.Circle(spot, c.t.size() / 2);
            c.mark(new Shape.Circle(spot, c.t.size()), 0, c.t.windup());
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 4, i -> {
                for (LivingEntity v : foesIn(new Shape.Circle(spot, c.t.size() * 2)))
                    drag(v, spot, .22);
                particle(ParticleTypes.PORTAL, spot.x, spot.y + 2, spot.z, 40, 1.5, .4);
                particle(ParticleTypes.SQUID_INK, spot.x, spot.y + 2, spot.z, 12, .4, 0);
                c.draw(heart, i > c.t.duration() - 24);
            });
            // It bursts at the end: get out of its heart
            c.at(c.t.windup() + c.t.duration(), () -> {
                c.burst(heart);
                c.harm(heart, c.t.damage(), DamageKind.VOID, v -> knockAway(v, spot, 1.2, .6));
                slam(c);
            });
        }));
        list.add(new BossAbility("void_reversal", "vortex", 26, c -> {
            Shape.Circle field = new Shape.Circle(c.origin, c.t.size());
            c.mark(new Shape.Circle(c.origin, 10), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(effect("zone"), 5, 1.2f);
                for (LivingEntity v : foesIn(field)) {
                    lift(v, c.t.duration());
                    particle(ParticleTypes.REVERSE_PORTAL, v.getX(), v.getY(), v.getZ(), 30, .5, .1);
                }
            });
        }));
        list.add(new BossAbility("void_teleport", "cast", 22, c -> {
            Vec3 spot = c.aim;
            Shape.Circle landing = new Shape.Circle(spot, c.t.size());
            c.mark(landing, 0, c.t.windup() + 24);
            c.at(c.t.windup(), () -> {
                c.sound(SoundEvents.ENDER_DRAGON_FLAP, 5, .4f);
                // It rears up, flies over and comes down on the mark
                leap(spot, 24, 16, () -> {
                    c.burst(landing);
                    c.harm(landing, c.t.damage(), DamageKind.VOID, v -> knockAway(v, spot, 1.4, .5));
                });
            });
        }));
        list.add(new BossAbility("void_distortion", "wave", 26, c -> {
            Shape.Circle field = new Shape.Circle(c.origin, c.t.size());
            c.mark(new Shape.Circle(c.origin, 10), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(effect("zone"), 5, .7f);
                for (LivingEntity v : c.harm(field, c.t.damage(), DamageKind.VOID, null)) {
                    afflict(v, MobEffects.CONFUSION, c.t.duration(), 0);
                    afflict(v, MobEffects.MOVEMENT_SLOWDOWN, c.t.duration(), unsealed(v) ? 2 : 0);
                }
            });
        }));
        list.add(new BossAbility("void_regen", "vortex", 26, boss -> boss.getHealth() < boss.getMaxHealth() * .8f, c -> {
            // Stopped by the Potion of Stillness: throw it during the warning, or during the mending
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 10, i -> {
                if (!hasEffect(ModVoid.STILLNESS)) {
                    healCapped(getMaxHealth() * .008f);
                    particle(ParticleTypes.HEART, getX(), getY(.5), getZ(), 8, 4, 0);
                }
                particle(marker(), getX(), getY(.4), getZ(), 25, 4, 0);
            });
        }));

        // ------------------------------------------------------------ ultimate
        list.add(new BossAbility("void_event_horizon", "vortex", 30, c -> {
            // Everything falls into it but a few rings of light, one time after another
            for (int i = 0; i < c.t.count(); i++) {
                int start = i * (c.t.windup() + 20), at = start + c.t.windup();
                List<Shape.Circle> safe = new ArrayList<>();
                Shape.Circle all = new Shape.Circle(c.origin, arena());
                c.at(start, () -> {
                    safe.addAll(Patterns.safeSpots(this, c.origin, 3, 12 + random.nextDouble() * 10, c.t.size(), random.nextDouble() * Math.PI * 2));
                    c.sound(effect("zone"), 5, .8f);
                });
                c.every(start, at - 1, 4, k -> {
                    for (Shape.Circle spot : safe) {
                        c.draw(spot, k > c.t.windup() - 16);
                        particle(ParticleTypes.END_ROD, spot.center().x, spot.center().y + 1, spot.center().z, 4, .8, .01);
                    }
                    c.draw(all, false);
                });
                c.at(at, () -> {
                    Shape.Outside ground = new Shape.Outside(c.origin, arena(), List.copyOf(safe));
                    c.burst(ground);
                    c.harm(ground, c.t.damage(), DamageKind.VOID, null);
                    slam(c);
                });
            }
            c.hold(c.t.count() * (c.t.windup() + 20));
        }));
        list.add(new BossAbility("void_devourer", "attack", 16, c -> {
            // Run round behind it: the maw takes all that stands in front
            Shape.Sector maw = new Shape.Sector(c.origin, c.dir, c.t.size(), 55, 0);
            c.mark(maw, 0, c.t.windup() + 30);
            c.every(c.t.windup(), c.t.windup() + 29, 3, i -> {
                for (LivingEntity v : foesIn(maw))
                    drag(v, c.origin, .18);
            });
            c.strike(c.t.windup() + 30, maw, c.t.damage(), DamageKind.STRIKE, v -> knockAway(v, c.origin, 1.6, .6));
            c.at(c.t.windup() + 30, () -> {
                c.sound(voice("roar"), 6, .7f);
                slam(c);
            });
        }));
        list.add(new BossAbility("void_oblivion", "wave", 26, c -> c.every(c.t.windup(), c.t.windup() + c.t.count() * 7, 7, i -> {
            Vec3 spot = i % 28 == 0 && c.target != null ? ground(c.target.getX(), c.target.getY(), c.target.getZ())
                    : c.scatter(c.origin, 30);
            Shape.Circle mark = new Shape.Circle(spot, c.t.size());
            c.draw(mark, true);
            c.zone(mark, 24, 20, c.t.damage(), DamageKind.VOID, ParticleTypes.END_ROD, null);
            particle(ParticleTypes.EXPLOSION, spot.x, spot.y + 1, spot.z, 3, 1, 0);
        })));
        return list;
    }
}
