package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.ArcReactorBlockEntity;
import com.abdur.godtechascension.block.ArcReactorClientHooks;
import com.abdur.godtechascension.compat.create.CreateClientCompat;
import com.abdur.godtechascension.entity.VerticalCarpetEntity;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.abdur.godtechascension.network.GodTechNetwork;
import com.abdur.godtechascension.oil.OilScannerHelper;
import com.abdur.godtechascension.registry.ModBlockEntities;
import com.abdur.godtechascension.registry.ModEntities;
import com.abdur.godtechascension.registry.ModItems;
import com.abdur.godtechascension.registry.ModMenus;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmorStandArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import org.joml.Vector3f;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Registers client-only menu screens, HUD overlays, 3D Jetpack layers, sound hooks, and Create renderers.
 */
@EventBusSubscriber(modid = GodTechAscension.MODID, value = Dist.CLIENT)
public final class GodTechClientSetup {

    public static final KeyMapping KEY_OPEN_JETPACK_STORAGE = new KeyMapping(
            "key.godtechascension.open_jetpack_storage",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            "key.categories.godtechascension"
    );

    private static final DustParticleOptions SUIT_BLUE_GLOW_PARTICLE =
            new DustParticleOptions(new Vector3f(0.08F, 0.78F, 1.0F), 0.55F);

