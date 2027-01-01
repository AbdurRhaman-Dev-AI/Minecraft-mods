package com.abdur.necromancy.overworld;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Smooth, house-safe, low-lag cascade tree chopping for all trees ({@code #minecraft:logs})
 * and all axes (Vanilla, Necro Arsenal, GodTech).
 *
 * <ul>
 *   <li>Breaks up to {@value #LOGS_PER_TICK} logs/tick bottom-to-top (no falling-block entity spam).</li>
 *   <li>Only activates when connected logs touch at least {@value #MIN_NATURAL_LEAVES} natural
 *       (non-persistent) leaves, or {@value #MIN_WART_BLOCKS} Nether wart blocks with no adjacent
 *       building blocks — protecting both Overworld and Nether player builds.</li>
 *   <li>Hold Shift (sneak) to chop a single block normally.</li>
 *   <li>Honors {@code LOWEST} break priority (protection plugins), {@code mayBuild}/{@code mayInteract},
 *       live Survival axe durability (terminates on hotbar swap or at 1 durability left), drops items
 *       neatly at the stump, fast-decays connected leaves, and auto-replants 1 sapling via {@code canSurvive}.</li>
 * </ul>
 */
public final class TreeChopper {
    public static final int LOGS_PER_TICK = 5;
    public static final int LEAVES_PER_TICK = 12;
    public static final int MIN_NATURAL_LEAVES = 3;
    public static final int MIN_WART_BLOCKS = 8;
    public static final int MAX_LEAVES_PER_TREE = 280;
    public static final int MAX_HORIZONTAL_RADIUS = 9;
    public static final int MAX_ACTIVE_JOBS = 16;

    /** Toggle for smooth cascade tree chopping (default true). */
    public static GameRules.Key<GameRules.BooleanValue> TREE_CHOP;

    private static final List<ChopJob> ACTIVE_JOBS = new ArrayList<>();
    private static final ThreadLocal<Boolean> CHOPPING = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static boolean registered;

    private TreeChopper() {
    }

    public static void register() {
        if (registered)
            return;
        registered = true;
        TREE_CHOP = GameRules.register("necromancyTreeChop", GameRules.Category.MISC,
                GameRules.BooleanValue.create(true));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, TreeChopper::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(TreeChopper::onServerTick);
        NeoForge.EVENT_BUS.addListener(TreeChopper::onServerStopped);
    }

    public static boolean isEnabled(ServerLevel level) {
        return TREE_CHOP == null || level.getGameRules().getBoolean(TREE_CHOP);
    }

    public static boolean isAxe(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        return stack.getItem() instanceof AxeItem || stack.is(ItemTags.AXES);
    }

    /** Scales max logs per chop by axe tier: 48 (wood/stone/gold), 96 (iron/mid), 192 (diamond/necro/godtech). */
    public static int maxLogsForTool(ItemStack stack) {
        if (stack.isEmpty())
            return 48;
        if (!stack.isDamageableItem())
            return 192;
        int max = stack.getMaxDamage();
        if (max >= 1000)
            return 192;
        if (max >= 250)
            return 96;
        return 48;
    }

    public static boolean isNaturalLeaf(BlockState state) {
        if (state == null || state.isAir())
            return false;
        if (state.is(BlockTags.LEAVES) || state.getBlock() instanceof LeavesBlock) {
            return !state.hasProperty(LeavesBlock.PERSISTENT) || !state.getValue(LeavesBlock.PERSISTENT);
        }
        return false;
    }

    public static boolean isWartBlock(BlockState state) {
        return state != null && state.is(BlockTags.WART_BLOCKS);
    }

    public static boolean isCanopyBlock(BlockState state) {
        return isNaturalLeaf(state) || isWartBlock(state);
    }

    public static boolean isLog(BlockState state) {
        return state != null && state.is(BlockTags.LOGS);
    }

    private static boolean isBuildingBlock(BlockState state) {
        if (state == null || state.isAir())
            return false;
        Block b = state.getBlock();
        return state.is(BlockTags.PLANKS)
                || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.DOORS)
                || state.is(BlockTags.TRAPDOORS)
                || state.is(Blocks.COBBLESTONE)
                || state.is(Blocks.GLASS)
                || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.BRICKS)
                || state.is(Blocks.NETHER_BRICKS)
                || b instanceof ChestBlock
                || b instanceof CraftingTableBlock
                || b instanceof FurnaceBlock
                || b instanceof DoorBlock
                || b instanceof LanternBlock
                || b instanceof TorchBlock;
    }

    public record TreeScan(List<BlockPos> logs, List<BlockPos> leaves, int naturalLeafCount, boolean hasNaturalCanopy) {
    }

    /** BFS scan upward/diagonally (including drooping branches above stump) for connected logs and canopy. */
    public static TreeScan scanTree(ServerLevel level, BlockPos origin, Block logBlock, int maxLogs) {
        Set<BlockPos> visitedLogs = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = origin.immutable();
        visitedLogs.add(start);
        queue.add(start);

        while (!queue.isEmpty() && visitedLogs.size() < maxLogs + 1) {
            BlockPos current = queue.poll();
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0)
                            continue;
                        BlockPos next = current.offset(dx, dy, dz);
                        if (visitedLogs.contains(next))
                            continue;
                        if (next.getY() < start.getY()
                                || Math.abs(next.getX() - start.getX()) > MAX_HORIZONTAL_RADIUS
                                || Math.abs(next.getZ() - start.getZ()) > MAX_HORIZONTAL_RADIUS)
                            continue;
                        if (!level.isLoaded(next))
                            continue;
                        if (level.getBlockState(next).is(logBlock)) {
                            visitedLogs.add(next);
                            queue.add(next);
                            if (visitedLogs.size() >= maxLogs + 1)
                                break;
                        }
                    }
                    if (visitedLogs.size() >= maxLogs + 1)
                        break;
                }
                if (visitedLogs.size() >= maxLogs + 1)
                    break;
            }
        }

        Set<BlockPos> seedLeaves = new HashSet<>();
        Set<BlockPos> seedWarts = new HashSet<>();
        boolean touchesBuild = false;
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        for (BlockPos logPos : visitedLogs) {
            int lx = logPos.getX();
            int ly = logPos.getY();
            int lz = logPos.getZ();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dy = -1; dy <= 2; dy++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 3)
                            continue;
                        probe.set(lx + dx, ly + dy, lz + dz);
                        if (!level.isLoaded(probe))
                            continue;
                        BlockState bs = level.getBlockState(probe);
                        if (Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && Math.abs(dz) <= 1 && isBuildingBlock(bs)) {
                            touchesBuild = true;
                        }
                        if (isNaturalLeaf(bs)) {
                            seedLeaves.add(probe.immutable());
                        } else if (isWartBlock(bs)) {
                            seedWarts.add(probe.immutable());
                        }
                    }
                }
            }
        }

        List<BlockPos> upperLogs = new ArrayList<>();
        for (BlockPos p : visitedLogs) {
            if (!p.equals(start)) {
                upperLogs.add(p);
            }
        }
        upperLogs.sort(Comparator.comparingInt((BlockPos p) -> p.getY())
                .thenComparingDouble(p -> p.distSqr(start)));

        boolean validLeafCanopy = seedLeaves.size() >= MIN_NATURAL_LEAVES;
        boolean validFungusCanopy = !touchesBuild && seedWarts.size() >= MIN_WART_BLOCKS;
        boolean hasCanopy = validLeafCanopy || validFungusCanopy;

        if (!hasCanopy) {
            return new TreeScan(upperLogs, List.of(), seedLeaves.size() + seedWarts.size(), false);
        }

        Set<BlockPos> seeds = validLeafCanopy ? seedLeaves : seedWarts;
        List<BlockPos> decayLeaves = new ArrayList<>(seeds);
        Set<BlockPos> visitedLeaves = new HashSet<>(seeds);
        Queue<BlockPos> leafQueue = new ArrayDeque<>(seeds);
        while (!leafQueue.isEmpty() && decayLeaves.size() < MAX_LEAVES_PER_TREE) {
            BlockPos current = leafQueue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (visitedLeaves.contains(next) || !level.isLoaded(next))
                    continue;
                if (Math.abs(next.getX() - start.getX()) > MAX_HORIZONTAL_RADIUS + 3
                        || Math.abs(next.getZ() - start.getZ()) > MAX_HORIZONTAL_RADIUS + 3
                        || next.getY() < start.getY())
                    continue;
                BlockState nextState = level.getBlockState(next);
                if (validLeafCanopy ? isNaturalLeaf(nextState) : isWartBlock(nextState)) {
                    visitedLeaves.add(next);
                    decayLeaves.add(next);
                    leafQueue.add(next);
                    if (decayLeaves.size() >= MAX_LEAVES_PER_TREE)
                        break;
                }
            }
        }

        decayLeaves.sort(Comparator.comparingInt((BlockPos p) -> p.getY()));
        return new TreeScan(upperLogs, decayLeaves, seeds.size(), true);
    }

    public static boolean enqueueChop(ServerLevel level, @Nullable ServerPlayer player, BlockPos origin,
                                      Block logBlock, ItemStack tool) {
        if (!isEnabled(level) || ACTIVE_JOBS.size() >= MAX_ACTIVE_JOBS)
            return false;
        // Deduplicate if an active job is already chopping this exact tree stump
        for (ChopJob existing : ACTIVE_JOBS) {
            if (existing.dimension.equals(level.dimension()) && existing.origin.distSqr(origin) <= 4.0D) {
                return false;
            }
        }
        int maxLogs = maxLogsForTool(tool);
        TreeScan scan = scanTree(level, origin, logBlock, maxLogs);
        if (!scan.hasNaturalCanopy() || scan.logs().isEmpty())
            return false;
        ACTIVE_JOBS.add(new ChopJob(
                level.dimension(),
                player == null ? null : player.getUUID(),
                origin.immutable(),
                logBlock,
                scan.logs(),
                scan.leaves(),
                player != null && player.isCreative()
        ));
        return true;
    }

    /** Advances all active chop jobs by one tick (safe to call from GameTests). */
    public static void tickAll(MinecraftServer server) {
        if (ACTIVE_JOBS.isEmpty())
            return;
        boolean prev = CHOPPING.get();
        CHOPPING.set(Boolean.TRUE);
        try {
            Iterator<ChopJob> it = ACTIVE_JOBS.iterator();
            while (it.hasNext()) {
                ChopJob job = it.next();
                if (job.step(server)) {
                    it.remove();
                }
            }
        } finally {
            CHOPPING.set(prev);
        }
    }

    public static int activeJobCount() {
        return ACTIVE_JOBS.size();
    }

    public static void clearJobs() {
        ACTIVE_JOBS.clear();
    }

    private static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || Boolean.TRUE.equals(CHOPPING.get()))
            return;
        if (!(event.getLevel() instanceof ServerLevel level))
            return;
        if (!(event.getPlayer() instanceof ServerPlayer player))
            return;
        if (player.isShiftKeyDown() || !player.mayBuild())
            return;
        BlockState state = event.getState();
        if (!isLog(state))
            return;
        ItemStack mainHand = player.getMainHandItem();
        if (!isAxe(mainHand))
            return;
        enqueueChop(level, player, event.getPos(), state.getBlock(), mainHand);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        tickAll(event.getServer());
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_JOBS.clear();
    }

    private static boolean hasNearbyLog(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos probe = new BlockPos.MutableBlockPos();
        int px = pos.getX();
        int py = pos.getY();
        int pz = pos.getZ();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0)
                        continue;
                    probe.set(px + dx, py + dy, pz + dz);
                    if (level.isLoaded(probe) && isLog(level.getBlockState(probe))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void spawnAtStump(ServerLevel level, BlockPos stump, ItemStack stack) {
        if (stack.isEmpty())
            return;
        double x = stump.getX() + 0.5D;
        double y = stump.getY() + 0.4D;
        double z = stump.getZ() + 0.5D;
        ItemEntity entity = new ItemEntity(level, x, y, z, stack);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
    }

    private static boolean tryReplantSapling(ServerLevel level, BlockPos stump, ItemStack drop) {
        if (drop.isEmpty() || !drop.is(ItemTags.SAPLINGS))
            return false;
        if (!(drop.getItem() instanceof BlockItem blockItem))
            return false;
        if (!level.isLoaded(stump) || !level.getBlockState(stump).isAir())
            return false;
        BlockState sapling = blockItem.getBlock().defaultBlockState();
        // Let Minecraft/modded sapling survival rules decide valid soil
        if (!sapling.canSurvive(level, stump))
            return false;
        level.setBlock(stump, sapling, Block.UPDATE_ALL);
        drop.shrink(1);
        return true;
    }

    private static final class ChopJob {
        private final ResourceKey<Level> dimension;
        @Nullable
        private final UUID playerId;
        private final BlockPos origin;
        private final Block logBlock;
        private final List<BlockPos> logs;
        private final List<BlockPos> leaves;
        private final boolean creative;
        private int logIndex;
        private int leafIndex;
        private boolean replanted;

        private ChopJob(ResourceKey<Level> dimension, @Nullable UUID playerId, BlockPos origin,
                        Block logBlock, List<BlockPos> logs, List<BlockPos> leaves, boolean creative) {
            this.dimension = dimension;
            this.playerId = playerId;
            this.origin = origin;
            this.logBlock = logBlock;
            this.logs = logs;
            this.leaves = leaves;
            this.creative = creative;
        }

        private boolean step(MinecraftServer server) {
            ServerLevel level = server.getLevel(dimension);
            if (level == null)
                return true;
            ServerPlayer player = playerId == null ? null : server.getPlayerList().getPlayer(playerId);

            // Phase 1: cascade break logs bottom-to-top
            if (logIndex < logs.size()) {
                // In Survival, stop cleanly if player logged out or swapped away from an axe (no durability exploit)
                ItemStack liveTool = ItemStack.EMPTY;
                if (!creative && playerId != null) {
                    if (player == null || !player.mayBuild() || !isAxe(player.getMainHandItem())) {
                        return true;
                    }
                    liveTool = player.getMainHandItem();
                }

                int broken = 0;
                while (logIndex < logs.size() && broken < LOGS_PER_TICK) {
                    BlockPos pos = logs.get(logIndex++);
                    if (!level.isLoaded(pos))
                        continue;
                    if (player != null && !level.mayInteract(player, pos))
                        continue;
                    BlockState state = level.getBlockState(pos);
                    if (!state.is(logBlock))
                        continue;

                    // Preserve axe at 1 durability remaining in Survival and stop immediately (leave canopy intact)
                    if (!creative && !liveTool.isEmpty() && liveTool.isDamageableItem()) {
                        if (liveTool.getMaxDamage() - liveTool.getDamageValue() <= 1) {
                            return true;
                        }
                        liveTool.hurtAndBreak(1, level, player, item -> {});
                    }

                    if (!creative) {
                        List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, liveTool);
                        for (ItemStack drop : drops) {
                            spawnAtStump(level, origin, drop);
                        }
                    }

                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
                    if ((broken & 1) == 0) {
                        level.levelEvent(2001, pos, Block.getId(state));
                    }
                    broken++;
                }
                return false;
            }

            // Phase 2: fast decay connected natural leaves / wart blocks + auto-replant 1 sapling
            int decayed = 0;
            while (leafIndex < leaves.size() && decayed < LEAVES_PER_TICK) {
                BlockPos pos = leaves.get(leafIndex++);
                if (!level.isLoaded(pos))
                    continue;
                if (player != null && !level.mayInteract(player, pos))
                    continue;
                BlockState state = level.getBlockState(pos);
                if (!isCanopyBlock(state))
                    continue;
                if (hasNearbyLog(level, pos))
                    continue;

                if (!creative) {
                    List<ItemStack> drops = Block.getDrops(state, level, pos, null, player, ItemStack.EMPTY);
                    for (ItemStack drop : drops) {
                        if (!replanted && tryReplantSapling(level, origin, drop)) {
                            replanted = true;
                        }
                        if (!drop.isEmpty()) {
                            spawnAtStump(level, origin, drop);
                        }
                    }
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_NEIGHBORS);
                decayed++;
            }
            return leafIndex >= leaves.size();
        }
    }
}
