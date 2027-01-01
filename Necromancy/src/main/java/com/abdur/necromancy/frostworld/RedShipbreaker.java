package com.abdur.necromancy.frostworld;

import com.abdur.necromancy.registry.ModParticles;
import com.abdur.necromancy.registry.ModRealm;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * Shared server/client state and destructive behavior for the Crimson (Red-Light)
 * Shipbreaker variant in the Frost Realm. Contains ZERO {@code net.minecraft.client.*}
 * imports so it is completely safe on dedicated servers.
 */
public final class RedShipbreaker {
    private static final int BREAK_RADIUS = 10;
    private static final int CORE_STRUCTURE_RADIUS = 7;
    private static final int MAX_BREAKS_PER_TICK = 140;
    private static final int MAX_BURSTS_PER_TICK = 6;
    private static final double HEAD_DAMAGE_RADIUS = 13.0D;
    private static final double BODY_DAMAGE_RADIUS = 9.0D;
    private static final float HEAD_DAMAGE = 10.0F; // 5 hearts
    private static final float BODY_DAMAGE = 6.0F;  // 3 hearts
    private static final long HIT_COOLDOWN_TICKS = 20L;

    private static final Set<UUID> SERVER_RED_IDS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> LAST_HIT_TICK = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> SPAWNING_RED = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final Set<UUID> CLIENT_RED_IDS = ConcurrentHashMap.newKeySet();
    private static final ThreadLocal<Boolean> RENDERING_RED = ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Nullable
    private static volatile Field eventPathField;
    @Nullable
    private static volatile Method pathPointsMethod;

    private RedShipbreaker() {
    }

    // --------------------------------------------------------- spawn flag

    public static void beginSpawningRed() {
        SPAWNING_RED.set(Boolean.TRUE);
    }

    public static void endSpawningRed() {
        SPAWNING_RED.set(Boolean.FALSE);
    }

    public static boolean consumeSpawningRed() {
        boolean val = Boolean.TRUE.equals(SPAWNING_RED.get());
        SPAWNING_RED.set(Boolean.FALSE);
        return val;
    }

    // ------------------------------------------------------- server state

    public static void markRed(@Nullable UUID id) {
        if (id != null) {
            SERVER_RED_IDS.add(id);
        }
    }

    public static boolean isServerRed(@Nullable UUID id) {
        return id != null && SERVER_RED_IDS.contains(id);
    }

    public static void syncToPlayer(ServerPlayer player, UUID id) {
        PacketDistributor.sendToPlayer(player, new RedShipbreakerPayload(id, true));
    }

    public static void syncAllToPlayer(ServerPlayer player) {
        for (UUID id : SERVER_RED_IDS) {
            PacketDistributor.sendToPlayer(player, new RedShipbreakerPayload(id, true));
        }
    }

    public static void unmarkRed(@Nullable ServerLevel level, @Nullable UUID id) {
        if (id == null) {
            return;
        }
        if (SERVER_RED_IDS.remove(id) && level != null && level.dimension() == ModRealm.FROST_REALM) {
            RedShipbreakerPayload remove = new RedShipbreakerPayload(id, false);
            for (ServerPlayer player : level.players()) {
                PacketDistributor.sendToPlayer(player, remove);
            }
        }
    }

    public static void resetServer() {
        SERVER_RED_IDS.clear();
        LAST_HIT_TICK.clear();
        SPAWNING_RED.set(Boolean.FALSE);
    }

    // ------------------------------------------------------- client state

    public static void handleClientSync(UUID id, boolean active) {
        if (active) {
            CLIENT_RED_IDS.add(id);
        } else {
            CLIENT_RED_IDS.remove(id);
        }
    }

    public static boolean isClientRed(@Nullable UUID id) {
        return id != null && CLIENT_RED_IDS.contains(id);
    }

    public static void setRenderingRed(boolean value) {
        RENDERING_RED.set(value ? Boolean.TRUE : Boolean.FALSE);
    }