    private GodTechClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ArcReactorClientHooks.setSoundSyncHandler(ArcReactorSoundManager::sync);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            ArcReactorSoundManager.stopAll();
            OilGuidanceState.clearAll();
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            OilGuidanceState.tickClient();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && !mc.isPaused()
                    && (mc.player.tickCount % 3 == 0)
                    && AscensionArmorItem.isWearingFullSet(mc.player)) {
                int localLight = mc.level.getMaxLocalRawBrightness(mc.player.blockPosition().above());
                if (localLight <= 11) {
                    var rng = mc.level.getRandom();
                    double px = mc.player.getX() + (rng.nextDouble() - 0.5D) * 0.85D;
                    double py = mc.player.getY() + 0.25D + rng.nextDouble() * 1.45D;
                    double pz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 0.85D;
                    mc.level.addParticle(SUIT_BLUE_GLOW_PARTICLE, px, py, pz, 0.0D, 0.015D, 0.0D);
                }
            }
            while (KEY_OPEN_JETPACK_STORAGE.consumeClick()) {
                if (mc.player != null && mc.screen == null) {
                    PacketDistributor.sendToServer(new GodTechNetwork.OpenJetpackStoragePayload());
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, OilGuidanceWorldRenderer::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Pre.class, JetpackInventoryButtonOverlay::onScreenRenderPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, ScreenEvent.RenderInventoryMobEffects.class, JetpackInventoryButtonOverlay::onRenderInventoryMobEffects);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.Render.Post.class, JetpackInventoryButtonOverlay::onScreenRenderPost);
        NeoForge.EVENT_BUS.addListener(ScreenEvent.MouseButtonPressed.Pre.class, JetpackInventoryButtonOverlay::onMouseButtonPressedPre);
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickBlock.class, e -> {
            if (e.getLevel().isClientSide()
                    && e.getHand() == InteractionHand.MAIN_HAND
                    && e.getEntity().getMainHandItem().isEmpty()
                    && OilGuidanceState.isWearingAscensionHelmet(e.getEntity())
                    && OilScannerHelper.isSurfaceScanner(e.getLevel().getBlockState(e.getPos()))) {
                OilGuidanceState.onRightClickScanner(e.getEntity(), e.getLevel(), e.getPos());
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.RightClickEmpty.class, e -> {
            if (e.getLevel().isClientSide()
                    && e.getHand() == InteractionHand.MAIN_HAND
                    && e.getEntity().isShiftKeyDown()
                    && OilGuidanceState.isWearingAscensionHelmet(e.getEntity())
                    && OilGuidanceState.hasActiveTarget()) {
                OilGuidanceState.clearTarget();
                e.getEntity().displayClientMessage(
                        Component.literal("Oil Reserve GPS cleared.").withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
        });
        // Allow placing/interacting with blocks straight through any Vertical Carpet under the crosshair
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            if (!e.isUseItem()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null || mc.level == null) {
                return;
            }
            if (!(mc.hitResult instanceof EntityHitResult ehr)
                    || !(ehr.getEntity() instanceof VerticalCarpetEntity)) {
                return;
            }
            InteractionHand hand = e.getHand();
            var held = mc.player.getItemInHand(hand);
            if (mc.player.isShiftKeyDown() && VerticalCarpetEntity.isCreateWrench(held)) {
                return;
            }
            if (held.isEmpty()) {
                return;
            }
            double reach = mc.player.blockInteractionRange();
            Vec3 eyePos = mc.player.getEyePosition(1.0F);
            Vec3 lookEnd = eyePos.add(mc.player.getViewVector(1.0F).scale(reach));
            BlockHitResult realHit = mc.level.clip(new ClipContext(
                    eyePos, lookEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
            InteractionResult result;
            if (realHit.getType() == HitResult.Type.BLOCK) {
                result = mc.gameMode.useItemOn(mc.player, hand, realHit);
            } else {
                result = mc.gameMode.useItem(mc.player, hand);
            }
            e.setSwingHand(result.shouldSwing());
            e.setCanceled(true);
        });
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KEY_OPEN_JETPACK_STORAGE);
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.ALLOY_SYNTHESIZER.get(), AlloySynthesizerScreen::new);
        event.register(ModMenus.JETPACK_STORAGE.get(), JetpackStorageScreen::new);
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.VERTICAL_CARPET.get(), VerticalCarpetEntityRenderer::new);
        if (ModList.get().isLoaded("create")) {
            CreateClientCompat.registerRenderers(event);
        } else {
            event.registerBlockEntityRenderer(
                    (BlockEntityType<ArcReactorBlockEntity>) (BlockEntityType<?>) ModBlockEntities.ARC_REACTOR.get(),
                    ArcReactorFallbackRenderer::new
            );
        }
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(JetpackModel.LAYER_LOCATION, JetpackModel::createBodyLayer);
        event.registerLayerDefinition(AscensionArmorModel.OUTER_LAYER, AscensionArmorModel::createOuterLayer);
        event.registerLayerDefinition(AscensionArmorModel.INNER_LAYER, AscensionArmorModel::createInnerLayer);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        IClientItemExtensions ascensionArmorExt = new IClientItemExtensions() {
            private AscensionArmorModel outerModel;
            private AscensionArmorModel innerModel;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(
                    LivingEntity livingEntity,
                    ItemStack itemStack,
                    EquipmentSlot equipmentSlot,
                    HumanoidModel<?> original
            ) {
                var entityModels = Minecraft.getInstance().getEntityModels();
                boolean isLegs = equipmentSlot == EquipmentSlot.LEGS;
                AscensionArmorModel model;
                if (isLegs) {
                    if (innerModel == null) {
                        innerModel = new AscensionArmorModel(entityModels.bakeLayer(AscensionArmorModel.INNER_LAYER));
                    }
                    model = innerModel;
                } else {
                    if (outerModel == null) {
                        outerModel = new AscensionArmorModel(entityModels.bakeLayer(AscensionArmorModel.OUTER_LAYER));
                    }
                    model = outerModel;
                }
                model.syncFrom(original, equipmentSlot);
                return model;
            }
        };
        event.registerItem(
                ascensionArmorExt,
                ModItems.ASCENSION_HELMET.get(),
                ModItems.ASCENSION_CHESTPLATE.get(),
                ModItems.ASCENSION_LEGGINGS.get(),
                ModItems.ASCENSION_BOOTS.get()
        );
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            var renderer = event.getSkin(skin);
            if (renderer instanceof LivingEntityRenderer<?, ?> living) {
                @SuppressWarnings("unchecked")
                var playerRenderer = (LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) living;
                playerRenderer.addLayer(new JetpackBackLayer<>(playerRenderer, event.getEntityModels()));
                playerRenderer.addLayer(new AscensionArmorEmissiveLayer<>(playerRenderer, event.getEntityModels()));
            }
        }

        var stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand instanceof LivingEntityRenderer<?, ?> living) {
            @SuppressWarnings("unchecked")
            var standRenderer = (LivingEntityRenderer<ArmorStand, ArmorStandArmorModel>) living;
            standRenderer.addLayer(new JetpackBackLayer<>(standRenderer, event.getEntityModels()));
            standRenderer.addLayer(new AscensionArmorEmissiveLayer<>(standRenderer, event.getEntityModels()));
        }
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "jetpack_hud"),
                JetpackHudOverlay::render
        );
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "oil_guidance_hud"),
                OilGuidanceHudOverlay::render
        );
    }
}
