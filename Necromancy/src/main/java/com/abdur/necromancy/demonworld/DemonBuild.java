package com.abdur.necromancy.demonworld;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.realm.Brush;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

/** Small helpers shared by the castle and the town. */
final class DemonBuild {
    private DemonBuild() {
    }

    static ResourceKey<LootTable> loot(String name) {
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, "chests/demonworld_" + name));
    }

    static void chest(Brush brush, int x, int y, int z, Direction facing, String table) {
        brush.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
        RandomizableContainer.setBlockEntityLootTable(brush.level(), brush.level().getRandom(), brush.at(x, y, z), loot(table));
    }

    /** Fills downward from just under the floor until the land holds. */
    static void footing(Brush brush, int x, int floor, int z, BlockState stone, int deepest) {
        for (int down = 1; down <= deepest; down++) {
            BlockPos pos = brush.at(x, floor - down, z);
            if (brush.level().isOutsideBuildHeight(pos))
                return;
            BlockState there = brush.level().getBlockState(pos);
            if (down > 2 && !there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced())
                return;
            brush.set(x, floor - down, z, stone);
        }
    }
}
