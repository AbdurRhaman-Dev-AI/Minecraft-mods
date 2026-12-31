package com.abdur.necromancy.demon;

import com.abdur.necromancy.boss.BossAbility;
import com.abdur.necromancy.boss.BossEntity;
import com.abdur.necromancy.boss.BossProjectile;
import com.abdur.necromancy.boss.BossTuning;
import com.abdur.necromancy.boss.Cast;
import com.abdur.necromancy.boss.DamageKind;
import com.abdur.necromancy.boss.Patterns;
import com.abdur.necromancy.boss.Shape;
import com.abdur.necromancy.registry.ModDemon;
import com.abdur.necromancy.registry.ModPrep;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The Supreme Commander: a great samurai who closes in quickly and chains his cuts. Red as a commander, gold and black
 * once awakened, violet as the Hell Emperor.
 */
public class DemonGeneral extends BossEntity {
    /** Share of his health the fallen souls give back each second on his own ground, unless sundered. */
    public static final float SOUL_HEALING = .006f;
    private static final ParticleOptions[] COLOURS = {
            new DustParticleOptions(new Vector3f(.95f, .05f, .08f), 1.5f),
            new DustParticleOptions(new Vector3f(1, .66f, .05f), 1.5f),
            new DustParticleOptions(new Vector3f(.66f, .14f, 1), 1.5f)};
    private static final BossEvent.BossBarColor[] BARS = {BossEvent.BossBarColor.RED, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarColor.PURPLE};
    private static final ChatFormatting[] VOICES = {ChatFormatting.RED, ChatFormatting.GOLD, ChatFormatting.DARK_PURPLE};

    public DemonGeneral(EntityType<? extends DemonGeneral> type, Level level) {
        super(type, level, BossTuning.DEMON_GENERAL, BossEvent.BossBarColor.RED);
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
    public ParticleOptions imminentMarker() {
        return ParticleTypes.FLAME;
    }

    @Override
    public ParticleOptions impactParticle() {
        return phase() == 3 ? ParticleTypes.WITCH : ParticleTypes.LAVA;
    }

    private SoundEvent voice(String what) {
        return ModDemon.voice(phase(), what);
    }

    @Override
    protected SoundEvent cueSound() {
        return voice("cast");
    }

    @Override
    protected SoundEvent ultimateSound() {
        return ModDemon.ULTIMATE.get();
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
        playSound(ModDemon.STEP.get(), 1, 1);
    }

    @Override
    protected String transformAnimation() {
        return "rage";
    }

    @Override
    protected ItemStack signatureDrop() {
        return new ItemStack(ModDemon.INFERNAL_KATANA.get());
    }

    @Override
    protected List<ItemStack> levelLoot(int level) {
        return switch (level) {
            case 1 -> List.of(new ItemStack(Items.DIAMOND, 6), new ItemStack(ModDemon.DEMON_ESSENCE.get(), 8), new ItemStack(Items.GOLDEN_APPLE, 3));
            case 2 -> List.of(new ItemStack(Items.NETHERITE_SCRAP, 3), new ItemStack(Items.DIAMOND, 10), new ItemStack(Items.GOLDEN_APPLE, 4));
            default -> List.of(new ItemStack(Items.NETHERITE_INGOT, 3), new ItemStack(Items.DIAMOND, 24),
                    new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 2));
        };
    }

