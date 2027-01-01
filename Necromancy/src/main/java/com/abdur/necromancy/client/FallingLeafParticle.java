package com.abdur.necromancy.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.util.Mth;

/**
 * Lightweight ambient falling leaf particle tinted to match its source tree canopy.
 * Uses normal world lighting so leaves blend naturally into forest shadows and sunlight.
 */
public class FallingLeafParticle extends TextureSheetParticle {

    private final float baseAlpha;
    private final float swayFreq;
    private final float swayAmp;
    private final float swayPhase;
    private final float spinSpeed;

    protected FallingLeafParticle(
            ClientLevel level,
            double x,
            double y,
            double z,
            double xd,
            double yd,
            double zd,
            ColorParticleOption option,
            SpriteSet sprites
    ) {
        super(level, x, y, z, xd, yd, zd);
        this.pickSprite(sprites);
        this.rCol = option.getRed();
        this.gCol = option.getGreen();
        this.bCol = option.getBlue();
        this.baseAlpha = 0.88F + this.random.nextFloat() * 0.12F;
        this.alpha = 0.0F;
        this.quadSize = 0.085F + this.random.nextFloat() * 0.045F;
        this.lifetime = 90 + this.random.nextInt(60);
        this.hasPhysics = true;

        this.xd = (this.random.nextDouble() - 0.5D) * 0.015D;
        this.yd = -0.022D - this.random.nextDouble() * 0.012D;
        this.zd = (this.random.nextDouble() - 0.5D) * 0.015D;

        this.swayFreq = 0.08F + this.random.nextFloat() * 0.06F;
        this.swayAmp = 0.0045F + this.random.nextFloat() * 0.0045F;
        this.swayPhase = this.random.nextFloat() * Mth.TWO_PI;
        this.roll = this.random.nextFloat() * Mth.TWO_PI;
        this.oRoll = this.roll;
        this.spinSpeed = (this.random.nextBoolean() ? 1.0F : -1.0F) * (0.04F + this.random.nextFloat() * 0.05F);
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.oRoll = this.roll;

        if (this.age++ >= this.lifetime) {
            this.remove();
            return;
        }

        if (this.onGround) {
            this.xd *= 0.6D;
            this.zd *= 0.6D;
            this.yd = 0.0D;
            // Skip full VoxelShape collision once a fallen leaf has come to rest
            if (Math.abs(this.xd) + Math.abs(this.zd) > 1.0E-4D) {
                this.move(this.xd, this.yd, this.zd);
            }
        } else {
            float sway = Mth.sin(this.age * this.swayFreq + this.swayPhase) * this.swayAmp;
            this.xd = this.xd * 0.94D + sway;
            this.zd = this.zd * 0.94D + Mth.cos(this.age * this.swayFreq * 0.8F + this.swayPhase) * this.swayAmp * 0.7D;
            this.yd = Mth.clamp(this.yd - 0.0006D, -0.032D, -0.014D);
            this.roll += this.spinSpeed;
            this.move(this.xd, this.yd, this.zd);
        }

        int remaining = this.lifetime - this.age;
        if (this.age < 8) {
            this.alpha = this.baseAlpha * (this.age / 8.0F);
        } else if (remaining < 18) {
            this.alpha = this.baseAlpha * (remaining / 18.0F);
        } else {
            this.alpha = this.baseAlpha;
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<ColorParticleOption> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(
                ColorParticleOption type,
                ClientLevel level,
                double x,
                double y,
                double z,
                double xd,
                double yd,
                double zd
        ) {
            return new FallingLeafParticle(level, x, y, z, xd, yd, zd, type, this.sprites);
        }
    }
}
