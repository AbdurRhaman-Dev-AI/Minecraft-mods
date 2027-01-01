package com.abdur.lastremains.client;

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
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.neoforge.client.ClientHooks;

/**
 * Renders each {@link PlayerCorpseEntity} with the dead player's real Minecraft skin
 * (classic Steve or slim Alex arms), grounded death poses, smooth falling animation,
 * equipped armor layers, and 3-stage decay visuals. Uses Minecraft's native skin manager
 * and {@link ResolvableProfile} caching so offline players' skins resolve automatically.
 */
public final class PlayerCorpseRenderer extends EntityRenderer<PlayerCorpseEntity> {
    private static final ResourceLocation SKELETON_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/skeleton/skeleton.png");
    private static final int DECAYED_TINT = FastColor.ARGB32.color(255, 178, 198, 152);
    private static final int FRESH_TINT = 0xFFFFFFFF;

    private static final Map<UUID, CompletableFuture<ResolvableProfile>> RESOLVED_CACHE = new ConcurrentHashMap<>();

    private final CorpseModel classicModel;
    private final CorpseModel slimModel;
    private final HumanoidModel<?> skeletonModel;
    private final HumanoidModel<?> innerArmor;
    private final HumanoidModel<?> outerArmor;

    public PlayerCorpseRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.classicModel = new CorpseModel(context.bakeLayer(CorpseModel.CLASSIC_LAYER));
        this.slimModel = new CorpseModel(context.bakeLayer(CorpseModel.SLIM_LAYER));
        this.skeletonModel = new HumanoidModel<>(context.bakeLayer(CorpseModel.SKELETON_LAYER));
        this.innerArmor = new HumanoidModel<>(context.bakeLayer(CorpseModel.ARMOR_INNER_LAYER));
        this.outerArmor = new HumanoidModel<>(context.bakeLayer(CorpseModel.ARMOR_OUTER_LAYER));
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
