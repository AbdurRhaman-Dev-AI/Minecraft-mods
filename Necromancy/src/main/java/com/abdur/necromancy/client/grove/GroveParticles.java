package com.abdur.necromancy.client.grove;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.grove.GroveKind;
import com.abdur.necromancy.grove.GroveRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class GroveParticles {
    @SubscribeEvent
    public static void register(RegisterParticleProvidersEvent event) {
        for (GroveKind kind : GroveKind.values())
            event.registerSpriteSet(GroveRegistry.TREES.get(kind).particle().get(), sprites ->
                    (type, level, x, y, z, dx, dy, dz) -> new Mote(level, x, y, z, dx, dy, dz, kind, sprites));
    }

    private static class Mote extends TextureSheetParticle {
        private final GroveKind kind;

        Mote(ClientLevel level, double x, double y, double z, double dx, double dy, double dz,
             GroveKind kind, SpriteSet sprites) {
            super(level, x, y, z);
            this.kind = kind;
            this.xd = dx;
            this.yd = kind == GroveKind.AURORA || kind == GroveKind.CRYSTAL ? .015 : -.025;
            this.zd = dz;
            gravity = kind == GroveKind.ECLIPSE ? .045f : 0;
            friction = .99f;
            hasPhysics = false;
            lifetime = 35 + random.nextInt(35);
            quadSize = .045f + random.nextFloat() * .055f;
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            oRoll = roll;
            roll += kind == GroveKind.SAKURA ? .065f : .025f;
            xd += Math.sin(age * .19) * .0015;
            zd += Math.cos(age * .21) * .0015;
            alpha = Math.min(1, (lifetime - age) / 12f);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return 0xF000F0;
        }
    }
}
