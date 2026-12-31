package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModPrep;
import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What lies under the ground of the Frost realm: the crypt with the queen's shade, and the crystal seam. */
final class Crypt {
    private static final int HALF = 12, HEIGHT = 11, DEPTH = 18;

    private Crypt() {
    }

    /** A vaulted hall under a small stone entrance with a stair down. Returns where the seal stands. */
    static BlockPos build(Brush brush, Act act) {
        int ground = brush.surface(0, 0) - 1;
        int floor = Math.max(ground - DEPTH, brush.level().getMinBuildHeight() + 2);
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState(), cracked = Blocks.CRACKED_STONE_BRICKS.defaultBlockState(),
                dark = Blocks.DEEPSLATE_TILES.defaultBlockState(), ice = Blocks.PACKED_ICE.defaultBlockState(),
                lamp = Blocks.SEA_LANTERN.defaultBlockState();
        for (int x = -HALF - 1; x <= HALF + 1; x++)
            for (int z = -HALF - 1; z <= HALF + 1; z++)
                for (int y = floor - 1; y <= floor + HEIGHT + 1; y++) {
                    boolean shell = Math.abs(x) > HALF || Math.abs(z) > HALF || y <= floor || y > floor + HEIGHT;
                    brush.set(x, y, z, !shell ? Blocks.AIR.defaultBlockState() : y == floor ? dark : (x * 7 + z * 3 + y) % 5 == 0 ? cracked : brick);
                }
        for (int[] corner : new int[][] {{-8, -8}, {8, -8}, {-8, 8}, {8, 8}})
            for (int y = 1; y <= HEIGHT; y++)
                brush.set(corner[0], floor + y, corner[1], y == 4 ? lamp : ice);
        for (int x = -6; x <= 6; x += 6)
            brush.set(x, floor + HEIGHT + 1, 0, lamp);
        // The seal against the north wall, a chest beside it
        brush.set(0, floor + 1, -10, ModRealm.CRYPT_SEAL.get().defaultBlockState());
        brush.set(3, floor + 1, -11, Blocks.CHEST.defaultBlockState());
        if (brush.level().getBlockEntity(brush.at(3, floor + 1, -11)) instanceof ChestBlockEntity chest) {
            chest.setItem(11, new ItemStack(ModPrep.EMBER_INGOT.get(), 6));
            chest.setItem(13, new ItemStack(Items.GOLDEN_CARROT, 12));
            chest.setItem(15, new ItemStack(ModPrep.FROST_CRYSTAL.get(), 3));
        }

        // A straight stair from the south wall up to the surface, with a hut frame over its mouth
        BlockState stair = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        int z = HALF + 1;
        for (int y = floor + 1; y <= ground; y++, z++) {
            for (int x = -2; x <= 2; x++) {
                boolean wall = Math.abs(x) == 2;
                brush.set(x, y - 1, z, brick);
                if (!wall)
                    brush.set(x, y, z, stair);
                else
                    brush.set(x, y, z, brick);
                for (int up = 1; up <= 4; up++)
                    brush.set(x, y + up, z, wall || y + up == ground - 1 && y + up > y + 3 ? brick : Blocks.AIR.defaultBlockState());
            }
            for (int x = -2; x <= 2; x++)
                if (!brush.level().getFluidState(brush.at(x, y + 5, z)).isEmpty())
                    brush.set(x, y + 5, z, brick);
        }
        for (int y = floor + 1; y <= floor + 4; y++)
            for (int x = -1; x <= 1; x++)
                brush.set(x, y, HALF + 1, y == floor + 1 ? stair : Blocks.AIR.defaultBlockState());
        for (int x : new int[] {-2, 2}) {
            brush.fill(x, x, ground + 1, ground + 4, z, z, dark);
            brush.set(x, ground + 5, z, lamp);
        }
        brush.fill(-2, 2, ground + 5, ground + 5, z - 1, z - 1, dark);
        return brush.at(0, floor + 1, -10);
    }

    /** A thick seam of frost crystal a little under the ground, marked above by a small ice needle. */
    static BlockPos deposit(Brush brush) {
        int ground = brush.surface(0, 0) - 1;
        int middle = Math.max(ground - 8, brush.level().getMinBuildHeight() + 3);
        BlockState ore = ModPrep.FROST_CRYSTAL_ORE.get().defaultBlockState();
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++)
                for (int y = -2; y <= 1; y++)
                    if (x * x + z * z + y * y * 3 <= 11)
                        brush.set(x, middle + y, z, (x + y + z & 1) == 0 ? ore : Blocks.BLUE_ICE.defaultBlockState());
        for (int y = 1; y <= 5; y++)
            brush.set(0, ground + y, 0, y == 5 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.BLUE_ICE.defaultBlockState());
        return brush.at(0, middle, 0);
    }
}
