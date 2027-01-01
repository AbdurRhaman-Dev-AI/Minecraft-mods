package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.registry.ModEntities;
import com.abdur.necromancy.registry.ModItems;
import com.abdur.necromancy.registry.ModParticles;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Registers client item extensions and animated purple light/smoke VFX for the Necromancy Scythe.
 */
@EventBusSubscriber(modid = NecromancyMod.MODID, value = Dist.CLIENT)
public final class NecromancyClientSetup {

    private NecromancyClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(LowSpecTuner::applyClientOptionsIfFirstRun);
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, ScytheVfxHandler::onInteractionKey);
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, ScytheVfxHandler::onClientTick);
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, ScytheVfxHandler::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, ScytheVfxHandler::onLogout);
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.PURPLE_SMOKE.get(), PurpleSmokeParticle.Provider::new);
        event.registerSpriteSet(ModParticles.PURPLE_SPARK.get(), PurpleSparkParticle.Provider::new);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.HELL_WOLF.get(), HellWolfRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(
                new IClientItemExtensions() {
                    @Override
                    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                        return ScytheItemRenderer.getInstance();
                    }

                    @Override
                    public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                        return HumanoidModel.ArmPose.ITEM;
                    }
                },
                ModItems.NECROMANCY_SCYTHE.get()
        );
    }
}
