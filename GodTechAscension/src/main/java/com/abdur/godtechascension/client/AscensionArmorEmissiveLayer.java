package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Renders fullbright glowing blue/cyan plasma channels & cores on top of the carved
 * Ascension Armor Set for both Players and Armor Stands.
 * When worn in dim/dark environments (especially as a Full Set), adds an electric blue
 * additive aura pass so every blue detail radiates sci-fi light in the dark.
 */
public class AscensionArmorEmissiveLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation LAYER_1_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/models/armor/ascension_layer_1_emissive.png"
    );
    private static final ResourceLocation LAYER_2_EMISSIVE = ResourceLocation.fromNamespaceAndPath(
            GodTechAscension.MODID, "textures/models/armor/ascension_layer_2_emissive.png"
    );

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    private final AscensionArmorModel outerModel;
    private final AscensionArmorModel innerModel;

    public AscensionArmorEmissiveLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
        super(parent);
        this.outerModel = new AscensionArmorModel(modelSet.bakeLayer(AscensionArmorModel.OUTER_LAYER));
        this.innerModel = new AscensionArmorModel(modelSet.bakeLayer(AscensionArmorModel.INNER_LAYER));
    }

    @Override
    public void render(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            T entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        int blockLight = LightTexture.block(packedLight);
        int skyLight = LightTexture.sky(packedLight);
        float maxLight = Math.max(blockLight, skyLight);
        float darkness = Mth.clamp((13.0F - maxLight) / 13.0F, 0.0F, 1.0F);
        boolean fullSet = AscensionArmorItem.isWearingFullSet(entity);

        float pulse = 0.90F + 0.10F * Mth.sin((entity.tickCount + partialTick) * 0.14F);
        int coreColor = FastColor.ARGB32.color(Math.round(pulse * 255.0F), 220, 248, 255);

        // Soft blue glow halo intensifies automatically in darkness and with the full suit
        float auraAlphaF = fullSet
                ? (0.28F + 0.55F * darkness) * pulse
                : (0.14F + 0.30F * darkness) * pulse;
        int auraColor = FastColor.ARGB32.color(Mth.clamp(Math.round(auraAlphaF * 255.0F), 0, 255), 56, 204, 255);

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!(stack.getItem() instanceof AscensionArmorItem armorItem) || armorItem.getEquipmentSlot() != slot) {
                continue;
            }
            boolean isLegs = slot == EquipmentSlot.LEGS;
            AscensionArmorModel model = isLegs ? innerModel : outerModel;
            ResourceLocation tex = isLegs ? LAYER_2_EMISSIVE : LAYER_1_EMISSIVE;

            model.syncFrom(this.getParentModel(), slot);

            // Pass 1: crisp fullbright carved blue plasma lines slightly proud of base mesh (zero z-fight)
            model.setSculptScale(AscensionArmorModel.SCULPT_SCALE + 0.002F);
            VertexConsumer coreConsumer = bufferSource.getBuffer(RenderType.armorCutoutNoCull(tex));
            model.renderToBuffer(poseStack, coreConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, coreColor);

            // Pass 2: soft additive blue light aura in the dark
            if (auraAlphaF > 0.05F) {
                model.setSculptScale(AscensionArmorModel.SCULPT_SCALE + 0.009F);
                VertexConsumer haloConsumer = bufferSource.getBuffer(RenderType.eyes(tex));
                model.renderToBuffer(poseStack, haloConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, auraColor);
            }

            model.setSculptScale(AscensionArmorModel.SCULPT_SCALE);
        }
    }
}
