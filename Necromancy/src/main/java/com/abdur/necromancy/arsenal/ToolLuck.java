package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.registry.ModEffects;
import com.abdur.necromancy.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** The random luck of the tools. A tool without luck works exactly like its netherite version. */
public final class ToolLuck {
    public static final float HASTE_CHANCE = .12f;
    public static final float TREE_CHANCE = .25f;
    public static final float HARVEST_CHANCE = .25f;
    public static final float CATCH_CHANCE = .25f;
    /** The biggest tree one swing can fell, to keep servers fast. */
    public static final int MAX_LOGS = 96;
    private static boolean felling;

    private ToolLuck() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ToolLuck::onBreak);
        NeoForge.EVENT_BUS.addListener(ToolLuck::onDrops);
        NeoForge.EVENT_BUS.addListener(ToolLuck::onFished);
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (felling || !(event.getPlayer() instanceof ServerPlayer player) || player.isCreative())
            return;
        ItemStack tool = player.getMainHandItem();
        BlockState state = event.getState();
        if (tool.getItem() instanceof NecroItems.Pickaxe || tool.getItem() instanceof NecroItems.Shovel) {
            if (tool.getDestroySpeed(state) > 1 && !player.hasEffect(ModEffects.GRAVE_HASTE) && player.getRandom().nextFloat() < HASTE_CHANCE)
                haste(player);
        } else if (tool.getItem() instanceof NecroItems.Axe && state.is(BlockTags.LOGS) && !player.isShiftKeyDown() && player.getRandom().nextFloat() < TREE_CHANCE) {
            BlockPos start = event.getPos().immutable();
            List<BlockPos> logs = tree(player.serverLevel(), start, state);
            if (!logs.isEmpty())
                player.server.tell(new TickTask(player.server.getTickCount(), () -> fell(player, tool, start, logs)));
        }
    }

    /** 1.5 to 3 times mining speed for 3 to 7 seconds. */
    public static void haste(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(ModEffects.GRAVE_HASTE, 60 + player.getRandom().nextInt(81), 1 + player.getRandom().nextInt(7)));
        lucky(player, player.blockPosition().above(), player.getMainHandItem());
    }

    /** All connected logs above the cut. Empty when no natural leaves touch them, so log houses are safe. */
    public static List<BlockPos> tree(ServerLevel level, BlockPos start, BlockState wood) {
        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(start));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(start));
        boolean leaves = false;
        while (!open.isEmpty() && logs.size() < MAX_LOGS) {
            BlockPos at = open.poll();
            for (BlockPos near : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) {
                if (near.getY() < start.getY() || !seen.add(near.immutable()))
                    continue;
                BlockState state = level.getBlockState(near);
                if (state.is(wood.getBlock())) {
                    logs.add(near.immutable());
                    open.add(near.immutable());
                } else if (state.is(BlockTags.LEAVES) && !(state.hasProperty(LeavesBlock.PERSISTENT) && state.getValue(LeavesBlock.PERSISTENT)) || state.is(BlockTags.WART_BLOCKS)) {
                    leaves = true;
                }
            }
        }
        return leaves ? logs : List.of();
    }

    /** Breaks the logs through the player, so protection mods, enchantments and tool wear all count. */
    private static void fell(ServerPlayer player, ItemStack axe, BlockPos start, List<BlockPos> logs) {
        felling = true;
        try {
            for (BlockPos log : logs) {
                if (axe.isEmpty() || player.getMainHandItem() != axe)
                    break;
                player.gameMode.destroyBlock(log);
            }
        } finally {
            felling = false;
        }
        lucky(player, start, axe);
    }

    private static void onDrops(BlockDropsEvent event) {
        BlockState state = event.getState();
        boolean ripe = state.getBlock() instanceof CropBlock crop ? crop.isMaxAge(state) : state.getBlock() instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
        if (!ripe || !(event.getTool().getItem() instanceof NecroItems.Hoe) || !(event.getBreaker() instanceof ServerPlayer player) || player.getRandom().nextFloat() >= HARVEST_CHANCE)
            return;
        for (ItemEntity drop : List.copyOf(event.getDrops())) {
            ItemEntity extra = new ItemEntity(event.getLevel(), drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy());
            extra.setDefaultPickUpDelay();
            event.getDrops().add(extra);
        }
        lucky(player, event.getPos(), event.getTool());
    }

    private static void onFished(ItemFishedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.getRandom().nextFloat() >= CATCH_CHANCE)
            return;
        ItemStack rod = player.getMainHandItem().getItem() instanceof NecroItems.Rod ? player.getMainHandItem() : player.getOffhandItem();
        if (!(rod.getItem() instanceof NecroItems.Rod))
            return;
        var hook = event.getHookEntity();
        LootParams params = new LootParams.Builder(player.serverLevel()).withParameter(LootContextParams.ORIGIN, hook.position()).withParameter(LootContextParams.TOOL, rod)
                .withParameter(LootContextParams.THIS_ENTITY, hook).withLuck(player.getLuck()).create(LootContextParamSets.FISHING);
        for (ItemStack stack : player.server.reloadableRegistries().getLootTable(BuiltInLootTables.FISHING).getRandomItems(params)) {
            ItemEntity drop = new ItemEntity(player.level(), hook.getX(), hook.getY(), hook.getZ(), stack);
            double dx = player.getX() - hook.getX(), dy = player.getY() - hook.getY(), dz = player.getZ() - hook.getZ();
            drop.setDeltaMovement(dx * .1, dy * .1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * .08, dz * .1);
            player.level().addFreshEntity(drop);
        }
        lucky(player, hook.blockPosition(), rod);
    }

    private static void lucky(ServerPlayer player, BlockPos at, ItemStack tool) {
        Theme theme = tool.getItem() instanceof NecroAnimated necro ? necro.theme() : Theme.NECRO;
        player.serverLevel().sendParticles(theme.spark(), at.getX() + .5, at.getY() + .6, at.getZ() + .5, 14, .4, .4, .4, .04);
        ModSounds.play(player, ModSounds.TOOL_LUCK, .5f);
    }
}
