package com.abdur.necromancy.client.mixin;

import com.abdur.necromancy.frostworld.RedShipbreaker;
import java.util.UUID;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flags the current thread when rendering a Crimson (Red-Light) Shipbreaker instance. */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.client.event.ShipbreakerClientState$ActiveClientEvent", remap = false)
public class ShipbreakerClientEventMixin {
    @Shadow(remap = false)
    @Final
    private UUID eventId;

    @Inject(method = "render", at = @At("HEAD"), remap = false, require = 0)
    private void necromancy$beginRedFlag(CallbackInfo ci) {
        RedShipbreaker.setRenderingRed(RedShipbreaker.isClientRed(this.eventId));
    }

    @Inject(method = "render", at = @At("RETURN"), remap = false, require = 0)
    private void necromancy$endRedFlag(CallbackInfo ci) {
        RedShipbreaker.setRenderingRed(false);
    }
}
