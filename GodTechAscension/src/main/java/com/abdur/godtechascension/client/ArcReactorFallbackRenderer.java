package com.abdur.godtechascension.client;

import com.abdur.godtechascension.block.ArcReactorBlock;
import com.abdur.godtechascension.block.ArcReactorBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Fallback BlockEntityRenderer for Arc Reactor when Create is not installed.
 * Renders enclosed flowing animated lava inside the sealed glass tank when active.
 */
public class ArcReactorFallbackRenderer implements BlockEntityRenderer<ArcReactorBlockEntity> {

    public ArcReactorFallbackRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            ArcReactorBlockEntity be,
            float partialTicks,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay
    ) {
        if (be.getBlockState().getOptionalValue(ArcReactorBlock.LIT).orElse(false)) {
            ArcReactorLavaRenderer.renderEnclosedLava(be.getLevel(), partialTicks, poseStack, bufferSource);
            ArcReactorLavaRenderer.renderGlowSquidTunnel(
                    be.getLevel(), partialTicks, Direction.Axis.Z, poseStack, bufferSource);
        }
    }
}
