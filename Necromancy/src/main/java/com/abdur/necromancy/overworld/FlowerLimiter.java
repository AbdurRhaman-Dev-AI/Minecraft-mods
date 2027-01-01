package com.abdur.necromancy.overworld;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.AzaleaBlock;
import net.minecraft.world.level.block.BambooSaplingBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DeadBushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.FungusBlock;
import net.minecraft.world.level.block.GrowingPlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.PinkPetalsBlock;
import net.minecraft.world.level.block.RootsBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SeagrassBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SporeBlossomBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TallFlowerBlock;
import net.minecraft.world.level.block.TallSeagrassBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.WitherRoseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Thins Overworld flower and ornamental-plant worldgen density and limits automatic regrowth,
 * with stricter caps in 8x8 cells that players have cleared.
 */
public final class FlowerLimiter {
    private static final String DATA_NAME = "necromancy_cleared_flowers";
    private static final String CELLS_KEY = "cells";
    private static final int DEFAULT_LIMIT = 2;

    /** Maximum thinned plants allowed in a local patch (0 disables automatic generation and regrowth). */
    public static GameRules.Key<GameRules.IntegerValue> FLOWER_LIMIT;

    private static final Map<Block, Boolean> THINNED_CACHE = new ConcurrentHashMap<>();
    private static boolean registered;

    private FlowerLimiter() {
    }

    public static void register() {
        if (registered)
            return;
        registered = true;
        FLOWER_LIMIT = GameRules.register("necromancyFlowerLimit", GameRules.Category.MISC,
                GameRules.IntegerValue.create(DEFAULT_LIMIT));
        NeoForge.EVENT_BUS.addListener(FlowerLimiter::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(FlowerLimiter::onRegisterCommands);
    }

    public static int limit(ServerLevel level) {
        return FLOWER_LIMIT == null ? DEFAULT_LIMIT : Math.max(0, level.getGameRules().getInt(FLOWER_LIMIT));
    }

    public static boolean isThinnedGroundPlant(BlockState state) {
        if (state == null || state.isAir() || state.canOcclude())
            return false;
        Block block = state.getBlock();
        Boolean cached = THINNED_CACHE.get(block);
        if (cached != null)
            return cached;
        boolean result = computeIsThinned(state, block);
        THINNED_CACHE.put(block, result);
        return result;
    }

    private static boolean computeIsThinned(BlockState state, Block block) {
        if (state.is(BlockTags.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.is(BlockTags.CLIMBABLE)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS)
                || state.is(BlockTags.BEE_GROWABLES))
            return false;
        if (block instanceof LeavesBlock
                || block instanceof GrowingPlantBlock
                || block instanceof VineBlock
                || block instanceof AzaleaBlock
                || block instanceof ChorusFlowerBlock
                || block instanceof SporeBlossomBlock
                || block instanceof SimpleWaterloggedBlock
                || block instanceof SaplingBlock
                || block instanceof CropBlock
                || block instanceof SweetBerryBushBlock
                || block instanceof StemBlock
                || block instanceof AttachedStemBlock
                || block instanceof NetherWartBlock
                || block instanceof BambooSaplingBlock
                || block instanceof MushroomBlock
                || block instanceof FungusBlock
                || block instanceof RootsBlock
                || block instanceof WitherRoseBlock
                || block instanceof DeadBushBlock
                || block instanceof SeagrassBlock
                || block instanceof TallSeagrassBlock
                || block instanceof WaterlilyBlock)
            return false;
        String namespace = BuiltInRegistries.BLOCK.getKey(block).getNamespace();
        if (NecromancyMod.MODID.equals(namespace))
            return false;
        if (state.is(BlockTags.SMALL_FLOWERS)
                || state.is(BlockTags.TALL_FLOWERS)
                || block instanceof FlowerBlock
                || block instanceof TallFlowerBlock
                || block instanceof PinkPetalsBlock)
            return true;
        return block instanceof BushBlock && Ornamental.ID.equals(namespace);
    }

    public static boolean isUpperDoubleHalf(BlockState state) {
        return state.getBlock() instanceof DoublePlantBlock
                && state.hasProperty(DoublePlantBlock.HALF)
                && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
    }

    public static void markCleared(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD)
            return;
        ClearedData data = ClearedData.of(level.getServer());
        if (data.cells.add(packCell(pos.getX() >> 3, pos.getZ() >> 3)))
            data.setDirty();
    }

