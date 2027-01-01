package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.FlowerLimiter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Limits live Overworld flower feature placements (such as bonemeal flower bursts) without affecting chunkgen RNG. */
@Mixin(SimpleBlockFeature.class)
public class SimpleBlockFeatureMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void necromancy$limitLiveFlowers(FeaturePlaceContext<SimpleBlockConfiguration> context,
            CallbackInfoReturnable<Boolean> cir) {
        if (!(context.level() instanceof ServerLevel serverLevel))
            return;
        BlockState state = context.config().toPlace().getState(RandomSource.create(context.origin().asLong()), context.origin());
        if (!FlowerLimiter.allowLiveFeaturePlacement(serverLevel, context.origin(), state)) {
            cir.setReturnValue(false);
        }
    }
}
