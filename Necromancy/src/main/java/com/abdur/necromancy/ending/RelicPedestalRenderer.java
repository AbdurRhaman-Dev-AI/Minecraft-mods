package com.abdur.necromancy.ending;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** The relic turning slowly above its pedestal. */
final class RelicPedestalRenderer implements BlockEntityRenderer<RelicPedestalBlockEntity> {
    private final ItemRenderer items;

    RelicPedestalRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.getItemRenderer();
    }

    @Override
    public int getViewDistance() {
        return 32;
    }

    @Override
    public void render(RelicPedestalBlockEntity pedestal, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        ItemStack relic = pedestal.relic();
        if (relic.isEmpty() || pedestal.getLevel() == null)
            return;
        float age = pedestal.getLevel().getGameTime() % 24000 + partialTick;
        pose.pushPose();
        pose.translate(.5, 1.25 + Math.sin(age / 12) * .04, .5);
        pose.mulPose(Axis.YP.rotationDegrees(age * 2 % 360));
        items.renderStatic(relic, ItemDisplayContext.GROUND, LightTexture.FULL_BRIGHT,
                overlay, pose, buffers, pedestal.getLevel(), 0);
        pose.popPose();
    }
}
