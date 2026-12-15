package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.item.ArmorGlowColor;
import com.abdur.godtechascension.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Low-end-friendly custom 3D BlockEntityWithoutLevelRenderer for GodTech weapons:
 * renders 4-vertex 128x128 baked icons in GUI slots and decimated 3D meshes in-world.
 */
public class GodWeaponItemRenderer extends BlockEntityWithoutLevelRenderer {

    private static final ResourceLocation SWORD_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/god_sword_3d.png");
    private static final ResourceLocation PICKAXE_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/god_pickaxe_3d.png");
    private static final ResourceLocation PISTOL_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/plasma_railgun_3d.png");
    private static final ResourceLocation PISTOL_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/plasma_railgun_3d_emissive.png");
    private static final ResourceLocation DELTA_AXE_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/delta_axe_3d.png");
    private static final ResourceLocation DELTA_AXE_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/delta_axe_3d_emissive.png");
    private static final ResourceLocation EMPIRE_AXE_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/empire_axe_3d.png");
    private static final ResourceLocation EMPIRE_AXE_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/empire_axe_3d_emissive.png");

    private static final ResourceLocation SWORD_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/god_sword_gui.png");
    private static final ResourceLocation PICKAXE_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/god_pickaxe_gui.png");
    private static final ResourceLocation PISTOL_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/plasma_railgun_gui.png");
    private static final ResourceLocation DELTA_AXE_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/delta_axe_gui.png");
    private static final ResourceLocation EMPIRE_AXE_GUI_ICON = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/item/empire_axe_gui.png");

    private static final ResourceLocation CREEPER_POWER_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");
    private static final ResourceLocation ASCENSION_ARMOR_TEX = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/models/armor/ascension_layer_1.png");
    private static final ResourceLocation ASCENSION_ARMOR_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/models/armor/ascension_layer_1_emissive.png");

    private static final String SWORD_MESH = "models/item/god_sword_mesh.bin";
    private static final String PICKAXE_MESH = "models/item/god_pickaxe_mesh.bin";
    private static final String PISTOL_MESH = "models/item/plasma_railgun_mesh.bin";
    private static final String DELTA_AXE_MESH = "models/item/delta_axe_mesh.bin";
    private static final String EMPIRE_AXE_MESH = "models/item/empire_axe_mesh.bin";

    private static GodWeaponItemRenderer instance;

    private AscensionArmorModel firstPersonChestArmor;

    private GodWeaponItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static GodWeaponItemRenderer getInstance() {
        if (instance == null) {
            instance = new GodWeaponItemRenderer();
        }
        return instance;
    }

