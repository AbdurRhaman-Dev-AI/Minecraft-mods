package com.abdur.godtechascension.event;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.MkvReactorFallbackBlockEntity;
import com.abdur.godtechascension.compat.create.CreateCompat;
import com.abdur.godtechascension.item.AscensionArmorItem;
import com.abdur.godtechascension.item.GodPickaxeItem;
import com.abdur.godtechascension.network.GodTechNetwork;
import com.abdur.godtechascension.registry.ModBlockEntities;
import com.abdur.godtechascension.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registers block capabilities, Create integration, Exosuit/Jetpack fall immunity,
 * and leak-free dynamic illumination for the full glowing Ascension Armor Set.
 */
@EventBusSubscriber(modid = GodTechAscension.MODID)
public final class GodTechEvents {

    private static final int SUIT_LIGHT_LEVEL = 10;

    private record TrackedLight(ResourceKey<Level> dimension, BlockPos pos) {
    }

    private static final Map<UUID, TrackedLight> SUIT_LIGHTS = new ConcurrentHashMap<>();

    private GodTechEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) {
            broadcastPlayerLocations(sp.getServer());
        }
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 == 0) {
            broadcastPlayerLocations(server);
        }
    }

    private static void broadcastPlayerLocations(MinecraftServer server) {
        if (server == null) {
            return;
        }
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) {
            return;
        }
        List<GodTechNetwork.TrackedPlayerEntry> entries = new ArrayList<>(players.size());
        for (var sp : players) {
            entries.add(new GodTechNetwork.TrackedPlayerEntry(
                    sp.getUUID(),
                    sp.getGameProfile().getName(),
                    sp.getX(),
                    sp.getY(),
                    sp.getZ(),
                    sp.level().dimension().location().toString()
            ));
        }
        PacketDistributor.sendToAllPlayers(new GodTechNetwork.PlayerLocationsPayload(entries));
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player) {
            ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
            ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
            if (boots.is(ModItems.ASCENSION_BOOTS.get()) || chest.is(ModItems.ASCENSION_JETPACK.get())) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        Player player = event.getEntity();
        if (!player.getMainHandItem().is(ModItems.GOD_PICKAXE.get())) {
            return;
        }
        var face = event.getFace() != null ? event.getFace() : net.minecraft.core.Direction.UP;
        if (event.getLevel().isClientSide()) {
            GodPickaxeItem.spawnMiningSparksClient(event.getLevel(), Vec3.atCenterOf(event.getPos()), face, 8);
        } else if (event.getLevel() instanceof ServerLevel sl) {
            GodPickaxeItem.spawnMiningSparksServer(sl, Vec3.atCenterOf(event.getPos()), face, 8);
        }
    }

    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (player.tickCount % 4 != 0) {
            return;
        }
        MinecraftServer server = serverLevel.getServer();
        UUID uuid = player.getUUID();

        boolean fullArmor = AscensionArmorItem.isWearingFullSet(player);
        boolean holdingSword = player.getMainHandItem().is(ModItems.GOD_SWORD.get())
                || player.getOffhandItem().is(ModItems.GOD_SWORD.get());
        int desiredLightLevel = fullArmor ? SUIT_LIGHT_LEVEL : (holdingSword ? 9 : 0);

        if (!player.isAlive() || player.isSpectator() || desiredLightLevel <= 0) {
            clearTrackedLight(server, uuid);
            return;
        }

        BlockPos desired = resolveAirLightPos(serverLevel, player.blockPosition());
        TrackedLight current = SUIT_LIGHTS.get(uuid);
        if (desired == null) {
            clearTrackedLight(server, uuid);
            return;
        }

        if (current != null && current.dimension().equals(serverLevel.dimension()) && current.pos().equals(desired)) {
            var existing = serverLevel.getBlockState(desired);
            if (!existing.is(Blocks.LIGHT) || existing.getValue(LightBlock.LEVEL) != desiredLightLevel) {
                placeLight(serverLevel, desired, desiredLightLevel);
            }
            return;
        }

        clearTrackedLight(server, uuid);
        if (placeLight(serverLevel, desired, desiredLightLevel)) {
            SUIT_LIGHTS.put(uuid, new TrackedLight(serverLevel.dimension(), desired));
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player.level() instanceof ServerLevel sl) {
            clearTrackedLight(sl.getServer(), player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangeDim(PlayerEvent.PlayerChangedDimensionEvent event) {
        Player player = event.getEntity();
        if (player.level() instanceof ServerLevel sl) {
            clearTrackedLight(sl.getServer(), player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        MinecraftServer server = event.getServer();
        for (UUID id : ListCopyOfKeys()) {
            clearTrackedLight(server, id);
        }
        SUIT_LIGHTS.clear();
    }

    private static java.util.List<UUID> ListCopyOfKeys() {
        return java.util.List.copyOf(SUIT_LIGHTS.keySet());
    }

    private static BlockPos resolveAirLightPos(ServerLevel level, BlockPos feetPos) {
        BlockPos headPos = feetPos.above();
        if (isPlaceableLightSpot(level, headPos)) {
            return headPos;
        }
        if (isPlaceableLightSpot(level, feetPos)) {
            return feetPos;
        }
        return null;
    }

    private static boolean isPlaceableLightSpot(ServerLevel level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos)
                && level.isLoaded(pos)
                && (level.getBlockState(pos).isAir() || level.getBlockState(pos).is(Blocks.LIGHT));
    }

    private static boolean placeLight(ServerLevel level, BlockPos pos, int lightLevel) {
        if (!isPlaceableLightSpot(level, pos)) {
            return false;
        }
        return level.setBlock(
                pos,
                Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lightLevel),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
        );
    }

    private static void clearTrackedLight(MinecraftServer server, UUID uuid) {
        TrackedLight tracked = SUIT_LIGHTS.remove(uuid);
        if (tracked == null || server == null) {
            return;
        }
        ServerLevel oldLevel = server.getLevel(tracked.dimension());
        if (oldLevel != null && oldLevel.isLoaded(tracked.pos())
                && oldLevel.getBlockState(tracked.pos()).is(Blocks.LIGHT)) {
            oldLevel.setBlock(
                    tracked.pos(),
                    Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
            );
        }
    }

    @EventBusSubscriber(modid = GodTechAscension.MODID)
    public static final class ModBusEvents {
        private ModBusEvents() {
        }

        @SubscribeEvent
        public static void onCommonSetup(FMLCommonSetupEvent event) {
            if (ModList.get().isLoaded("create")) {
                event.enqueueWork(CreateCompat::onCommonSetup);
            }
        }

        @SubscribeEvent
        public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
            GodTechNetwork.onRegisterPayloads(event);
        }

        @SubscribeEvent
        public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
            event.registerBlockEntity(
                    Capabilities.EnergyStorage.BLOCK,
                    ModBlockEntities.MKV_REACTOR_CONTROLLER.get(),
                    (be, side) -> {
                        if (ModList.get().isLoaded("create")) {
                            return CreateCompat.getMkvEnergyStorage(be);
                        }
                        return be instanceof MkvReactorFallbackBlockEntity fb ? fb.getEnergyStorage() : null;
                    }
            );
            event.registerBlockEntity(
                    Capabilities.EnergyStorage.BLOCK,
                    ModBlockEntities.ALLOY_SYNTHESIZER.get(),
                    (be, side) -> be.getEnergyStorage()
            );
            event.registerBlockEntity(
                    Capabilities.ItemHandler.BLOCK,
                    ModBlockEntities.ALLOY_SYNTHESIZER.get(),
                    (be, side) -> be.getAutomationItemHandler()
            );
        }
    }
}
