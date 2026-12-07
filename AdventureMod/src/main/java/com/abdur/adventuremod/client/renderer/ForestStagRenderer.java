package com.abdur.adventuremod.client.renderer;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.client.model.ForestStagModel;
import com.abdur.adventuremod.entity.ForestStagEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ForestStagRenderer extends MobRenderer<ForestStagEntity, ForestStagModel> {

    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/forest_stag.png");

    public ForestStagRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new ForestStagModel(ctx.bakeLayer(ForestStagModel.LAYER_LOCATION)), 0.65F);
    }

    @Override
    public ResourceLocation getTextureLocation(ForestStagEntity entity) {
        return TEX;
    }
}
