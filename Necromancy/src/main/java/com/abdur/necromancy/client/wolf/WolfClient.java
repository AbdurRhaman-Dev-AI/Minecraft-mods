package com.abdur.necromancy.client.wolf;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.client.NearGlowLayer;
import com.abdur.necromancy.wolf.DemonWolf;
import com.abdur.necromancy.wolf.ModWolf;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** Draws the Demon Wolf: glow, a collar in the chosen colour and the armour when it wears one. */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class WolfClient {
    private static final double MAX_RENDER_DIST_SQ = 48.0 * 48.0;

    private WolfClient() {
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModWolf.DEMON_WOLF.get(), context -> {
            var renderer = new GeoEntityRenderer<DemonWolf>(context, new DefaultedEntityGeoModel<>(
                    ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "demon_wolf"), true)) {
                {
                    shadowRadius = 1.4f;
                }

                @Override
                public boolean shouldRender(DemonWolf wolf, Frustum view, double x, double y, double z) {
                    return wolf.distanceToSqr(x, y, z) < MAX_RENDER_DIST_SQ && super.shouldRender(wolf, view, x, y, z);
                }

                @Override
                public void renderRecursively(PoseStack pose, DemonWolf wolf, GeoBone bone, RenderType type, MultiBufferSource buffers,
                        VertexConsumer buffer, boolean again, float partialTick, int light, int overlay, int colour) {
                    String name = bone.getName();
                    if (name.startsWith("armor_") && !wolf.armoured() || name.equals("collar") && !wolf.isTame())
                        return;
                    if (name.equals("collar"))
                        colour = wolf.collar().getTextureDiffuseColor();
                    super.renderRecursively(pose, wolf, bone, type, buffers, buffer, again, partialTick, light, overlay, colour);
                }
            };
            renderer.withScale(1.25f);
            renderer.addRenderLayer(new NearGlowLayer<>(renderer, 24.0));
            return renderer;
        });
    }
}
