package com.abdur.adventuremod.client.model;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.ForestStagEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Lightweight antlered Forest Stag model.
 */
public class ForestStagModel extends EntityModel<ForestStagEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "forest_stag"), "main");

    private final ModelPart body;
    private final ModelPart head;
    private final ModelPart legFL;
    private final ModelPart legFR;
    private final ModelPart legBL;
    private final ModelPart legBR;

    public ForestStagModel(ModelPart root) {
        this.body = root.getChild("body");
        this.head = root.getChild("head");
        this.legFL = root.getChild("leg_fl");
        this.legFR = root.getChild("leg_fr");
        this.legBL = root.getChild("leg_bl");
        this.legBR = root.getChild("leg_br");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("body",
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -8.0F, 8, 8, 16),
                PartPose.offset(0.0F, 12.0F, 0.0F));

        root.addOrReplaceChild("head",
                CubeListBuilder.create()
                        .texOffs(0, 24).addBox(-2.5F, -8.0F, -5.0F, 5, 10, 6)
                        .texOffs(22, 24).addBox(-5.0F, -14.0F, -3.0F, 3, 6, 1)
                        .texOffs(22, 24).addBox(2.0F, -14.0F, -3.0F, 3, 6, 1),
                PartPose.offset(0.0F, 9.0F, -8.0F));

        CubeListBuilder leg = CubeListBuilder.create().texOffs(32, 0).addBox(-1.5F, 0.0F, -1.5F, 3, 10, 3);
        root.addOrReplaceChild("leg_fl", leg, PartPose.offset(2.5F, 14.0F, -6.0F));
        root.addOrReplaceChild("leg_fr", leg, PartPose.offset(-2.5F, 14.0F, -6.0F));
        root.addOrReplaceChild("leg_bl", leg, PartPose.offset(2.5F, 14.0F, 6.0F));
        root.addOrReplaceChild("leg_br", leg, PartPose.offset(-2.5F, 14.0F, 6.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(ForestStagEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        this.head.xRot = headPitch * Mth.DEG_TO_RAD * 0.5F;
        float swing = Mth.cos(limbSwing * 0.6662F) * 1.1F * limbSwingAmount;
        this.legFL.xRot = swing;
        this.legBR.xRot = swing;
        this.legFR.xRot = -swing;
        this.legBL.xRot = -swing;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.head.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.legFL.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.legFR.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.legBL.render(poseStack, buffer, packedLight, packedOverlay, color);
        this.legBR.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
