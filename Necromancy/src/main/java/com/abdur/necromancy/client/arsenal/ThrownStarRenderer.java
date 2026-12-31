package com.abdur.necromancy.client.arsenal;

import com.abdur.necromancy.arsenal.ThrownStar;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

/** The star spins flat through the air. */
public class ThrownStarRenderer extends EntityRenderer<ThrownStar> {
    private final ItemRenderer items;

    public ThrownStarRenderer(EntityRendererProvider.Context context) {
        super(context);
        items = context.getItemRenderer();
    }

    @Override
    public void render(ThrownStar star, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.translate(0, .12, 0);
        pose.mulPose(Axis.YP.rotationDegrees((star.tickCount + partialTick) * 42));
        pose.mulPose(Axis.XP.rotationDegrees(80));
        items.renderStatic(star.getItem(), ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffer, star.level(), star.getId());
        pose.popPose();
        super.render(star, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownStar star) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
