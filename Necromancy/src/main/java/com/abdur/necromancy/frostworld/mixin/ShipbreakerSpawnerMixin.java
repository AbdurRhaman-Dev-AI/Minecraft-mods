package com.abdur.necromancy.frostworld.mixin;

import com.abdur.necromancy.frostworld.FrostShipbreaker;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Permanently blocks Aquamirae's natural Shipbreaker spawner outside {@code necromancy:frost_realm}. */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.server.spawner.ShipbreakerSpawner", remap = false)
public class ShipbreakerSpawnerMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$frostOnlyTick(ServerLevel level, boolean spawnEnemies, boolean spawnFriendlies,
                                          CallbackInfoReturnable<Integer> cir) {
        if (!FrostShipbreaker.isShipbreakerAllowed(level)) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "trySpawn", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$frostOnlyTrySpawn(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
        if (!FrostShipbreaker.isShipbreakerAllowed(level)) {
            cir.setReturnValue(false);
        }
    }
}
