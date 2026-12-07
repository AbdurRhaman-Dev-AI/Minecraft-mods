package com.abdur.adventuremod.client.renderer;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.client.model.SkyFalconModel;
import com.abdur.adventuremod.entity.SkyFalconEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SkyFalconRenderer extends MobRenderer<SkyFalconEntity, SkyFalconModel> {

    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/sky_falcon.png");

    public SkyFalconRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SkyFalconModel(ctx.bakeLayer(SkyFalconModel.LAYER_LOCATION)), 0.35F);
    }

    @Override
    public ResourceLocation getTextureLocation(SkyFalconEntity entity) {
        return TEX;
    }
}
