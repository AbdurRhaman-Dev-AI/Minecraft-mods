package com.abdur.necromancy.voidvillage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * A village drawn before it is placed: the blocks, what goes in the chests and who lives where. Nothing here touches the
 * world, so the same seed always draws the same village and it can be laid down a piece at a time.
 */
public final class Canvas {
    public final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
    public final Map<BlockPos, String> loot = new LinkedHashMap<>();
    public final Map<BlockPos, List<Component>> signs = new LinkedHashMap<>();
    public final List<Resident> residents = new ArrayList<>();
    public final List<BlockPos> beds = new ArrayList<>();
    public final List<BlockPos> water = new ArrayList<>();

    /** Someone to move in: the kind, where they appear, their bed, their work and (guards) their round. */
    public record Resident(String kind, BlockPos at, BlockPos home, BlockPos work, List<BlockPos> route) {
    }

    public void set(BlockPos pos, BlockState state) {
        // A bed someone has been given stays: later trees and trimmings go around it
        if (get(pos).getBlock() instanceof BedBlock && !(state.getBlock() instanceof BedBlock))
            return;
        blocks.put(pos.immutable(), state);
    }

    public BlockState get(BlockPos pos) {
        return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
    }

    public void door(BlockPos pos, Direction facing) {
        BlockState state = VVBlocks.DOOR.get().defaultBlockState().setValue(DoorBlock.FACING, facing);
        set(pos, state.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(pos.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** A bed with its foot at {@code foot}, the head towards {@code toHead}. */
    public void bed(Theme theme, BlockPos foot, Direction toHead) {
        BlockState state = theme.bed().defaultBlockState().setValue(BedBlock.FACING, toHead);
        set(foot, state.setValue(BedBlock.PART, BedPart.FOOT));
        set(foot.relative(toHead), state.setValue(BedBlock.PART, BedPart.HEAD));
        beds.add(foot.relative(toHead).immutable());
    }

    public void chest(BlockPos pos, Direction facing, String table) {
        set(pos, Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, facing));
        loot.put(pos.immutable(), table);
    }

    public void barrel(BlockPos pos, String table) {
        set(pos, Blocks.BARREL.defaultBlockState().setValue(net.minecraft.world.level.block.BarrelBlock.FACING, Direction.UP));
        loot.put(pos.immutable(), table);
    }

    public void hanging(BlockPos pos, BlockState lantern) {
        set(pos, lantern.setValue(LanternBlock.HANGING, true));
    }

    public static BlockState stair(VVBlocks.Family family, Direction up) {
        return family.stairs().get().defaultBlockState().setValue(StairBlock.FACING, up);
    }

    public static BlockState upsideDown(VVBlocks.Family family, Direction up) {
        return stair(family, up).setValue(StairBlock.HALF, Half.TOP);
    }

    public static BlockState slab(VVBlocks.Family family, boolean top) {
        return family.slab().get().defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    /** A building's own coordinates: {@code a} along the front wall, {@code b} from back to front, {@code up} from the floor. */
    public record Frame(Canvas canvas, int x, int y, int z, Direction front, Direction right) {
        public BlockPos pos(int a, int up, int b) {
            return new BlockPos(x + right.getStepX() * a + front.getStepX() * b, y + up, z + right.getStepZ() * a + front.getStepZ() * b);
        }

        public void set(int a, int up, int b, BlockState state) {
            canvas.set(pos(a, up, b), state);
        }

        public void fill(int a1, int a2, int up1, int up2, int b1, int b2, BlockState state) {
            for (int a = a1; a <= a2; a++)
                for (int b = b1; b <= b2; b++)
                    for (int up = up1; up <= up2; up++)
                        set(a, up, b, state);
        }

        public Direction back() {
            return front.getOpposite();
        }

        public Direction left() {
            return right.getOpposite();
        }
    }
}
