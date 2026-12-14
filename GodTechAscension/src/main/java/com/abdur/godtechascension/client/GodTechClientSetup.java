package com.abdur.godtechascension.client;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.ArcReactorBlockEntity;
import com.abdur.godtechascension.block.ArcReactorClientHooks;
import com.abdur.godtechascension.compat.create.CreateClientCompat;
import com.abdur.godtechascension.entity.VerticalCarpetEntity;
import com.abdur.godtechascension.item.ArmorGlowColor;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.abdur.godtechascension.item.GodPickaxeItem;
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
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.joml.Vector3f;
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
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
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

    public static final KeyMapping KEY_PLAYER_TRACKER = new KeyMapping(
            "key.godtechascension.player_tracker",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_TAB,
            "key.categories.godtechascension"
    );

    private static final DustParticleOptions SUIT_BLUE_GLOW_PARTICLE =
            new DustParticleOptions(new Vector3f(0.08F, 0.78F, 1.0F), 0.55F);
    private static final DustParticleOptions DELTA_POISON_GREEN_PARTICLE =
            new DustParticleOptions(new Vector3f(0.18F, 0.98F, 0.25F), 0.95F);
    private static final DustParticleOptions DELTA_CYAN_SPARK_PARTICLE =
            new DustParticleOptions(new Vector3f(0.15F, 0.92F, 1.0F), 0.75F);
    private static final DustParticleOptions EMPIRE_ICE_PARTICLE =
            new DustParticleOptions(new Vector3f(0.25F, 0.90F, 1.0F), 0.95F);
    private static final DustParticleOptions EMPIRE_EMBER_PARTICLE =
            new DustParticleOptions(new Vector3f(1.0F, 0.36F, 0.08F), 0.95F);

    private static BlockPos activeBedrockPos;
    private static int bedrockBreakTicks;

    private GodTechClientSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        ArcReactorClientHooks.setSoundSyncHandler(ArcReactorSoundManager::sync);
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, e -> {
            ArcReactorSoundManager.stopAll();
            OilGuidanceState.clearAll();
            PlayerTrackerState.clear();
        });
        NeoForge.EVENT_BUS.addListener(InputEvent.Key.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.screen != null || e.getAction() != GLFW.GLFW_PRESS) {
                return;
            }
            if (KEY_PLAYER_TRACKER.matches(e.getKey(), e.getScanCode())) {
                PlayerTrackerState.Mode mode = PlayerTrackerState.cycleMode();
                ChatFormatting fmt = switch (mode) {
                    case NAMES_AND_ARROWS -> ChatFormatting.AQUA;
                    case ARROWS_ONLY -> ChatFormatting.GOLD;
                    case OFF -> ChatFormatting.GRAY;
                };
                mc.player.displayClientMessage(Component.literal(mode.label()).withStyle(fmt), true);
            }
        });
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            OilGuidanceState.tickClient();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null && !mc.isPaused()) {
                var rng = mc.level.getRandom();
                // Full Armor Set electric blue plasma aura in dim areas
                if ((mc.player.tickCount % 3 == 0) && AscensionArmorItem.isWearingFullSet(mc.player)) {
                    int localLight = mc.level.getMaxLocalRawBrightness(mc.player.blockPosition().above());
                    if (localLight <= 11) {
                        double px = mc.player.getX() + (rng.nextDouble() - 0.5D) * 0.85D;
                        double py = mc.player.getY() + 0.25D + rng.nextDouble() * 1.45D;
                        double pz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 0.85D;
                        mc.level.addParticle(SUIT_BLUE_GLOW_PARTICLE, px, py, pz, 0.0D, 0.015D, 0.0D);
                    }
                }
                // God Sword moving / swinging Charged Creeper electric sparks
                boolean holdingSword = mc.player.getMainHandItem().is(ModItems.GOD_SWORD.get())
                        || mc.player.getOffhandItem().is(ModItems.GOD_SWORD.get());
                if (holdingSword && (mc.player.swinging || mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0012D)) {
                    if (mc.player.tickCount % 2 == 0) {
                        double sx = mc.player.getX() + (rng.nextDouble() - 0.5D) * 0.75D;
                        double sy = mc.player.getY() + 0.75D + rng.nextDouble() * 0.75D;
                        double sz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 0.75D;
                        mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK, sx, sy, sz, 0.0D, 0.02D, 0.0D);
                    }
                }
                tickAxeAnimations(mc);
                // God Pickaxe Bedrock mining & blue sparks whenever striking ground/blocks
                if (mc.player.getMainHandItem().is(ModItems.GOD_PICKAXE.get())
                        && mc.options.keyAttack.isDown()
                        && mc.hitResult instanceof BlockHitResult bhr
                        && bhr.getType() == HitResult.Type.BLOCK) {
                    BlockPos hitPos = bhr.getBlockPos();
                    if (mc.player.tickCount % 2 == 0) {
                        GodPickaxeItem.spawnMiningSparksClient(mc.level, bhr.getLocation(), bhr.getDirection(), 5);
                    }
                    if (mc.level.getBlockState(hitPos).is(Blocks.BEDROCK)) {
                        if (!hitPos.equals(activeBedrockPos)) {
                            if (activeBedrockPos != null) {
                                mc.level.destroyBlockProgress(mc.player.getId(), activeBedrockPos, -1);
                            }
                            activeBedrockPos = hitPos;
                            bedrockBreakTicks = 0;
                        }
                        bedrockBreakTicks++;
                        int stage = Math.min(9, (bedrockBreakTicks * 10) / GodPickaxeItem.BEDROCK_BREAK_TICKS);
                        mc.level.destroyBlockProgress(mc.player.getId(), hitPos, stage);
                        if (bedrockBreakTicks % 4 == 1) {
                            mc.player.swing(InteractionHand.MAIN_HAND);
                            mc.level.playLocalSound(
                                    hitPos.getX() + 0.5D, hitPos.getY() + 0.5D, hitPos.getZ() + 0.5D,
                                    SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.BLOCKS, 0.7F, 1.3F, false
                            );
                        }
                        if (bedrockBreakTicks >= GodPickaxeItem.BEDROCK_BREAK_TICKS) {
                            mc.level.destroyBlockProgress(mc.player.getId(), hitPos, -1);
                            PacketDistributor.sendToServer(new GodTechNetwork.BreakBedrockPayload(hitPos));
                            activeBedrockPos = null;
                            bedrockBreakTicks = 0;
                        }
                    } else if (activeBedrockPos != null) {
                        mc.level.destroyBlockProgress(mc.player.getId(), activeBedrockPos, -1);
                        activeBedrockPos = null;
                        bedrockBreakTicks = 0;
                    }
                } else if (activeBedrockPos != null) {
                    mc.level.destroyBlockProgress(mc.player.getId(), activeBedrockPos, -1);
                    activeBedrockPos = null;
                    bedrockBreakTicks = 0;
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
        // Plasma Pistol Left-Click shot + passing Right-Click straight through Vertical Carpets
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, e -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.gameMode == null || mc.level == null) {
                return;
            }
            if (e.isAttack() && mc.player.getMainHandItem().is(ModItems.PLASMA_RAILGUN.get())) {
                if (!mc.player.getCooldowns().isOnCooldown(ModItems.PLASMA_RAILGUN.get())) {
                    PacketDistributor.sendToServer(new GodTechNetwork.FirePlasmaPistolPayload());
                    e.setSwingHand(true);
                } else {
                    e.setSwingHand(false);
                }
                e.setCanceled(true);
                return;
            }
            if (!e.isUseItem()) {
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
        event.register(KEY_PLAYER_TRACKER);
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

        IClientItemExtensions weapon3dExt = new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return GodWeaponItemRenderer.getInstance();
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                if (itemStack.is(ModItems.PLASMA_RAILGUN.get())) {
                    return HumanoidModel.ArmPose.BOW_AND_ARROW;
                }
                return HumanoidModel.ArmPose.ITEM;
            }
        };
        event.registerItem(
                weapon3dExt,
                ModItems.GOD_SWORD.get(),
                ModItems.GOD_PICKAXE.get(),
                ModItems.DELTA_AXE.get(),
                ModItems.EMPIRE_AXE.get(),
                ModItems.PLASMA_RAILGUN.get()
        );
    }

    private static void tickAxeAnimations(Minecraft mc) {
        boolean holdingDelta = mc.player.getMainHandItem().is(ModItems.DELTA_AXE.get())
                || mc.player.getOffhandItem().is(ModItems.DELTA_AXE.get());
        boolean holdingEmpire = mc.player.getMainHandItem().is(ModItems.EMPIRE_AXE.get())
                || mc.player.getOffhandItem().is(ModItems.EMPIRE_AXE.get());
        if (!holdingDelta && !holdingEmpire) {
            return;
        }
        var rng = mc.level.getRandom();
        boolean moving = mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0012D;
        boolean swinging = mc.player.swinging;

        if (holdingDelta && (swinging || moving || mc.player.tickCount % 4 == 0)) {
            int count = swinging ? 3 : 1;
            for (int i = 0; i < count; i++) {
                double px = mc.player.getX() + (rng.nextDouble() - 0.5D) * 0.85D;
                double py = mc.player.getY() + 0.75D + rng.nextDouble() * 0.85D;
                double pz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 0.85D;
                mc.level.addAlwaysVisibleParticle(
                        rng.nextInt(3) == 0 ? DELTA_CYAN_SPARK_PARTICLE : DELTA_POISON_GREEN_PARTICLE,
                        true, px, py, pz, 0.0D, 0.025D, 0.0D
                );
            }
            if (swinging && mc.player.swingTime == 1) {
                spawnAxeSwingArc(mc, true);
            }
        }
        if (holdingEmpire && (swinging || moving || mc.player.tickCount % 4 == 0)) {
            int count = swinging ? 3 : 1;
            for (int i = 0; i < count; i++) {
                double px = mc.player.getX() + (rng.nextDouble() - 0.5D) * 0.85D;
                double py = mc.player.getY() + 0.75D + rng.nextDouble() * 0.85D;
                double pz = mc.player.getZ() + (rng.nextDouble() - 0.5D) * 0.85D;
                boolean frost = (mc.player.tickCount + i) % 2 == 0;
                mc.level.addAlwaysVisibleParticle(
                        frost ? ParticleTypes.SNOWFLAKE : EMPIRE_EMBER_PARTICLE,
                        true, px, py, pz, 0.0D, frost ? 0.01D : 0.03D, 0.0D
                );
            }
            if (swinging && mc.player.swingTime == 1) {
                spawnAxeSwingArc(mc, false);
            }
        }
    }

    private static void spawnAxeSwingArc(Minecraft mc, boolean isDelta) {
        Vec3 eye = mc.player.getEyePosition(1.0F);
        Vec3 look = mc.player.getViewVector(1.0F).normalize();
        Vec3 right = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (right.lengthSqr() < 1.0E-4D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(look).normalize();
        for (int i = 0; i <= 8; i++) {
            double frac = (i / 8.0D) * 2.0D - 1.0D;
            Vec3 pos = eye.add(look.scale(1.35D))
                    .add(right.scale(frac * 0.85D))
                    .add(up.scale(0.18D - frac * 0.32D));
            if (isDelta) {
                mc.level.addAlwaysVisibleParticle(
                        i % 2 == 0 ? DELTA_POISON_GREEN_PARTICLE : DELTA_CYAN_SPARK_PARTICLE,
                        true, pos.x, pos.y, pos.z, look.x * 0.04D, 0.02D, look.z * 0.04D
                );
            } else {
                mc.level.addAlwaysVisibleParticle(
                        i % 2 == 0 ? EMPIRE_ICE_PARTICLE : ParticleTypes.FLAME,
                        true, pos.x, pos.y, pos.z, look.x * 0.04D, 0.02D, look.z * 0.04D
                );
            }
        }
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
    public static void onAddPackFinders(AddPackFindersEvent event) {
        if (event.getPackType() == PackType.CLIENT_RESOURCES) {
            event.addPackFinders(
                    ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "resourcepacks/clean_glass"),
                    PackType.CLIENT_RESOURCES,
                    Component.literal("GodTech: Clean Seamless Glass"),
                    PackSource.BUILT_IN,
                    true,
                    Pack.Position.TOP
            );
        }
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(
                (stack, tintIndex) -> tintIndex == 1 ? ArmorGlowColor.getItemTintArgb(stack) : -1,
                ModItems.ASCENSION_HELMET.get(),
                ModItems.ASCENSION_CHESTPLATE.get(),
                ModItems.ASCENSION_LEGGINGS.get(),
                ModItems.ASCENSION_BOOTS.get()
        );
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
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "player_tracker_hud"),
                PlayerTrackerOverlay::render
        );
    }
}
