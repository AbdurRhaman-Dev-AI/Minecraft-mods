package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.VoidLeviathan;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.realm.RealmZone;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * The void realm's music: a loop for each level of the Leviathan's fight, and between fights the same themes played more
 * softly, by where the player is.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class VoidMusic {
    private static final double RANGE = 80;
    /** By zone (none, wilds, village, court, depths): which theme and how loud. */
    private static final int[] THEME = {0, 0, 0, 0, 1};
    private static final float[] LOUD = {0, .3f, .45f, .8f, .6f};
    private static final int HEARD = 2400, QUIET = 1800;
    private static Loop playing;
    private static int away;

    private VoidMusic() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null || game.isPaused() || game.level.getGameTime() % 10 != 0)
            return;
        int level = 0;
        int serpentLevel = 0;
        double rangeSq = RANGE * RANGE;
        double serpentRangeSq = 40.0 * 40.0;
        for (Entity entity : game.level.entitiesForRendering()) {
            if (entity instanceof VoidLeviathan boss && !boss.isEcho() && boss.isAlive() && boss.distanceToSqr(game.player) < rangeSq)
                level = Math.max(level, boss.phase());
            else if (level == 0 && entity instanceof VoidCreature serpent && serpent.serpent() && serpent.isAlive()
                    && serpent.distanceToSqr(game.player) < serpentRangeSq)
                serpentLevel = Math.max(serpentLevel, serpent.getType() == ModVoid.GOLDEN_LEVIATHAN.get() ? 2 : 1);
        }
        if (level == 0)
            level = serpentLevel;
        int theme = level - 1;
        float loud = 1;
        if (level == 0) {
            boolean here = game.level.dimension() == ModVoid.VOID_REALM
                    && System.currentTimeMillis() - RealmZone.heardAt < 5000;
            int zone = here ? RealmZone.heard : RealmZone.NONE;
            away = zone == RealmZone.WILDS ? away + 10 : 0;
            if (zone == RealmZone.NONE || away % (HEARD + QUIET) > HEARD) {
                if (playing != null)
                    playing.wanted = false;
                playing = null;
                return;
            }
            theme = THEME[zone];
            loud = LOUD[zone];
        }
        game.getMusicManager().stopPlaying();
        SoundEvent sound = ModVoid.MUSIC.get(theme).get();
        if (playing == null || playing.sound != sound || playing.isStopped()) {
            if (playing != null)
                playing.wanted = false;
            playing = new Loop(sound);
            game.getSoundManager().play(playing);
        }
        playing.loud = loud;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final SoundEvent sound;
        private boolean wanted = true;
        private float loud = 1;

        private Loop(SoundEvent sound) {
            // The jukebox slider, as for the other boss themes
            super(sound, SoundSource.RECORDS, RandomSource.create());
            this.sound = sound;
            this.looping = true;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = .05f;
        }

        @Override
        public void tick() {
            volume = !wanted ? volume - .025f : volume < loud ? Math.min(loud, volume + .025f) : Math.max(loud, volume - .025f);
            if (volume <= 0)
                stop();
        }
    }
}
