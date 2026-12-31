package com.abdur.necromancy.client.arsenal;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/** A little green ghost that rises from a fallen enemy and fades. */
public class SoulGhostParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    SoulGhostParticle(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        hasPhysics = false;
        lifetime = 36;
        quadSize = .38f;
        setParticleSpeed(0, .045, 0);
        setSprite(sprites.get(0, 1));
    }

    @Override
    public void tick() {
        xo = x;
        yo = y;
        zo = z;
        if (age++ >= lifetime) {
            remove();
            return;
        }
        move(Math.sin(age * .35) * .012, yd, 0);
        setSprite(sprites.get(age / 5 % 2, 1));
        alpha = Math.min(1, (lifetime - age) / 14f);
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd) {
            return new SoulGhostParticle(level, x, y, z, sprites);
        }
    }
}
