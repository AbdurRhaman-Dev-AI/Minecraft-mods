package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles client-side animated purple smoke, glowing purple light aura when holding/running
 * with the Necromancy Scythe, and a fullbright 3D curved purple crescent slash arc on attack/swing.
 */
public final class ScytheVfxHandler {

    private static final ResourceLocation PURPLE_SLASH_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/misc/purple_slash_glow.png");

    private static final DustColorTransitionOptions PURPLE_SMOKE_DARK = new DustColorTransitionOptions(
            new Vector3f(0.38F, 0.06F, 0.62F),
            new Vector3f(0.12F, 0.02F, 0.22F),
            1.65F
    );
    private static final DustColorTransitionOptions PURPLE_SMOKE_MID = new DustColorTransitionOptions(
            new Vector3f(0.62F, 0.14F, 0.92F),
            new Vector3f(0.24F, 0.04F, 0.38F),
            1.45F
    );
    private static final DustColorTransitionOptions PURPLE_LIGHT_GLOW = new DustColorTransitionOptions(
            new Vector3f(0.96F, 0.78F, 1.0F),
            new Vector3f(0.70F, 0.14F, 1.0F),
            1.15F
    );
    private static final DustColorTransitionOptions SLASH_CORE_GLOW = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.90F, 1.0F),
            new Vector3f(0.78F, 0.18F, 1.0F),
            1.35F
    );

    private static final long SLASH_DURATION_MS = 260L;
    private static final int MAX_ACTIVE_SLASHES = 16;
    private static final double EFFECT_RADIUS_SQ = 36.0D * 36.0D;

    private static final List<ActiveSlash> ACTIVE_SLASHES = new ArrayList<>();
    private static final Map<UUID, Long> LAST_TRIGGER_TICK = new ConcurrentHashMap<>();
    private static boolean flipSlashAngle = false;

    private record ActiveSlash(
            Vec3 origin,
            Vec3 forward,
            Vec3 arcRight,
            Vec3 arcUp,
            long startMs,
            long durationMs
    ) {
    }

    private ScytheVfxHandler() {
    }

    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) {
            return;
        }
        if (mc.player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())) {
            triggerSlash(mc.player);
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            return;
        }

        long gameTime = mc.level.getGameTime();
        RandomSource rand = mc.level.random;

        for (AbstractClientPlayer player : mc.level.players()) {
            if (player.isSpectator() || !isHoldingScythe(player)) {
                continue;
            }
            if (player != mc.player && player.distanceToSqr(mc.player) > EFFECT_RADIUS_SQ) {
                continue;
            }

            if (player.swinging && player.swingTime == 1 && player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())) {
                triggerSlash(player);
            }

            spawnHoldingAndMovingAura(player, gameTime, rand);
        }
    }

    private static boolean isHoldingScythe(Player player) {
        return player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())
                || player.getOffhandItem().is(ModItems.NECROMANCY_SCYTHE.get());
    }

    private static void spawnHoldingAndMovingAura(AbstractClientPlayer player, long gameTime, RandomSource rand) {
        double dx = player.getX() - player.xo;
        double dz = player.getZ() - player.zo;
        double horizSpeed = Math.hypot(dx, dz);
        boolean moving = horizSpeed > 0.02D;
        boolean sprinting = player.isSprinting();

        boolean mainHand = player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get());
        float handSign = mainHand ? 1.0F : -1.0F;
        double bodyYawRad = Math.toRadians(player.yBodyRot);
        double sideX = -Math.cos(bodyYawRad) * 0.42D * handSign;
        double sideZ = -Math.sin(bodyYawRad) * 0.42D * handSign;
        double fwdX = -Math.sin(bodyYawRad) * 0.36D;
        double fwdZ = Math.cos(bodyYawRad) * 0.36D;

        double scytheX = player.getX() + sideX + fwdX;
        double scytheY = player.getY() + 1.25D + (moving ? 0.10D : 0.0D);
        double scytheZ = player.getZ() + sideZ + fwdZ;

        // Idle: gentle rising purple smoke + glowing purple light sparks around the blade
        if (gameTime % 2 == 0) {
            DustColorTransitionOptions smoke = rand.nextBoolean() ? PURPLE_SMOKE_DARK : PURPLE_SMOKE_MID;
            player.level().addParticle(
                    smoke,
                    scytheX + (rand.nextDouble() - 0.5D) * 0.32D,
                    scytheY + (rand.nextDouble() - 0.5D) * 0.36D,
                    scytheZ + (rand.nextDouble() - 0.5D) * 0.32D,
                    -dx * 0.35D, 0.025D + rand.nextDouble() * 0.02D, -dz * 0.35D
            );
            player.level().addParticle(
                    PURPLE_LIGHT_GLOW,
                    scytheX + (rand.nextDouble() - 0.5D) * 0.28D,
                    scytheY + (rand.nextDouble() - 0.5D) * 0.28D,
                    scytheZ + (rand.nextDouble() - 0.5D) * 0.28D,
                    0.0D, 0.02D, 0.0D
            );
        }

        // Moving / Running / Sprinting: flowing trail of purple smoke & glowing violet light behind the scythe & player
        if (moving || sprinting) {
            int count = sprinting ? 3 : 2;
            for (int i = 0; i < count; i++) {
                double trailFrac = 0.45D + i * 0.55D;
                double px = scytheX - dx * trailFrac + (rand.nextDouble() - 0.5D) * 0.40D;
                double py = scytheY - 0.15D + rand.nextDouble() * 0.50D;
                double pz = scytheZ - dz * trailFrac + (rand.nextDouble() - 0.5D) * 0.40D;

                DustColorTransitionOptions smokeOpt = (i % 2 == 0) ? PURPLE_SMOKE_DARK : PURPLE_SMOKE_MID;
                player.level().addParticle(
                        smokeOpt,
                        px, py, pz,
                        -dx * 0.45D + (rand.nextDouble() - 0.5D) * 0.02D,
                        0.015D + rand.nextDouble() * 0.025D,
                        -dz * 0.45D + (rand.nextDouble() - 0.5D) * 0.02D
                );
            }
            if (sprinting || gameTime % 2 == 0) {
                player.level().addParticle(
                        rand.nextInt(3) == 0 ? ParticleTypes.WITCH : PURPLE_LIGHT_GLOW,
                        scytheX - dx * 0.6D + (rand.nextDouble() - 0.5D) * 0.35D,
                        scytheY + (rand.nextDouble() - 0.5D) * 0.35D,
                        scytheZ - dz * 0.6D + (rand.nextDouble() - 0.5D) * 0.35D,
                        -dx * 0.3D, 0.03D, -dz * 0.3D
                );
            }
        }
    }

    public static void triggerSlash(AbstractClientPlayer player) {
        if (player.level() == null) {
            return;
        }
        long nowTick = player.level().getGameTime();
        Long lastTick = LAST_TRIGGER_TICK.get(player.getUUID());
        if (lastTick != null && nowTick - lastTick <= 1L) {
            return;
        }
        LAST_TRIGGER_TICK.put(player.getUUID(), nowTick);

        Vec3 look = player.getViewVector(1.0F).normalize();
        Vec3 worldUp = Math.abs(look.y) > 0.94D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = look.cross(worldUp).normalize();
        Vec3 up = right.cross(look).normalize();

        double tiltRad = Math.toRadians(flipSlashAngle ? -28.0D : 26.0D);
        flipSlashAngle = !flipSlashAngle;
        double cos = Math.cos(tiltRad);
        double sin = Math.sin(tiltRad);
        Vec3 arcRight = right.scale(cos).add(up.scale(sin)).normalize();
        Vec3 arcUp = right.scale(-sin).add(up.scale(cos)).normalize();

        Vec3 origin = player.getEyePosition(1.0F).add(look.scale(0.35D)).add(0.0D, -0.14D, 0.0D);

        synchronized (ACTIVE_SLASHES) {
            if (ACTIVE_SLASHES.size() >= MAX_ACTIVE_SLASHES) {
                ACTIVE_SLASHES.removeFirst();
            }
            ACTIVE_SLASHES.add(new ActiveSlash(origin, look, arcRight, arcUp, Util.getMillis(), SLASH_DURATION_MS));
        }

        // Sweep glowing purple light & purple smoke particles along the curved blade slash arc
        RandomSource rand = player.level().random;
        int steps = 14;
        double halfArc = Math.toRadians(76.0D);
        for (int i = 0; i < steps; i++) {
            double t = i / (double) (steps - 1);
            double theta = -halfArc + t * (2.0D * halfArc);
            Vec3 radialDir = look.scale(Math.cos(theta)).add(arcRight.scale(Math.sin(theta))).normalize();
            double radius = 1.65D + (rand.nextDouble() - 0.5D) * 0.25D;
            Vec3 p = origin.add(radialDir.scale(radius));

            player.level().addParticle(
                    i % 2 == 0 ? SLASH_CORE_GLOW : PURPLE_LIGHT_GLOW,
                    p.x, p.y, p.z,
                    radialDir.x * 0.08D, 0.02D, radialDir.z * 0.08D
            );
            if (i % 2 == 0) {
                player.level().addParticle(
                        PURPLE_SMOKE_MID,
                        p.x, p.y, p.z,
                        radialDir.x * 0.05D, 0.03D, radialDir.z * 0.05D
                );
            }
            if (i % 4 == 0) {
                player.level().addParticle(ParticleTypes.WITCH, p.x, p.y, p.z, 0.0D, 0.04D, 0.0D);
            }
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        long now = Util.getMillis();
        List<ActiveSlash> snapshot;
        synchronized (ACTIVE_SLASHES) {
            Iterator<ActiveSlash> it = ACTIVE_SLASHES.iterator();
            while (it.hasNext()) {
                if (now - it.next().startMs() > SLASH_DURATION_MS) {
                    it.remove();
                }
            }
            if (ACTIVE_SLASHES.isEmpty()) {
                return;
            }
            snapshot = new ArrayList<>(ACTIVE_SLASHES);
        }

        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        Matrix4f mat = poseStack.last().pose();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        RenderType renderType = RenderType.entityTranslucentEmissive(PURPLE_SLASH_TEX, false);
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        for (ActiveSlash slash : snapshot) {
            float progress = Mth.clamp((now - slash.startMs()) / (float) slash.durationMs(), 0.0F, 1.0F);
            renderSlashArc(mat, consumer, slash, progress);
        }

        poseStack.popPose();
        bufferSource.endBatch(renderType);
    }

    private static void renderSlashArc(Matrix4f mat, VertexConsumer consumer, ActiveSlash slash, float progress) {
        float fade = Mth.sin(progress * (float) Math.PI);
        int alpha = Mth.clamp(Math.round(fade * 255.0F), 0, 255);
        if (alpha <= 4) {
            return;
        }
        int color = FastColor.ARGB32.color(alpha, 240, 175, 255);

        float outerRadius = 1.60F + progress * 0.78F;
        float width = 0.64F * (1.0F - 0.35F * progress);
        float innerRadius = Math.max(0.45F, outerRadius - width);

        int segments = 20;
        double halfArc = Math.toRadians(78.0D);
        // Sweep leading edge quickly across the crescent
        double sweepProgress = Math.min(1.0D, progress * 1.45D);
        int maxSeg = Math.max(2, (int) Math.ceil(segments * sweepProgress));

        Vec3 ox = slash.origin();
        Vec3 fwd = slash.forward();
        Vec3 right = slash.arcRight();
        Vec3 up = slash.arcUp();
        float nx = (float) up.x;
        float ny = (float) up.y;
        float nz = (float) up.z;

        for (int s = 0; s < maxSeg; s++) {
            float u0 = s / (float) segments;
            float u1 = (s + 1) / (float) segments;
            double a0 = -halfArc + u0 * (2.0D * halfArc);
            double a1 = -halfArc + u1 * (2.0D * halfArc);

            Vec3 dir0 = fwd.scale(Math.cos(a0)).add(right.scale(Math.sin(a0)));
            Vec3 dir1 = fwd.scale(Math.cos(a1)).add(right.scale(Math.sin(a1)));

            double out0x = ox.x + dir0.x * outerRadius;
            double out0y = ox.y + dir0.y * outerRadius;
            double out0z = ox.z + dir0.z * outerRadius;

            double in0x = ox.x + dir0.x * innerRadius;
            double in0y = ox.y + dir0.y * innerRadius;
            double in0z = ox.z + dir0.z * innerRadius;

            double out1x = ox.x + dir1.x * outerRadius;
            double out1y = ox.y + dir1.y * outerRadius;
            double out1z = ox.z + dir1.z * outerRadius;

            double in1x = ox.x + dir1.x * innerRadius;
            double in1y = ox.y + dir1.y * innerRadius;
            double in1z = ox.z + dir1.z * innerRadius;

            // Top face quad
            emitSlashVert(mat, consumer, (float) out0x, (float) out0y, (float) out0z, u0, 0.0F, color, nx, ny, nz);
            emitSlashVert(mat, consumer, (float) out1x, (float) out1y, (float) out1z, u1, 0.0F, color, nx, ny, nz);
            emitSlashVert(mat, consumer, (float) in1x, (float) in1y, (float) in1z, u1, 1.0F, color, nx, ny, nz);
            emitSlashVert(mat, consumer, (float) in0x, (float) in0y, (float) in0z, u0, 1.0F, color, nx, ny, nz);

            // Underside face quad so the slash crescent is visible from below & behind
            emitSlashVert(mat, consumer, (float) in0x, (float) in0y, (float) in0z, u0, 1.0F, color, -nx, -ny, -nz);
            emitSlashVert(mat, consumer, (float) in1x, (float) in1y, (float) in1z, u1, 1.0F, color, -nx, -ny, -nz);
            emitSlashVert(mat, consumer, (float) out1x, (float) out1y, (float) out1z, u1, 0.0F, color, -nx, -ny, -nz);
            emitSlashVert(mat, consumer, (float) out0x, (float) out0y, (float) out0z, u0, 0.0F, color, -nx, -ny, -nz);
        }
    }

    private static void emitSlashVert(
            Matrix4f mat,
            VertexConsumer consumer,
            float x,
            float y,
            float z,
            float u,
            float v,
            int color,
            float nx,
            float ny,
            float nz
    ) {
        consumer.addVertex(mat, x, y, z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(nx, ny, nz);
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        synchronized (ACTIVE_SLASHES) {
            ACTIVE_SLASHES.clear();
        }
        LAST_TRIGGER_TICK.clear();
    }
}
