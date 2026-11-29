package com.abdur.godtrades5050.client;

import com.abdur.godtrades5050.RicardoEntity;
import com.abdur.godtrades5050.RicardoRegistry;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

/**
 * Positional looping DotA music attached to Ricardo Milos (audible within 25 blocks).
 * Stops immediately if Ricardo dies or despawns.
 */
public class RicardoSoundInstance extends AbstractTickableSoundInstance {

    // Range = 16 * volume = 25.0 blocks (combined with 0.32x normalized OGG so it isn't too loud)
    private static final float VOLUME_25_BLOCKS = 25.0F / 16.0F;

    private final RicardoEntity ricardo;

    public RicardoSoundInstance(RicardoEntity ricardo) {
        super(RicardoRegistry.RICARDO_DOTA.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
        this.ricardo = ricardo;
        this.looping = true;
        this.delay = 0;
        this.volume = VOLUME_25_BLOCKS;
        this.pitch = 1.0F;
        this.attenuation = Attenuation.LINEAR;
        this.x = ricardo.getX();
        this.y = ricardo.getY();
        this.z = ricardo.getZ();
    }

    @Override
    public boolean canPlaySound() {
        return !this.ricardo.isRemoved() && this.ricardo.isAlive();
    }

    @Override
    public void tick() {
        if (this.ricardo.isRemoved() || !this.ricardo.isAlive()) {
            this.stop();
            return;
        }
        this.x = this.ricardo.getX();
        this.y = this.ricardo.getY();
        this.z = this.ricardo.getZ();
    }
}
