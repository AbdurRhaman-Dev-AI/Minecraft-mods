package com.abdur.lastremains.client;

import com.abdur.lastremains.LastRemainsMod;
import com.abdur.lastremains.animation.CorpsePose;
import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Reusable humanoid corpse model preserving exact Minecraft player proportions
 * for both classic (Steve 4px arms) and slim (Alex 3px arms) skins, supporting
 * five grounded death poses and smooth falling/settling interpolation.
 */
public final class CorpseModel extends EntityModel<PlayerCorpseEntity> {
    public static final ModelLayerLocation CLASSIC_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "player_corpse"), "classic");
    public static final ModelLayerLocation SLIM_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "player_corpse_slim"), "slim");
    public static final ModelLayerLocation ARMOR_INNER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "player_corpse"), "armor_inner");
    public static final ModelLayerLocation ARMOR_OUTER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "player_corpse"), "armor_outer");
    public static final ModelLayerLocation SKELETON_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(LastRemainsMod.MODID, "player_corpse"), "skeleton");

    private final ModelPart head;
    private final ModelPart hat;
    private final ModelPart body;
    private final ModelPart jacket;
    private final ModelPart rightArm;
    private final ModelPart rightSleeve;
    private final ModelPart leftArm;
    private final ModelPart leftSleeve;
    private final ModelPart rightLeg;
    private final ModelPart rightPants;
    private final ModelPart leftLeg;
    private final ModelPart leftPants;

    public CorpseModel(ModelPart root) {
        this.head = root.getChild("head");
        this.hat = root.getChild("hat");
        this.body = root.getChild("body");
        this.jacket = root.getChild("jacket");
        this.rightArm = root.getChild("right_arm");
        this.rightSleeve = root.getChild("right_sleeve");
        this.leftArm = root.getChild("left_arm");
        this.leftSleeve = root.getChild("left_sleeve");
        this.rightLeg = root.getChild("right_leg");
        this.rightPants = root.getChild("right_pants");
        this.leftLeg = root.getChild("left_leg");
        this.leftPants = root.getChild("left_pants");
    }

    public static LayerDefinition createBodyLayer(boolean slim) {
        return LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, slim), 64, 64);
    }

    @Override
    public void setupAnim(PlayerCorpseEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Pose is explicitly driven by applyPose() inside PlayerCorpseRenderer
    }

    public void applyPose(CorpsePose pose, float settle) {
        resetParts();
        float s = Mth.clamp(settle, 0.0F, 1.0F);

        switch (pose) {
            case BACK_DEATH -> {
                head.xRot = lerp(0.0F, 0.08F, s);
                head.yRot = lerp(0.0F, 0.22F, s);
                rightArm.xRot = lerp(0.0F, -0.15F, s);
                rightArm.zRot = lerp(0.0F, 0.52F, s);
                leftArm.xRot = lerp(0.0F, -0.10F, s);
                leftArm.zRot = lerp(0.0F, -0.42F, s);
                rightLeg.xRot = lerp(0.0F, 0.05F, s);
                rightLeg.zRot = lerp(0.0F, 0.14F, s);
                leftLeg.xRot = lerp(0.0F, -0.04F, s);
                leftLeg.zRot = lerp(0.0F, -0.16F, s);
            }
            case FACE_DOWN -> {
                head.xRot = lerp(0.0F, 0.12F, s);
                head.yRot = lerp(0.0F, -0.58F, s);
                rightArm.xRot = lerp(0.0F, -2.25F, s);
                rightArm.zRot = lerp(0.0F, 0.25F, s);
                leftArm.xRot = lerp(0.0F, -0.35F, s);
                leftArm.zRot = lerp(0.0F, -0.55F, s);
                rightLeg.xRot = lerp(0.0F, 0.08F, s);
                rightLeg.zRot = lerp(0.0F, 0.10F, s);
                leftLeg.xRot = lerp(0.0F, -0.05F, s);
                leftLeg.zRot = lerp(0.0F, -0.12F, s);
            }
            case SIDE_DEATH -> {
                head.xRot = lerp(0.0F, 0.18F, s);
                head.yRot = lerp(0.0F, 0.35F, s);
                head.zRot = lerp(0.0F, -0.25F, s);
                rightArm.xRot = lerp(0.0F, -0.65F, s);
                rightArm.zRot = lerp(0.0F, 0.25F, s);
                leftArm.xRot = lerp(0.0F, -1.05F, s);
                leftArm.zRot = lerp(0.0F, -0.20F, s);
                rightLeg.xRot = lerp(0.0F, -0.45F, s);
                leftLeg.xRot = lerp(0.0F, -0.78F, s);
                leftLeg.zRot = lerp(0.0F, -0.10F, s);
            }
            case KNEELING_DEATH -> {
                // Torso slumped forward onto bent knees
                float dropY = lerp(0.0F, 6.0F, s);
                head.y += dropY;
                body.y += dropY;
                rightArm.y += dropY;
                leftArm.y += dropY;
                rightLeg.y += dropY;
                leftLeg.y += dropY;
                head.xRot = lerp(0.0F, 0.65F, s);
                head.yRot = lerp(0.0F, 0.18F, s);
                body.xRot = lerp(0.0F, 0.52F, s);
                rightArm.xRot = lerp(0.0F, -0.35F, s);
                rightArm.zRot = lerp(0.0F, 0.18F, s);
                leftArm.xRot = lerp(0.0F, -0.45F, s);
                leftArm.zRot = lerp(0.0F, -0.22F, s);
                rightLeg.xRot = lerp(0.0F, 1.35F, s);
                leftLeg.xRot = lerp(0.0F, 1.42F, s);
            }
            case COMBAT_DEATH -> {
                // One arm extended forward in a fallen sword-swing pose
                head.xRot = lerp(0.0F, -0.05F, s);
                head.yRot = lerp(0.0F, -0.45F, s);
                rightArm.xRot = lerp(0.0F, -2.75F, s);
                rightArm.zRot = lerp(0.0F, 0.18F, s);
                leftArm.xRot = lerp(0.0F, -0.55F, s);
                leftArm.zRot = lerp(0.0F, -0.85F, s);
                rightLeg.xRot = lerp(0.0F, -0.28F, s);
                rightLeg.zRot = lerp(0.0F, 0.28F, s);
                leftLeg.xRot = lerp(0.0F, 0.15F, s);
                leftLeg.zRot = lerp(0.0F, -0.18F, s);
            }
        }
        syncOuterLayers();
    }

    public void copyPoseTo(HumanoidModel<?> armor) {
        armor.head.copyFrom(this.head);
        armor.hat.copyFrom(this.head);
        armor.body.copyFrom(this.body);
        armor.rightArm.copyFrom(this.rightArm);
        armor.leftArm.copyFrom(this.leftArm);
        armor.rightLeg.copyFrom(this.rightLeg);
        armor.leftLeg.copyFrom(this.leftLeg);
    }

    public void setAllVisible(boolean visible) {
        head.visible = visible;
        hat.visible = visible;
        body.visible = visible;
        jacket.visible = visible;
        rightArm.visible = visible;
        rightSleeve.visible = visible;
        leftArm.visible = visible;
        leftSleeve.visible = visible;
        rightLeg.visible = visible;
        rightPants.visible = visible;
        leftLeg.visible = visible;
        leftPants.visible = visible;
    }

    private void resetParts() {
        head.setPos(0.0F, 0.0F, 0.0F);
        head.setRotation(0.0F, 0.0F, 0.0F);
        body.setPos(0.0F, 0.0F, 0.0F);
        body.setRotation(0.0F, 0.0F, 0.0F);
        rightArm.setPos(-5.0F, 2.0F, 0.0F);
        rightArm.setRotation(0.0F, 0.0F, 0.0F);
        leftArm.setPos(5.0F, 2.0F, 0.0F);
        leftArm.setRotation(0.0F, 0.0F, 0.0F);
        rightLeg.setPos(-1.9F, 12.0F, 0.0F);
        rightLeg.setRotation(0.0F, 0.0F, 0.0F);
        leftLeg.setPos(1.9F, 12.0F, 0.0F);
        leftLeg.setRotation(0.0F, 0.0F, 0.0F);
    }

    private void syncOuterLayers() {
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
    }

    private static float lerp(float from, float to, float t) {
        return from + (to - from) * t;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer consumer, int packedLight, int packedOverlay, int color) {
        head.render(poseStack, consumer, packedLight, packedOverlay, color);
        hat.render(poseStack, consumer, packedLight, packedOverlay, color);
        body.render(poseStack, consumer, packedLight, packedOverlay, color);
        jacket.render(poseStack, consumer, packedLight, packedOverlay, color);
        rightArm.render(poseStack, consumer, packedLight, packedOverlay, color);
        rightSleeve.render(poseStack, consumer, packedLight, packedOverlay, color);
        leftArm.render(poseStack, consumer, packedLight, packedOverlay, color);
        leftSleeve.render(poseStack, consumer, packedLight, packedOverlay, color);
        rightLeg.render(poseStack, consumer, packedLight, packedOverlay, color);
        rightPants.render(poseStack, consumer, packedLight, packedOverlay, color);
        leftLeg.render(poseStack, consumer, packedLight, packedOverlay, color);
        leftPants.render(poseStack, consumer, packedLight, packedOverlay, color);
    }
}
