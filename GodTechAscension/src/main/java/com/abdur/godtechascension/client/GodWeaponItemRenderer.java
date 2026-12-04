package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Custom 3D BlockEntityWithoutLevelRenderer for the God Sword (with Charged Creeper lightning aura),
 * enlarged Ice God Pickaxe, and Cyberpunk Plasma Pistol (with fullbright cyan emissive conduits).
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
    private static final ResourceLocation CREEPER_POWER_TEX =
            ResourceLocation.withDefaultNamespace("textures/entity/creeper/creeper_armor.png");

    private static final String SWORD_MESH = "models/item/god_sword_mesh.bin";
    private static final String PICKAXE_MESH = "models/item/god_pickaxe_mesh.bin";
    private static final String PISTOL_MESH = "models/item/plasma_railgun_mesh.bin";

    private static GodWeaponItemRenderer instance;

    private final Vector3f scratchPos = new Vector3f();
    private final Vector3f scratchNorm = new Vector3f();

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
        boolean isSword = stack.is(ModItems.GOD_SWORD.get());
        boolean isPickaxe = stack.is(ModItems.GOD_PICKAXE.get());
        boolean isPistol = stack.is(ModItems.PLASMA_RAILGUN.get());

        if (isSword) {
            mesh = WeaponModelData.get(SWORD_MESH);
            texture = SWORD_TEX;
        } else if (isPickaxe) {
            mesh = WeaponModelData.get(PICKAXE_MESH);
            texture = PICKAXE_TEX;
        } else if (isPistol) {
            mesh = WeaponModelData.get(PISTOL_MESH);
            texture = PISTOL_TEX;
        } else {
            return;
        }
        if (mesh == null) {
            return;
        }

        poseStack.pushPose();
        // ItemRenderer translates (-0.5, -0.5, -0.5) before renderByItem; restore pivot to center (0, 0, 0).
        poseStack.translate(0.5F, 0.5F, 0.5F);

        if (displayContext == ItemDisplayContext.GUI
                || displayContext == ItemDisplayContext.GROUND
                || displayContext == ItemDisplayContext.FIXED) {
            // Center the full weapon mesh cleanly inside inventory/frame/ground bounds
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
        }

        // Base 3D textured pass (NoCull so single-sided ice/blade fins look crisp from all angles)
        VertexConsumer baseConsumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));
        drawMesh(poseStack.last(), baseConsumer, mesh, packedLight, packedOverlay, -1, false);

        if (isSword) {
            // Charged Creeper animated lightning aura crawling up & down the long blade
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
        } else if (isPistol) {
            // Fullbright glowing cyan conduits & underbarrel plasma core on the cyberpunk pistol
            poseStack.pushPose();
            poseStack.translate(mesh.midX(), mesh.midY(), mesh.midZ());
            poseStack.scale(1.004F, 1.004F, 1.004F);
            poseStack.translate(-mesh.midX(), -mesh.midY(), -mesh.midZ());
            VertexConsumer emConsumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(PISTOL_EMISSIVE, false));
            drawMesh(poseStack.last(), emConsumer, mesh, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, false);
            poseStack.popPose();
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

            emitVertex(mat, normMat, consumer, i0, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            emitVertex(mat, normMat, consumer, i1, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
            // Entity quads vs triangles: NeoForge / Vanilla VertexConsumer entity formats use QUADS (4 verts per quad),
            // so repeat i2 cleanly as the 4th degenerate vertex just like JetpackBackLayer / RicardoRenderer!
            emitVertex(mat, normMat, consumer, i2, px, py, pz, nx, ny, nz, uu, vv, packedLight, packedOverlay, color, spatialSwirlUv);
        }
    }

    private void emitVertex(
            Matrix4f mat,
            Matrix3f normMat,
            VertexConsumer consumer,
            int vi,
            float[] px,
            float[] py,
            float[] pz,
            float[] nx,
            float[] ny,
            float[] nz,
            float[] uu,
            float[] vv,
            int packedLight,
            int packedOverlay,
            int color,
            boolean spatialSwirlUv
    ) {
        scratchPos.set(px[vi], py[vi], pz[vi]).mulPosition(mat);
        scratchNorm.set(nx[vi], ny[vi], nz[vi]).mul(normMat).normalize();
        float u = spatialSwirlUv ? (px[vi] + pz[vi]) * 1.6F : uu[vi];
        float v = spatialSwirlUv ? py[vi] * 0.55F : vv[vi];
        consumer.addVertex(scratchPos.x, scratchPos.y, scratchPos.z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(scratchNorm.x, scratchNorm.y, scratchNorm.z);
    }
}
