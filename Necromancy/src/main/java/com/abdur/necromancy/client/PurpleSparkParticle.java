package com.abdur.necromancy.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * Fullbright glowing white-violet 4-point star spark particle emitted around the Necromancy Scythe.
 */
public class PurpleSparkParticle extends TextureSheetParticle {

    private final SpriteSet sprites;
    private final float baseSize;

    protected PurpleSparkParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xd,
            double yd,
            double zd,
            SpriteSet sprites
    ) {
        super(level, x, y, z, xd, yd, zd);
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.friction = 0.92F;
        this.lifetime = 12 + this.random.nextInt(8);
        this.baseSize = 0.08F + this.random.nextFloat() * 0.045F;
        this.quadSize = this.baseSize;
        this.rCol = 1.0F;
        this.gCol = 1.0F;
        this.bCol = 1.0F;
        this.alpha = 1.0F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }
        float progress = this.age / (float) this.lifetime;
        this.yd += 0.0024D;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= this.friction;
        this.yd *= 0.95F;
        this.zd *= this.friction;

        this.quadSize = this.baseSize * (1.0F - 0.55F * progress);
        this.alpha = Mth.clamp(1.0F - progress * progress, 0.0F, 1.0F);
        this.setSpriteFromAge(this.sprites);
    }

    @Override
    public int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                SimpleParticleType type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xd,
                double yd,
                double zd
        ) {
            return new PurpleSparkParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
