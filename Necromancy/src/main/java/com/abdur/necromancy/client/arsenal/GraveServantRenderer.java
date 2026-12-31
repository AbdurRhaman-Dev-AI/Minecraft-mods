package com.abdur.necromancy.client.arsenal;

import com.abdur.necromancy.arsenal.GraveServant;
import com.abdur.necromancy.registry.ModArsenal;
import net.minecraft.client.model.SkeletonModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;

/** The normal skeleton with glowing green eyes. */
public class GraveServantRenderer extends SkeletonRenderer<GraveServant> {
    private static final RenderType EYES = RenderType.eyes(ModArsenal.id("textures/entity/grave_servant_eyes.png"));

    public GraveServantRenderer(EntityRendererProvider.Context context) {
        super(context);
        addLayer(new EyesLayer<GraveServant, SkeletonModel<GraveServant>>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }
}
