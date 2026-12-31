package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.boss.FrostQueen;
import com.abdur.necromancy.realm.RealmZone;
import com.abdur.necromancy.registry.ModRealm;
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
 * The Frost realm's music: one loop per level during the Queen's fight, and between fights the same themes played more
 * softly, by where the player is.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class FrostMusic {
    private static final double RANGE = 64;
    private static Loop playing;
    private static int away;
    /** By zone (wilds, village, castle, depths): which theme and how loud. */
    private static final int[] THEME = {0, 0, 0, 0, 1};
    private static final float[] LOUD = {0, .3f, .45f, .8f, .55f};
    private static final int HEARD = 2400, QUIET = 1800;

    private FrostMusic() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (game.level == null || game.player == null || game.isPaused() || game.level.getGameTime() % 10 != 0)
            return;
        int level = 0;
        double rangeSq = RANGE * RANGE;
        // Each realm has its own themes; its boss and its zones share them
        boolean demon = game.level.dimension() == com.abdur.necromancy.registry.ModDemon.DEMON_REALM;
        for (Entity entity : game.level.entitiesForRendering())
            if (entity instanceof FrostQueen queen && !queen.isEcho() && queen.isAlive() && queen.distanceToSqr(game.player) < rangeSq)
                level = Math.max(level, queen.phase());
            else if (entity instanceof com.abdur.necromancy.demon.DemonGeneral general && !general.isEcho() && general.isAlive()
                    && general.distanceToSqr(game.player) < rangeSq) {
                level = Math.max(level, general.phase());
                demon = true;
            }
        int theme = level - 1;
        float loud = 1;
        if (level == 0) {
            boolean fresh = System.currentTimeMillis() - RealmZone.heardAt < 5000
                    && game.level.dimension() == ModRealm.FROST_REALM;
            int zone = fresh ? RealmZone.heard : RealmZone.NONE;
            // Out in the wilds the theme comes and goes, so that silence and wind have their turn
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
        SoundEvent sound = (demon ? com.abdur.necromancy.registry.ModDemon.MUSIC : ModRealm.MUSIC).get(theme).get();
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
            // The jukebox slider: many players keep the game's own music off and should still hear the fight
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
