package com.abdur.godtechascension.network;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.client.PlayerTrackerState;
import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.item.GodPickaxeItem;
import com.abdur.godtechascension.item.PlasmaRailgunItem;
import com.abdur.godtechascension.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Registers network payloads for GodTech: Ascension (Jetpack storage, Plasma Pistol firing, Bedrock breaking).
 */
public final class GodTechNetwork {

    public static final int CHEST_INVENTORY_SLOT = 38; // Inventory.armor slot 2 (CHEST)

    public record OpenJetpackStoragePayload() implements CustomPacketPayload {
        public static final Type<OpenJetpackStoragePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "open_jetpack_storage"));
        public static final StreamCodec<ByteBuf, OpenJetpackStoragePayload> STREAM_CODEC =
                StreamCodec.unit(new OpenJetpackStoragePayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record FirePlasmaPistolPayload() implements CustomPacketPayload {
        public static final Type<FirePlasmaPistolPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "fire_plasma_pistol"));
        public static final StreamCodec<ByteBuf, FirePlasmaPistolPayload> STREAM_CODEC =
                StreamCodec.unit(new FirePlasmaPistolPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BreakBedrockPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<BreakBedrockPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "break_bedrock"));
        public static final StreamCodec<ByteBuf, BreakBedrockPayload> STREAM_CODEC =
                BlockPos.STREAM_CODEC.map(BreakBedrockPayload::new, BreakBedrockPayload::pos);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record TrackedPlayerEntry(UUID id, String name, double x, double y, double z, String dimension) {
        public static final StreamCodec<ByteBuf, TrackedPlayerEntry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, TrackedPlayerEntry::id,
                ByteBufCodecs.STRING_UTF8, TrackedPlayerEntry::name,
                ByteBufCodecs.DOUBLE, TrackedPlayerEntry::x,
                ByteBufCodecs.DOUBLE, TrackedPlayerEntry::y,
                ByteBufCodecs.DOUBLE, TrackedPlayerEntry::z,
                ByteBufCodecs.STRING_UTF8, TrackedPlayerEntry::dimension,
                TrackedPlayerEntry::new
        );
    }

    public record PlayerLocationsPayload(List<TrackedPlayerEntry> players) implements CustomPacketPayload {
        public static final Type<PlayerLocationsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(GodTechAscension.MODID, "player_locations"));
        public static final StreamCodec<ByteBuf, PlayerLocationsPayload> STREAM_CODEC =
                TrackedPlayerEntry.STREAM_CODEC.apply(ByteBufCodecs.list())
                        .map(PlayerLocationsPayload::new, PlayerLocationsPayload::players);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private GodTechNetwork() {
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                OpenJetpackStoragePayload.TYPE,
                OpenJetpackStoragePayload.STREAM_CODEC,
                GodTechNetwork::handleOpenJetpackStorage
        );
        registrar.playToServer(
                FirePlasmaPistolPayload.TYPE,
                FirePlasmaPistolPayload.STREAM_CODEC,
                GodTechNetwork::handleFirePlasmaPistol
        );
        registrar.playToServer(
                BreakBedrockPayload.TYPE,
                BreakBedrockPayload.STREAM_CODEC,
                GodTechNetwork::handleBreakBedrock
        );
        registrar.playToClient(
                PlayerLocationsPayload.TYPE,
                PlayerLocationsPayload.STREAM_CODEC,
                GodTechNetwork::handlePlayerLocations
        );
    }

    private static void handleOpenJetpackStorage(OpenJetpackStoragePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            if (serverPlayer.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.ASCENSION_JETPACK.get())) {
                AscensionJetpackItem.openStorageMenu(serverPlayer, CHEST_INVENTORY_SLOT);
                return;
            }
            int heldSlot = AscensionJetpackItem.findJetpackSlot(serverPlayer);
            if (heldSlot >= 0) {
                AscensionJetpackItem.openStorageMenu(serverPlayer, heldSlot);
            }
        });
    }

    private static void handleFirePlasmaPistol(FirePlasmaPistolPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            ItemStack main = serverPlayer.getMainHandItem();
            if (main.is(ModItems.PLASMA_RAILGUN.get())) {
                PlasmaRailgunItem.firePlasmaAttack(serverPlayer, main);
            }
        });
    }

    private static void handleBreakBedrock(BreakBedrockPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer serverPlayer)) {
                return;
            }
            if (!serverPlayer.getMainHandItem().is(ModItems.GOD_PICKAXE.get())) {
                return;
            }
            if (serverPlayer.level() instanceof ServerLevel sl) {
                GodPickaxeItem.breakBedrock(serverPlayer, sl, payload.pos());
            }
        });
    }

    private static void handlePlayerLocations(PlayerLocationsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> PlayerTrackerState.updatePlayers(payload.players()));
    }
}
