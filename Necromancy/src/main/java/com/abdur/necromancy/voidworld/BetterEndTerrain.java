package com.abdur.necromancy.voidworld;

import com.mojang.serialization.MapCodec;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Scope BetterEnd's static terrain state under its own lock to isolate the actual End. */
final class BetterEndTerrain implements DensityFunction.SimpleFunction {
    private static final int OFFSET = 8192;
    private static final int HEIGHT = 256;
    private final VoidBiomeSource source;
    private final ThreadLocal<Column> columns = ThreadLocal.withInitial(Column::new);
    private volatile Session session;
    private final ThreadLocal<BiomeCache> biomes = ThreadLocal.withInitial(BiomeCache::new);
    private long seed;
    private Climate.Sampler sampler;

    BetterEndTerrain(VoidBiomeSource source) { this.source = source; }

    synchronized void bind(long seed, Climate.Sampler sampler) {
        if (this.seed != seed || this.sampler != sampler)
            session = null;
        this.seed = seed;
        this.sampler = sampler;
    }

    private Session session() {
        Session active = session;
        if (active != null)
            return active;
        synchronized (this) {
            if (session == null) {
                if (sampler == null)
                    throw new IllegalStateException("Void terrain requested before seed binding");
                session = new Session(seed, sampler);
            }
            return session;
        }
    }

    Holder<Biome> biome(int x, int y, int z) {
        Session active = session();
        BiomeCache cache = biomes.get();
        if (cache.owner != active || cache.values.size() >= 4096) {
            cache.owner = active;
            cache.values.clear();
        }
        long key = BlockPos.asLong(x, y, z);
        return cache.values.computeIfAbsent(key, ignored ->
                active.scopedBiome(() -> active.delegate.getNoiseBiome(x + OFFSET / 4, y, z + OFFSET / 4, active.sampler)));
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX(), y = context.blockY(), z = context.blockZ();
        double reserve = source.reserve(x, z);
        double shelf = Math.max(-1, Math.min(1, Math.min((78 - y) / 12.0, (y - 45) / 12.0)));
        if (reserve >= 1)
            return shelf;
        double terrain = -1;
        if (y >= 0 && y < HEIGHT) {
            Column column = columns.get();
            Session active = session();
            if (column.owner != active || column.x != x || column.z != z) {
                column.owner = active;
                active.scoped(() -> {
                    active.fill(column.values, x + OFFSET, z + OFFSET);
                    return null;
                });
                column.x = x;
                column.z = z;
            }
            int index = y / 8;
            double fraction = (y % 8) / 8.0;
            terrain = column.values[index] * (1 - fraction) + column.values[index + 1] * fraction;
        }
        return Math.max(-64, Math.min(64, terrain * (1 - reserve) + shelf * reserve));
    }

    @Override public double minValue() { return -64; }
    @Override public double maxValue() { return 64; }
    @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        // The owning generator serializes the fallback settings, then rebuilds this runtime function.
        return KeyDispatchDataCodec.of(MapCodec.unit(this));
    }

    private static final class BiomeCache {
        Session owner;
        final Map<Long, Holder<Biome>> values = new HashMap<>();
    }

    private static final class Column {
        Session owner;
        int x = Integer.MIN_VALUE, z = Integer.MIN_VALUE;
        final double[] values = new double[HEIGHT / 8 + 1];
    }

    private static final class Session {
        private final ReentrantLock lock;
        private final Field[] fields;
        private final Object[] state;
        private final Map<Object, Object> sharedCache;
        private final Map<Object, Object> cache = new HashMap<>();
        private final Method fill;
        private final BiomeSource delegate;
        private final Climate.Sampler sampler;

        @SuppressWarnings("unchecked")
        Session(long seed, Climate.Sampler sampler) {
            this.sampler = sampler;
            try {
                Class<?> terrain = Class.forName("org.betterx.betterend.world.generator.TerrainGenerator");
                Class<?> config = Class.forName("org.betterx.wover.generator.api.biomesource.end.WoverEndConfig");
                Class<?> biomeSource = Class.forName("org.betterx.wover.generator.impl.biomesource.end.WoverEndBiomeSource");
                lock = (ReentrantLock) field(terrain, "LOCKER").get(null);
                sharedCache = (Map<Object, Object>) field(terrain, "TERRAIN_BOOL_CACHE_MAP").get(null);
                String[] names = {"largeIslands", "mediumIslands", "smallIslands", "noise1", "noise2", "biomeSource", "config", "sampler"};
                fields = new Field[names.length];
                for (int i = 0; i < names.length; i++)
                    fields[i] = field(terrain, names[i]);
                fill = terrain.getMethod("fillTerrainDensity", double[].class, int.class, int.class, int.class, int.class, int.class);
                delegate = (BiomeSource) biomeSource.getConstructor(config).newInstance(config.getField("MINECRAFT_18").get(null));
                biomeSource.getMethod("setMaxHeight", int.class).invoke(delegate, HEIGHT);
                lock.lock();
                try {
                    Object[] previous = snapshot();
                    Map<Object, Object> previousCache = new HashMap<>(sharedCache);
                    try {
                        terrain.getMethod("initNoise", long.class, BiomeSource.class, Climate.Sampler.class)
                                .invoke(null, seed, delegate, sampler);
                        biomeSource.getMethod("setSeed", long.class).invoke(delegate, seed);
                        biomeSource.getMethod("reloadBiomes").invoke(delegate);
                        state = snapshot();
                    } finally {
                        restore(previous);
                        sharedCache.clear();
                        sharedCache.putAll(previousCache);
                    }
                } finally {
                    lock.unlock();
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot initialize BetterEnd Void terrain", e);
            }
        }

        private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }

        private Object[] snapshot() throws IllegalAccessException {
            Object[] values = new Object[fields.length];
            for (int i = 0; i < fields.length; i++)
                values[i] = fields[i].get(null);
            return values;
        }

        private void restore(Object[] values) throws IllegalAccessException {
            for (int i = 0; i < fields.length; i++)
                fields[i].set(null, values[i]);
        }

        <T> T scopedBiome(Supplier<T> action) {
            lock.lock();
            try {
                Object[] previous = snapshot();
                try {
                    restore(state);
                    return action.get();
                } finally {
                    restore(previous);
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot select BetterEnd biome state", e);
            } finally {
                lock.unlock();
            }
        }

        <T> T scoped(Supplier<T> action) {
            lock.lock();
            try {
                Object[] previous = snapshot();
                Map<Object, Object> previousCache = new HashMap<>(sharedCache);
                try {
                    restore(state);
                    sharedCache.clear();
                    sharedCache.putAll(cache);
                    return action.get();
                } finally {
                    if (sharedCache.size() < 8192) {
                        cache.clear();
                        cache.putAll(sharedCache);
                    } else {
                        cache.clear();
                    }
                    restore(previous);
                    sharedCache.clear();
                    sharedCache.putAll(previousCache);
                }
            } catch (IllegalAccessException e) {
                throw new IllegalStateException("Cannot select BetterEnd terrain state", e);
            } finally {
                lock.unlock();
            }
        }

        void fill(double[] values, int x, int z) {
            try {
                fill.invoke(null, values, x, z, 4, 8, HEIGHT);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("BetterEnd terrain sampling failed", e);
            }
        }
    }
}
