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
 * Renders the fullbright glowing cyan plasma channels and cores on top of the carved
 * Ascension Armor Set for both Players and Armor Stands.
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
        float pulse = 0.88F + 0.12F * Mth.sin((entity.tickCount + partialTick) * 0.12F);
        int alpha = Math.round(pulse * 255.0F);
        int color = FastColor.ARGB32.color(alpha, 255, 255, 255);

        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!(stack.getItem() instanceof AscensionArmorItem armorItem) || armorItem.getEquipmentSlot() != slot) {
                continue;
            }
            boolean isLegs = slot == EquipmentSlot.LEGS;
            AscensionArmorModel model = isLegs ? innerModel : outerModel;
            ResourceLocation tex = isLegs ? LAYER_2_EMISSIVE : LAYER_1_EMISSIVE;

            model.syncFrom(this.getParentModel(), slot);
            VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucentEmissive(tex, false));
            model.renderToBuffer(poseStack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        }
    }
}