    @Override
    public void renderByItem(
            ItemStack stack,
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        WeaponModelData.BakedMesh mesh;
        ResourceLocation texture;
        ResourceLocation guiIcon;
        boolean isSword = stack.is(ModItems.GOD_SWORD.get());
        boolean isPickaxe = stack.is(ModItems.GOD_PICKAXE.get());
        boolean isPistol = stack.is(ModItems.PLASMA_RAILGUN.get());
        boolean isDeltaAxe = stack.is(ModItems.DELTA_AXE.get());
        boolean isEmpireAxe = stack.is(ModItems.EMPIRE_AXE.get());

        if (isSword) {
            mesh = WeaponModelData.get(SWORD_MESH);
            texture = SWORD_TEX;
            guiIcon = SWORD_GUI_ICON;
        } else if (isPickaxe) {
            mesh = WeaponModelData.get(PICKAXE_MESH);
            texture = PICKAXE_TEX;
            guiIcon = PICKAXE_GUI_ICON;
        } else if (isPistol) {
            mesh = WeaponModelData.get(PISTOL_MESH);
            texture = PISTOL_TEX;
            guiIcon = PISTOL_GUI_ICON;
        } else if (isDeltaAxe) {
            mesh = WeaponModelData.get(DELTA_AXE_MESH);
            texture = DELTA_AXE_TEX;
            guiIcon = DELTA_AXE_GUI_ICON;
        } else if (isEmpireAxe) {
            mesh = WeaponModelData.get(EMPIRE_AXE_MESH);
            texture = EMPIRE_AXE_TEX;
            guiIcon = EMPIRE_AXE_GUI_ICON;
        } else {
            return;
        }

        // Fast 4-vertex baked 2D icon in GUI/hotbar slots
        if (displayContext == ItemDisplayContext.GUI) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.5F, 0.5F);
            Matrix4f mat = poseStack.last().pose();
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(guiIcon));
            consumer.addVertex(mat, -0.5F, -0.5F, 0.0F).setColor(-1).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, 0.5F, -0.5F, 0.0F).setColor(-1).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, 0.5F, 0.5F, 0.0F).setColor(-1).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            consumer.addVertex(mat, -0.5F, 0.5F, 0.0F).setColor(-1).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0.0F, 0.0F, 1.0F);
            poseStack.popPose();
            return;
        }

        if (mesh == null) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GROUND || displayContext == ItemDisplayContext.FIXED) {
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        } else if (displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            renderFirstPersonHand(
                    displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                    isPistol,
                    isDeltaAxe || isEmpireAxe,
                    poseStack,
                    bufferSource,
                    packedLight
            );
        }

        boolean heldInHand = displayContext == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || displayContext == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;

        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        drawMesh(poseStack.last(), baseConsumer, mesh, packedLight, packedOverlay, -1, false);

        if (isSword) {
            if (heldInHand) {
                float timeTicks = (Util.getMillis() % 60_000L) / 50.0F;
                float uOff = (timeTicks * 0.014F) % 1.0F;
                float vOff = (timeTicks * 0.011F) % 1.0F;
                poseStack.pushPose();
                poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
                poseStack.scale(1.035F, 1.012F, 1.035F);
                poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
                VertexConsumer swirlConsumer = bufferSource.getBuffer(RenderType.energySwirl(CREEPER_POWER_TEX, uOff, vOff));
                drawMesh(poseStack.last(), swirlConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF7CE8FF, true);
                poseStack.popPose();
            }
        } else if (isPistol) {
            poseStack.pushPose();
            poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
            poseStack.scale(1.004F, 1.004F, 1.004F);
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
            VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(PISTOL_EMISSIVE, false));
            drawMesh(poseStack.last(), emConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, false);
            poseStack.popPose();
        } else if (isDeltaAxe) {
            renderAxeEffects(poseStack, bufferSource, mesh, DELTA_AXE_EMISSIVE, 0xFF38FF52, 0xFFB8FFBE, 0.018F, 0.013F, heldInHand);
        } else if (isEmpireAxe) {
            float phase = 0.5F + 0.5F * (float) Math.sin((Util.getMillis() % 60_000L) * 0.0045D);
            int swirlTint = lerpArgb(0xFFFF6E24, 0xFF5CE6FF, phase);
            renderAxeEffects(poseStack, bufferSource, mesh, EMPIRE_AXE_EMISSIVE, swirlTint, 0xFFFFE2C0, 0.016F, -0.014F, heldInHand);
        }

        poseStack.popPose();
    }

    private void renderAxeEffects(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            WeaponModelData.BakedMesh mesh,
            ResourceLocation emissiveTex,
            int swirlColor,
            int pulseBaseColor,
            float uSpeed,
            float vSpeed,
            boolean withSwirl
    ) {
        long ms = Util.getMillis() % 60_000L;
        float timeTicks = ms / 50.0F;
        float pulse = 0.78F + 0.22F * (float) Math.sin(ms * 0.0055D);
        int emissiveColor = lerpArgb(pulseBaseColor, 0xFFFFFFFF, pulse);

        poseStack.pushPose();
        poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
        poseStack.scale(1.004F, 1.004F, 1.004F);
        poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(emissiveTex, false));
        drawMesh(poseStack.last(), emConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, emissiveColor, false);
        poseStack.popPose();

        if (withSwirl) {
            float swingBoost = 1.0F;
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.swinging) {
                swingBoost = 2.4F;
            }
            float uOff = Math.floorMod((long) (timeTicks * uSpeed * swingBoost * 1000.0F), 1000L) / 1000.0F;
            float vOff = Math.floorMod((long) (timeTicks * vSpeed * swingBoost * 1000.0F), 1000L) / 1000.0F;
            poseStack.pushPose();
            poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
            poseStack.scale(1.030F, 1.014F, 1.030F);
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
            VertexConsumer swirlConsumer = bufferSource.getBuffer(RenderType.energySwirl(CREEPER_POWER_TEX, uOff, vOff));
            drawMesh(poseStack.last(), swirlConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, swirlColor, true);
            poseStack.popPose();
        }
    }

    private static int lerpArgb(int argbA, int argbB, float t) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        int a = Math.round(((argbA >>> 24) & 0xFF) + (((argbB >>> 24) & 0xFF) - ((argbA >>> 24) & 0xFF)) * c);
        int r = Math.round(((argbA >>> 16) & 0xFF) + (((argbB >>> 16) & 0xFF) - ((argbA >>> 16) & 0xFF)) * c);
        int g = Math.round(((argbA >>> 8) & 0xFF) + (((argbB >>> 8) & 0xFF) - ((argbA >>> 8) & 0xFF)) * c);
        int b = Math.round((argbA & 0xFF) + ((argbB & 0xFF) - (argbA & 0xFF)) * c);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private void renderFirstPersonHand(
            boolean leftHand,
            boolean isPistol,
            boolean isAxe,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight
    ) {
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.player instanceof AbstractClientPlayer clientPlayer) || clientPlayer.isInvisible()) {
            return;
        }
        var renderer = mc.getEntityRenderDispatcher().getRenderer(clientPlayer);
        if (!(renderer instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        float sideSign = leftHand ? -1.0F : 1.0F;
        poseStack.pushPose();
        if (isPistol) {
            poseStack.translate(0.0F, -0.06F, 0.05F);
            poseStack.mulPose(Axis.YP.rotationDegrees(leftHand ? -168.0F : 168.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(76.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -8.0F));
        } else if (isAxe) {
            poseStack.translate(sideSign * -0.055F, -0.02F, 0.03F);
            poseStack.mulPose(Axis.YP.rotationDegrees(leftHand ? -148.0F : 148.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(72.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -10.0F));
        } else {
            poseStack.translate(0.0F, 0.0F, 0.04F);
            poseStack.mulPose(Axis.YP.rotationDegrees(leftHand ? -162.0F : 162.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(66.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(sideSign * -14.0F));
        }
        poseStack.translate(sideSign * (6.0F / 16.0F), -10.5F / 16.0F, 0.0F);

        if (leftHand) {
            playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, clientPlayer);
        } else {
            playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, clientPlayer);
        }

        ItemStack chestStack = clientPlayer.getItemBySlot(EquipmentSlot.CHEST);
        if (chestStack.is(ModItems.ASCENSION_CHESTPLATE.get())) {
            if (firstPersonChestArmor == null) {
                firstPersonChestArmor = new AscensionArmorModel(
                        mc.getEntityModels().bakeLayer(AscensionArmorModel.OUTER_LAYER)
                );
            }
            firstPersonChestArmor.setSculptScale(AscensionArmorModel.SCULPT_SCALE);
            var armPart = leftHand ? firstPersonChestArmor.leftArm : firstPersonChestArmor.rightArm;
            armPart.resetPose();
            VertexConsumer armorConsumer = bufferSource.getBuffer(RenderType.armorCutoutNoCull(ASCENSION_ARMOR_TEX));
            armPart.render(poseStack, armorConsumer, packedLight, OverlayTexture.NO_OVERLAY);
            int glowArgb = ArmorGlowColor.getCoreArgb(chestStack, 1.0F);
            VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(ASCENSION_ARMOR_EMISSIVE, false));
            armPart.render(poseStack, emConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, glowArgb);
        }

        poseStack.popPose();
    }

    private void drawMesh(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            WeaponModelData.BakedMesh mesh,
            int packedLight,
            int packedOverlay,
            int color,
            boolean spatialSwirlUv
    ) {
        Matrix4f mat = pose.pose();
        Matrix3f normMat = pose.normal();
        float m00 = mat.m00(), m10 = mat.m10(), m20 = mat.m20(), m30 = mat.m30();
        float m01 = mat.m01(), m11 = mat.m11(), m21 = mat.m21(), m31 = mat.m31();
        float m02 = mat.m02(), m12 = mat.m12(), m22 = mat.m22(), m32 = mat.m32();
        float n00 = normMat.m00(), n10 = normMat.m10(), n20 = normMat.m20();
        float n01 = normMat.m01(), n11 = normMat.m11(), n21 = normMat.m21();
        float n02 = normMat.m02(), n12 = normMat.m12(), n22 = normMat.m22();

        int[] idx = mesh.indices();
        int triCount = mesh.triangleCount();
        float[] px = mesh.posX();
        float[] py = mesh.posY();
        float[] pz = mesh.posZ();
        float[] nx = mesh.normX();
        float[] ny = mesh.normY();
        float[] nz = mesh.normZ();
        float[] uu = mesh.u();
        float[] vv = mesh.v();

        for (int t = 0; t < triCount; t++) {
            int base = t * 3;
            int i0 = idx[base];
            int i1 = idx[base + 1];
            int i2 = idx[base + 2];

            emitVertexFast(consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
            emitVertexFast(consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv,
                    m00, m10, m20, m30, m01, m11, m21, m31, m02, m12, m22, m32,
                    n00, n10, n20, n01, n11, n21, n02, n12, n22);
        }
    }

    private static void emitVertexFast(
            VertexConsumer consumer,
            int vi,
            float[] px, float[] py, float[] pz,
            float[] nx, float[] ny, float[] nz,
            float[] uu, float[] vv,
            int packedLight, int packedOverlay, int color, boolean spatialSwirlUv,
            float m00, float m10, float m20, float m30,
            float m01, float m11, float m21, float m31,
            float m02, float m12, float m22, float m32,
            float n00, float n10, float n20,
            float n01, float n11, float n21,
            float n02, float n12, float n22
    ) {
        float x = px[vi], y = py[vi], z = pz[vi];
        float inx = nx[vi], iny = ny[vi], inz = nz[vi];
        float u = spatialSwirlUv ? (x + z) * 1.6F : uu[vi];
        float v = spatialSwirlUv ? y * 0.55F : vv[vi];
        consumer.addVertex(
                        m00 * x + m10 * y + m20 * z + m30,
                        m01 * x + m11 * y + m21 * z + m31,
                        m02 * x + m12 * y + m22 * z + m32)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(
                        n00 * inx + n10 * iny + n20 * inz,
                        n01 * inx + n11 * iny + n21 * inz,
                        n02 * inx + n12 * iny + n22 * inz);
    }
}
