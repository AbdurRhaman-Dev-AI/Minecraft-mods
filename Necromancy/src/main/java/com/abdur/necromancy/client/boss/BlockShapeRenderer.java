package com.abdur.necromancy.client.boss;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;

/**
 * An entity built from stacked blocks: the ice mirrors, the void tentacles, and the stand-in for a boss whose model is
 * not there.
 */
public class BlockShapeRenderer<T extends Entity> extends EntityRenderer<T> {
    private final BlockRenderDispatcher blocks;
    private final BlockState state;
    private final float width, depth;
    private final int pieces;
    private final float sway;

    public BlockShapeRenderer(EntityRendererProvider.Context context, BlockState state, float width, float depth, int pieces, float sway) {
        super(context);
        this.blocks = context.getBlockRenderDispatcher();
        this.state = state;
        this.width = width;
        this.depth = depth;
        this.pieces = pieces;
        this.sway = sway;
    }

    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float height = entity.getBbHeight() / pieces, time = entity.tickCount + partialTick;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-entity.getViewYRot(partialTick)));
        for (int i = 0; i < pieces; i++) {
            float lean = sway * i / pieces, taper = sway == 0 ? 1 : 1 - .6f * i / pieces;
            pose.pushPose();
            pose.translate(Mth.sin(time * .12f + i * .6f) * lean, i * height, Mth.cos(time * .09f + i * .5f) * lean);
            pose.scale(width * taper, height, depth * taper);
            pose.translate(-.5, 0, -.5);
            blocks.renderSingleBlock(state, pose, buffer, sway == 0 ? 0xF000F0 : light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
        pose.popPose();
        super.render(entity, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