    public static boolean isRenderingRed() {
        return Boolean.TRUE.equals(RENDERING_RED.get());
    }

    public static void clearClient() {
        CLIENT_RED_IDS.clear();
        RENDERING_RED.set(Boolean.FALSE);
    }

    // ------------------------------------------------ destructive physics

    @SuppressWarnings("unchecked")
    @Nullable
    private static List<Vec3> extractPoints(@Nullable Object eventObj) {
        if (eventObj == null) {
            return null;
        }
        try {
            Field f = eventPathField;
            if (f == null) {
                f = eventObj.getClass().getDeclaredField("path");
                f.setAccessible(true);
                eventPathField = f;
            }
            Object pathObj = f.get(eventObj);
            if (pathObj == null) {
                return null;
            }
            Method m = pathPointsMethod;
            if (m == null) {
                m = pathObj.getClass().getMethod("points");
                pathPointsMethod = m;
            }
            Object result = m.invoke(pathObj);
            if (result instanceof List<?> list) {
                return (List<Vec3>) list;
            }
        } catch (ReflectiveOperationException ignored) {
            // Optional Aquamirae reflection
        }
        return null;
    }

    public static void applyRedDestruction(ServerLevel level, UUID eventId, @Nullable Object eventObj, double headIndex) {
        if (level.dimension() != ModRealm.FROST_REALM) {
            return;
        }
        List<Vec3> points = extractPoints(eventObj);
        if (points == null || points.isEmpty()) {
            return;
        }
        int headIdx = Math.min(Math.max(0, (int) headIndex), points.size() - 1);
        int breakIdx = Math.min(headIdx + 2, points.size() - 1);
        Vec3 headPos = points.get(headIdx);
        Vec3 breakPos = points.get(breakIdx);

        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            breakIceAndStructures(level, breakPos);
        }

        long now = level.getGameTime();
        // Clean stale cooldown entries occasionally
        if (LAST_HIT_TICK.size() > 128) {
            LAST_HIT_TICK.entrySet().removeIf(e -> now - e.getValue() > HIT_COOLDOWN_TICKS * 4);
        }

        // Head strike: heavy survivable hit (5 hearts)
        damageEntitiesNear(level, headPos, HEAD_DAMAGE_RADIUS, HEAD_DAMAGE, now, true);

