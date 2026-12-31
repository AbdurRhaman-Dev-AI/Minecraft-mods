package com.abdur.necromancy.boss;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModAncient;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Forgotten Protector: a titan of stone and root. It slams and roots what stands near, rains stone on what stands
 * far, calls old defenders and mends itself on its own ground. A player without the Heartward Charm barely scratches it.
 */
public class AncientGuardian extends BossEntity {
    public static final BossTuning.Stats STATS = new BossTuning.Stats("ancient_guardian", 1800, .55f, .2, 9);
    /** Share of its health it regains each second on its own ground, unless under Rootbane. */
    public static final float GROVE_HEALING = .005f;
    /** How much of a blow gets through the ward, and how much harder it hits, when the player has no charm. */
    public static final float WARD_TAKEN = .3f, WARD_DEALT = 1.5f;
    /** Sage green, emerald and gold, violet and gold. */
    private static final ParticleOptions[] COLOURS = {
            new DustParticleOptions(new Vector3f(.45f, .65f, .35f), 1.6f),
            new DustParticleOptions(new Vector3f(.1f, .95f, .5f), 1.6f),
            new DustParticleOptions(new Vector3f(.62f, .25f, .95f), 1.6f)};
    private static final BossEvent.BossBarColor[] BARS = {
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarColor.PURPLE};
    private static final ChatFormatting[] VOICES = {ChatFormatting.DARK_GREEN, ChatFormatting.GOLD, ChatFormatting.LIGHT_PURPLE};
    private static final String[] TIERS = {"basic", "medium", "hard"};

    public static final List<String> ABILITIES = List.of("ancient_slam", "ancient_fist", "ancient_hammer", "ancient_snare",
            "ancient_thorns", "ancient_wrath", "ancient_shatter", "ancient_vine", "ancient_boulders", "ancient_roar",
            "ancient_regrowth", "ancient_barrier", "ancient_prison", "ancient_spirits", "ancient_blessing",
            "ancient_cataclysm", "ancient_titan", "ancient_kingdom");

    static {
        //     id                  tier            phase cd  windup min max damage size duration count
        move("ancient_slam",      BossTuning.Tier.NORMAL,   1,  6,  26,   0, 16,  13,  8,    0,   1);
        move("ancient_fist",      BossTuning.Tier.NORMAL,   1,  7,  28,   0, 26,  11,  22,   0,   1);
        move("ancient_hammer",    BossTuning.Tier.NORMAL,   1,  8,  30,   0, 20,  15,  5,    0,   1);
        move("ancient_snare",     BossTuning.Tier.NORMAL,   1, 14,  30,   0, 28,   5,  2,   50,   3);
        move("ancient_thorns",    BossTuning.Tier.NORMAL,   1,  9,  28,   4, 32,   6,  9,    0,   9);
        move("ancient_wrath",     BossTuning.Tier.NORMAL,   2, 16,  32,   0, 30,   9,  3,    0,   6);
        move("ancient_shatter",   BossTuning.Tier.NORMAL,   2, 12,  30,   0, 30,   8,  4,    0,   4);
        move("ancient_vine",      BossTuning.Tier.NORMAL,   1, 10,  24,   7, 26,   7,  24,   0,   1);
        move("ancient_boulders",  BossTuning.Tier.NORMAL,   1, 15,  30,   0, 34,  12,  3.5, 90,   7);
        move("ancient_roar",      BossTuning.Tier.NORMAL,   2, 20,  30,   0, 16,   6,  15,   0,   1);
        move("ancient_regrowth",  BossTuning.Tier.SPECIAL,  2, 45,  30,   0, 40,   0,  0,  120,   1);
        move("ancient_barrier",   BossTuning.Tier.SPECIAL,  1, 40,  20,   0, 40,   0,  0,  120,   1);
        move("ancient_prison",    BossTuning.Tier.SPECIAL,  2, 35,  36,   0, 32,   8,  2.5, 60,   1);
        move("ancient_spirits",   BossTuning.Tier.SPECIAL,  2, 45,  30,   0, 40,   0,  9,    0,   4);
        move("ancient_blessing",  BossTuning.Tier.SPECIAL,  3, 60,  24,   0, 40,   0,  0,  200,   1);
        move("ancient_cataclysm", BossTuning.Tier.ULTIMATE, 2, 80,  50,   0, 40,  18,  32,   0,   4);
        move("ancient_titan",     BossTuning.Tier.ULTIMATE, 3, 75,  40,   0, 40,  14,  30,   0,   4);
        move("ancient_kingdom",   BossTuning.Tier.ULTIMATE, 3, 90,  70,   0, 40,  24,  4.5,  0,   3);
    }

