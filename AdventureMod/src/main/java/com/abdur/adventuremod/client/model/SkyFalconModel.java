package com.abdur.adventuremod.client.model;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.SkyFalconEntity;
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
 * Lightweight Sky Falcon bird model.
 */
public class SkyFalconModel extends EntityModel<SkyFalconEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "sky_falcon"), "main");

    private final ModelPart body;
    private final ModelPart leftWing;
    private final ModelPart rightWing;

    public SkyFalconModel(ModelPart root) {
        this.body = root.getChild("body");
        this.leftWing = this.body.getChild("left_wing");
        this.rightWing = this.body.getChild("right_wing");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.0F, -2.5F, -3.5F, 4, 5, 7)
                        .texOffs(18, 0).addBox(-1.5F, -5.5F, -4.5F, 3, 3, 3)
                        .texOffs(0, 12).addBox(-0.5F, -4.5F, -6.0F, 1, 1, 2),
                PartPose.offset(0.0F, 20.0F, 0.0F));

        body.addOrReplaceChild("left_wing",
                CubeListBuilder.create().texOffs(0, 16).addBox(0.0F, -0.5F, -2.5F, 6, 1, 5),
                PartPose.offset(2.0F, -1.5F, 0.0F));

        body.addOrReplaceChild("right_wing",
                CubeListBuilder.create().texOffs(0, 22).addBox(-6.0F, -0.5F, -2.5F, 6, 1, 5),
                PartPose.offset(-2.0F, -1.5F, 0.0F));

        return LayerDefinition.create(mesh, 32, 32);
    }

    @Override
    public void setupAnim(SkyFalconEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float flap = entity.onGround() ? 0.1F : Mth.sin(ageInTicks * 0.6F) * 0.7F;
        this.leftWing.zRot = flap;
        this.rightWing.zRot = -flap;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
