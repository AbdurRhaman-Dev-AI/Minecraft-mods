package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * 3D CNC-carved obsidian-steel & brushed-silver armor model for the Ascension Exosuit.
 * Uses 2x-density child sculpt parts (0.5F scale) under standard HumanoidModel bones so every
 * beveled ridge, recessed cyan visor cavity, stepped pauldron, knee core, and armored boot cuff
 * stays aligned pixel-perfect with the 256x256 (Layer 1) and 128x128 (Layer 2) textures
 * without any coplanar waist/boot z-fighting.
 */
public class AscensionArmorModel extends HumanoidModel<LivingEntity> {

    public static final ModelLayerLocation OUTER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "ascension_armor"),
            "outer"
    );

    public static final ModelLayerLocation INNER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "ascension_armor"),
            "inner"
    );

    public static final float SCULPT_SCALE = 0.5F;

    public AscensionArmorModel(ModelPart root) {
        super(root);
        setSculptScale(SCULPT_SCALE);
    }

    public void setSculptScale(float scale) {
        applyScale(this.head, scale);
        applyScale(this.body, scale);
        applyScale(this.rightArm, scale);
        applyScale(this.leftArm, scale);
        applyScale(this.rightLeg, scale);
        applyScale(this.leftLeg, scale);
    }

    private static void applyScale(ModelPart limb, float scale) {
        if (limb.hasChild("sculpt")) {
            ModelPart sculpt = limb.getChild("sculpt");
            sculpt.xScale = scale;
            sculpt.yScale = scale;
            sculpt.zScale = scale;
        }
    }

    /**
     * Copies pose/rotations from the wearer's HumanoidModel and toggles visibility strictly for
     * the requested armor slot while keeping all 0.5F sculpt child scales intact.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void syncFrom(HumanoidModel<?> source, EquipmentSlot slot) {
        ((HumanoidModel) source).copyPropertiesTo((HumanoidModel) this);
        this.setAllVisible(false);
        this.hat.visible = false;
        switch (slot) {
            case HEAD -> this.head.visible = true;
            case CHEST -> {
                this.body.visible = true;
                this.rightArm.visible = true;
                this.leftArm.visible = true;
            }
            case LEGS -> {
                this.body.visible = true;
                this.rightLeg.visible = true;
                this.leftLeg.visible = true;
            }
            case FEET -> {
                this.rightLeg.visible = true;
                this.leftLeg.visible = true;
            }
            default -> {
            }
        }
    }

    private static PartDefinition createBaseHumanoidRoots(MeshDefinition mesh) {
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        return root;
    }

    public static LayerDefinition createOuterLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = createBaseHumanoidRoots(mesh);

        // HEAD -> Helmet (Layer 1: 256x256)
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
        head.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-9F, -17F, -9F, 18, 18, 18, CubeDeformation.NONE)
                        .texOffs(73, 0).addBox(-10F, -17F, -10F, 20, 4, 5, CubeDeformation.NONE)
                        .texOffs(124, 0).addBox(-2F, -19F, -11F, 4, 6, 3, CubeDeformation.NONE)
                        .texOffs(139, 0).addBox(-3F, -18F, -8F, 6, 2, 16, CubeDeformation.NONE)
                        .texOffs(184, 0).addBox(-10F, -8F, -10F, 7, 8, 6, CubeDeformation.NONE)
                        .texOffs(211, 0).addBox(3F, -8F, -10F, 7, 8, 6, CubeDeformation.NONE)
                        .texOffs(238, 0).addBox(-3F, -3F, -10F, 6, 3, 2, CubeDeformation.NONE)
                        .texOffs(0, 37).addBox(-11F, -13F, -4F, 2, 7, 8, CubeDeformation.NONE)
                        .texOffs(21, 37).addBox(9F, -13F, -4F, 2, 7, 8, CubeDeformation.NONE)
                        .texOffs(42, 37).addBox(-11F, -19F, -2F, 2, 7, 5, CubeDeformation.NONE)
                        .texOffs(57, 37).addBox(9F, -19F, -2F, 2, 7, 5, CubeDeformation.NONE)
                        .texOffs(72, 37).addBox(-11F, -23F, 0F, 2, 5, 3, CubeDeformation.NONE)
                        .texOffs(83, 37).addBox(9F, -23F, 0F, 2, 5, 3, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // BODY -> Chestplate (Layer 1: 256x256, ends cleanly at y=17 to avoid waist z-fighting)
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(94, 37).addBox(-9F, 0F, -5F, 18, 17, 10, CubeDeformation.NONE)
                        .texOffs(151, 37).addBox(-8F, -1F, -6F, 4, 10, 12, CubeDeformation.NONE)
                        .texOffs(184, 37).addBox(4F, -1F, -6F, 4, 10, 12, CubeDeformation.NONE)
                        .texOffs(217, 37).addBox(-4F, 4F, -6F, 8, 8, 2, CubeDeformation.NONE)
                        .texOffs(0, 65).addBox(-6F, 13F, -6F, 12, 5, 2, CubeDeformation.NONE)
                        .texOffs(29, 65).addBox(-5F, 3F, 4F, 10, 14, 2, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // RIGHT ARM -> Right Pauldron & Gauntlet
        PartDefinition rightArm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        rightArm.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(54, 65).addBox(-7F, -4F, -5F, 10, 24, 10, CubeDeformation.NONE)
                        .texOffs(95, 65).addBox(-9F, -5F, -6F, 12, 8, 12, CubeDeformation.NONE)
                        .texOffs(144, 65).addBox(-10F, -4F, -5F, 2, 5, 10, CubeDeformation.NONE)
                        .texOffs(169, 65).addBox(-8F, 12F, -6F, 11, 8, 12, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // LEFT ARM -> Left Pauldron & Gauntlet
        PartDefinition leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
        leftArm.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(216, 65).addBox(-3F, -4F, -5F, 10, 24, 10, CubeDeformation.NONE)
                        .texOffs(0, 100).addBox(-3F, -5F, -6F, 12, 8, 12, CubeDeformation.NONE)
                        .texOffs(49, 100).addBox(8F, -4F, -5F, 2, 5, 10, CubeDeformation.NONE)
                        .texOffs(74, 100).addBox(-3F, 12F, -6F, 11, 8, 12, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // RIGHT LEG -> Right Boot Greaves & Toe Cap
        PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
        rightLeg.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(121, 100).addBox(-5F, 15F, -5F, 10, 10, 10, new CubeDeformation(0.2F))
                        .texOffs(162, 100).addBox(-6F, 15F, -6F, 12, 3, 12, CubeDeformation.NONE)
                        .texOffs(211, 100).addBox(-2F, 17F, -6F, 4, 4, 2, CubeDeformation.NONE)
                        .texOffs(224, 100).addBox(-6F, 19F, -4F, 2, 5, 8, CubeDeformation.NONE)
                        .texOffs(0, 121).addBox(-5F, 20F, -7F, 10, 5, 3, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // LEFT LEG -> Left Boot Greaves & Toe Cap
        PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
        leftLeg.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(27, 121).addBox(-5F, 15F, -5F, 10, 10, 10, new CubeDeformation(0.2F))
                        .texOffs(68, 121).addBox(-6F, 15F, -6F, 12, 3, 12, CubeDeformation.NONE)
                        .texOffs(117, 121).addBox(-2F, 17F, -6F, 4, 4, 2, CubeDeformation.NONE)
                        .texOffs(130, 121).addBox(4F, 19F, -4F, 2, 5, 8, CubeDeformation.NONE)
                        .texOffs(151, 121).addBox(-5F, 20F, -7F, 10, 5, 3, CubeDeformation.NONE),
                PartPose.ZERO
        );

        return LayerDefinition.create(mesh, 256, 256);
    }

    public static LayerDefinition createInnerLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = createBaseHumanoidRoots(mesh);

        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));

        // BODY -> Waist Belt & Core Buckle (Layer 2: 128x128, slight 0.2F wrap around cuirass rim)
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
        body.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-9F, 17F, -5F, 18, 7, 10, new CubeDeformation(0.2F))
                        .texOffs(57, 0).addBox(-3F, 18F, -6F, 6, 6, 2, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // RIGHT LEG -> Right Thigh & Knee Core (ends cleanly at y=16 right above boots)
        PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
        rightLeg.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(74, 0).addBox(-5F, 0F, -5F, 10, 16, 10, CubeDeformation.NONE)
                        .texOffs(0, 27).addBox(-6F, 2F, -6F, 4, 9, 11, CubeDeformation.NONE)
                        .texOffs(31, 27).addBox(-3F, 8F, -6F, 6, 6, 2, CubeDeformation.NONE),
                PartPose.ZERO
        );

        // LEFT LEG -> Left Thigh & Knee Core
        PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
        leftLeg.addOrReplaceChild("sculpt",
                CubeListBuilder.create()
                        .texOffs(48, 27).addBox(-5F, 0F, -5F, 10, 16, 10, CubeDeformation.NONE)
                        .texOffs(89, 27).addBox(2F, 2F, -6F, 4, 9, 11, CubeDeformation.NONE)
                        .texOffs(0, 54).addBox(-3F, 8F, -6F, 6, 6, 2, CubeDeformation.NONE),
                PartPose.ZERO
        );

        return LayerDefinition.create(mesh, 128, 128);
    }
}