    private static void move(String id, BossTuning.Tier tier, int phase, int cooldown, int windup, double min, double max, float damage,
            double size, int duration, int count) {
        BossTuning.define(new BossTuning.Move(id, tier, phase, cooldown, windup, min, max, damage, size, duration, count));
    }

    public AncientGuardian(EntityType<? extends AncientGuardian> type, Level level) {
        super(type, level, STATS, BossEvent.BossBarColor.GREEN);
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
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
    }

    @Override
    public double extraReach() {
        return 5;
    }

    private SoundEvent voice(String what) {
        return ModAncient.event("ancient_guardian_" + TIERS[phase() - 1] + "_" + what);
    }

    private static SoundEvent effect(String what) {
        return ModAncient.event("ancient_guardian_" + what);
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

    private void say(String line) {
        if (level() instanceof ServerLevel server)
            for (ServerPlayer player : server.players())
                if (player.distanceToSqr(this) < ABANDON_RANGE * ABANDON_RANGE)
                    player.sendSystemMessage(Component.translatable("dialogue.necromancy.ancient_guardian." + line).withStyle(VOICES[phase() - 1]));
    }

    @Override
    protected void onPhase(int phase) {
        say("level" + phase);
    }

    @Override
    protected void onFinalDefeat() {
        say("defeat");
    }

    @Override
    protected String transformAnimation() {
        return "roar";
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive())
            return;
        if (tickCount % 4 == 0)
            particle(marker(), getX(), getY(.5), getZ(), isEcho() ? 3 : 10, 2.8, 0);
        if (onHomeGround() && tickCount % 20 == 0 && getHealth() < getMaxHealth() && !hasEffect(ModAncient.ROOTBANE)
                && level().getNearestPlayer(this, 48) != null) {
            heal(getMaxHealth() * GROVE_HEALING);
            particle(ParticleTypes.HAPPY_VILLAGER, getX(), getY(.3), getZ(), 20, 3, 0);
        }
    }

    // ------------------------------------------------------------------ the ward

    private boolean onHomeGround() {
        return bound() && !isEcho() && !isTransforming();
    }

    public static boolean warded(LivingEntity who) {
        return who instanceof Player player && !player.getInventory().hasAnyMatching(held -> held.is(ModAncient.CHARM.get()));
    }

