package com.abdur.necromancy.frostworld.mixin;

import com.abdur.necromancy.frostworld.FrostShipbreaker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Permanently blocks ShipbreakerEvent.trigger outside {@code necromancy:frost_realm} (spawner, boss, jukebox). */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.server.event.ShipbreakerEvent", remap = false)
public class ShipbreakerEventMixin {
    @Inject(method = "trigger", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void necromancy$frostOnlyTrigger(ServerLevel level, Vec3 pos,
                                                    CallbackInfoReturnable<Object> cir) {
        if (!FrostShipbreaker.isShipbreakerAllowed(level)) {
            cir.setReturnValue(null);
        }
    }
}
