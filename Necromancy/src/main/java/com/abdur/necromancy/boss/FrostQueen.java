package com.abdur.necromancy.boss;

import com.abdur.necromancy.registry.ModBosses;
import com.abdur.necromancy.registry.ModRealm;
import com.abdur.necromancy.realm.VoidAnchorBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import com.abdur.necromancy.registry.ModPrep;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** The Ice Sovereign: a small, mobile caster who holds her distance, freezes movement and shapes where you may stand. */
public class FrostQueen extends BossEntity {
    /** Share of her health she regains each second on her own ground, unless sundered. */
    public static final float ANCHOR_HEALING = .006f;
    /** Blue, pink, purple: one colour per level for the markers, the aura, the bar and her lines. */
    private static final ParticleOptions[] COLOURS = {
            new DustParticleOptions(new Vector3f(.3f, .6f, 1), 1.4f),
            new DustParticleOptions(new Vector3f(1, .35f, .7f), 1.4f),
            new DustParticleOptions(new Vector3f(.4f, .06f, .75f), 1.4f)};
    private static final BossEvent.BossBarColor[] BARS = {
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarColor.PINK, BossEvent.BossBarColor.PURPLE};
    private static final ChatFormatting[] VOICES = {ChatFormatting.AQUA, ChatFormatting.LIGHT_PURPLE, ChatFormatting.DARK_PURPLE};

    public FrostQueen(EntityType<? extends FrostQueen> type, Level level) {
        super(type, level, BossTuning.FROST_QUEEN, BossEvent.BossBarColor.BLUE);
    }

    @Override
    public ParticleOptions marker() {
        return COLOURS[phase() - 1];
    }

