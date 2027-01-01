package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleOptions;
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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Emits custom fullbright glowing purple smoke and violet star sparks while holding,
 * moving, or running with the Necromancy Scythe, plus a fullbright additive 3D curved
 * purple crescent light wave + smoke burst whenever attacking or swinging.
 */
public final class ScytheVfxHandler {

    private static final ResourceLocation PURPLE_SLASH_TEX = ResourceLocation.fromNamespaceAndPath(
            NecromancyMod.MODID, "textures/misc/purple_slash_glow.png");

    public static final int SMOKE_PULSE_INTERVAL_TICKS = 20; // bold smoke plume every 1 second (20 ticks)
    private static final long SLASH_DURATION_MS = 280L;
    private static final int MAX_ACTIVE_SLASHES = 8;
    private static final double EFFECT_RADIUS_SQ = 36.0D * 36.0D;

    private static final List<ActiveSlash> ACTIVE_SLASHES = new ArrayList<>();
    private static final List<ActiveSlash> RENDER_SNAPSHOT = new ArrayList<>();
    private static final Map<UUID, Long> LAST_TRIGGER_TICK = new ConcurrentHashMap<>();
    private static volatile boolean hasActiveSlashes = false;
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

            if (player.swinging && player.swingTime <= 1 && player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())) {
                triggerSlash(player);
            }

            spawnHoldingAndMovingAura(mc, player, gameTime, rand);
        }
    }

    private static boolean isHoldingScythe(Player player) {
        return player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get())
                || player.getOffhandItem().is(ModItems.NECROMANCY_SCYTHE.get());
    }

    private static void spawnParticle(Player player, ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL) {
            return;
        }
        player.level().addParticle(particle, x, y, z, vx, vy, vz);
    }

    private static void spawnHoldingAndMovingAura(Minecraft mc, AbstractClientPlayer player, long gameTime, RandomSource rand) {
        double posDx = player.getX() - player.xo;
        double posDz = player.getZ() - player.zo;
        Vec3 dm = player.getDeltaMovement();
        double dx = Math.abs(posDx) >= Math.abs(dm.x) ? posDx : dm.x;
        double dz = Math.abs(posDz) >= Math.abs(dm.z) ? posDz : dm.z;

        double horizSpeed = Math.max(Math.hypot(posDx, posDz), Math.hypot(dm.x, dm.z));
        boolean moving = horizSpeed > 0.015D || Math.abs(dm.y) > 0.08D;
        boolean sprinting = player.isSprinting();
        boolean mainHand = player.getMainHandItem().is(ModItems.NECROMANCY_SCYTHE.get());
        float handSign = mainHand ? 1.0F : -1.0F;

        boolean pulseEverySecond = (gameTime % SMOKE_PULSE_INTERVAL_TICKS == 0);
        boolean isLocalFirstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();

        if (isLocalFirstPerson) {
            // Anchor cleanly right off the on-screen scythe blade on the right (never blocking the crosshair)
            Vec3 eye = player.getEyePosition(1.0F);
            Vec3 look = player.getViewVector(1.0F).normalize();
            Vec3 worldUp = Math.abs(look.y) > 0.94D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 right = look.cross(worldUp).normalize();
            Vec3 up = right.cross(look).normalize();

            // Continuous smooth curling wisp while holding
            if (gameTime % 3 == 0) {
                double fDist = 1.08D + rand.nextDouble() * 0.24D;
                double rDist = (0.42D + rand.nextDouble() * 0.20D) * handSign;
                double uDist = 0.06D + rand.nextDouble() * 0.28D;
                Vec3 p = eye.add(look.scale(fDist)).add(right.scale(rDist)).add(up.scale(uDist));
                spawnParticle(player, ModParticles.PURPLE_SMOKE.get(), p.x, p.y, p.z,
                        dx * 0.18D + (rand.nextDouble() - 0.5D) * 0.012D,
                        0.032D + rand.nextDouble() * 0.016D,
                        dz * 0.18D + (rand.nextDouble() - 0.5D) * 0.012D);
            }

            // Clean rhythmic 1-second plume rising off the blade tip & halo hub
            if (pulseEverySecond) {
                for (int i = 0; i < 4; i++) {
                    double fDist = 1.05D + rand.nextDouble() * 0.30D;
                    double rDist = (0.40D + rand.nextDouble() * 0.24D) * handSign;
                    double uDist = 0.06D + rand.nextDouble() * 0.32D;
                    Vec3 p = eye.add(look.scale(fDist)).add(right.scale(rDist)).add(up.scale(uDist));
                    spawnParticle(player, ModParticles.PURPLE_SMOKE.get(), p.x, p.y, p.z,
                            dx * 0.15D + (rand.nextDouble() - 0.5D) * 0.018D,
                            0.042D + rand.nextDouble() * 0.022D,
                            dz * 0.15D + (rand.nextDouble() - 0.5D) * 0.018D);
                }
                for (int i = 0; i < 3; i++) {
                    double fDist = 1.06D + rand.nextDouble() * 0.28D;
                    double rDist = (0.40D + rand.nextDouble() * 0.24D) * handSign;
                    double uDist = 0.08D + rand.nextDouble() * 0.30D;
                    Vec3 sp = eye.add(look.scale(fDist)).add(right.scale(rDist)).add(up.scale(uDist));
                    spawnParticle(player, ModParticles.PURPLE_SPARK.get(), sp.x, sp.y, sp.z,
                            (rand.nextDouble() - 0.5D) * 0.020D,
                            0.038D + rand.nextDouble() * 0.022D,
                            (rand.nextDouble() - 0.5D) * 0.020D);
                }
            }

            // Moving / Running / Sprinting: flowing purple smoke off blade + behind-player wake
            if (moving || sprinting) {
                int fpMove = sprinting ? 2 : 1;
                for (int i = 0; i < fpMove; i++) {
                    double fDist = 1.05D + rand.nextDouble() * 0.28D;
                    double rDist = (0.42D + rand.nextDouble() * 0.22D) * handSign;
                    double uDist = 0.04D + rand.nextDouble() * 0.30D;
                    Vec3 p = eye.add(look.scale(fDist)).add(right.scale(rDist)).add(up.scale(uDist));
                    spawnParticle(player, ModParticles.PURPLE_SMOKE.get(), p.x, p.y, p.z,
                            dx * 0.12D + (rand.nextDouble() - 0.5D) * 0.014D,
                            0.035D + rand.nextDouble() * 0.020D,
                            dz * 0.12D + (rand.nextDouble() - 0.5D) * 0.014D);
                }
                if (gameTime % 2 == 0) {
                    double fDist = 1.08D + rand.nextDouble() * 0.24D;
                    double rDist = (0.44D + rand.nextDouble() * 0.20D) * handSign;
                    double uDist = 0.06D + rand.nextDouble() * 0.28D;
                    Vec3 sp = eye.add(look.scale(fDist)).add(right.scale(rDist)).add(up.scale(uDist));
                    spawnParticle(player, ModParticles.PURPLE_SPARK.get(), sp.x, sp.y, sp.z,
                            (rand.nextDouble() - 0.5D) * 0.018D, 0.035D, (rand.nextDouble() - 0.5D) * 0.018D);
                }
                // Trailing wake behind player (stays behind camera view cleanly)
                double wakeX = player.getX() - dx * 2.2D + (rand.nextDouble() - 0.5D) * 0.50D;
                double wakeY = player.getY() + 0.55D + rand.nextDouble() * 0.85D;
                double wakeZ = player.getZ() - dz * 2.2D + (rand.nextDouble() - 0.5D) * 0.50D;
                spawnParticle(player, ModParticles.PURPLE_SMOKE.get(), wakeX, wakeY, wakeZ,
                        -dx * 0.22D, 0.032D + rand.nextDouble() * 0.020D, -dz * 0.22D);
            }
        } else {
            // World/Third-Person aura, 1-second plume, & moving trail (F5 and other players)
            double bodyYawRad = Math.toRadians(player.yBodyRot);
            double sideX = -Math.cos(bodyYawRad) * 0.48D * handSign;
            double sideZ = -Math.sin(bodyYawRad) * 0.48D * handSign;
            double fwdX = -Math.sin(bodyYawRad) * 0.44D;
            double fwdZ = Math.cos(bodyYawRad) * 0.44D;

            double scytheX = player.getX() + sideX + fwdX;
            double scytheY = player.getY() + 1.55D + (moving ? 0.12D : 0.0D);
            double scytheZ = player.getZ() + sideZ + fwdZ;

            if (gameTime % 3 == 0) {
                spawnParticle(player, ModParticles.PURPLE_SMOKE.get(),
                        scytheX + (rand.nextDouble() - 0.5D) * 0.34D,
                        scytheY + (rand.nextDouble() - 0.5D) * 0.42D,
                        scytheZ + (rand.nextDouble() - 0.5D) * 0.34D,
                        -dx * 0.18D, 0.034D, -dz * 0.18D);
            }

            if (pulseEverySecond) {
                for (int i = 0; i < 5; i++) {
                    spawnParticle(player, ModParticles.PURPLE_SMOKE.get(),
                            scytheX + (rand.nextDouble() - 0.5D) * 0.50D,
                            player.getY() + 1.20D + rand.nextDouble() * 1.00D,
                            scytheZ + (rand.nextDouble() - 0.5D) * 0.50D,
                            -dx * 0.18D + (rand.nextDouble() - 0.5D) * 0.018D,
                            0.044D + rand.nextDouble() * 0.025D,
                            -dz * 0.18D + (rand.nextDouble() - 0.5D) * 0.018D);
                }
                for (int i = 0; i < 4; i++) {
                    spawnParticle(player, ModParticles.PURPLE_SPARK.get(),
                            scytheX + (rand.nextDouble() - 0.5D) * 0.50D,
                            player.getY() + 1.25D + rand.nextDouble() * 0.95D,
                            scytheZ + (rand.nextDouble() - 0.5D) * 0.50D,
                            (rand.nextDouble() - 0.5D) * 0.022D,
                            0.040D + rand.nextDouble() * 0.025D,
                            (rand.nextDouble() - 0.5D) * 0.022D);
                }
            }

            if (moving || sprinting) {
                int count = sprinting ? 3 : 2;
                for (int i = 0; i < count; i++) {
                    double trailFrac = 0.55D + i * 0.55D;
                    double px = player.getX() + sideX * 0.5D - dx * trailFrac + (rand.nextDouble() - 0.5D) * 0.50D;
                    double py = player.getY() + 0.50D + rand.nextDouble() * 1.20D;
                    double pz = player.getZ() + sideZ * 0.5D - dz * trailFrac + (rand.nextDouble() - 0.5D) * 0.50D;

                    spawnParticle(player, ModParticles.PURPLE_SMOKE.get(), px, py, pz,
                            -dx * 0.24D + (rand.nextDouble() - 0.5D) * 0.016D,
                            0.032D + rand.nextDouble() * 0.022D,
                            -dz * 0.24D + (rand.nextDouble() - 0.5D) * 0.016D);
                }
                spawnParticle(player, rand.nextInt(3) == 0 ? ParticleTypes.WITCH : ModParticles.PURPLE_SPARK.get(),
                        scytheX - dx * 0.7D + (rand.nextDouble() - 0.5D) * 0.38D,
                        scytheY + (rand.nextDouble() - 0.5D) * 0.40D,
                        scytheZ - dz * 0.7D + (rand.nextDouble() - 0.5D) * 0.38D,
                        -dx * 0.18D, 0.036D, -dz * 0.18D);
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

        double tiltRad = Math.toRadians(flipSlashAngle ? -32.0D : 30.0D);
        flipSlashAngle = !flipSlashAngle;
        double cos = Math.cos(tiltRad);
        double sin = Math.sin(tiltRad);
        Vec3 arcRight = right.scale(cos).add(up.scale(sin)).normalize();
        Vec3 arcUp = right.scale(-sin).add(up.scale(cos)).normalize();

        Vec3 origin = player.getEyePosition(1.0F).add(look.scale(0.30D)).add(0.0D, -0.18D, 0.0D);

        synchronized (ACTIVE_SLASHES) {
            if (ACTIVE_SLASHES.size() >= MAX_ACTIVE_SLASHES) {
                ACTIVE_SLASHES.removeFirst();
            }
            ACTIVE_SLASHES.add(new ActiveSlash(origin, look, arcRight, arcUp, Util.getMillis(), SLASH_DURATION_MS));
            hasActiveSlashes = true;
        }

        // Sweep crisp glowing purple smoke & violet star sparks across the attack arc
        RandomSource rand = player.level().random;
        int steps = 12;
        double halfArc = Math.toRadians(76.0D);
        for (int i = 0; i < steps; i++) {
            double t = i / (double) (steps - 1);
            double theta = -halfArc + t * (2.0D * halfArc);
            Vec3 radialDir = look.scale(Math.cos(theta)).add(arcRight.scale(Math.sin(theta))).normalize();
            double radius = 1.65D + (rand.nextDouble() - 0.5D) * 0.35D;
            Vec3 p = origin.add(radialDir.scale(radius)).add(arcUp.scale((rand.nextDouble() - 0.5D) * 0.25D));

            spawnParticle(player, ModParticles.PURPLE_SMOKE.get(),
                    p.x, p.y, p.z,
                    radialDir.x * 0.06D, 0.038D + rand.nextDouble() * 0.022D, radialDir.z * 0.06D);

            if (i % 2 == 0) {
                spawnParticle(player, ModParticles.PURPLE_SPARK.get(),
                        p.x, p.y, p.z,
                        radialDir.x * 0.08D, 0.035D, radialDir.z * 0.08D);
            }
            if (i % 4 == 0) {
                spawnParticle(player, ParticleTypes.WITCH, p.x, p.y, p.z, 0.0D, 0.045D, 0.0D);
            }
        }
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !hasActiveSlashes) {
            return;
        }
        long now = Util.getMillis();
        RENDER_SNAPSHOT.clear();
        synchronized (ACTIVE_SLASHES) {
            Iterator<ActiveSlash> it = ACTIVE_SLASHES.iterator();
            while (it.hasNext()) {
                if (now - it.next().startMs() > SLASH_DURATION_MS) {
                    it.remove();
                }
            }
            if (ACTIVE_SLASHES.isEmpty()) {
                hasActiveSlashes = false;
                return;
            }
            RENDER_SNAPSHOT.addAll(ACTIVE_SLASHES);
        }

        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        Matrix4f mat = poseStack.last().pose();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        // Fullbright additive glow compatible with Sodium, ImmediatelyFast, and Vanilla
        RenderType renderType = RenderType.eyes(PURPLE_SLASH_TEX);
        VertexConsumer consumer = bufferSource.getBuffer(renderType);

        for (ActiveSlash slash : RENDER_SNAPSHOT) {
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
        int color = FastColor.ARGB32.color(alpha, 255, 220, 255);

        float outerRadius = 1.65F + progress * 0.75F;
        float width = 0.78F * (1.0F - 0.30F * progress);
        float innerRadius = Math.max(0.50F, outerRadius - width);
        float wallHalfHeight = 0.28F * (1.0F - 0.25F * progress);

        int segments = 22;
        double halfArc = Math.toRadians(78.0D);
        double sweepProgress = Math.min(1.0D, progress * 1.65D);
        int maxSeg = Math.max(3, (int) Math.ceil(segments * sweepProgress));

        double oxx = slash.origin().x, oxy = slash.origin().y, oxz = slash.origin().z;
        double fx = slash.forward().x, fy = slash.forward().y, fz = slash.forward().z;
        double rx = slash.arcRight().x, ry = slash.arcRight().y, rz = slash.arcRight().z;
        double ux = slash.arcUp().x, uy = slash.arcUp().y, uz = slash.arcUp().z;
        float unx = (float) ux, uny = (float) uy, unz = (float) uz;
        double midR = outerRadius - 0.14D;

        for (int s = 0; s < maxSeg; s++) {
            float u0 = s / (float) segments;
            float u1 = (s + 1) / (float) segments;
            double a0 = -halfArc + u0 * (2.0D * halfArc);
            double a1 = -halfArc + u1 * (2.0D * halfArc);
            double c0 = Math.cos(a0), s0 = Math.sin(a0);
            double c1 = Math.cos(a1), s1 = Math.sin(a1);

            double d0x = fx * c0 + rx * s0, d0y = fy * c0 + ry * s0, d0z = fz * c0 + rz * s0;
            double d1x = fx * c1 + rx * s1, d1y = fy * c1 + ry * s1, d1z = fz * c1 + rz * s1;

            emitDoubleQuad(mat, consumer,
                    (float) (oxx + d0x * outerRadius), (float) (oxy + d0y * outerRadius), (float) (oxz + d0z * outerRadius), u0, 0.0F,
                    (float) (oxx + d1x * outerRadius), (float) (oxy + d1y * outerRadius), (float) (oxz + d1z * outerRadius), u1, 0.0F,
                    (float) (oxx + d1x * innerRadius), (float) (oxy + d1y * innerRadius), (float) (oxz + d1z * innerRadius), u1, 1.0F,
                    (float) (oxx + d0x * innerRadius), (float) (oxy + d0y * innerRadius), (float) (oxz + d0z * innerRadius), u0, 1.0F,
                    color, unx, uny, unz);

            double w0x = oxx + d0x * midR, w0y = oxy + d0y * midR, w0z = oxz + d0z * midR;
            double w1x = oxx + d1x * midR, w1y = oxy + d1y * midR, w1z = oxz + d1z * midR;
            double hx = ux * wallHalfHeight, hy = uy * wallHalfHeight, hz = uz * wallHalfHeight;

            emitDoubleQuad(mat, consumer,
                    (float) (w0x + hx), (float) (w0y + hy), (float) (w0z + hz), u0, 0.0F,
                    (float) (w1x + hx), (float) (w1y + hy), (float) (w1z + hz), u1, 0.0F,
                    (float) (w1x - hx), (float) (w1y - hy), (float) (w1z - hz), u1, 1.0F,
                    (float) (w0x - hx), (float) (w0y - hy), (float) (w0z - hz), u0, 1.0F,
                    color, (float) d0x, (float) d0y, (float) d0z);
        }
    }

    private static void emitDoubleQuad(
            Matrix4f mat,
            VertexConsumer consumer,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int color,
            float nx, float ny, float nz
    ) {
        emitSlashVert(mat, consumer, x0, y0, z0, u0, v0, color, nx, ny, nz);
        emitSlashVert(mat, consumer, x1, y1, z1, u1, v1, color, nx, ny, nz);
        emitSlashVert(mat, consumer, x2, y2, z2, u2, v2, color, nx, ny, nz);
        emitSlashVert(mat, consumer, x3, y3, z3, u3, v3, color, nx, ny, nz);

        emitSlashVert(mat, consumer, x3, y3, z3, u3, v3, color, -nx, -ny, -nz);
        emitSlashVert(mat, consumer, x2, y2, z2, u2, v2, color, -nx, -ny, -nz);
        emitSlashVert(mat, consumer, x1, y1, z1, u1, v1, color, -nx, -ny, -nz);
        emitSlashVert(mat, consumer, x0, y0, z0, u0, v0, color, -nx, -ny, -nz);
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
            hasActiveSlashes = false;
        }
        LAST_TRIGGER_TICK.clear();
    }
}
