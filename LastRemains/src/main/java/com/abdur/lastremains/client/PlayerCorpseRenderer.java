package com.abdur.lastremains.client;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.animation.CorpseAnimation;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.config.CorpseConfig;
import com.abdur.lastremains.data.CorpseData;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import org.joml.Matrix4f;

/**
 * Renders each {@link PlayerCorpseEntity} with the dead player's real Minecraft skin
 * (classic Steve or slim Alex arms), grounded death poses, smooth falling animation,
 * equipped armor layers, and 3-stage decay visuals. Uses Minecraft's native skin manager
 * and {@link ResolvableProfile} caching so offline players' skins resolve automatically.
 */
public final class PlayerCorpseRenderer extends EntityRenderer<PlayerCorpseEntity> {
    private static final ResourceLocation SKELETON_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
    private static final ResourceLocation SOUL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "textures/entity/corpse_soul.png");
    private static final ResourceLocation SOUL_RUNE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "textures/entity/soul_rune_circle.png");
    private static final ResourceLocation SOUL_RIBBON_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "textures/entity/soul_ribbon.png");
    private static final int DECAYED_TINT = FastColor.ARGB32.color(255, 178, 198, 152);
    private static final int FRESH_TINT = 0xFFFFFFFF;

    private static final Map<UUID, CompletableFuture<ResolvableProfile>> RESOLVED_CACHE = new ConcurrentHashMap<>();

    private final CorpseModel classicModel;
    private final CorpseModel slimModel;
    private final HumanoidModel<?> skeletonModel;
    private final HumanoidModel<?> innerArmor;
    private final HumanoidModel<?> outerArmor;
    private final CorpseSoulModel soulModel;

    public PlayerCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.classicModel = new CorpseModel(context.bakeLayer(CorpseModel.CLASSIC_LAYER));
        this.slimModel = new CorpseModel(context.bakeLayer(CorpseModel.SLIM_LAYER));
        this.skeletonModel = new HumanoidModel<>(context.bakeLayer(CorpseModel.SKELETON_LAYER));
        this.innerArmor = new HumanoidModel<>(context.bakeLayer(CorpseModel.ARMOR_INNER_LAYER));
        this.outerArmor = new HumanoidModel<>(context.bakeLayer(CorpseModel.ARMOR_OUTER_LAYER));
        this.soulModel = new CorpseSoulModel(context.bakeLayer(CorpseSoulModel.SOUL_LAYER));
        this.shadowRadius = 0.65F;
    }

    @Override
    public void render(
            PlayerCorpseEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);

        int stage = entity.getDecayStage();
        CorpsePose pose = entity.getClientPose();
        float settle = CorpseConfig.isDeathAnimationEnabled()
                ? CorpseAnimation.getSettleProgress(entity.getAnimTicks(), partialTick)
                : 1.0F;
        float clampedSettle = Mth.clamp(settle, 0.0F, 1.0F);

        PlayerSkin skin = resolveSkin(entity.getClientOwnerUuid(), entity.getClientOwnerName(), entity.getClientProfile());
        boolean useSlim = stage < CorpseData.STAGE_SKELETON
                && (skin.model() == PlayerSkin.Model.SLIM || entity.isClientSlimModel());
        CorpseModel model = useSlim ? slimModel : classicModel;

        ResourceLocation bodyTex = stage >= CorpseData.STAGE_SKELETON ? SKELETON_TEXTURE : skin.texture();
        int tint = stage == CorpseData.STAGE_DECAYED ? DECAYED_TINT : FRESH_TINT;

        poseStack.pushPose();
        // Rotate to player's facing yaw at death
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entity.getClientDeathYaw()));

        // Apply ground transform based on pose and settling animation
        applyGroundTransform(poseStack, pose, clampedSettle);

        // Minecraft entity model coordinate flip (Y-down)
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.501F, 0.0F);

        model.applyPose(pose, clampedSettle);

        if (stage >= CorpseData.STAGE_SKELETON) {
            // Use dedicated 64x32 model so vanilla skeleton.png UVs map accurately
            model.copyPoseTo(skeletonModel);
            skeletonModel.setAllVisible(true);
            skeletonModel.hat.visible = false;
            VertexConsumer skelConsumer = buffer.getBuffer(RenderType.entityCutoutNoCull(SKELETON_TEXTURE));
            skeletonModel.renderToBuffer(poseStack, skelConsumer, packedLight, OverlayTexture.NO_OVERLAY, FRESH_TINT);
        } else {
            model.setAllVisible(true);
            VertexConsumer bodyConsumer = buffer.getBuffer(RenderType.entityTranslucent(bodyTex));
            model.renderToBuffer(poseStack, bodyConsumer, packedLight, OverlayTexture.NO_OVERLAY, tint);
        }

        // Render equipped armor layers in all stages (stays visible over skeleton too!)
        if (CorpseConfig.isArmorRenderingEnabled()) {
            renderArmor(entity, model, poseStack, buffer, packedLight);
        }

        poseStack.popPose();

        // Render floating animated soul, ground rune circle, ribbons, wisps & mist column in upright world space
        renderSoulEffects(entity, partialTick, clampedSettle, stage, poseStack, buffer);
    }

    private void renderSoulEffects(
            PlayerCorpseEntity entity,
            float partialTick,
            float emerge,
            int stage,
            PoseStack poseStack,
            MultiBufferSource buffer
    ) {
        if (emerge <= 0.01F) {
            return;
        }
        float age = entity.tickCount + partialTick;
        boolean hasItems = entity.hasClientItems();
        boolean blocked = isProtectedFromLocalViewer(entity);

        int soulColor;
        int runeAlpha;
        if (!hasItems) {
            // Looted but unburied: calm pale lavender-blue signaling ready to bury
            soulColor = FastColor.ARGB32.color(170, 189, 208, 255);
            runeAlpha = 145;
        } else if (blocked) {
            // Owner-protected from local viewer: warm aqua-gold tint
            soulColor = FastColor.ARGB32.color(225, 234, 247, 196);
            runeAlpha = 200;
        } else if (stage >= CorpseData.STAGE_DECAYED) {
            // Decayed / skeleton: mystic cyan-violet tint
            soulColor = FastColor.ARGB32.color(225, 192, 222, 255);
            runeAlpha = 210;
        } else {
            // Fresh with loot: vibrant glowing cyan-blue
            soulColor = FastColor.ARGB32.color(230, 214, 252, 255);
            runeAlpha = 230;
        }

        if (CorpseConfig.isSoulRuneCircleEnabled()) {
            renderRuneCircle(poseStack, buffer, age, emerge, soulColor, runeAlpha);
        }
        if (CorpseConfig.isAnimatedSoulEnabled()) {
            renderFloatingSoul(entity, poseStack, buffer, age, emerge, soulColor);
            renderSwirlingRibbons(poseStack, buffer, age, emerge, hasItems, blocked);
            renderOrbitingWisps(poseStack, buffer, age, emerge, soulColor);
        }
        if (CorpseConfig.isSoulMistBeamEnabled() && hasItems) {
            renderSoulMistColumn(poseStack, buffer, age, emerge, soulColor);
        }
    }

    private static boolean isProtectedFromLocalViewer(PlayerCorpseEntity entity) {
        Minecraft mc = Minecraft.getInstance();
        Player viewer = mc.player;
        if (viewer == null || viewer.getUUID().equals(entity.getClientOwnerUuid())) {
            return false;
        }
        CorpseConfig.AccessMode mode = CorpseConfig.getAccessMode();
        if (mode == CorpseConfig.AccessMode.PUBLIC) {
            return false;
        }
        if (mode == CorpseConfig.AccessMode.OWNER_ONLY) {
            return true;
        }
        if (mode == CorpseConfig.AccessMode.TEAM_OR_OWNER) {
            return viewer.getTeam() == null
                    || entity.level().getScoreboard().getPlayersTeam(entity.getClientOwnerName()) != viewer.getTeam();
        }
        long elapsed = Math.max(0L, entity.level().getGameTime() - entity.getClientDeathGameTime());
        return elapsed < (long) CorpseConfig.getLootProtectionSeconds() * 20L;
    }

    private void renderRuneCircle(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float age,
            float emerge,
            int tintColor,
            int baseAlpha
    ) {
        float pulse = 0.94F + Mth.sin(age * 0.08F) * 0.06F;
        float radius = 0.95F * emerge * pulse;
        int r = FastColor.ARGB32.red(tintColor);
        int g = FastColor.ARGB32.green(tintColor);
        int b = FastColor.ARGB32.blue(tintColor);
        int a = Mth.clamp((int) (baseAlpha * emerge), 0, 255);

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.035F, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 0.9F));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SOUL_RUNE_TEXTURE));

        // Top face & bottom face so visible from any angle
        addDoubleSidedQuad(vc, pose, mat,
                -radius, 0.0F, -radius, 0.0F, 0.0F,
                -radius, 0.0F, radius, 0.0F, 1.0F,
                radius, 0.0F, radius, 1.0F, 1.0F,
                radius, 0.0F, -radius, 1.0F, 0.0F,
                r, g, b, a, 0.0F, 1.0F, 0.0F);
        poseStack.popPose();
    }

    private void renderFloatingSoul(
            PlayerCorpseEntity entity,
            PoseStack poseStack,
            MultiBufferSource buffer,
            float age,
            float emerge,
            int tintColor
    ) {
        float bob = Mth.sin(age * 0.085F) * 0.14F;
        float floatY = Mth.lerp(emerge, 0.35F, 1.18F) + bob * emerge;
        float scale = 0.85F * emerge;

        // Softly turn horizontally to face the viewer camera
        Vec3 camPos = this.entityRenderDispatcher.camera.getPosition();
        double dx = camPos.x - entity.getX();
        double dz = camPos.z - entity.getZ();
        float yawDeg = (float) (Mth.atan2(dx, dz) * (180.0D / Math.PI));

        poseStack.pushPose();
        poseStack.translate(0.0F, floatY, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(yawDeg + 180.0F));
        poseStack.scale(-scale, -scale, scale);
        poseStack.translate(0.0F, -0.75F, 0.0F);

        soulModel.animate(age);
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SOUL_TEXTURE));
        soulModel.renderToBuffer(poseStack, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tintColor);
        poseStack.popPose();
    }

    private void renderSwirlingRibbons(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float age,
            float emerge,
            boolean hasItems,
            boolean blocked
    ) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SOUL_RIBBON_TEXTURE));
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();
        int segments = 14;
        float halfWidth = 0.085F * emerge;
        float alphaScale = hasItems ? 0.92F : 0.62F;

        for (int ribbon = 0; ribbon < 2; ribbon++) {
            float phaseOffset = ribbon * (float) Math.PI;
            float baseSpin = age * 0.055F * (ribbon == 0 ? 1.0F : -0.82F) + phaseOffset;

            for (int i = 0; i < segments; i++) {
                float t0 = i / (float) segments;
                float t1 = (i + 1) / (float) segments;

                float ang0 = baseSpin + t0 * (float) (Math.PI * 2.15D);
                float ang1 = baseSpin + t1 * (float) (Math.PI * 2.15D);

                float r0 = Mth.lerp(Mth.sin(t0 * (float) Math.PI), 0.38F, 0.58F) * emerge;
                float r1 = Mth.lerp(Mth.sin(t1 * (float) Math.PI), 0.38F, 0.58F) * emerge;

                float y0 = Mth.lerp(t0, 0.45F, 1.85F) + Mth.sin(age * 0.085F + t0 * 1.4F) * 0.06F;
                float y1 = Mth.lerp(t1, 0.45F, 1.85F) + Mth.sin(age * 0.085F + t1 * 1.4F) * 0.06F;

                float x0 = Mth.cos(ang0) * r0;
                float z0 = Mth.sin(ang0) * r0;
                float x1 = Mth.cos(ang1) * r1;
                float z1 = Mth.sin(ang1) * r1;

                float endFade0 = Mth.sin(t0 * (float) Math.PI);
                float endFade1 = Mth.sin(t1 * (float) Math.PI);
                int a0 = Mth.clamp((int) (215 * endFade0 * emerge * alphaScale), 0, 255);
                int a1 = Mth.clamp((int) (215 * endFade1 * emerge * alphaScale), 0, 255);

                // Violet at bottom -> bright cyan at top (or soft aqua-gold if protected)
                int red0 = blocked ? (int) Mth.lerp(t0, 140, 234) : (int) Mth.lerp(t0, 130, 82);
                int grn0 = blocked ? (int) Mth.lerp(t0, 225, 247) : (int) Mth.lerp(t0, 88, 244);
                int blu0 = blocked ? (int) Mth.lerp(t0, 175, 196) : 255;

                int red1 = blocked ? (int) Mth.lerp(t1, 140, 234) : (int) Mth.lerp(t1, 130, 82);
                int grn1 = blocked ? (int) Mth.lerp(t1, 225, 247) : (int) Mth.lerp(t1, 88, 244);
                int blu1 = blocked ? (int) Mth.lerp(t1, 175, 196) : 255;

                // Front side
                vc.addVertex(mat, x0, y0 - halfWidth, z0).setColor(red0, grn0, blu0, a0).setUv(t0, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                vc.addVertex(mat, x0, y0 + halfWidth, z0).setColor(red0, grn0, blu0, a0).setUv(t0, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                vc.addVertex(mat, x1, y1 + halfWidth, z1).setColor(red1, grn1, blu1, a1).setUv(t1, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
                vc.addVertex(mat, x1, y1 - halfWidth, z1).setColor(red1, grn1, blu1, a1).setUv(t1, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);

                // Back side
                vc.addVertex(mat, x1, y1 - halfWidth, z1).setColor(red1, grn1, blu1, a1).setUv(t1, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
                vc.addVertex(mat, x1, y1 + halfWidth, z1).setColor(red1, grn1, blu1, a1).setUv(t1, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
                vc.addVertex(mat, x0, y0 + halfWidth, z0).setColor(red0, grn0, blu0, a0).setUv(t0, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
                vc.addVertex(mat, x0, y0 - halfWidth, z0).setColor(red0, grn0, blu0, a0).setUv(t0, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, -1.0F, 0.0F);
            }
        }
    }

    private void renderOrbitingWisps(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float age,
            float emerge,
            int tintColor
    ) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SOUL_TEXTURE));
        int r = FastColor.ARGB32.red(tintColor);
        int g = FastColor.ARGB32.green(tintColor);
        int b = FastColor.ARGB32.blue(tintColor);
        int a = Mth.clamp((int) (FastColor.ARGB32.alpha(tintColor) * emerge), 0, 255);
        float size = 0.14F * emerge;

        for (int i = 0; i < 4; i++) {
            float angle = age * (0.048F + (i % 2) * 0.015F) + i * ((float) Math.PI * 0.5F);
            float radius = (0.58F + (i % 2) * 0.14F) * emerge;
            float wy = 0.85F + (i * 0.23F) + Mth.sin(age * 0.13F + i * 1.7F) * 0.14F;
            float wx = Mth.cos(angle) * radius;
            float wz = Mth.sin(angle) * radius;

            poseStack.pushPose();
            poseStack.translate(wx, wy, wz);
            poseStack.mulPose(this.entityRenderDispatcher.cameraOrientation());
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();

            // Sample dedicated 16x16 wisp sprite at (48..64, 48..64) -> UV 0.75..1.0
            addDoubleSidedQuad(vc, pose, mat,
                    -size, -size, 0.0F, 0.75F, 1.0F,
                    size, -size, 0.0F, 1.0F, 1.0F,
                    size, size, 0.0F, 1.0F, 0.75F,
                    -size, size, 0.0F, 0.75F, 0.75F,
                    r, g, b, a, 0.0F, 0.0F, 1.0F);
            poseStack.popPose();
        }
    }

    private void renderSoulMistColumn(
            PoseStack poseStack,
            MultiBufferSource buffer,
            float age,
            float emerge,
            int tintColor
    ) {
        VertexConsumer vc = buffer.getBuffer(RenderType.entityTranslucentEmissive(SOUL_RIBBON_TEXTURE));
        int r = FastColor.ARGB32.red(tintColor);
        int g = FastColor.ARGB32.green(tintColor);
        int b = FastColor.ARGB32.blue(tintColor);
        int baseAlpha = Mth.clamp((int) (55 * emerge * (0.88F + Mth.sin(age * 0.06F) * 0.12F)), 0, 255);
        float bottomW = 0.24F * emerge;
        float topW = 0.08F * emerge;
        float y0 = 0.25F;
        float y1 = 4.6F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(age * 0.35F));
        for (int i = 0; i < 2; i++) {
            PoseStack.Pose pose = poseStack.last();
            Matrix4f mat = pose.pose();
            // Front
            vc.addVertex(mat, -bottomW, y0, 0.0F).setColor(r, g, b, baseAlpha).setUv(0.2F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            vc.addVertex(mat, bottomW, y0, 0.0F).setColor(r, g, b, baseAlpha).setUv(0.8F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            vc.addVertex(mat, topW, y1, 0.0F).setColor(r, g, b, 0).setUv(0.8F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            vc.addVertex(mat, -topW, y1, 0.0F).setColor(r, g, b, 0).setUv(0.2F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, 1.0F);
            // Back
            vc.addVertex(mat, -topW, y1, 0.0F).setColor(r, g, b, 0).setUv(0.2F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, -1.0F);
            vc.addVertex(mat, topW, y1, 0.0F).setColor(r, g, b, 0).setUv(0.8F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, -1.0F);
            vc.addVertex(mat, bottomW, y0, 0.0F).setColor(r, g, b, baseAlpha).setUv(0.8F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, -1.0F);
            vc.addVertex(mat, -bottomW, y0, 0.0F).setColor(r, g, b, baseAlpha).setUv(0.2F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0.0F, 0.0F, -1.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
        poseStack.popPose();
    }

    private static void addDoubleSidedQuad(
            VertexConsumer vc, PoseStack.Pose pose, Matrix4f mat,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3,
            int r, int g, int b, int a,
            float nx, float ny, float nz
    ) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);

        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, -nx, -ny, -nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, -nx, -ny, -nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, -nx, -ny, -nz);
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, -nx, -ny, -nz);
    }

    private void applyGroundTransform(PoseStack poseStack, CorpsePose pose, float settle) {
        // After scale(-1, -1, 1) the face points toward -Z, so XP +90 lies face-up on back
        // and XP -90 lies face-down. Y=0.26 clears the ground plane cleanly without clipping.
        switch (pose) {
            case BACK_DEATH -> {
                poseStack.translate(0.0F, Mth.lerp(settle, 0.0F, 0.26F), Mth.lerp(settle, 0.0F, -0.72F));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(settle, 0.0F, 90.0F)));
            }
            case FACE_DOWN -> {
                poseStack.translate(0.0F, Mth.lerp(settle, 0.0F, 0.26F), Mth.lerp(settle, 0.0F, 0.72F));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(settle, 0.0F, -90.0F)));
            }
            case SIDE_DEATH -> {
                poseStack.translate(Mth.lerp(settle, 0.0F, 0.12F), Mth.lerp(settle, 0.0F, 0.28F), Mth.lerp(settle, 0.0F, -0.58F));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(settle, 0.0F, 90.0F)));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(settle, 0.0F, 72.0F)));
            }
            case KNEELING_DEATH -> {
                poseStack.translate(0.0F, Mth.lerp(settle, 0.0F, -0.02F), 0.0F);
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(settle, 0.0F, 18.0F)));
            }
            case COMBAT_DEATH -> {
                poseStack.translate(0.0F, Mth.lerp(settle, 0.0F, 0.26F), Mth.lerp(settle, 0.0F, -0.75F));
                poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(settle, 0.0F, 90.0F)));
                poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(settle, 0.0F, -18.0F)));
            }
        }
    }

    private void renderArmor(
            PlayerCorpseEntity entity,
            CorpseModel bodyModel,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight
    ) {
        ItemStack[] eq = entity.getClientEquipment(); // 0=feet, 1=legs, 2=chest, 3=head
        EquipmentSlot[] slots = {EquipmentSlot.FEET, EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD};
        for (int i = 0; i < 4; i++) {
            ItemStack stack = eq[i];
            if (!(stack.getItem() instanceof ArmorItem armorItem)) {
                continue;
            }
            EquipmentSlot slot = slots[i];
            if (armorItem.getEquipmentSlot() != slot) {
                continue;
            }
            boolean isInner = (slot == EquipmentSlot.LEGS);
            HumanoidModel<?> armorModel = isInner ? innerArmor : outerArmor;
            bodyModel.copyPoseTo(armorModel);
            setArmorVisibility(armorModel, slot);

            for (ArmorMaterial.Layer layer : armorItem.getMaterial().value().layers()) {
                ResourceLocation tex = ClientHooks.getArmorTexture(entity, stack, layer, isInner, slot);
                int color = layer.dyeable()
                        ? FastColor.ARGB32.opaque(DyedItemColor.getOrDefault(stack, -6265536))
                        : 0xFFFFFFFF;
                VertexConsumer vc = buffer.getBuffer(RenderType.armorCutoutNoCull(tex));
                armorModel.renderToBuffer(poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY, color);
            }
        }
    }

    private static void setArmorVisibility(HumanoidModel<?> model, EquipmentSlot slot) {
        model.setAllVisible(false);
        switch (slot) {
            case HEAD -> {
                model.head.visible = true;
                model.hat.visible = true;
            }
            case CHEST -> {
                model.body.visible = true;
                model.rightArm.visible = true;
                model.leftArm.visible = true;
            }
            case LEGS -> {
                model.body.visible = true;
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            case FEET -> {
                model.rightLeg.visible = true;
                model.leftLeg.visible = true;
            }
            default -> {
            }
        }
    }

    /**
     * Resolves a player's skin using Minecraft's built-in SkinManager and cached async
     * {@link ResolvableProfile} resolution, falling back safely to the UUID's default skin.
     */
    public static PlayerSkin resolveSkin(UUID uuid, String name, ResolvableProfile profile) {
        Minecraft mc = Minecraft.getInstance();
        if (uuid == null) {
            return DefaultPlayerSkin.get(new UUID(0L, 0L));
        }
        GameProfile gp = profile != null ? profile.gameProfile() : new GameProfile(uuid, name != null ? name : "Unknown");
        if (profile != null && !profile.isResolved()) {
            CompletableFuture<ResolvableProfile> future = RESOLVED_CACHE.computeIfAbsent(uuid, k -> profile.resolve());
            if (future.isCompletedExceptionally()) {
                RESOLVED_CACHE.remove(uuid, future);
            } else if (future.isDone()) {
                ResolvableProfile resolved = future.getNow(null);
                if (resolved != null && resolved.gameProfile() != null) {
                    gp = resolved.gameProfile();
                }
            }
        }
        return mc.getSkinManager().getInsecureSkin(gp);
    }

    @Override
    public ResourceLocation getTextureLocation(PlayerCorpseEntity entity) {
        if (entity.getDecayStage() >= CorpseData.STAGE_SKELETON) {
            return SKELETON_TEXTURE;
        }
        return resolveSkin(entity.getClientOwnerUuid(), entity.getClientOwnerName(), entity.getClientProfile()).texture();
    }
}
