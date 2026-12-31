package com.abdur.necromancy.ending;

import com.abdur.necromancy.NecromancyMod;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** The hatchling, with eyes that glow violet. */
final class HatchlingRenderer extends MobRenderer<GuardianHatchling, HatchlingModel> {
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID,
            "textures/entity/guardian_hatchling.png");
    private static final RenderType EYES = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID,
            "textures/entity/guardian_hatchling_eyes.png"));

    HatchlingRenderer(EntityRendererProvider.Context context) {
        super(context, new HatchlingModel(context.bakeLayer(HatchlingModel.LAYER)), .4F);
        addLayer(new EyesLayer<GuardianHatchling, HatchlingModel>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(GuardianHatchling young) {
        return SKIN;
    }
}