    @Override
    protected BossEvent.BossBarColor barColor(int level) {
        return BARS[level - 1];
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide && isAlive() && onHomeGround())
            homeGround();
        // A light ring of her colour around her, so the level shows even from behind and in the dark
        if (!level().isClientSide && isAlive() && tickCount % 4 == 0)
            particle(marker(), getX(), getY(.45), getZ(), isEcho() ? 2 : 6, .9, 0);
    }

    @Override
    public ParticleOptions imminentMarker() {
        return ParticleTypes.SOUL_FIRE_FLAME;
    }

    @Override
    public ParticleOptions impactParticle() {
        return new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState());
    }

    private SoundEvent voice(String what) {
        return ModRealm.voice(phase(), what);
    }

    @Override
    protected SoundEvent cueSound() {
        return voice("cast");
    }

    @Override
    protected SoundEvent ultimateSound() {
        return ModRealm.FROST_ULTIMATE.get();
    }

    @Override
    protected SoundEvent entranceSound() {
        return voice("roar");
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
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
        return 200;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(ModRealm.FROST_STEP.get(), 1, 1);
    }

    /** Says a line to everyone near the throne. */
    private void say(String line) {
        if (level() instanceof ServerLevel server)
            for (ServerPlayer player : server.players())
                if (player.distanceToSqr(this) < ABANDON_RANGE * ABANDON_RANGE)
                    player.sendSystemMessage(Component.translatable("dialogue.necromancy.frost_queen." + line).withStyle(VOICES[phase() - 1]));
    }

    @Override
    protected void onFinalDefeat() {
        say("defeat");
        if (level() instanceof ServerLevel server)
            VoidAnchorBlock.set(server, home(), false);
    }

    @Override
    protected ItemStack signatureDrop() {
        return new ItemStack(ModBosses.ETERNAL_FROST_CROWN.get());
    }

    /** A shade of the queen that guards the crypt: weaker, without the cold or the regeneration, and it stays fallen. */
    private boolean shade;

    public void makeShade() {
        shade = true;
    }

    public boolean isShade() {
        return shade;
    }

    /** Woken from the Frozen Throne: here the cold bites and the Anchor mends her. */
    private boolean onHomeGround() {
        return bound() && !shade && !isEcho() && !isTransforming();
    }

    private void homeGround() {
        boolean anyNear = false;
        for (ServerPlayer player : ((ServerLevel) level()).players()) {
            if (!player.isSpectator() && !player.isCreative() && player.distanceToSqr(this) < 40 * 40) {
                anyNear = true;
                Cold.bite(player);
            }
        }
        if (anyNear && tickCount % 20 == 0 && getHealth() < getMaxHealth() && !hasEffect(ModPrep.SUNDERED)) {
            heal(getMaxHealth() * ANCHOR_HEALING);
            particle(ParticleTypes.HEART, getX(), getY(.8), getZ(), 4, 1, 0);
        }
    }

    @Override
    protected float damageAgainst(LivingEntity victim) {
        return onHomeGround() ? Cold.damageFactor(victim) : 1;
    }

    @Override
    protected boolean ascends() {
        return !shade;
    }

    @Override
    protected float strength() {
        return shade ? .7f : 1;
    }

    @Override
    protected Component getTypeName() {
        return shade ? Component.translatable("entity.necromancy.frost_queen.shade") : super.getTypeName();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Shade", shade);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        // Before the rest, which sets her health by it
        shade = tag.getBoolean("Shade");
        super.readAdditionalSaveData(tag);
    }

    @Override
    protected List<ItemStack> levelLoot(int level) {
        if (shade)
            return List.of(new ItemStack(ModPrep.EMBER_PLATE.get()), new ItemStack(Items.DIAMOND, 3), new ItemStack(Items.GOLDEN_APPLE, 2));
        return switch (level) {
            case 1 -> List.of(new ItemStack(Items.DIAMOND, 4), new ItemStack(Items.BLUE_ICE, 16), new ItemStack(Items.GOLDEN_APPLE, 2));
            case 2 -> List.of(new ItemStack(Items.DIAMOND, 8), new ItemStack(Items.EMERALD, 8), new ItemStack(Items.GOLDEN_APPLE, 3));
            default -> List.of(new ItemStack(Items.NETHERITE_INGOT, 2), new ItemStack(Items.DIAMOND, 16),
                    new ItemStack(Items.ENCHANTED_GOLDEN_APPLE));
        };
    }

    @Override
    protected String transformAnimation() {
        return "domain";
    }

    /** The freezing overlay and a short slow. */
    private void chill(LivingEntity victim) {
        victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 40, victim.getTicksFrozen() + 70));
        afflict(victim, MobEffects.MOVEMENT_SLOWDOWN, 40, 1);
    }

    private void freeze(LivingEntity victim, int ticks) {
        chill(victim);
        if (snare(victim, ticks))
            particle(impactParticle(), victim.getX(), victim.getY(.5), victim.getZ(), 30, .4, .05);
    }

    private void crack(Cast c) {
        c.sound(ModRealm.FROST_STRIKE.get(), 3, 1);
    }

    private Vec3 hand(Cast c) {
        return Patterns.point(c, .8, 1.2, 3.6);
    }

    private void icePillar(Vec3 base, int height, int lifetime) {
        for (int up = 0; up < height; up++)
            placeTemp(base, up, ModBosses.ICE.get(), lifetime);
    }

    private void snow(Vec3 center, double radius, int lifetime, double share) {
        for (double x = -radius; x <= radius; x++)
            for (double z = -radius; z <= radius; z++)
                if (x * x + z * z <= radius * radius && random.nextDouble() < share)
                    placeTemp(ground(center.x + x, center.y, center.z + z), 0, ModBosses.FROST_COVER.get(), lifetime);
    }

    private void chains(Vec3 from, LivingEntity to) {
        Patterns.line(this, ParticleTypes.SNOWFLAKE, from, to.position().add(0, to.getBbHeight() * .5, 0), .8);
    }

    @Override
    protected List<BossAbility> createAbilities() {
        List<BossAbility> list = new ArrayList<>();

        // ------------------------------------------------------------ normal
        list.add(new BossAbility("frost_spike", "spike", 16, c -> {
            c.mark(new Shape.Strip(c.origin, c.dir, c.t.size(), 1.2), 0, c.t.windup());
            Set<LivingEntity> done = new HashSet<>();
            int pieces = (int) Math.ceil(c.t.size() / 4);
            for (int i = 0; i < pieces; i++) {
                Shape.Strip piece = new Shape.Strip(c.ahead(i * 4), c.dir, 4, 1.2);
                c.at(c.t.windup() + i * 2, () -> {
                    c.burst(piece);
                    icePillar(c.ground(piece.center()), 2, c.t.duration());
                    for (LivingEntity v : foesIn(piece))
                        if (done.add(v) && c.hurt(v, c.t.damage(), DamageKind.FROST, null)) {
                            chill(v);
                            shove(v, 0, .4, 0);
                        }
                    crack(c);
                });
            }
        }));
        list.add(new BossAbility("ice_lance", "attack", 14, c -> {
            int lock = c.t.windup() - 10;
            Vec3[] at = {c.aim.add(0, 1, 0)};
            c.every(0, lock, 1, i -> {
                if (c.target != null && c.target.isAlive())
                    at[0] = c.target.position().add(0, c.target.getBbHeight() * .5, 0);
                if (i % 3 == 0 || i == lock) {
                    Vec3 way = at[0].subtract(position()).multiply(1, 0, 1);
                    face(way);
                    c.draw(new Shape.Strip(c.origin, way.lengthSqr() < .01 ? c.dir : way.normalize(), c.t.size(), .5), i == lock);
                    if (i == lock)
                        c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 3, 1.8f);
                }
            });
            c.every(lock, c.t.windup(), 3, i -> Patterns.line(this, marker(), hand(c), at[0], 1));
            c.at(c.t.windup(), () -> c.sound(voice("attack"), 2, 1));
            c.at(c.t.windup(), () -> Patterns.fire(c, BossProjectile.Look.ICE_LANCE, hand(c), at[0], 2.2, c.t.damage(), DamageKind.FROST)
                    .size(.9f).onHit(this::chill).trail(ParticleTypes.SNOWFLAKE).life(c.t.duration()));
        }));
        list.add(new BossAbility("blizzard_beam", "beam", 22, c ->
                Patterns.sweepBeam(c, 45, c.t.size(), c.t.windup(), c.t.duration(), 6, c.t.damage(), DamageKind.FROST, ParticleTypes.SNOWFLAKE, 1, 3.4, this::chill)));
        list.add(new BossAbility("frozen_ring", "ring", 24, c -> {
            Vec3 center = c.aim;
            c.mark(new Shape.Circle(center, c.t.size()), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                // A ring of ice with one opening
                double gap = random.nextDouble() * Math.PI * 2;
                Set<BlockPos> wall = new HashSet<>();
                Shape.arc(center, c.t.size(), gap + .65, gap + Math.PI * 2 - .65, .7, (x, z) -> wall.add(BlockPos.containing(x, center.y + .01, z)));
                for (BlockPos base : wall)
                    for (int up = 0; up < 2; up++)
                        placeTemp(base.above(up), ModBosses.ICE.get(), c.t.duration() + 20);
                for (int i = 1; i <= 4; i++)
                    particle(ParticleTypes.END_ROD, center.x + Math.cos(gap) * i * 1.4, center.y + .5, center.z + Math.sin(gap) * i * 1.4, 4, .2, .01);
                crack(c);
            });
            c.strike(c.t.windup() + c.t.duration(), new Shape.Circle(center, c.t.size() - .5), c.t.damage(), DamageKind.FROST, v -> freeze(v, 30));
        }));
        list.add(new BossAbility("crystal_barrage", "cast", 22, c -> {
            List<LivingEntity> foes = new ArrayList<>(foes(c.t.max()));
            if (c.target != null && !foes.contains(c.target))
                foes.addFirst(c.target);
            if (foes.size() > 3)
                foes.subList(3, foes.size()).clear();
            c.every(0, c.t.windup() - 1, 4, i -> {
                for (LivingEntity foe : foes)
                    c.draw(new Shape.Circle(c.ground(foe.position()), 1.4), i > c.t.windup() - 10);
                for (int k = 0; k < c.t.count(); k++)
                    particle(ParticleTypes.END_ROD, getX() + Math.cos(k * 1.26 + i * .1) * 1.8, getY() + 5.6, getZ() + Math.sin(k * 1.26 + i * .1) * 1.8, 1, 0, 0);
            });
            for (int k = 0; k < c.t.count(); k++) {
                int n = k;
                c.at(c.t.windup() + k * 8, () -> {
                    if (foes.isEmpty())
                        return;
                    LivingEntity foe = foes.get(n % foes.size());
                    Vec3 from = position().add(Math.cos(n * 1.26) * 1.8, 5.6, Math.sin(n * 1.26) * 1.8);
                    Patterns.fire(c, BossProjectile.Look.CRYSTAL, from, foe.position().add(0, foe.getBbHeight() * .5, 0), .85, c.t.damage(), DamageKind.FROST)
                            .homing(foe, .07).onHit(this::chill).trail(ParticleTypes.END_ROD).life(c.t.duration());
                    c.sound(ModRealm.FROST_SHOT.get(), 2, 1);
                });
            }
        }));
        list.add(new BossAbility("snowstorm", "cast", 22, c -> {
            Shape.Circle storm = new Shape.Circle(c.origin, BossTuning.ARENA - 4);
            c.mark(storm, 0, c.t.windup());
            c.mark(new Shape.Circle(c.origin, c.t.size()), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(ModRealm.FROST_ZONE.get(), 3, 1);
                Zone zone = c.zone(storm, c.t.duration(), 20, 0, DamageKind.FROST, ParticleTypes.SNOWFLAKE, null);
                // Safe in the eye next to her, or under a roof
                zone.pulse(age -> {
                    if (age % 2 == 0)
                        particle(ParticleTypes.SNOWFLAKE, getX(), getY() + 3, getZ(), 40, 14, .06);
                    if (age % 10 == 0)
                        c.draw(new Shape.Circle(c.ground(position()), c.t.size()), false);
                    if (age > 0 && age % 20 == 0)
                        for (LivingEntity v : foesIn(storm))
                            if (horizontalDistance(v) > c.t.size() && level().canSeeSky(BlockPos.containing(v.getEyePosition()))
                                    && c.hurt(v, c.t.damage(), DamageKind.FROST, null)) {
                                chill(v);
                                afflict(v, MobEffects.DARKNESS, 40, 0);
                            }
                });
            });
        }));
        list.add(new BossAbility("ice_shards", "attack", 14, c -> {
            c.mark(new Shape.Sector(c.origin, c.dir, c.t.size(), 32, 0), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(voice("attack"), 2, 1);
                Vec3 from = Patterns.point(c, 1, 0, 2.8);
                double far = Math.max(3, Shape.flat(c.aim.x - c.origin.x, c.aim.z - c.origin.z));
                for (int i = 0; i < c.t.count(); i++) {
                    Vec3 to = c.origin.add(c.turned(-30 + 60.0 * i / (c.t.count() - 1)).scale(far)).add(0, 1, 0);
                    Patterns.fire(c, BossProjectile.Look.ICE_SHARD, from, to, 1.2, c.t.damage(), DamageKind.STRIKE).onHit(this::chill).life(9);
                }
                crack(c);
            });
        }));
        list.add(new BossAbility("frost_nova", "ring", 24, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            c.mark(area, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.burst(area);
                crack(c);
                for (LivingEntity v : foesIn(area))
                    if (c.sees(getEyePosition(), v) && c.hurt(v, c.t.damage(), DamageKind.FROST, null)) {
                        freeze(v, c.t.duration());
                        knockAway(v, c.origin, .6, .2);
                    }
            });
        }));
        list.add(new BossAbility("frozen_chains", "cast", 22, c -> {
            List<LivingEntity> foes = foes(c.t.max());
            List<LivingEntity> linked = new ArrayList<>(foes.subList(0, Math.min(c.t.count(), foes.size())));
            c.every(0, c.t.windup() - 1, 4, i -> {
                for (LivingEntity v : linked) {
                    c.draw(new Shape.Circle(c.ground(v.position()), 1.2), i > c.t.windup() - 10);
                    if (c.sees(getEyePosition(), v) && horizontalDistance(v) <= c.t.size())
                        chains(getEyePosition(), v);
                }
            });
            c.at(c.t.windup(), () -> {
                for (LivingEntity v : linked)
                    // The chain breaks behind cover or out of reach
                    if (v.isAlive() && horizontalDistance(v) <= c.t.size() && c.sees(getEyePosition(), v) && c.hurt(v, c.t.damage(), DamageKind.FROST, null))
                        freeze(v, c.t.duration());
                c.sound(SoundEvents.ANVIL_LAND, 1.5f, 1.8f);
            });
        }));
        list.add(new BossAbility("arctic_explosion", "ring", 24, c -> {
            List<Vec3> spots = new ArrayList<>();
            spots.add(c.aim);
            spots.add(c.scatter(c.aim.add(c.dir.scale(5)), 3));
            while (spots.size() < c.t.count())
                spots.add(c.scatter(c.aim, 9));
            for (int i = 0; i < spots.size(); i++) {
                int at = c.t.windup() + i * 12;
                c.strike(at, new Shape.Circle(spots.get(i), c.t.size()), c.t.damage(), DamageKind.FROST, this::chill);
                c.at(at, () -> crack(c));
            }
        }));

        // ------------------------------------------------------------ special
        list.add(new BossAbility("absolute_zero", "domain", 32, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            Map<UUID, Vec3> before = new HashMap<>();
            c.mark(area, 0, c.t.windup());
            c.every(0, c.t.windup() - 1, 3, i -> particle(ParticleTypes.SNOWFLAKE, getX(), getY(.6), getZ(), 20 + i / 2, 1 + (c.t.windup() - i) * .1, .02));
            c.at(c.t.windup() - 20, () -> {
                c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 4, .5f);
                foesIn(area).forEach(v -> before.put(v.getUUID(), v.position()));
            });
            // Whoever stands still in the last second freezes: keep moving
            c.at(c.t.windup(), () -> {
                c.burst(area);
                crack(c);
                for (LivingEntity v : foesIn(area)) {
                    Vec3 was = before.get(v.getUUID());
                    if (was != null && Shape.flat(v.getX() - was.x, v.getZ() - was.z) < 1.2 && c.hurt(v, c.t.damage(), DamageKind.FROST, null))
                        freeze(v, c.t.duration());
                }
            });
        }));
        list.add(new BossAbility("ice_mirror", "cast", 22, boss -> boss.summonCount(ModBosses.ICE_MIRROR.get()) == 0, c -> {
            Patterns.summon(c, Patterns.around(c, c.aim, c.t.count(), c.t.size(), 60), c.t.windup(), c.t.count(), 400,
                    List.<EntityType<? extends BossMinion>>of(ModBosses.ICE_MIRROR.get()));
            c.at(c.t.windup(), () -> reflect(c.t.duration()));
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 5, i -> Shape.arc(position(), 1.8, i * .2, i * .2 + Math.PI * 2, 1,
                    (x, z) -> particle(ParticleTypes.END_ROD, x, getY() + 2.5, z, 1, 0, 0)));
        }));
        list.add(new BossAbility("frozen_domain", "domain", 32, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            int cycle = c.t.windup() + 30, cycles = c.t.duration() / 60;
            List<Shape.Circle> safe = new ArrayList<>();
            c.mark(area, 0, c.t.windup());
            Zone zone = c.zone(area, cycle * cycles, 10000, 0, DamageKind.FROST, ParticleTypes.SNOWFLAKE, null).silent();
            // The safe circles move every cycle: first they are shown, then everything outside them freezes
            zone.pulse(age -> {
                int step = age % cycle;
                if (step == 0) {
                    safe.clear();
                    safe.addAll(Patterns.safeSpots(this, c.origin, c.t.count(), 6 + random.nextDouble() * 7, 3.5, random.nextDouble() * Math.PI * 2));
                }
                if (step % 4 == 0) {
                    for (Shape.Circle spot : safe) {
                        c.draw(spot, step >= c.t.windup() - 8 && step < c.t.windup());
                        particle(ParticleTypes.END_ROD, spot.center().x, spot.center().y + 1, spot.center().z, 3, .5, .01);
                    }
                    c.draw(area, false);
                }
                if (step >= c.t.windup() && (step - c.t.windup()) % 10 == 0) {
                    Shape.Outside cold = new Shape.Outside(c.origin, c.t.size(), List.copyOf(safe));
                    c.burst(cold, ParticleTypes.SNOWFLAKE);
                    c.harm(cold, c.t.damage(), DamageKind.FROST, this::chill);
                }
            });
            c.at(c.t.windup(), () -> snow(c.origin, c.t.size(), cycle * cycles, .5));
        }));
        list.add(new BossAbility("crystal_wings", "cast", 22, boss -> !boss.flag(WINGS), c -> {
            int land = c.t.windup() + c.t.duration();
            c.at(0, () -> {
                setFlag(WINGS, true);
                setNoGravity(true);
                c.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 4, .8f);
            });
            // Rises, hovers and settles again; arrows reach her all the time
            c.every(1, land, 1, i -> {
                double height = Math.min(1, Math.min((i + 1) / 20.0, (land - i - 1) / 20.0)) * 6;
                setPos(getX(), c.origin.y + Math.max(0, height), getZ());
                setDeltaMovement(Vec3.ZERO);
                if (i % 4 == 0)
                    particle(ParticleTypes.SNOWFLAKE, getX(), getY(.5), getZ(), 6, 1.5, .02);
            });
            int interval = (c.t.duration() - 40) / c.t.count();
            for (int k = 0; k < c.t.count(); k++) {
                int at = c.t.windup() + k * interval;
                c.at(at, () -> {
                    List<LivingEntity> foes = foes(BossTuning.ARENA);
                    Vec3 spot = foes.isEmpty() ? c.scatter(c.aim, 6) : c.ground(foes.get(random.nextInt(foes.size())).position());
                    Patterns.falling(c, spot, at + 20, c.t.size(), c.t.damage(), DamageKind.ERUPTION, BossProjectile.Look.CRYSTAL, 2, this::chill);
                });
            }
            c.at(land, () -> {
                setFlag(WINGS, false);
                setNoGravity(false);
            });
        }));
        list.add(new BossAbility("eternal_frost_aura", "cast", 22, c -> {
            c.mark(new Shape.Circle(c.origin, c.t.size()), 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.sound(ModRealm.FROST_ZONE.get(), 3, 1);
                Zone zone = c.zone(new Shape.Circle(c.origin, c.t.size()), c.t.duration(), 10000, 0, DamageKind.FROST, ParticleTypes.SNOWFLAKE, null).silent();
                // The aura walks with her: melee has to step in and out
                zone.pulse(age -> {
                    Shape.Circle aura = new Shape.Circle(c.ground(position()), c.t.size());
                    if (age % 5 == 0) {
                        c.draw(aura, false);
                        particle(ParticleTypes.SNOWFLAKE, getX(), getY(.4), getZ(), 10, c.t.size() * .5, .01);
                    }
                    if (age % 20 == 10)
                        c.harm(aura, c.t.damage(), DamageKind.FROST, this::chill);
                });
            });
        }));

        // ------------------------------------------------------------ ultimate
        list.add(new BossAbility("eternal_winter", "domain", 32, c -> {
            List<Shape> start = new ArrayList<>();
            for (int i = 0; i < c.t.count(); i++)
                start.add(new Shape.Strip(c.origin, c.turned(i * 90), BossTuning.ARENA - 4, c.t.size()));
            c.mark(new Shape.Many(start), 0, c.t.windup());
            // Four arms of blizzard turn around her: walk with them
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 1, i -> {
                List<Shape> arms = new ArrayList<>();
                for (int k = 0; k < c.t.count(); k++)
                    arms.add(new Shape.Strip(c.origin, c.turned(k * 90 + i * 1.5), BossTuning.ARENA - 4, c.t.size()));
                Shape cross = new Shape.Many(arms);
                if (i % 6 == 0) {
                    c.draw(cross, true);
                    c.burst(cross, ParticleTypes.SNOWFLAKE);
                }
                if (i % 6 == 0)
                    c.harm(cross, c.t.damage(), DamageKind.FROST, this::chill);
                if (i % 20 == 0)
                    c.sound(SoundEvents.SNOW_BREAK, 4, .5f);
            });
        }));
        list.add(new BossAbility("glacial_apocalypse", "domain", 32, c -> {
            for (int i = 0; i < c.t.count(); i++) {
                int at = i * 40;
                c.at(at, () -> {
                    LivingEntity target = c.target;
                    Vec3 spot = target != null && target.isAlive() ? c.ground(target.position()) : c.aim;
                    Patterns.falling(c, spot, at + c.t.windup(), c.t.size(), c.t.damage(), DamageKind.ERUPTION, BossProjectile.Look.ICE_LANCE, 6,
                            v -> knockAway(v, spot, 1, .6));
                    c.at(at + c.t.windup(), () -> {
                        crack(c);
                        for (int k = 0; k < 10; k++)
                            icePillar(c.scatter(spot, c.t.size()), 1 + random.nextInt(2), 120);
                    });
                });
            }
            c.hold((c.t.count() - 1) * 40 + c.t.windup());
        }));
        list.add(new BossAbility("heart_of_the_frozen_world", "domain", 32, c -> {
            List<Shape.Circle> safe = new ArrayList<>();
            List<Vec3> pillars = new ArrayList<>();
            for (int i = 0; i < c.t.count(); i++) {
                Vec3 d = c.turned(45 + i * 90);
                pillars.add(c.ground(c.origin.add(d.scale(9))));
                safe.add(new Shape.Circle(c.ground(c.origin.add(d.scale(12))), c.t.size()));
            }
            Shape.Outside world = new Shape.Outside(c.origin, BossTuning.ARENA, safe);
            c.mark(world, 0, c.t.windup());
            c.every(10, c.t.windup() - 1, 8, i -> {
                for (Shape.Circle spot : safe)
                    particle(ParticleTypes.END_ROD, spot.center().x, spot.center().y + 1, spot.center().z, 6, .6, .01);
                particle(ParticleTypes.SNOWFLAKE, getX(), getY(.6), getZ(), 30, 2, .05);
            });
            c.at(10, () -> {
                for (Vec3 p : pillars) {
                    Vec3 across = new Vec3(-(p.z - c.origin.z), 0, p.x - c.origin.x).normalize();
                    for (int k = -1; k <= 1; k++)
                        icePillar(c.ground(p.add(across.scale(k))), 4, c.t.windup() + 40);
                }
                crack(c);
            });
            // Everyone she can see outside the marked spots is hit: hide behind a pillar
            c.at(c.t.windup(), () -> {
                c.burst(world, ParticleTypes.SNOWFLAKE);
                c.sound(SoundEvents.LIGHTNING_BOLT_THUNDER, 5, 1.6f);
                for (LivingEntity v : foesIn(world))
                    if (c.sees(getEyePosition(), v) && c.hurt(v, c.t.damage(), DamageKind.FROST, null))
                        freeze(v, 40);
            });
        }));
        return list;
    }

    @Override
    protected void onPhase(int phase) {
        say("level" + phase);
        if (phase == 3 && level() instanceof ServerLevel server) {
            VoidAnchorBlock.set(server, home(), true);
        if (phase == 3)
            snow(position(), 16, 20 * 60, .35);
        }
    }

    @Override
    protected void bossTick() {
        if (phase() == 3 && tickCount % 4 == 0)
            particle(ParticleTypes.SNOWFLAKE, getX(), getY() + 4, getZ(), 4, 8, .01);
    }

    @Override
    public int defeatTicks() {
        return 70;
    }

    @Override
    protected void defeatEffect(int tick) {
        // She freezes solid and shatters
        double a = tick * .5;
        particle(ParticleTypes.SNOWFLAKE, getX() + Math.cos(a) * 2, getY() + tick * .08, getZ() + Math.sin(a) * 2, 8, .2, .01);
        if (tick % 10 == 1)
            sound(SoundEvents.GLASS_HIT, 3, .5f + tick * .012f);
        if (tick == defeatTicks()) {
            particle(impactParticle(), getX(), getY(.5), getZ(), 250, 1.5, .5);
            sound(SoundEvents.GLASS_BREAK, 5, .5f);
        }
    }
}
