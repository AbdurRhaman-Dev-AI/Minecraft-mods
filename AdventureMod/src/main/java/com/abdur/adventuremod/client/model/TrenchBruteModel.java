package com.abdur.adventuremod.client.model;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.entity.TrenchBruteEntity;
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
 * Heavy armored deep-trench angler monster model with glowing lure stalk.
 */
public class TrenchBruteModel extends EntityModel<TrenchBruteEntity> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(AdventureMod.MODID, "trench_brute"), "main");

    private final ModelPart body;
    private final ModelPart tail;
    private final ModelPart lure;

    public TrenchBruteModel(ModelPart root) {
        this.body = root.getChild("body");
        this.tail = this.body.getChild("tail");
        this.lure = this.body.getChild("lure");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7.0F, -6.0F, -10.0F, 14, 12, 18)
                        .texOffs(0, 30).addBox(-6.0F, 1.0F, -13.0F, 12, 4, 4)
                        .texOffs(32, 30).addBox(-5.0F, -8.0F, -7.0F, 10, 2, 12),
                PartPose.offset(0.0F, 17.0F, 0.0F));

        body.addOrReplaceChild("tail",
                CubeListBuilder.create()
                        .texOffs(0, 44).addBox(-4.0F, -4.0F, 0.0F, 8, 8, 10)
                        .texOffs(36, 44).addBox(-1.0F, -6.0F, 8.0F, 2, 12, 6),
                PartPose.offset(0.0F, 0.0F, 8.0F));

        body.addOrReplaceChild("lure",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-0.5F, -7.0F, -2.0F, 1, 7, 1)
                        .texOffs(46, 0).addBox(-2.0F, -9.0F, -5.0F, 4, 4, 4),
                PartPose.offset(0.0F, -6.0F, -9.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(TrenchBruteEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.tail.yRot = Mth.sin(ageInTicks * 0.18F + limbSwing * 0.5F) * 0.30F;
        this.lure.xRot = 0.25F + Mth.sin(ageInTicks * 0.15F) * 0.15F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.body.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