    private void say(String line) {
        if (level() instanceof ServerLevel server)
            for (ServerPlayer player : server.players())
                if (player.distanceToSqr(this) < ABANDON_RANGE * ABANDON_RANGE)
                    player.sendSystemMessage(Component.translatable("dialogue.necromancy.demon_general." + line).withStyle(VOICES[phase() - 1]));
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
    protected void defeatEffect(int tick) {
        if (tick % 4 == 0)
            particle(marker(), getX(), getY(.5), getZ(), 40, 2, .05);
        if (tick % 10 == 0)
            particle(ParticleTypes.SOUL, getX(), getY(.3), getZ(), 25, 1.5, .08);
    }

    @Override
    public double extraReach() {
        return 1.5;
    }

    /** Woken from the War Banner: here the heat burns and the fallen mend him. */
    private boolean onHomeGround() {
        return bound() && !isEcho() && !isTransforming();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide || !isAlive())
            return;
        if (tickCount % 4 == 0)
            particle(marker(), getX(), getY(.35), getZ(), isEcho() ? 2 : 8, 1.6, 0);
        if (onHomeGround() && tickCount % 20 == 0) {
            List<ServerPlayer> near = ((ServerLevel) level()).getPlayers(p -> !p.isSpectator() && !p.isCreative() && p.distanceToSqr(this) < 40 * 40);
            near.forEach(p -> Heat.sear(this, p));
            if (!near.isEmpty() && getHealth() < getMaxHealth() && !hasEffect(ModPrep.SUNDERED)) {
                heal(getMaxHealth() * SOUL_HEALING);
                particle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(.7), getZ(), 12, 1.5, .02);
            }
        }
    }

    @Override
    protected float damageAgainst(LivingEntity victim) {
        return onHomeGround() ? Heat.damageFactor(victim) : 1;
    }

    // ------------------------------------------------------------------ abilities

    private void burn(LivingEntity victim) {
        victim.igniteForSeconds(3);
    }

    private void slash(Cast c) {
        c.sound(ModDemon.STRIKE.get(), 3, 1);
    }

    private Vec3 hand(Cast c) {
        return Patterns.point(c, 2, 1.8, 7);
    }

    /** A cut in an arc before him. */
    private void arcCut(Cast c, int tick, double radius, double half, float damage, DamageKind kind) {
        Shape.Sector arc = new Shape.Sector(c.origin, c.dir, radius, half, 0);
        c.strike(tick, arc, damage, kind, this::burn);
        c.at(tick, () -> slash(c));
    }

    @Override
    protected List<BossAbility> createAbilities() {
        List<BossAbility> list = new ArrayList<>();

        // ------------------------------------------------------------ normal
        list.add(new BossAbility("crimson_slash", "slash", 12, c -> arcCut(c, c.t.windup(), c.t.size(), 65, c.t.damage(), DamageKind.STRIKE)));
        list.add(new BossAbility("hellfire_blade", "slash", 12, c -> {
            arcCut(c, c.t.windup(), c.t.size() * .6, 55, c.t.damage(), DamageKind.STRIKE);
            c.at(c.t.windup(), () -> {
                for (int i = -1; i <= 1; i++)
                    Patterns.fire(c, BossProjectile.Look.BLADE, hand(c), c.origin.add(c.turned(i * 18).scale(c.t.size() + 6)).add(0, 1, 0), 1.1,
                            c.t.damage() * .6f, DamageKind.BURN).size(1.6f).onHit(this::burn).trail(ParticleTypes.FLAME).life(c.t.duration());
            });
        }));
        list.add(new BossAbility("demon_dash", "attack", 10, c -> {
            Shape.Strip path = new Shape.Strip(c.origin, c.dir, c.t.size(), 2);
            c.mark(path, 0, c.t.windup());
            c.at(c.t.windup(), () -> {
                c.burst(path);
                c.harm(path, c.t.damage(), DamageKind.STRIKE, v -> knockAway(v, c.origin, 1, .4));
                Vec3 end = safeSpot(c.ground(c.ahead(c.t.size() - 2)));
                Patterns.line(this, marker(), position().add(0, 3, 0), end.add(0, 3, 0), .7);
                leap(end, 8, .6, () -> slash(c));
            });
        }));
        list.add(new BossAbility("shadow_cleave", "slash", 12, c -> {
            arcCut(c, c.t.windup(), c.t.size(), 90, c.t.damage(), DamageKind.STRIKE);
            c.at(c.t.windup() + 1, () -> foesIn(new Shape.Sector(c.origin, c.dir, c.t.size(), 90, 0))
                    .forEach(v -> afflict(v, MobEffects.DARKNESS, 50, 0)));
        }));
        list.add(new BossAbility("infernal_cross", "slash", 12, c -> {
            double half = c.t.size();
            Shape.Strip one = new Shape.Strip(c.aim.subtract(c.turned(45).scale(half)), c.turned(45), half * 2, 1.4);
            Shape.Strip two = new Shape.Strip(c.aim.subtract(c.turned(-45).scale(half)), c.turned(-45), half * 2, 1.4);
            c.strike(c.t.windup(), one, c.t.damage(), DamageKind.BURN, this::burn);
            c.strike(c.t.windup() + 8, two, c.t.damage(), DamageKind.BURN, this::burn);
        }));
        list.add(new BossAbility("blood_moon_strike", "barrage", 16, c -> {
            Shape.Circle mark = new Shape.Circle(c.aim, c.t.size());
            c.strike(c.t.windup(), mark, c.t.damage(), DamageKind.ERUPTION, v -> shove(v, 0, .7, 0));
            c.at(c.t.windup() - 10, () -> leap(c.aim.subtract(c.dir.scale(3)), 10, 6, null));
            c.at(c.t.windup(), () -> slash(c));
        }));
        list.add(new BossAbility("soul_reaper", "slash", 12, c -> {
            Shape.Ring ring = new Shape.Ring(c.origin, 2, c.t.size());
            c.strike(c.t.windup(), ring, c.t.damage(), DamageKind.SOUL, v -> healCapped(getMaxHealth() * .01f));
            c.at(c.t.windup(), () -> slash(c));
        }));
        list.add(new BossAbility("flame_tornado", "storm", 16, c -> {
            Vec3[] at = {c.ground(c.ahead(4))};
            c.mark(new Shape.Circle(at[0], c.t.size()), 0, c.t.windup());
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 2, i -> {
                if (c.target != null && c.target.isAlive()) {
                    Vec3 way = c.target.position().subtract(at[0]).multiply(1, 0, 1);
                    if (way.lengthSqr() > 1)
                        at[0] = c.ground(at[0].add(way.normalize().scale(.35)));
                }
                for (int up = 0; up < 6; up++)
                    particle(ParticleTypes.FLAME, at[0].x, at[0].y + up * .7, at[0].z, 4, .3 + up * .25, .03);
                if (i % 10 == 0) {
                    Shape.Circle spot = new Shape.Circle(at[0], c.t.size());
                    c.draw(spot, true);
                    c.harm(spot, c.t.damage(), DamageKind.BURN, this::burn);
                }
            });
        }));
        list.add(new BossAbility("demonic_roar", "rage", 14, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            c.strike(c.t.windup(), area, c.t.damage(), DamageKind.STRIKE, v -> {
                knockAway(v, c.origin, 1.2, .4);
                afflict(v, MobEffects.WEAKNESS, 100, 0);
            });
            c.at(c.t.windup(), () -> c.sound(voice("roar"), 4, 1));
        }));
        list.add(new BossAbility("abyssal_explosion", "cast", 14, c -> {
            for (Vec3 spot : Patterns.rain(c, c.t.count(), 14))
                Patterns.falling(c, spot, c.t.windup() + random.nextInt(20), c.t.size(), c.t.damage(), DamageKind.ERUPTION,
                        BossProjectile.Look.VOID_ORB, 1.4f, this::burn);
        }));

        // ------------------------------------------------------------ special
        list.add(new BossAbility("hellfire_domain", "summon", 16, c -> {
            List<Shape.Circle> safe = Patterns.safeSpots(this, c.origin, c.t.count(), 9, 3.5, random.nextDouble() * 6);
            Shape.Outside fire = new Shape.Outside(c.origin, c.t.size(), safe);
            safe.forEach(spot -> c.mark(spot, 0, c.t.windup() + c.t.duration()));
            c.mark(fire, 0, c.t.windup());
            c.at(c.t.windup(), () -> c.zone(fire, c.t.duration(), 20, c.t.damage(), DamageKind.BURN, ParticleTypes.FLAME, this::burn));
        }));
        list.add(new BossAbility("shadow_clone", "teleport", 10, c -> {
            List<Vec3> spots = Patterns.around(c, c.aim, c.t.count(), 7, 60);
            spots.forEach(spot -> c.mark(new Shape.Strip(spot, c.aim.subtract(spot).normalize(), 9, 1.2), 0, c.t.windup()));
            c.at(c.t.windup(), () -> {
                for (Vec3 spot : spots) {
                    particle(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 3, spot.z, 60, 1.2, .02);
                    c.harm(new Shape.Strip(spot, c.aim.subtract(spot).normalize(), 9, 1.2), c.t.damage(), DamageKind.STRIKE, this::burn);
                }
                slash(c);
            });
        }));
        list.add(new BossAbility("soul_absorption", "cast", 14, c -> {
            Shape.Circle area = new Shape.Circle(c.origin, c.t.size());
            c.mark(area, 0, c.t.windup());
            interruptible(c, 60);
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 10, i -> {
                c.draw(area, true);
                for (LivingEntity v : foesIn(area))
                    if (c.sees(getEyePosition(), v) && c.hurt(v, c.t.damage(), DamageKind.SOUL, null)) {
                        Patterns.line(this, ParticleTypes.SOUL, v.position().add(0, 1, 0), position().add(0, 6, 0), .8);
                        healCapped(getMaxHealth() * .006f);
                        knockAway(v, c.origin, -.3, 0);
                    }
            });
        }));
        list.add(new BossAbility("demonic_regeneration", "rage", 14, c -> {
            // Breakable: enough damage in time stops him
            interruptible(c, 90);
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 20, i -> {
                if (!hasEffect(ModPrep.SUNDERED)) {
                    healCapped(getMaxHealth() * .012f);
                    particle(ParticleTypes.HEART, getX(), getY(.8), getZ(), 10, 2, 0);
                }
            });
        }));
        list.add(new BossAbility("infernal_meteor", "summon", 16, c -> {
            List<Vec3> spots = Patterns.rain(c, c.t.count(), 18);
            for (int i = 0; i < spots.size(); i++)
                Patterns.falling(c, spots.get(i), c.t.windup() + i * 6, c.t.size(), c.t.damage(), DamageKind.ERUPTION,
                        BossProjectile.Look.METEOR, 2.6f, this::burn);
        }));

        // ------------------------------------------------------------ ultimate
        list.add(new BossAbility("thousand_demon_blades", "barrage", 16, c -> {
            c.mark(new Shape.Circle(c.origin, 3), 0, c.t.windup());
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 5, i -> {
                for (int k = 0; k < c.t.count(); k++) {
                    double turn = 360.0 * k / c.t.count() + i * 3;
                    Vec3 from = c.origin.add(c.turned(turn).scale(2.5)).add(0, 1, 0);
                    Patterns.fire(c, BossProjectile.Look.BLADE, from, from.add(c.turned(turn).scale(8)), .75, c.t.damage(), DamageKind.STRIKE)
                            .size(1.2f).trail(marker()).life(32);
                }
                c.sound(ModDemon.SHOT.get(), 2, 1);
            });
        }));
        list.add(new BossAbility("apocalypse_execution", "slash", 12, c -> {
            // One long, clearly shown blow on whoever he has chosen: run or die
            Vec3[] at = {c.aim};
            int lock = c.t.windup() - 16;
            c.every(0, lock, 2, i -> {
                if (c.target != null && c.target.isAlive())
                    at[0] = c.ground(c.target.position());
                c.draw(new Shape.Circle(at[0], c.t.size()), false);
            });
            c.every(lock, c.t.windup(), 2, i -> c.draw(new Shape.Circle(at[0], c.t.size()), true));
            c.at(lock, () -> c.sound(SoundEvents.BELL_BLOCK, 4, .5f));
            c.at(c.t.windup() - 12, () -> leap(at[0].subtract(c.dir.scale(3)), 12, 10, null));
            c.at(c.t.windup(), () -> {
                Shape.Circle blow = new Shape.Circle(at[0], c.t.size());
                c.burst(blow);
                c.harm(blow, c.t.damage(), DamageKind.ERUPTION, this::burn);
                slash(c);
            });
        }));
        list.add(new BossAbility("eternal_hellstorm", "storm", 16, c -> {
            c.mark(new Shape.Circle(c.origin, 20), 0, c.t.windup());
            c.every(c.t.windup(), c.t.windup() + c.t.duration(), 8, i -> {
                for (Vec3 spot : Patterns.rain(c, c.t.count(), 20))
                    if (random.nextInt(3) == 0)
                        particle(ParticleTypes.FLAME, spot.x, spot.y + 5, spot.z, 8, .4, .02);
                    else {
                        Shape.Circle drop = new Shape.Circle(spot, c.t.size());
                        c.strike(c.t.windup() + i + 24, drop, c.t.damage(), DamageKind.BURN, this::burn);
                    }
            });
        }));
        return list;
    }
}
