package com.abdur.necromancy.client;

import com.abdur.necromancy.NecromancyMod;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.lang.ref.SoftReference;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.loading.FileLoader;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;

/**
 * Replaces GeckoLib's eager full-bake cache for the {@code necromancy} namespace with a
 * demand-loaded adaptive LRU + SoftReference cache. On low-RAM PCs (<= 4 GB heap) only
 * 6 active models are kept strongly pinned so unused boss/realm models are reclaimed
 * immediately by GC.
 */
public final class LazyGeckoCache {
    private static final Logger LOGGER = LogManager.getLogger("BrokenSeal/LazyGeckoCache");
    private static final Set<String> EXCLUDED_NAMESPACES = Set.of("moreplayermodels", "customnpcs", "gunsrpg");
    private static final int STRONG_CACHE_LIMIT = Runtime.getRuntime().maxMemory() <= 4_300_000_000L ? 6 : 16;

    private LazyGeckoCache() {
    }

    public static CompletableFuture<Void> reload(
            PreparableReloadListener.PreparationBarrier stage,
            ResourceManager resourceManager,
            ProfilerFiller prepProfiler,
            ProfilerFiller reloadProfiler,
            Executor backgroundExecutor,
            Executor gameExecutor,
            BiConsumer<Map<ResourceLocation, BakedAnimations>, Map<ResourceLocation, BakedGeoModel>> setter
    ) {
        Map<ResourceLocation, BakedAnimations> eagerAnims = new Object2ObjectOpenHashMap<>();
        Map<ResourceLocation, BakedGeoModel> eagerModels = new Object2ObjectOpenHashMap<>();
        Set<ResourceLocation> lazyAnimKeys = Collections.synchronizedSet(new LinkedHashSet<>());
        Set<ResourceLocation> lazyModelKeys = Collections.synchronizedSet(new LinkedHashSet<>());

        CompletableFuture<Void> animTask = loadResources(
                backgroundExecutor,
                resourceManager,
                "animations",
                loc -> FileLoader.loadAnimationsFile(loc, resourceManager),
                eagerAnims::put,
                lazyAnimKeys
        );
        CompletableFuture<Void> modelTask = loadResources(
                backgroundExecutor,
                resourceManager,
                "geo",
                loc -> bakeModel(loc, resourceManager),
                eagerModels::put,
                lazyModelKeys
        );

        return CompletableFuture.allOf(animTask, modelTask)
                .thenCompose(stage::wait)
                .thenAcceptAsync(v -> {
                    Set<ResourceLocation> frozenAnimKeys = Collections.unmodifiableSet(new HashSet<>(lazyAnimKeys));
                    Set<ResourceLocation> frozenModelKeys = Collections.unmodifiableSet(new HashSet<>(lazyModelKeys));

                    Map<ResourceLocation, BakedAnimations> animMap = new LazyCacheMap<>(
                            eagerAnims,
                            frozenAnimKeys,
                            loc -> loadAnimationSafe(loc, liveResourceManager(resourceManager))
                    );
                    Map<ResourceLocation, BakedGeoModel> modelMap = new LazyCacheMap<>(
                            eagerModels,
                            frozenModelKeys,
                            loc -> bakeModelSafe(loc, liveResourceManager(resourceManager))
                    );

                    setter.accept(animMap, modelMap);
                    LOGGER.info(
                            "Lazy GeckoLib cache active (LRU={}): {} necromancy models and {} animations deferred (other mods eager: {} models, {} animations)",
                            STRONG_CACHE_LIMIT, frozenModelKeys.size(), frozenAnimKeys.size(), eagerModels.size(), eagerAnims.size()
                    );
                }, gameExecutor);
    }

