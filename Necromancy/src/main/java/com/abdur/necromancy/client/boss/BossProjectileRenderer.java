package com.abdur.necromancy.client.boss;

import com.abdur.necromancy.boss.BossProjectile;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Thrown rocks, ice and blades, drawn with vanilla blocks and items and turned the way they fly. */
public class BossProjectileRenderer extends EntityRenderer<BossProjectile> {
    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public BossProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override
    public void render(BossProjectile projectile, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        BossProjectile.Look look = projectile.look();
        float size = projectile.size(), time = projectile.tickCount + partialTick;
        Vec3 v = projectile.getDeltaMovement();
        pose.pushPose();
        pose.translate(0, projectile.getBbHeight() / 2, 0);
        boolean tumbles = look == BossProjectile.Look.ROCK || look == BossProjectile.Look.METEOR || look == BossProjectile.Look.VOID_ORB;
        if (tumbles) {
            pose.mulPose(Axis.YP.rotationDegrees(time * 11));
            pose.mulPose(Axis.XP.rotationDegrees(time * 17));
        } else if (v.lengthSqr() > 1.0E-4) {
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(v.x, v.z)));
            pose.mulPose(Axis.XP.rotation((float) -Math.asin(v.y / v.length())));
        }
        if (look.block != null) {
            if (look == BossProjectile.Look.ICE_LANCE)
                pose.scale(size * .45f, size * .45f, size * 2);
            else
                pose.scale(size, size, size);
            pose.translate(-.5, -.5, -.5);
            blocks.renderSingleBlock(look.block.defaultBlockState(), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        } else {
            // Item pictures point up and to the right: lay them along the flight direction
            pose.mulPose(Axis.YP.rotationDegrees(-90));
            pose.mulPose(Axis.ZP.rotationDegrees(-45));
            pose.scale(size * 1.5f, size * 1.5f, size * 1.5f);
            items.renderStatic(look.stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffer,
                    projectile.level(), projectile.getId());
        }
        pose.popPose();
        super.render(projectile, yaw, partialTick, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(BossProjectile projectile) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
