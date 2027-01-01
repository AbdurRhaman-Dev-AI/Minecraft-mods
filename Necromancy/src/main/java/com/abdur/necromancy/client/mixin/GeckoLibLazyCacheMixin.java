package com.abdur.necromancy.client.mixin;

import com.abdur.necromancy.client.LazyGeckoCache;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Defers baking of {@code necromancy} GeckoLib models and animations until first render. */
@Mixin(value = GeckoLibCache.class, remap = false)
public abstract class GeckoLibLazyCacheMixin {
    @Shadow
    private static Map<ResourceLocation, BakedAnimations> ANIMATIONS;

    @Shadow
    private static Map<ResourceLocation, BakedGeoModel> MODELS;

    @Inject(method = "reload", at = @At("HEAD"), cancellable = true)
    private static void necromancy$lazyReload(
            PreparableReloadListener.PreparationBarrier stage,
            ResourceManager resourceManager,
            ProfilerFiller prepProfiler,
            ProfilerFiller reloadProfiler,
            Executor backgroundExecutor,
            Executor gameExecutor,
            CallbackInfoReturnable<CompletableFuture<Void>> cir
    ) {
        cir.setReturnValue(LazyGeckoCache.reload(
                stage,
                resourceManager,
                prepProfiler,
                reloadProfiler,
                backgroundExecutor,
                gameExecutor,
                (anims, models) -> {
                    ANIMATIONS = anims;
                    MODELS = models;
                }
        ));
    }
}