    @Override
    protected float damageAgainst(LivingEntity victim) {
        return bound() && warded(victim) ? WARD_DEALT : 1;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && bound() && !isTransforming() && source.getEntity() instanceof Player player && warded(player)) {
            amount *= WARD_TAKEN;
            if (!isEcho())
                player.displayClientMessage(Component.translatable("entity.necromancy.ancient_guardian.ward"), true);
        }
        return super.hurt(source, amount);
    }

    // ------------------------------------------------------------------ rewards and defeat

    @Override
    protected ItemStack signatureDrop() {
        return new ItemStack(ModAncient.HEART_OF_NATURE.get());
    }

    @Override
    protected List<ItemStack> levelLoot(int level) {
        return switch (level) {
            case 1 -> List.of(new ItemStack(ModAncient.AMBER.get(), 6), new ItemStack(Items.DIAMOND, 5), new ItemStack(Items.EMERALD, 8),
                    new ItemStack(Items.GOLDEN_APPLE, 3));
            case 2 -> List.of(new ItemStack(ModAncient.AMBER.get(), 12), new ItemStack(Items.DIAMOND, 10), new ItemStack(Items.TOTEM_OF_UNDYING));
            default -> List.of(new ItemStack(Items.NETHERITE_INGOT, 3), new ItemStack(Items.DIAMOND, 20),
                    new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
        };
    }

    @Override
    public int defeatTicks() {
        return 80;
    }

    @Override
    protected void defeatEffect(int tick) {
        particle(impactParticle(), getX(), getY(.8 - tick * .008), getZ(), 25, 3, .1);
        // The last form alone forgives, once the fog has drained from it
        if (phase() == 3 && (tick == 30 || tick == 55 || tick == defeatTicks())) {
            say("forgive" + (tick == 30 ? 1 : tick == 55 ? 2 : 3));
            particle(ParticleTypes.CHERRY_LEAVES, getX(), getY(1), getZ(), 80, 8, 0);
        }
        if (tick % 12 == 1)
            sound(SoundEvents.DEEPSLATE_BREAK, 4, .5f);
        if (tick == defeatTicks()) {
            particle(ParticleTypes.HAPPY_VILLAGER, getX(), getY(.3), getZ(), 300, 6, .2);
            sound(SoundEvents.BEACON_DEACTIVATE, 5, .6f);
        }
    }

    // ------------------------------------------------------------------ abilities

    private void root(LivingEntity victim, int ticks) {
        if (snare(victim, warded(victim) ? ticks : ticks / 2))
            particle(ParticleTypes.COMPOSTER, victim.getX(), victim.getY(.3), victim.getZ(), 30, .4, .05);
    }

    private void stun(LivingEntity victim) {
        afflict(victim, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
    }

    private void rootWall(Vec3 base, int height, int lifetime) {
        for (int up = 0; up < height; up++)
            placeTemp(base, up, ModAncient.ROOTS.get(), lifetime);
    }

    private void rubble(Vec3 base, int height, int lifetime) {
        for (int up = 0; up < height; up++)
            placeTemp(base, up, ModAncient.RUBBLE.get(), lifetime);
    }

    private void crack(Cast c) {
        c.sound(effect("strike"), 4, .9f);
    }

    /** A line of eruptions running out from the Guardian, each piece a moment after the last. */
    private void fissure(Cast c, Vec3 dir, double length, double half, int start, Set<LivingEntity> done, boolean stone) {
        c.mark(new Shape.Strip(c.origin, dir, length, half), 0, start);
        int pieces = (int) Math.ceil(length / 4);
        for (int i = 0; i < pieces; i++) {
            Shape.Strip piece = new Shape.Strip(c.origin.add(dir.scale(i * 4)), dir, 4, half);
            c.at(start + i * 2, () -> {
                c.burst(piece);
                if (stone)
                    rubble(c.ground(piece.center()), 1, 60);
                for (LivingEntity v : foesIn(piece))
                    if (done.add(v) && c.hurt(v, c.t.damage(), DamageKind.ERUPTION, null))
                        shove(v, 0, .5, 0);
                crack(c);
            });
        }
    }

    @Override
    protected List<BossAbility> createAbilities() {
        List<BossAbility> list = new ArrayList<>();

        // ------------------------------------------------------------ normal
        list.add(new BossAbility("ancient_slam", "slam", 28, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            c.mark(area, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.burst(area);
                crack(c);
            });
            // The ring runs on outward: jump it
            Patterns.wave(c, c.origin, 2, c.t.size() + 10, c.t.windup(), .8, c.t.damage(), DamageKind.ERUPTION, this::stun);
        }));
        list.add(new BossAbility("ancient_fist", "attack", 18, c -> {
            fissure(c, c.dir, c.t.size(), 1.8, c.t.windup(), new HashSet<>(), true);
        }));
        list.add(new BossAbility("ancient_hammer", "slam", 28, c -> {
            Vec3 spot = c.aim;
            c.strike(c.t.windup(), new Shape.Circle(spot, c.t.size()), c.t.damage(), DamageKind.STRIKE, v -> knockAway(v, spot, 1.2, .6));
            c.at(c.t.windup(), () -> crack(c));
        }));
        list.add(new BossAbility("ancient_snare", "cast", 22, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 24);
            for (Vec3 spot : spots)
                c.strike(c.t.windup(), new Shape.Circle(spot, c.t.size()), c.t.damage(), DamageKind.ERUPTION, v -> root(v, c.t.duration()));
        }));
        list.add(new BossAbility("ancient_thorns", "cast", 22, c -> {
            c.mark(new Shape.Sector(c.origin, c.dir, 30, 35, 0), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(effect("shot"), 3, 1);
                Vec3 from = Patterns.point(c, 3, 0, 8);
                double far = Math.max(8, Shape.flat(c.aim.x - c.origin.x, c.aim.z - c.origin.z));
                for (int i = 0; i < c.t.count(); i++) {
                    Vec3 to = c.origin.add(c.turned(-32 + 64.0 * i / (c.t.count() - 1)).scale(far)).add(0, 1, 0);
                    Patterns.fire(c, BossProjectile.Look.THORN, from, to, 1.3, c.t.damage(), DamageKind.STRIKE).size(1.4f).life(40);
                }
            });
        }));
        list.add(new BossAbility("ancient_wrath", "cast", 22, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 26);
            for (int i = 0; i < spots.size(); i++) {
                Vec3 spot = spots.get(i);
                int at = c.t.windup() + i * 8;
                c.strike(at, new Shape.Circle(spot, c.t.size()), c.t.damage(), DamageKind.ERUPTION, v -> root(v, 20));
                c.at(at, () -> {
                    rootWall(spot, 2, 60);
                    crack(c);
                });
            }
        }));
        list.add(new BossAbility("ancient_shatter", "beam", 20, c -> {
            for (int i = 0; i < c.t.count(); i++) {
                Vec3 spot = i == 0 ? c.aim : c.scatter(c.aim, 9);
                int at = c.t.windup() + i * 10;
                Patterns.falling(c, spot, at, c.t.size(), c.t.damage(), DamageKind.ERUPTION, BossProjectile.Look.CRYSTAL, 3,
                        v -> afflict(v, MobEffects.WEAKNESS, 80, 0));
                c.at(at, () -> c.sound(SoundEvents.GLASS_BREAK, 3, .6f));
            }
        }));
        list.add(new BossAbility("ancient_vine", "attack", 18, c -> {
            Shape.Strip whip = new Shape.Strip(c.origin, c.dir, c.t.size(), 1.5);
            c.mark(whip, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                Patterns.line(this, ParticleTypes.COMPOSTER, position().add(0, 7, 0), c.aim.add(0, 1, 0), .6);
                for (LivingEntity v : c.harm(whip, c.t.damage(), DamageKind.STRIKE, null)) {
                    // Dragged in to where the fists are
                    Vec3 way = position().subtract(v.position()).multiply(1, 0, 1).normalize();
                    shove(v, way.x * 1.4, .4, way.z * 1.4);
                }
                c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 4, .5f);
            });
        }));
        list.add(new BossAbility("ancient_boulders", "summon", 30, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 28);
            for (int i = 0; i < spots.size(); i++) {
                Vec3 spot = spots.get(i);
                int at = c.t.windup() + i * c.t.duration() / c.t.count();
                Patterns.falling(c, spot, at, c.t.size(), c.t.damage(), DamageKind.ERUPTION, BossProjectile.Look.ROCK, 3, this::stun);
                c.at(at, () -> {
                    rubble(spot, 2, 100);
                    crack(c);
                });
            }
        }));
        list.add(new BossAbility("ancient_roar", "roar", 22, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            c.mark(area, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(voice("roar"), 6, 1);
                c.burst(area, ParticleTypes.CLOUD);
                for (LivingEntity v : c.harm(area, c.t.damage(), DamageKind.STRIKE, null)) {
                    knockAway(v, c.origin, 1.6, .5);
                    afflict(v, MobEffects.WEAKNESS, 100, 0);
                }
            });
        }));

        // ------------------------------------------------------------ special
        list.add(new BossAbility("ancient_regrowth", "shield", 20, boss -> boss.getHealth() < boss.getMaxHealth() * .8f, c -> {
            // Stopped by Rootbane: throw it during the warning, or during the mending
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 10, i -> {
                if (!hasEffect(ModAncient.ROOTBANE))
                    healCapped(getMaxHealth() * .008f);
                particle(ParticleTypes.HAPPY_VILLAGER, getX(), getY(.5), getZ(), 25, 3.5, 0);
            });
        }));
        list.add(new BossAbility("ancient_barrier", "shield", 20, c -> {
            c.at(c.t.windup(), () -> {
                barrier(c.t.duration(), .35f);
                c.sound(SoundEvents.SHIELD_BLOCK, 4, .5f);
            });
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 4, i -> Shape.arc(position(), 4.5, i * .15, i * .15 + Math.PI * 2, 1,
                    (x, z) -> particle(marker(), x, getY() + 3 + (i % 24) * .25, z, 1, 0, 0)));
        }));
        list.add(new BossAbility("ancient_prison", "cast", 22, c -> {
            Vec3 spot = c.aim;
            Shape.Circle cell = new Shape.Circle(spot, c.t.size());
            c.mark(cell, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                Set<BlockPos> wall = new HashSet<>();
                Shape.arc(spot, c.t.size() + .4, 0, Math.PI * 2, .7, (x, z) -> wall.add(BlockPos.containing(x, spot.y + .01, z)));
                for (BlockPos base : wall)
                    for (int up = 0; up < 3; up++)
                        placeTemp(base.above(up), ModAncient.RUBBLE.get(), c.t.duration() + 10);
                for (LivingEntity v : foesIn(cell))
                    root(v, 20);
                crack(c);
            });
            // Break out before the walls close in
            c.strike(c.t.windup() + c.t.duration(), cell, c.t.damage(), DamageKind.ERUPTION);
        }));
        list.add(new BossAbility("ancient_spirits", "summon", 30, boss -> boss.summonCount(ModAncient.ANCESTRAL_SPIRIT.get()) == 0, c -> {
            List<Vec3> places = Patterns.around(c, c.origin, c.t.count(), c.t.size(), 45);
            for (Vec3 place : places)
                c.mark(new Shape.Circle(place, 1.2), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                for (int i = 0; i < places.size(); i++)
                    summon(i % 2 == 0 ? ModAncient.ANCESTRAL_SPIRIT.get() : ModAncient.CRYSTAL_SHARDLING.get(), places.get(i), c.target);
            });
        }));
        list.add(new BossAbility("ancient_blessing", "shield", 20, c -> {
            c.at(c.t.windup(), () -> {
                barrier(c.t.duration(), .7f);
                afflict(this, MobEffects.DAMAGE_BOOST, c.t.duration(), 0);
                removeEffect(ModAncient.ROOTBANE);
                c.sound(SoundEvents.BEACON_ACTIVATE, 5, .7f);
                particle(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY(.6), getZ(), 120, 3, .3);
            });
        }));

        // ------------------------------------------------------------ ultimate
        list.add(new BossAbility("ancient_cataclysm", "slam", 28, c -> {
            Set<LivingEntity> done = new HashSet<>();
            // Four fissures, then four more between them
            for (int wave = 0; wave < 2; wave++)
                for (int i = 0; i < c.t.count(); i++)
                    fissure(c, c.turned(wave * 45 + i * 90), c.t.size(), 2, c.t.windup() + wave * 30, wave == 0 ? done : new HashSet<>(done), false);
        }));
        list.add(new BossAbility("ancient_titan", "roar", 22, c -> {
            c.mark(new Shape.Circle(c.origin, 9), 0, c.t.windup());
            c.at(c.t.windup(), () -> c.sound(voice("roar"), 6, .7f));
            for (int i = 0; i < c.t.count(); i++)
                Patterns.wave(c, c.origin, 2, c.t.size(), c.t.windup() + i * 25, .7, c.t.damage(), DamageKind.ERUPTION, this::stun);
        }));
        list.add(new BossAbility("ancient_kingdom", "shield", 20, c -> {
            // The whole court erupts but a few rings of light, three times over
            for (int i = 0; i < c.t.count(); i++) {
                int start = i * (c.t.windup() + 20), at = start + c.t.windup();
                List<Shape.Circle> safe = new ArrayList<>();
                Shape.Circle all = new Shape.Circle(c.origin, arena());
                c.at(start, () -> {
                    safe.addAll(Patterns.safeSpots(this, c.origin, 3, 10 + random.nextDouble() * 10, c.t.size(), random.nextDouble() * Math.PI * 2));
                    c.sound(effect("zone"), 4, 1);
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
                    c.harm(ground, c.t.damage(), DamageKind.ERUPTION, this::stun);
                    crack(c);
                });
            }
            c.hold(c.t.count() * (c.t.windup() + 20));
        }));
        return list;
    }

    /** Calls a creature of the realm to fight at its side; it leaves when the fight does. */
    private void summon(EntityType<RealmCreature> type, Vec3 place, LivingEntity target) {
        RealmCreature called = type.create(level());
        if (called == null)
            return;
        called.moveTo(place.x, place.y, place.z, getYRot(), 0);
        called.finalizeSpawn((ServerLevel) level(), level().getCurrentDifficultyAt(blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        if (level().addFreshEntity(called)) {
            called.setTarget(target);
            track(called);
            particle(ParticleTypes.POOF, place.x, place.y + 1, place.z, 25, .5, .05);
        }
    }
}