    private static ResourceManager liveResourceManager(ResourceManager fallback) {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null) {
            ResourceManager current = mc.getResourceManager();
            if (current != null) {
                return current;
            }
        }
        return fallback;
    }

    private static <T> CompletableFuture<Void> loadResources(
            Executor executor,
            ResourceManager resourceManager,
            String folder,
            Function<ResourceLocation, T> loader,
            BiConsumer<ResourceLocation, T> eagerSink,
            Set<ResourceLocation> lazyKeys
    ) {
        return CompletableFuture.supplyAsync(
                () -> resourceManager.listResources(folder, LazyGeckoCache::isGeckoJson),
                executor
        ).thenComposeAsync(resources -> {
            List<CompletableFuture<Void>> futures = new ArrayList<>();
            for (ResourceLocation loc : resources.keySet()) {
                if (NecromancyMod.MODID.equals(loc.getNamespace())) {
                    lazyKeys.add(loc);
                    continue;
                }
                futures.add(CompletableFuture.supplyAsync(() -> {
                    try {
                        return loader.apply(loc);
                    } catch (Throwable t) {
                        LOGGER.error("Failed to load GeckoLib resource {}", loc, t);
                        return null;
                    }
                }, executor).thenAccept(val -> {
                    if (val != null) {
                        synchronized (eagerSink) {
                            eagerSink.accept(loc, val);
                        }
                    }
                }));
            }
            return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new));
        }, executor);
    }

    private static boolean isGeckoJson(ResourceLocation loc) {
        String ns = loc.getNamespace().toLowerCase(Locale.ROOT);
        if (EXCLUDED_NAMESPACES.contains(ns)) {
            return false;
        }
        return loc.getPath().endsWith(".json");
    }

    private static BakedGeoModel bakeModel(ResourceLocation loc, ResourceManager resourceManager) {
        Model raw = FileLoader.loadModelFile(loc, resourceManager);
        return BakedModelFactory.getForNamespace(loc.getNamespace())
                .constructGeoModel(GeometryTree.fromModel(raw));
    }

    private static BakedGeoModel bakeModelSafe(ResourceLocation loc, ResourceManager resourceManager) {
        try {
            return bakeModel(loc, resourceManager);
        } catch (Throwable t) {
            LOGGER.error("Lazy load failed for geo model {} (cached as failed until reload)", loc, t);
            return null;
        }
    }

    private static BakedAnimations loadAnimationSafe(ResourceLocation loc, ResourceManager resourceManager) {
        try {
            return FileLoader.loadAnimationsFile(loc, resourceManager);
        } catch (Throwable t) {
            LOGGER.error("Lazy load failed for animation {} (cached as failed until reload)", loc, t);
            return null;
        }
    }

    /**
     * Thread-safe hybrid map: eager entries for external mods, plus an adaptive strong LRU +
     * SoftReference cache + negative failure cache for {@code necromancy}. Overrides {@link #keySet()}
     * so inspecting keys never triggers eager baking of all 152 models.
     */
    private static final class LazyCacheMap<T> extends AbstractMap<ResourceLocation, T> {
        private final Map<ResourceLocation, T> eager;
        private final Set<ResourceLocation> lazyKeys;
        private final Set<ResourceLocation> allKeys;
        private final Set<ResourceLocation> failedKeys = ConcurrentHashMap.newKeySet();
        private final Function<ResourceLocation, T> loader;
        private final Map<ResourceLocation, SoftReference<T>> softCache = new ConcurrentHashMap<>();
        private final LinkedHashMap<ResourceLocation, T> strongLru = new LinkedHashMap<>(STRONG_CACHE_LIMIT + 4, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<ResourceLocation, T> eldest) {
                return size() > STRONG_CACHE_LIMIT;
            }
        };

        private LazyCacheMap(Map<ResourceLocation, T> eager, Set<ResourceLocation> lazyKeys, Function<ResourceLocation, T> loader) {
            this.eager = eager;
            this.lazyKeys = lazyKeys;
            LinkedHashSet<ResourceLocation> union = new LinkedHashSet<>(eager.keySet());
            union.addAll(lazyKeys);
            this.allKeys = Collections.unmodifiableSet(union);
            this.loader = loader;
        }

        @Override
        public T get(Object key) {
            if (!(key instanceof ResourceLocation loc)) {
                return null;
            }
            T hit = eager.get(loc);
            if (hit != null) {
                return hit;
            }
            if (!lazyKeys.contains(loc) || failedKeys.contains(loc)) {
                return null;
            }
            synchronized (strongLru) {
                T strong = strongLru.get(loc);
                if (strong != null) {
                    return strong;
                }
            }
            SoftReference<T> ref = softCache.get(loc);
            T soft = ref == null ? null : ref.get();
            if (soft != null) {
                synchronized (strongLru) {
                    strongLru.put(loc, soft);
                }
                return soft;
            }
            synchronized (this) {
                if (failedKeys.contains(loc)) {
                    return null;
                }
                SoftReference<T> recheck = softCache.get(loc);
                T already = recheck == null ? null : recheck.get();
                if (already != null) {
                    synchronized (strongLru) {
                        strongLru.put(loc, already);
                    }
                    return already;
                }
                T loaded = loader.apply(loc);
                if (loaded != null) {
                    softCache.put(loc, new SoftReference<>(loaded));
                    synchronized (strongLru) {
                        strongLru.put(loc, loaded);
                    }
                } else {
                    failedKeys.add(loc);
                }
                return loaded;
            }
        }

        @Override
        public boolean containsKey(Object key) {
            return (key instanceof ResourceLocation loc) && allKeys.contains(loc) && !failedKeys.contains(loc);
        }

        @Override
        public Set<ResourceLocation> keySet() {
            return allKeys;
        }

        @Override
        public int size() {
            return allKeys.size();
        }

        @Override
        public Set<Entry<ResourceLocation, T>> entrySet() {
            LinkedHashMap<ResourceLocation, T> snapshot = new LinkedHashMap<>(eager);
            for (ResourceLocation loc : lazyKeys) {
                T val = get(loc);
                if (val != null) {
                    snapshot.put(loc, val);
                }
            }
            return Collections.unmodifiableSet(snapshot.entrySet());
        }
    }
}
