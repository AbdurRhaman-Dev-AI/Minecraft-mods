package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.VerticalCarpetBlock;
import com.abdur.godtechascension.entity.VerticalCarpetEntity;
import com.abdur.godtechascension.registry.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Renders zero-space VerticalCarpetEntity flush against its supporting wall block
 * using the colored Vertical Carpet block model and vanilla wool textures.
 */
public class VerticalCarpetEntityRenderer extends EntityRenderer<VerticalCarpetEntity> {

    private static final ResourceLocation BLOCK_ATLAS = InventoryMenu.BLOCK_ATLAS;

    public VerticalCarpetEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(
            VerticalCarpetEntity entity,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight) {
        poseStack.pushPose();
        BlockPos pos = entity.getPos();
        // Entity origin is at AABB center; translate back to exact block corner (pos.x, pos.y, pos.z)
        poseStack.translate(pos.getX() - entity.getX(), pos.getY() - entity.getY(), pos.getZ() - entity.getZ());

        BlockState state = ModBlocks.VERTICAL_CARPETS.get(entity.getColor()).get()
                .defaultBlockState()
                .setValue(VerticalCarpetBlock.FACING, entity.getDirection());

        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        dispatcher.renderSingleBlock(state, poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(VerticalCarpetEntity entity) {
        return BLOCK_ATLAS;
    }
}
