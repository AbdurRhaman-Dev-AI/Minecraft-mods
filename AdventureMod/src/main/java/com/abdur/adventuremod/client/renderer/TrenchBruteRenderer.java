package com.abdur.adventuremod.client.renderer;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.client.model.TrenchBruteModel;
import com.abdur.adventuremod.entity.TrenchBruteEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class TrenchBruteRenderer extends MobRenderer<TrenchBruteEntity, TrenchBruteModel> {

    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/trench_brute.png");
    private static final RenderType GLOW = RenderType.eyes(ResourceLocation.fromNamespaceAndPath(
            AdventureMod.MODID, "textures/entity/trench_brute_glow.png"));

    public TrenchBruteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new TrenchBruteModel(ctx.bakeLayer(TrenchBruteModel.LAYER_LOCATION)), 0.85F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(TrenchBruteEntity entity) {
        return TEX;
    }
}