        // Front body graze (points behind head)
        int tailEnd = Math.max(0, headIdx - 90);
        for (int i = headIdx - 6; i >= tailEnd; i -= 6) {
            damageEntitiesNear(level, points.get(i), BODY_DAMAGE_RADIUS, BODY_DAMAGE, now, false);
        }
    }

    private static final int[][] SPHERE_OFFSETS = buildCenterOutSphereOffsets(BREAK_RADIUS);

    private static int[][] buildCenterOutSphereOffsets(int radius) {
        int rSqMax = radius * radius;
        List<int[]> list = new ArrayList<>();
        for (int dy = -radius; dy <= radius; dy++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int dSq = dx * dx + dy * dy + dz * dz;
                    if (dSq <= rSqMax) {
                        list.add(new int[] {dx, dy, dz, dSq});
                    }
                }
            }
        }
        list.sort((a, b) -> Integer.compare(a[3], b[3]));
        return list.toArray(new int[0][]);
    }

    private static void breakIceAndStructures(ServerLevel level, Vec3 center) {
        BlockPos origin = BlockPos.containing(center);
        RandomSource rng = level.getRandom();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int broken = 0;
        int bursts = 0;
        boolean playedSound = false;
        int coreSq = CORE_STRUCTURE_RADIUS * CORE_STRUCTURE_RADIUS;

        // Iterate outward from the center so the cap always carves a true breach tunnel around the head
        for (int[] off : SPHERE_OFFSETS) {
            if (broken >= MAX_BREAKS_PER_TICK) {
                break;
            }
            int y = origin.getY() + off[1];
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) {
                continue;
            }
            m.set(origin.getX() + off[0], y, origin.getZ() + off[2]);
            if (!level.isLoaded(m)) {
                continue;
            }
            BlockState state = level.getBlockState(m);
            if (!isDestructibleByRed(level, m, state, off[3] <= coreSq, rng)) {
                continue;
            }
            boolean wasIce = isIceLike(state);
            BlockPos pos = m.immutable();
            level.destroyBlock(pos, false);
            broken++;

            if (bursts < MAX_BURSTS_PER_TICK && rng.nextInt(12) == 0) {
                bursts++;
                level.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, wasIce ? Blocks.PACKED_ICE.defaultBlockState() : state),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        5, 0.35D, 0.35D, 0.35D, 0.12D
                );
                level.sendParticles(
                        ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 1.0F, 0.22F, 0.22F),
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        3, 0.4D, 0.4D, 0.4D, 0.08D
                );
            }
            if (!playedSound) {
                playedSound = true;
                level.playSound(null, pos,
                        wasIce ? SoundEvents.GLASS_BREAK : SoundEvents.GENERIC_EXPLODE.value(),
                        SoundSource.HOSTILE, wasIce ? 0.9F : 0.45F, 0.7F + rng.nextFloat() * 0.35F);
            }
        }
    }

    private static boolean isIceLike(BlockState state) {
        return state.is(Blocks.ICE) || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE) || state.is(Blocks.FROSTED_ICE)
                || state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK);
    }

    private static boolean isAlwaysFragile(BlockState state) {
        return isIceLike(state)
                || state.is(Tags.Blocks.GLASS_BLOCKS)
                || state.is(Tags.Blocks.GLASS_PANES)
                || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.is(BlockTags.PLANKS)
                || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_FENCES);
    }

    private static boolean isDestructibleByRed(ServerLevel level, BlockPos pos, BlockState state,
                                               boolean inCore, RandomSource rng) {
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        // Protect chests, furnaces, Create machines, thrones, shrines
        if (level.getBlockEntity(pos) != null) {
            return false;
        }
        float speed = state.getDestroySpeed(level, pos);
        // Protect bedrock/unbreakables and ultra-hard blocks (obsidian, netherite, ancient debris)
        if (speed < 0.0F || speed > 12.0F) {
            return false;
        }
        if (isAlwaysFragile(state)) {
            return true;
        }
        // Structure breaching: 100% in inner core (radius <= 7), jagged 45% tear in outer ring (7..10)
        return inCore || rng.nextFloat() < 0.45F;
    }

    private static void damageEntitiesNear(ServerLevel level, Vec3 center, double radius,
                                           float damage, long now, boolean headStrike) {
        AABB box = new AABB(
                center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius
        );
        List<LivingEntity> victims = new ArrayList<>(level.getEntitiesOfClass(
                LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator()
                        && !(e instanceof ServerPlayer sp && sp.isCreative())
                        && e.position().distanceToSqr(center) <= radius * radius
        ));
        for (LivingEntity entity : victims) {
            UUID eid = entity.getUUID();
            Long last = LAST_HIT_TICK.get(eid);
            if (last != null && now - last < HIT_COOLDOWN_TICKS) {
                continue;
            }
            if (!entity.hurt(level.damageSources().freeze(), damage)) {
                continue;
            }
            LAST_HIT_TICK.put(eid, now);
            entity.setTicksFrozen(Math.max(entity.getTicksFrozen(), headStrike ? 200 : 140));
            if (headStrike) {
                entity.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, true));
            }
            Vec3 away = entity.position().subtract(center);
            double dist = away.length();
            Vec3 dir = dist > 0.01D ? away.scale(1.0D / dist) : new Vec3(0.0D, 1.0D, 0.0D);
            double push = headStrike ? 1.5D : 0.95D;
            entity.push(dir.x * push, headStrike ? 0.65D : 0.4D, dir.z * push);
            entity.hurtMarked = true;

            level.sendParticles(
                    ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 1.0F, 0.18F, 0.18F),
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                    10, 0.45D, 0.45D, 0.45D, 0.14D
            );
        }
    }
}
