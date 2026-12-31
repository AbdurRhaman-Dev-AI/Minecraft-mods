package com.abdur.necromancy.voidvillage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootTable;

/** Lays a drawn village into the world, as much at a time as it is asked for, so that nobody's game stalls. */
public final class Construction {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    /** How high above an island's floor natural land is taken away. */
    private static final int HEADROOM = 36;

    private final ServerLevel level;
    private final VillageLayout.Village village;
    private final List<Map.Entry<BlockPos, BlockState>> blocks;
    private int column, block, joined;
    private final List<Entity> arrived = new ArrayList<>();

    public Construction(ServerLevel level, VillageLayout.Village village) {
        this.level = level;
        this.village = village;
        this.blocks = new ArrayList<>(village.canvas().blocks.entrySet());
    }

    /** Builds everything at once; returns who moved in. */
    public static List<Entity> build(ServerLevel level, VillageLayout.Village village) {
        Construction work = new Construction(level, village);
        while (!work.step(Integer.MAX_VALUE)) {
        }
        return work.arrived;
    }

    /** Does about {@code budget} blocks of work; true when the village stands and is lived in. */
    public boolean step(int budget) {
        List<int[]> clear = village.clear();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (; column < clear.size() && budget > 0; column++) {
            int[] c = clear.get(column);
            int cleared = 0;
            for (int up = 1; up <= HEADROOM; up++) {
                BlockPos pos = new BlockPos(c[0], c[1] + up, c[2]);
                if (!level.getBlockState(pos).isAir()) {
                    level.setBlock(pos, air, FLAGS);
                    cleared++;
                }
            }
            budget -= Math.max(2, cleared);
        }
        for (; block < blocks.size() && budget > 0; block++, budget--)
            level.setBlock(blocks.get(block).getKey(), blocks.get(block).getValue(), FLAGS);
        for (; block == blocks.size() && joined < blocks.size() && budget > 0; joined++, budget--)
            join(blocks.get(joined).getKey());
        if (budget <= 0 || column < clear.size() || joined < blocks.size())
            return false;
        finish();
        return true;
    }

    /** Fences, walls, panes and roof corners take their shape once all their neighbours stand. */
    private void join(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block kind = state.getBlock();
        if (kind instanceof FenceBlock || kind instanceof WallBlock || kind instanceof IronBarsBlock || kind instanceof StairBlock) {
            BlockState shaped = Block.updateFromNeighbourShapes(state, level, pos);
            if (shaped != state && !shaped.isAir())
                level.setBlock(pos, shaped, FLAGS);
        }
    }

    private void finish() {
        Canvas canvas = village.canvas();
        canvas.loot.forEach((pos, table) -> {
            if (level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity chest) {
                chest.setLootTable(table(table));
                chest.setLootTableSeed(level.getSeed() ^ pos.asLong());
            }
        });
        canvas.signs.forEach((pos, lines) -> {
            if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
                SignText text = sign.getFrontText();
                int i = 0;
                for (Component line : lines)
                    text = text.setMessage(i++, line);
                sign.setText(text, true);
            }
        });
        for (BlockPos pos : canvas.water)
            level.scheduleTick(pos, Fluids.WATER, 5);
        stairway();
        BlockPos square = village.plaza().above();
        for (Canvas.Resident who : canvas.residents) {
            EntityType<? extends Mob> type = switch (who.kind()) {
                case "vv_guard" -> VVEntities.GUARD.get();
                case "vv_golem" -> VVEntities.GOLEM.get();
                default -> VVEntities.FOLK.stream().filter(f -> f.getId().getPath().equals(who.kind())).findFirst().orElseThrow().get();
            };
            Mob mob = type.create(level);
            if (mob == null)
                continue;
            mob.moveTo(who.at().getX() + .5, who.at().getY(), who.at().getZ() + .5, level.random.nextFloat() * 360, 0);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(who.at()), MobSpawnType.STRUCTURE, null);
            if (mob instanceof Folk folk)
                folk.settle(who.home(), who.work(), square);
            else if (mob instanceof VillageDefender defender)
                defender.patrol(who.route());
            level.addFreshEntity(mob);
            arrived.add(mob);
        }
    }

    /** From the landing a flight of steps runs on south until it meets the ground, when there is any within reach. */
    private void stairway() {
        BlockPos plaza = village.plaza();
        int z = plaza.getZ() + village.size().radius + 15, y = plaza.getY();
        List<BlockPos> steps = new ArrayList<>();
        for (int i = 0; i < 28; i++, z++) {
            int ground = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, plaza.getX(), z) - 1;
            if (ground <= level.getMinBuildHeight()) {
                steps.add(new BlockPos(plaza.getX(), y, z));
                continue;
            }
            if (ground == y) {
                lay(steps);
                return;
            }
            y += Integer.signum(ground - y);
            steps.add(new BlockPos(plaza.getX(), y, z));
        }
    }

    private void lay(List<BlockPos> steps) {
        for (BlockPos at : steps)
            for (int x = -1; x <= 1; x++) {
                level.setBlock(at.offset(x, 0, 0), VVBlocks.BRICKS.state(), FLAGS);
                for (int up = 1; up <= 3; up++)
                    level.setBlock(at.offset(x, up, 0), Blocks.AIR.defaultBlockState(), FLAGS);
            }
    }

    private static ResourceKey<LootTable> table(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("necromancy", "chests/" + name));
    }
}
