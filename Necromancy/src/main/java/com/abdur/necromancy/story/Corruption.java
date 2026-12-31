package com.abdur.necromancy.story;

import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * How the broken seal shows in the Overworld: particles, sounds, a line now and then and a short mild effect. No block
 * is ever changed. Only players near the surface feel it, and each gets their own, a few packets a second at most.
 */
final class Corruption {
    /** Once a second, one chance in this of a spell of the stage's own: about every four minutes. */
    private static final int SPELL_CHANCE = 240;
    /** Lines of each stage in the language file. */
    private static final int LINES = 3;

    private Corruption() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Corruption::tick);
    }

    private static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 10 != 0 || player.isSpectator()
                || !(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !level.getGameRules().getBoolean(ModRealm.STORY_EVENTS))
            return;
        StoryData data = StoryData.of(level.getServer());
        if (data.stage <= 0 || data.restored)
            return;
        BlockPos pos = player.blockPosition();
        if (pos.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) - 8)
            return;
        int stage = Math.min(data.stage, 4);
        air(level, player, stage);
        if (player.tickCount % 20 != 0)
            return;
        RandomSource random = player.getRandom();
        if (random.nextInt(SPELL_CHANCE / 4) == 0)
            sound(player, stage);
        if (random.nextInt(SPELL_CHANCE) == 0)
            spell(player, stage);
    }

    private static void air(ServerLevel level, ServerPlayer player, int stage) {
        switch (stage) {
            case 1 -> {
                cloud(level, player, ParticleTypes.SNOWFLAKE, 8, 2, .02);
                if (!level.canSeeSky(player.blockPosition().above()))
                    cloud(level, player, ParticleTypes.WITCH, 3, 1, 0);
            }
            case 2 -> {
                cloud(level, player, ParticleTypes.CRIMSON_SPORE, 14, 3, 0);
                cloud(level, player, ParticleTypes.ASH, 10, 3, 0);
            }
            case 3 -> {
                cloud(level, player, ParticleTypes.WARPED_SPORE, 10, 2, 0);
                cloud(level, player, ParticleTypes.WITCH, 3, .5, 0);
            }
            default -> {
                cloud(level, player, ParticleTypes.REVERSE_PORTAL, 12, 1, .05);
                cloud(level, player, ParticleTypes.WHITE_ASH, 10, 3, 0);
            }
        }
    }

    private static void cloud(ServerLevel level, ServerPlayer player, ParticleOptions particle, int count, double height,
            double speed) {
        level.sendParticles(player, particle, false, player.getX(), player.getY() + height, player.getZ(), count, 7, 2, 7, speed);
    }

    private static void sound(ServerPlayer player, int stage) {
        SoundEvent sound = switch (stage) {
            case 1 -> SoundEvents.AMBIENT_SOUL_SAND_VALLEY_ADDITIONS.value();
            case 2 -> SoundEvents.NOTE_BLOCK_BASEDRUM.value();
            case 3 -> SoundEvents.WARDEN_HEARTBEAT;
            default -> SoundEvents.AMBIENT_BASALT_DELTAS_ADDITIONS.value();
        };
        player.playNotifySound(sound, SoundSource.AMBIENT, .8f, stage == 2 ? .5f : .7f);
    }

    /** A line, a louder sound and a few seconds of a mild effect. */
    private static void spell(ServerPlayer player, int stage) {
        player.sendSystemMessage(Component.translatable("story.necromancy.whisper." + stage + "." + player.getRandom().nextInt(LINES))
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        sound(player, stage);
        if (player.isCreative())
            return;
        player.addEffect(new MobEffectInstance(stage == 2 ? MobEffects.HUNGER : stage == 4 ? MobEffects.DARKNESS
                : MobEffects.MOVEMENT_SLOWDOWN, stage == 4 ? 60 : 100, 0, true, false, true));
    }
}
