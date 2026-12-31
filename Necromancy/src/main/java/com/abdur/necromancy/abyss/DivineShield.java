package com.abdur.necromancy.abyss;

import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.realm.VoidSites;
import com.abdur.necromancy.registry.ModVoid;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * The Golden Leviathan's last gift. Once it has been beaten, its light takes one blow that would have killed, in the
 * last level of the fight with the Void Leviathan: once for each such fight.
 */
final class DivineShield {
    private static final String GIVEN = "necromancy_divine_shield", SPENT = "necromancy_divine_shield_spent";
    private static final double REACH = 96;
    private static final int HOLDS = 100;
    private static final DustParticleOptions AMBER = new DustParticleOptions(new Vector3f(1, .75f, .15f), 1.8f);

    private DivineShield() {
    }

    private static boolean golden(ServerLevel level) {
        return level.getServer().overworld() != null && VoidSites.won(level) >= 2;
    }

    /** The words of the gift, the first time a traveller is in the void after the Golden one has fallen. */
    static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 23
                || !(player.level() instanceof ServerLevel level) || level.dimension() != ModVoid.VOID_REALM
                || player.isSpectator() || !golden(level))
            return;
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.getBoolean(GIVEN))
            return;
        kept.putBoolean(GIVEN, true);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
        for (int i = 1; i <= 3; i++)
            player.sendSystemMessage(Component.translatable("dialogue.necromancy.abyss.gift." + i).withStyle(ChatFormatting.GOLD));
        sphere(level, player);
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1, 1.2f);
    }

    static void save(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)
                || event.getNewDamage() < player.getHealth() || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return;
        List<VoidLeviathan> fights = level.getEntitiesOfClass(VoidLeviathan.class, player.getBoundingBox().inflate(REACH),
                boss -> boss.isAlive() && boss.finalLevel());
        if (fights.isEmpty() || !golden(level))
            return;
        VoidLeviathan boss = fights.get(0);
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (kept.hasUUID(SPENT) && kept.getUUID(SPENT).equals(boss.getUUID()))
            return;
        kept.putUUID(SPENT, boss.getUUID());
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);

        event.setNewDamage(0);
        player.setHealth(Math.max(player.getHealth(), player.getMaxHealth() / 2));
        shelter(player);
        // Luma and any other companion at their side stands within the same light
        for (RealmCreature friend : level.getEntitiesOfClass(RealmCreature.class, player.getBoundingBox().inflate(12),
                c -> c.isAlive() && player.getUUID().equals(c.owner())))
            shelter(friend);
        // The flare throws the great serpent back and leaves its heart open
        boss.stagger();
        sphere(level, player);
        level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 120, .5, .8, .5, .4);
        level.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1, 1.2f);
        level.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2, .8f);
        player.connection.send(new ClientboundSetTitleTextPacket(
                Component.translatable("title.necromancy.divine_shield").withStyle(ChatFormatting.GOLD)));
        player.sendSystemMessage(Component.translatable("dialogue.necromancy.abyss.shield").withStyle(ChatFormatting.GOLD));
    }

    private static void shelter(LivingEntity who) {
        List.copyOf(who.getActiveEffects()).stream()
                .filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                .forEach(e -> who.removeEffect(e.getEffect()));
        who.clearFire();
        who.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, HOLDS, 4));
        who.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, HOLDS * 2, 0));
    }

    /** A dome of six-sided facets about the traveller. */
    private static void sphere(ServerLevel level, ServerPlayer player) {
        for (int ring = -2; ring <= 2; ring++) {
            double tilt = ring * Math.PI / 6, r = Math.cos(tilt) * 2.2, y = player.getY() + 1 + Math.sin(tilt) * 2.2;
            for (int side = 0; side < 6; side++) {
                double a = Math.PI / 3 * side + (ring & 1) * Math.PI / 6, b = a + Math.PI / 3;
                for (int i = 0; i < 6; i++) {
                    double t = i / 6.0;
                    level.sendParticles(AMBER, player.getX() + r * (Math.cos(a) * (1 - t) + Math.cos(b) * t), y,
                            player.getZ() + r * (Math.sin(a) * (1 - t) + Math.sin(b) * t), 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
