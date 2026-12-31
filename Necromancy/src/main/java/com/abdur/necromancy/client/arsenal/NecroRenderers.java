package com.abdur.necromancy.client.arsenal;

import com.abdur.necromancy.arsenal.NecroAnimated;
import com.abdur.necromancy.arsenal.NecroArmor;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.arsenal.NecroCrate;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Renderers are created on first use, so a dedicated server never loads these client classes. */
public final class NecroRenderers {
    private NecroRenderers() {}

    public static <T extends Item & NecroAnimated> GeoRenderProvider item(T item) {
        return new ItemProvider<T>(new DefaultedItemGeoModel<>(ModArsenal.id(item.modelName())));
    }

    public static GeoRenderProvider crateItem(String model) {
        return new ItemProvider<NecroCrate.CrateItem>(new DefaultedBlockGeoModel<>(ModArsenal.id(model)));
    }

    public static GeoRenderProvider armor(String model) {
        return new GeoRenderProvider() {
            private GeoArmorRenderer<NecroArmor> renderer;

            @Override
            public <E extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(@Nullable E entity, ItemStack stack, @Nullable EquipmentSlot slot, @Nullable HumanoidModel<E> original) {
                if (renderer == null) {
                    renderer = new GeoArmorRenderer<>(new DefaultedItemGeoModel<NecroArmor>(ModArsenal.id(model)) {
                        @Override
                        protected String subtype() {
                            return "armor";
                        }
                    });
                    GeoArmorRenderer<NecroArmor> armorRenderer = renderer;
                    renderer.addRenderLayer(new AutoGlowingGeoLayer<>(renderer) {
                        @Override
                        public void render(PoseStack pose, NecroArmor animatable, software.bernie.geckolib.cache.object.BakedGeoModel baked,
                                net.minecraft.client.renderer.RenderType type, MultiBufferSource buffers,
                                com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick, int light, int overlay) {
                            net.minecraft.world.entity.Entity camera = net.minecraft.client.Minecraft.getInstance().getCameraEntity();
                            net.minecraft.world.entity.Entity wearer = armorRenderer.getCurrentEntity();
                            if (camera == null || (wearer != null && camera.distanceToSqr(wearer) > 24.0 * 24.0))
                                return;
                            super.render(pose, animatable, baked, type, buffers, buffer, partialTick, light, overlay);
                        }
                    });
                }
                return renderer;
            }
        };
    }

    private static class ItemProvider<T extends Item & software.bernie.geckolib.animatable.GeoItem> implements GeoRenderProvider {
        private final GeoModel<T> model;
        private GeoItemRenderer<T> renderer;

        ItemProvider(GeoModel<T> model) {
            this.model = model;
        }

        @Override
        public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
            if (renderer == null) {
                ItemDisplayContext[] currentContext = { ItemDisplayContext.NONE };
                GeoItemRenderer<T> itemRenderer = new GeoItemRenderer<>(model) {
                    @Override
                    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                            MultiBufferSource buffers, int packedLight, int packedOverlay) {
                        currentContext[0] = context;
                        super.renderByItem(stack, context, pose, buffers, packedLight, packedOverlay);
                    }
                };
                itemRenderer.addRenderLayer(new AutoGlowingGeoLayer<>(itemRenderer) {
                    @Override
                    public void render(PoseStack pose, T animatable, software.bernie.geckolib.cache.object.BakedGeoModel baked,
                            net.minecraft.client.renderer.RenderType type, MultiBufferSource buffers,
                            com.mojang.blaze3d.vertex.VertexConsumer buffer, float partialTick, int light, int overlay) {
                        ItemDisplayContext ctx = currentContext[0];
                        if (ctx == ItemDisplayContext.GUI || ctx == ItemDisplayContext.GROUND)
                            return;
                        super.render(pose, animatable, baked, type, buffers, buffer, partialTick, light, overlay);
                    }
                });
                renderer = itemRenderer;
            }
            return renderer;
        }
    }
}
