package com.abdur.godtechascension.network;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.registry.ModItems;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers network payloads for GodTech: Ascension (such as opening worn Jetpack 64-slot storage).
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

    private GodTechNetwork() {
    }

    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                OpenJetpackStoragePayload.TYPE,
                OpenJetpackStoragePayload.STREAM_CODEC,
                GodTechNetwork::handleOpenJetpackStorage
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
}
