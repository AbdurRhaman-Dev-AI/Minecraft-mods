package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.FlowerLimiter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Limits spontaneous Overworld flower and ornamental-plant regrowth/spread on random ticks. */
@Mixin(BlockBehaviour.BlockStateBase.class)
public class PlantRandomTickMixin {
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void necromancy$limitPlantTick(ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        BlockState self = (BlockState) (Object) this;
        if (!FlowerLimiter.allowRandomTick(level, pos, self, random)) {
            ci.cancel();
        }
    }
}
