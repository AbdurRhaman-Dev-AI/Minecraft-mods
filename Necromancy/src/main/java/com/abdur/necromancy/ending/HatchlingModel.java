package com.abdur.necromancy.ending;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A small four-legged dragon in the vanilla style: big head, folded wings and a swinging tail. */
final class HatchlingModel extends HierarchicalModel<GuardianHatchling> {
    static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "guardian_hatchling"), "main");

    private final ModelPart root, head, tail, leftWing, rightWing, frontLeft, frontRight, backLeft, backRight;

    HatchlingModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        tail = root.getChild("tail");
        leftWing = root.getChild("left_wing");
        rightWing = root.getChild("right_wing");
        frontLeft = root.getChild("front_left");
        frontRight = root.getChild("front_right");
        backLeft = root.getChild("back_left");
        backRight = root.getChild("back_right");
    }

    static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -4, 6, 6, 9),
                PartPose.offset(0, 17, 0));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3, -4, -5, 6, 5, 5)
                .texOffs(24, 16).addBox(-2, -2, -8, 4, 3, 3), PartPose.offset(0, 15, -4));
        head.addOrReplaceChild("horns", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3, -6, -2, 1, 2, 2).addBox(2, -6, -2, 1, 2, 2), PartPose.ZERO);
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-1.5F, -1.5F, 0, 3, 3, 6), PartPose.offset(0, 17, 5));
        tail.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(32, 9).addBox(-1, -1, 0, 2, 2, 5),
                PartPose.offset(0, 0, 6));
        root.addOrReplaceChild("left_wing", CubeListBuilder.create().texOffs(0, 34).addBox(0, 0, -1, 1, 5, 9),
                PartPose.offset(3, 13.5F, -2));
        root.addOrReplaceChild("right_wing", CubeListBuilder.create().texOffs(0, 34).mirror().addBox(-1, 0, -1, 1, 5, 9),
                PartPose.offset(-3, 13.5F, -2));
        String[] legs = {"front_left", "front_right", "back_left", "back_right"};
        for (int i = 0; i < legs.length; i++)
            root.addOrReplaceChild(legs[i], CubeListBuilder.create().texOffs(0, 26).addBox(-1, 0, -1, 2, 4, 2),
                    PartPose.offset(i % 2 == 0 ? 2 : -2, 20, i < 2 ? -3 : 3));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(GuardianHatchling young, float swing, float amount, float age, float headYaw, float headPitch) {
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        tail.yRot = Mth.sin(age * .12F) * .35F;
        float flutter = .08F + Mth.sin(age * .1F) * .06F + amount * .25F;
        leftWing.zRot = -flutter;
        rightWing.zRot = flutter;
        float step = Mth.cos(swing * .9F) * amount;
        frontLeft.xRot = step;
        backRight.xRot = step;
        frontRight.xRot = -step;
        backLeft.xRot = -step;
    }
}
