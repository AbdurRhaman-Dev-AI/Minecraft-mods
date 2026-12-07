package com.abdur.adventuremod.client.renderer;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.client.model.AbyssalStalkerModel;
import com.abdur.adventuremod.entity.AbyssalStalkerEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class AbyssalStalkerRenderer extends MobRenderer<AbyssalStalkerEntity, AbyssalStalkerModel> {

    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/abyssal_stalker.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/abyssal_stalker_glow.png"));

    public AbyssalStalkerRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new AbyssalStalkerModel(ctx.bakeLayer(AbyssalStalkerModel.LAYER_LOCATION)), 0.55F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssalStalkerEntity entity) {
        return TEX;
    }
}
