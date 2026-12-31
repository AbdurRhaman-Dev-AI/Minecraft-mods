package com.abdur.necromancy.arsenal;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What a full Inferno or Knight set does. The Necro set has its own powers in {@link SoulCombat}. */
public final class SetBonus {
    /** Chance that a melee attacker is punished by the armor. */
    public static final float REVENGE_CHANCE = .25f;
    private static final int CHECK_EVERY = 40;

    private SetBonus() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SetBonus::onTick);
        NeoForge.EVENT_BUS.addListener(SetBonus::onHurt);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % CHECK_EVERY == 0) {
            Theme theme = NecroArmor.set(player);
            if (theme != null)
                apply(player, theme);
        }
    }

    public static void apply(ServerPlayer player, Theme theme) {
        boolean weak = player.getHealth() < player.getMaxHealth() / 2;
        switch (theme) {
            case INFERNO -> {
                player.setTicksFrozen(0);
                give(player, MobEffects.FIRE_RESISTANCE);
                give(player, MobEffects.REGENERATION);
            }
            case SHADOW -> give(player, MobEffects.NIGHT_VISION);
            case CRIMSON -> {
                if (weak)
                    give(player, MobEffects.DAMAGE_BOOST);
            }
            case FROST -> {
                player.setTicksFrozen(0);
                give(player, MobEffects.DAMAGE_RESISTANCE);
                give(player, MobEffects.FIRE_RESISTANCE);
            }
            case VENOM -> {
                player.removeEffect(MobEffects.POISON);
                give(player, MobEffects.JUMP);
            }
            case ROYAL -> {
                give(player, MobEffects.LUCK);
                give(player, MobEffects.DIG_SPEED);
            }
            case SERAPH -> {
                if (!player.isShiftKeyDown() && !player.isFallFlying())
                    give(player, MobEffects.SLOW_FALLING, 50);
                if (weak)
                    give(player, MobEffects.REGENERATION);
            }
            default -> {
            }
        }
    }

    /** Night vision flickers below ten seconds, so the effects last longer than the time between two checks. */
    private static void give(ServerPlayer player, Holder<MobEffect> effect) {
        give(player, effect, effect == MobEffects.NIGHT_VISION ? 260 : 100);
    }

    private static void give(ServerPlayer player, Holder<MobEffect> effect, int ticks) {
        player.addEffect(new MobEffectInstance(effect, ticks, 0, true, false, true));
    }

    private static void onHurt(LivingDamageEvent.Post event) {
        LivingEntity wearer = event.getEntity();
        if (event.getNewDamage() <= 0 || !(wearer.level() instanceof ServerLevel) || !(event.getSource().getDirectEntity() instanceof LivingEntity attacker) || attacker == wearer)
            return;
        Theme theme = NecroArmor.set(wearer);
        if (theme != null && theme != Theme.NECRO && wearer.getRandom().nextFloat() < REVENGE_CHANCE)
            revenge(wearer, attacker, theme);
    }

    public static void revenge(LivingEntity wearer, LivingEntity attacker, Theme theme) {
        switch (theme) {
            case INFERNO -> attacker.igniteForSeconds(4);
            case SHADOW -> attacker.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60), wearer);
            case CRIMSON -> wearer.heal(2);
            case FROST -> attacker.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2), wearer);
            case VENOM -> attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 80), wearer);
            case ROYAL -> attacker.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80), wearer);
            case SERAPH -> attacker.knockback(1.2, wearer.getX() - attacker.getX(), wearer.getZ() - attacker.getZ());
            default -> {
            }
        }
        ((ServerLevel) wearer.level()).sendParticles(theme.spark(), attacker.getX(), attacker.getY(.6), attacker.getZ(), 10, .3, .4, .3, .04);
    }
}
