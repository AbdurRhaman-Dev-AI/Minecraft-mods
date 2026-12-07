package com.abdur.adventuremod.client.model;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.AbyssalStalkerEntity;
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
 * Lightweight sleek deep-sea predator model for Abyssal Stalker.
 */
public class AbyssalStalkerModel extends EntityModel<AbyssalStalkerEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "abyssal_stalker"), "main");

    private final ModelPart body;
    private final ModelPart tail;
    private final ModelPart leftFin;
    private final ModelPart rightFin;

    public AbyssalStalkerModel(ModelPart root) {
        this.body = root.getChild("body");
        this.tail = this.body.getChild("tail");
        this.leftFin = this.body.getChild("left_fin");
        this.rightFin = this.body.getChild("right_fin");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.0F, -3.5F, -8.0F, 8, 7, 15)
                        .texOffs(0, 22).addBox(-1.0F, -6.5F, -4.0F, 2, 3, 8)
                        .texOffs(32, 0).addBox(-3.5F, -2.5F, -12.0F, 7, 5, 4),
                PartPose.offset(0.0F, 20.0F, 0.0F));

        body.addOrReplaceChild("tail",
                CubeListBuilder.create()
                        .texOffs(20, 22).addBox(-2.0F, -2.5F, 0.0F, 4, 5, 8)
                        .texOffs(0, 33).addBox(-0.5F, -4.5F, 6.0F, 1, 9, 5),
                PartPose.offset(0.0F, 0.0F, 7.0F));

        body.addOrReplaceChild("left_fin",
                CubeListBuilder.create().texOffs(36, 22).addBox(0.0F, -0.5F, -2.0F, 5, 1, 4),
                PartPose.offset(4.0F, 1.5F, -1.0F));

        body.addOrReplaceChild("right_fin",
                CubeListBuilder.create().texOffs(36, 27).addBox(-5.0F, -0.5F, -2.0F, 5, 1, 4),
                PartPose.offset(-4.0F, 1.5F, -1.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(AbyssalStalkerEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.tail.yRot = Mth.sin(ageInTicks * 0.25F + limbSwing * 0.6F) * 0.35F;
        this.leftFin.zRot = 0.2F + Mth.sin(ageInTicks * 0.2F) * 0.22F;
        this.rightFin.zRot = -0.2F - Mth.sin(ageInTicks * 0.2F) * 0.22F;
        this.body.xRot = headPitch * Mth.DEG_TO_RAD * 0.5F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
