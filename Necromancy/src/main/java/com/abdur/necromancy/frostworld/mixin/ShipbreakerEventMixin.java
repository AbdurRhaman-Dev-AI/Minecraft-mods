package com.abdur.necromancy.frostworld.mixin;

import com.abdur.necromancy.frostworld.FrostShipbreaker;
import com.abdur.necromancy.frostworld.RedShipbreaker;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Permanently restricts Shipbreaker to {@code necromancy:frost_realm}, tracks active events,
 * syncs Crimson (Red-Light) Shipbreaker IDs to clients once per newly tracked player, and
 * swaps Red Shipbreaker physics from instant-kill / raw griefing to fair heavy damage plus
 * capped {@code mobGriefing}-respecting ice and structure breaching.
 */
@Pseudo
@Mixin(targets = "dev.obscuria.aquamirae.server.event.ShipbreakerEvent", remap = false)
public class ShipbreakerEventMixin {
    @Shadow(remap = false)
    @Final
    public UUID id;

    @Shadow(remap = false)
    private double headIndex;

    @Inject(method = "trigger", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void necromancy$frostOnlyTrigger(ServerLevel level, Vec3 pos,
                                                    CallbackInfoReturnable<Object> cir) {
        if (!FrostShipbreaker.isShipbreakerAllowed(level)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "<init>", at = @At("RETURN"), remap = false, require = 0)
    private void necromancy$onConstruct(CallbackInfo ci) {
        FrostShipbreaker.onEventStarted(this.id);
        if (RedShipbreaker.consumeSpawningRed()) {
            RedShipbreaker.markRed(this.id);
        }
    }

    @Inject(
            method = "trackPlayer",
            at = @At(value = "NEW", target = "dev/obscuria/aquamirae/network/ClientboundShipbreakerAddPayload"),
            remap = false,
            require = 0
    )
    private void necromancy$syncRedBeforeAdd(ServerPlayer player, CallbackInfo ci) {
        if (RedShipbreaker.isServerRed(this.id)) {
            RedShipbreaker.syncToPlayer(player, this.id);
        }
    }

    @Inject(method = "onStop", at = @At("HEAD"), remap = false, require = 0)
    private void necromancy$onStop(ServerLevel level, CallbackInfo ci) {
        FrostShipbreaker.onEventStopped(this.id);
        RedShipbreaker.unmarkRed(level, this.id);
    }

    @Inject(method = "killEntitiesNear", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$skipInstantKillForRed(ServerLevel level, Vec3 pos, double radius, CallbackInfo ci) {
        if (RedShipbreaker.isServerRed(this.id)) {
            ci.cancel();
        }
    }

    @Inject(method = "breakBlocksNear", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void necromancy$skipRawGriefForRed(ServerLevel level, Vec3 pos, double radius, CallbackInfo ci) {
        if (RedShipbreaker.isServerRed(this.id)) {
            ci.cancel();
        }
    }

    @Inject(method = "applyPhysics", at = @At("TAIL"), remap = false, require = 0)
    private void necromancy$applyRedPhysics(ServerLevel level, CallbackInfo ci) {
        if (RedShipbreaker.isServerRed(this.id)) {
            RedShipbreaker.applyRedDestruction(level, this.id, this, this.headIndex);
        }
    }
}
