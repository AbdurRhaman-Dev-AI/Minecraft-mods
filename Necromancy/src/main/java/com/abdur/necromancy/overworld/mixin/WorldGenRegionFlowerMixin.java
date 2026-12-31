package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.FlowerLimiter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thins Overworld flowers and ornamental plants placed during chunk generation. */
@Mixin(WorldGenRegion.class)
public class WorldGenRegionFlowerMixin {
    @Inject(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",
            at = @At("HEAD"), cancellable = true)
    private void necromancy$limitFlowers(BlockPos pos, BlockState state, int flags, int recursionLeft,
            CallbackInfoReturnable<Boolean> cir) {
        if (FlowerLimiter.isThinnedGroundPlant(state)
                && !FlowerLimiter.allowWorldgenPlacement((WorldGenRegion) (Object) this, pos, state)) {
            cir.setReturnValue(false);
        }
    }
}
