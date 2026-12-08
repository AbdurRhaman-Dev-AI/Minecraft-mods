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
 * Fullbright curling, billowing purple glowing smoke particle for the Necromancy Scythe.
 */
public class PurpleSmokeParticle extends TextureSheetParticle {

    private final SpriteSet sprites;
    private final float baseSize;
    private final float spinSpeed;
    private final float curlPhase;

    protected PurpleSmokeParticle(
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
        this.friction = 0.95F;
        this.lifetime = 24 + this.random.nextInt(13);
        this.baseSize = 0.30F + this.random.nextFloat() * 0.16F;
        this.quadSize = this.baseSize * 0.85F;
        this.roll = this.random.nextFloat() * ((float) Math.PI * 2.0F);
        this.oRoll = this.roll;
        this.spinSpeed = (this.random.nextFloat() - 0.5F) * 0.14F;
        this.curlPhase = this.random.nextFloat() * 6.283F;
        this.rCol = 1.0F;
        this.gCol = 1.0F;
        this.bCol = 1.0F;
        this.alpha = 0.98F;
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
        // Strong upward buoyancy + organic curling tendrils rising high into open view
        this.xd += Math.sin(this.age * 0.35D + this.curlPhase) * 0.0028D;
        this.zd += Math.cos(this.age * 0.32D + this.curlPhase) * 0.0028D;
        this.yd += 0.0055D;
        this.move(this.xd, this.yd, this.zd);
        this.xd *= this.friction;
        this.yd *= 0.97F;
        this.zd *= this.friction;

        this.oRoll = this.roll;
        this.roll += this.spinSpeed;
        this.quadSize = this.baseSize * (0.85F + 1.05F * Mth.sqrt(progress));
        this.alpha = progress < 0.68F ? 0.98F : Mth.clamp(0.98F * (1.0F - (progress - 0.68F) / 0.32F), 0.0F, 0.98F);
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
            return new PurpleSmokeParticle(level, x, y, z, xd, yd, zd, this.sprites);
        }
    }
}