    public static boolean isCleared(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD)
            return false;
        return ClearedData.of(level.getServer()).cells.contains(packCell(pos.getX() >> 3, pos.getZ() >> 3));
    }

    public static int countNearby(LevelReader level, BlockPos origin, int xzRadius) {
        return countNearby(level, origin, xzRadius, Integer.MAX_VALUE);
    }

    @SuppressWarnings("deprecation")
    public static int countNearby(LevelReader level, BlockPos origin, int xzRadius, int cap) {
        if (cap <= 0)
            return 0;
        int count = 0;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        for (int dx = -xzRadius; dx <= xzRadius; dx++) {
            int x = ox + dx;
            int chunkX = x >> 4;
            for (int dz = -xzRadius; dz <= xzRadius; dz++) {
                int z = oz + dz;
                if (!level.hasChunk(chunkX, z >> 4))
                    continue;
                for (int dy = -1; dy <= 1; dy++) {
                    int y = oy + dy;
                    probe.set(x, y, z);
                    if (level.isOutsideBuildHeight(probe))
                        continue;
                    BlockState state = level.getBlockState(probe);
                    if (isThinnedGroundPlant(state) && !isUpperDoubleHalf(state)) {
                        if (++count >= cap)
                            return count;
                    }
                }
            }
        }
        return count;
    }

    public static boolean allowWorldgenPlacement(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (!isThinnedGroundPlant(state))
            return true;
        ServerLevel serverLevel = level.getLevel();
        if (serverLevel.dimension() != Level.OVERWORLD)
            return true;
        if (isUpperDoubleHalf(state))
            return level.getBlockState(pos.below()).is(state.getBlock());
        int maxNearby = limit(serverLevel);
        if (maxNearby <= 0)
            return false;
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        h ^= (h >>> 30);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 27);
        if (Math.floorMod(h, 100) >= 25)
            return false;
        return countNearby(level, pos, 4, maxNearby) < maxNearby;
    }

    public static boolean allowLiveFeaturePlacement(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isThinnedGroundPlant(state) || level.dimension() != Level.OVERWORLD)
            return true;
        if (isUpperDoubleHalf(state))
            return level.getBlockState(pos.below()).is(state.getBlock());
        int maxNearby = limit(level);
        if (maxNearby <= 0)
            return false;
        if (isCleared(level, pos)) {
            if (level.random.nextInt(10) != 0)
                return false;
            int cap = Math.min(1, maxNearby);
            return countNearby(level, pos, 5, cap) < cap;
        }
        if (level.random.nextInt(10) >= 3)
            return false;
        return countNearby(level, pos, 4, maxNearby) < maxNearby;
    }

    public static boolean allowRandomTick(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (level.dimension() != Level.OVERWORLD || !isThinnedGroundPlant(state))
            return true;
        int maxNearby = limit(level);
        if (maxNearby <= 0)
            return false;
        if (isCleared(level, pos)) {
            int cap = Math.min(1, maxNearby);
            return random.nextInt(20) == 0 && countNearby(level, pos, 5, cap + 1) <= cap;
        }
        return random.nextInt(5) == 0 && countNearby(level, pos, 4, maxNearby + 1) <= maxNearby;
    }

    @SuppressWarnings("deprecation")
    public static int clearArea(ServerLevel level, BlockPos center, int radius) {
        int removed = 0;
        int minY = Math.max(level.getMinBuildHeight(), center.getY() - 16);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, center.getY() + 16);
        int cx = center.getX();
        int cz = center.getZ();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        ClearedData data = level.dimension() == Level.OVERWORLD ? ClearedData.of(level.getServer()) : null;
        boolean markedAny = false;

        for (int dx = -radius; dx <= radius; dx++) {
            int x = cx + dx;
            int chunkX = x >> 4;
            for (int dz = -radius; dz <= radius; dz++) {
                int z = cz + dz;
                if (!level.hasChunk(chunkX, z >> 4))
                    continue;
                if (data != null && data.cells.add(packCell(x >> 3, z >> 3)))
                    markedAny = true;
                for (int y = minY; y <= maxY; y++) {
                    probe.set(x, y, z);
                    BlockState state = level.getBlockState(probe);
                    if (!isThinnedGroundPlant(state))
                        continue;
                    if (state.getBlock() instanceof DoublePlantBlock && state.hasProperty(DoublePlantBlock.HALF)) {
                        DoubleBlockHalf half = state.getValue(DoublePlantBlock.HALF);
                        BlockPos other = half == DoubleBlockHalf.LOWER ? probe.above() : probe.below();
                        if (!level.isOutsideBuildHeight(other) && level.getBlockState(other).is(state.getBlock()))
                            level.setBlock(other, air, flags);
                        level.setBlock(probe, air, flags);
                        removed++;
                    } else {
                        level.setBlock(probe, air, flags);
                        removed++;
                    }
                }
            }
        }
        if (markedAny)
            data.setDirty();
        return removed;
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel().isClientSide())
            return;
        if (event.getLevel() instanceof ServerLevel serverLevel
                && serverLevel.dimension() == Level.OVERWORLD
                && isThinnedGroundPlant(event.getState())) {
            markCleared(serverLevel, event.getPos());
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("clearflowers")
                .requires(source -> source.hasPermission(2))
                .executes(context -> runClearCommand(context.getSource(), 32))
                .then(Commands.argument("radius", IntegerArgumentType.integer(1, 128))
                        .executes(context -> runClearCommand(context.getSource(),
                                IntegerArgumentType.getInteger(context, "radius")))));
    }

    private static int runClearCommand(net.minecraft.commands.CommandSourceStack source, int radius) {
        ServerLevel level = source.getLevel();
        BlockPos center = BlockPos.containing(source.getPosition());
        int removed = clearArea(level, center, radius);
        source.sendSuccess(() -> Component.literal(
                "Cleared " + removed + " flowers/ornamental plants within " + radius
                        + " blocks. Regrowth in this area is now strictly limited."), true);
        return removed;
    }

    private static long packCell(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
    }

    private static final class ClearedData extends SavedData {
        private static final SavedData.Factory<ClearedData> FACTORY =
                new SavedData.Factory<>(ClearedData::new, ClearedData::load);
        final Set<Long> cells = new HashSet<>();

        static ClearedData of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
        }

        static ClearedData load(CompoundTag tag, HolderLookup.Provider registries) {
            ClearedData data = new ClearedData();
            for (long cell : tag.getLongArray(CELLS_KEY))
                data.cells.add(cell);
            return data;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            long[] values = new long[cells.size()];
            int i = 0;
            for (long cell : cells)
                values[i++] = cell;
            tag.putLongArray(CELLS_KEY, values);
            return tag;
        }
    }
}
