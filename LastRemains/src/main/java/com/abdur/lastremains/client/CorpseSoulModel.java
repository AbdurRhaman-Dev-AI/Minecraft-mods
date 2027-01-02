package com.abdur.lastremains.client;

import com.abdur.lastremains.LastRemainsMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Lightweight native Minecraft voxel spirit model rendered floating above unburied player corpses.
 * Features a glowing head with square eyes, flickering flame crest, gently swaying arms,
 * and a 3-segment curved ghostly tail.
 */
public final class CorpseSoulModel extends Model {
    public static final ModelLayerLocation SOUL_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "corpse_soul"), "main");

    private final ModelPart head;
    private final ModelPart crestBase;
    private final ModelPart crestTip;
    private final ModelPart torso;
    private final ModelPart leftArm;
    private final ModelPart rightArm;
    private final ModelPart tailUpper;
    private final ModelPart tailMid;
    private final ModelPart tailTip;

    public CorpseSoulModel(ModelPart root) {
        super(RenderType::entityTranslucentEmissive);
        this.head = root.getChild("head");
        this.crestBase = this.head.getChild("crest_base");
        this.crestTip = this.crestBase.getChild("crest_tip");
        this.torso = root.getChild("torso");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.tailUpper = root.getChild("tail_upper");
        this.tailMid = this.tailUpper.getChild("tail_mid");
        this.tailTip = this.tailMid.getChild("tail_tip");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Head (6x6x6) at (0,0) with tiny ear wisps and layered flame crest curving upward/back
        PartDefinition head = root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0F, -6.0F, -3.0F, 6.0F, 6.0F, 6.0F)
                        .texOffs(52, 0).addBox(-4.0F, -4.0F, -0.5F, 1.0F, 2.0F, 1.0F)
                        .texOffs(52, 0).mirror().addBox(3.0F, -4.0F, -0.5F, 1.0F, 2.0F, 1.0F).mirror(false),
                PartPose.offset(0.0F, 6.0F, 0.0F));

        PartDefinition crestBase = head.addOrReplaceChild("crest_base",
                CubeListBuilder.create()
                        .texOffs(24, 0).addBox(-2.0F, -3.0F, -2.0F, 4.0F, 3.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, -5.6F, 0.3F, -0.22F, 0.0F, 0.0F));

        crestBase.addOrReplaceChild("crest_tip",
                CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-1.0F, -3.0F, -1.5F, 2.0F, 3.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, -2.6F, 0.4F, -0.35F, 0.0F, 0.0F));

        // Slim floating torso (4x5x3) at (0,14)
        root.addOrReplaceChild("torso",
                CubeListBuilder.create()
                        .texOffs(0, 14).addBox(-2.0F, 0.0F, -1.5F, 4.0F, 5.0F, 3.0F),
                PartPose.offset(0.0F, 6.5F, 0.0F));

        // Floating side arms (2x5x2) at (16,14)
        root.addOrReplaceChild("left_arm",
                CubeListBuilder.create()
                        .texOffs(16, 14).addBox(-0.5F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F),
                PartPose.offsetAndRotation(2.5F, 7.0F, 0.0F, -0.15F, 0.0F, -0.55F));

        root.addOrReplaceChild("right_arm",
                CubeListBuilder.create()
                        .texOffs(16, 14).mirror().addBox(-1.5F, 0.0F, -1.0F, 2.0F, 5.0F, 2.0F).mirror(false),
                PartPose.offsetAndRotation(-2.5F, 7.0F, 0.0F, -0.15F, 0.0F, 0.55F));

        // 3-segment curved ghostly tail rippling downward
        PartDefinition tailUpper = root.addOrReplaceChild("tail_upper",
                CubeListBuilder.create()
                        .texOffs(26, 14).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F),
                PartPose.offset(0.0F, 11.0F, 0.0F));

        PartDefinition tailMid = tailUpper.addOrReplaceChild("tail_mid",
                CubeListBuilder.create()
                        .texOffs(40, 14).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 4.0F, 2.0F),
                PartPose.offset(0.0F, 3.4F, 0.2F));

        tailMid.addOrReplaceChild("tail_tip",
                CubeListBuilder.create()
                        .texOffs(50, 14).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 3.0F, 2.0F),
                PartPose.offset(0.0F, 3.2F, 0.2F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    public void animate(float ageInTicks) {
        // Gentle head nod & curious tilt
        head.xRot = Mth.sin(ageInTicks * 0.09F) * 0.08F;
        head.zRot = Mth.cos(ageInTicks * 0.06F) * 0.07F;

        // Flame crest flicker
        crestBase.xRot = -0.22F + Mth.sin(ageInTicks * 0.22F) * 0.14F;
        crestBase.zRot = Mth.cos(ageInTicks * 0.16F) * 0.10F;
        crestTip.xRot = -0.35F + Mth.sin(ageInTicks * 0.26F + 0.9F) * 0.22F;
        crestTip.zRot = Mth.cos(ageInTicks * 0.20F + 0.7F) * 0.14F;

        // Graceful floating arms
        float armWave = Mth.sin(ageInTicks * 0.12F) * 0.16F;
        leftArm.zRot = -0.58F - armWave;
        rightArm.zRot = 0.58F + armWave;
        leftArm.xRot = -0.15F + Mth.cos(ageInTicks * 0.09F) * 0.12F;
        rightArm.xRot = -0.15F + Mth.sin(ageInTicks * 0.09F) * 0.12F;

        // Subtle torso breath
        torso.xRot = Mth.sin(ageInTicks * 0.08F) * 0.05F;

        // 3-segment S-curve tail wave
        tailUpper.xRot = 0.14F + Mth.sin(ageInTicks * 0.16F) * 0.18F;
        tailUpper.zRot = Mth.cos(ageInTicks * 0.11F) * 0.10F;
        tailMid.xRot = 0.20F + Mth.sin(ageInTicks * 0.16F - 0.9F) * 0.24F;
        tailMid.zRot = Mth.cos(ageInTicks * 0.11F - 0.8F) * 0.14F;
        tailTip.xRot = 0.26F + Mth.sin(ageInTicks * 0.16F - 1.8F) * 0.30F;
        tailTip.zRot = Mth.cos(ageInTicks * 0.11F - 1.6F) * 0.18F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int packedLight, int packedOverlay, int color) {
        head.render(poseStack, consumer, packedLight, packedOverlay, color);
        torso.render(poseStack, consumer, packedLight, packedOverlay, color);
        leftArm.render(poseStack, consumer, packedLight, packedOverlay, color);
        rightArm.render(poseStack, consumer, packedLight, packedOverlay, color);
        tailUpper.render(poseStack, consumer, packedLight, packedOverlay, color);
    }
}
