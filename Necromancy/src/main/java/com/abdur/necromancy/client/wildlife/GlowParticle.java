package com.abdur.necromancy.client.wildlife;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/** A small light that drifts and fades. */
public class GlowParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private GlowParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites,
            float size, int life) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        hasPhysics = false;
        friction = .94f;
        lifetime = life + random.nextInt(life / 3 + 1);
        quadSize = size * (.8f + random.nextFloat() * .4f);
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            setSpriteFromAge(sprites);
            float progress = age / (float) lifetime;
            alpha = 1 - progress * progress;
        }
    }

    @Override
    public int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Provider(SpriteSet sprites, float size, int life) implements ParticleProvider<SimpleParticleType> {
        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd,
                double zd) {
            // Spread from the server arrives as speed; the flashes stay where they are
            double still = size > 1 ? 0 : 1;
            return new GlowParticle(level, x, y, z, xd * still, yd * still, zd * still, sprites, size, life);
        }
    }
}
