package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.ArcReactorBlockEntity;
import com.abdur.godtechascension.block.ArcReactorClientHooks;
import com.abdur.godtechascension.compat.create.CreateClientCompat;
import com.abdur.godtechascension.oil.OilScannerHelper;
import com.abdur.godtechascension.registry.ModBlockEntities;
import com.abdur.godtechascension.registry.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.model.ArmorStandArmorModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Registers client-only menu screens, HUD overlays, 3D Jetpack layers, sound hooks, and Create renderers.
 */
@EventBusSubscriber(modid = GodTechAscension.MODID, value = Dist.CLIENT)
public final class GodTechClientSetup {

    private GodTechClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ArcReactorClientHooks.setSoundSyncHandler(ArcReactorSoundManager::sync);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            ArcReactorSoundManager.stopAll();
            OilGuidanceState.clearAll();
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> OilGuidanceState.tickClient());
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, OilGuidanceWorldRenderer::onRenderLevelStage);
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
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.ALLOY_SYNTHESIZER.get(), AlloySynthesizerScreen::new);
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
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
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            var renderer = event.getSkin(skin);
            if (renderer instanceof LivingEntityRenderer<?, ?> living) {
                @SuppressWarnings("unchecked")
                var playerRenderer = (LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) living;
                playerRenderer.addLayer(new JetpackBackLayer<>(playerRenderer, event.getEntityModels()));
            }
        }

        var stand = event.getRenderer(EntityType.ARMOR_STAND);
        if (stand instanceof LivingEntityRenderer<?, ?> living) {
            @SuppressWarnings("unchecked")
            var standRenderer = (LivingEntityRenderer<ArmorStand, ArmorStandArmorModel>) living;
            standRenderer.addLayer(new JetpackBackLayer<>(standRenderer, event.getEntityModels()));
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
