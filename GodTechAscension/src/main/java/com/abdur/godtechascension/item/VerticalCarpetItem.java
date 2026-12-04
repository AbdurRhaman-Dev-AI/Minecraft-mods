package com.abdur.godtechascension.item;

import com.abdur.godtechascension.entity.VerticalCarpetEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * BlockItem for Vertical Carpet that places a zero-block-space {@link VerticalCarpetEntity}
 * flush onto any vertical wall face so other blocks can still occupy the same block coordinate.
 */
public class VerticalCarpetItem extends BlockItem {

    private final DyeColor color;

    public VerticalCarpetItem(Block block, DyeColor color, Properties properties) {
        super(block, properties);
        this.color = color;
    }

    public DyeColor getColor() {
        return color;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clickedPos = context.getClickedPos();
        Direction clickedFace = context.getClickedFace();
        ItemStack stack = context.getItemInHand();

        PlacementTarget target = resolvePlacementTarget(
                level, player, clickedPos, clickedFace, context.getHorizontalDirection());
        if (target == null) {
            return InteractionResult.FAIL;
        }

        if (player != null && !player.mayUseItemAt(target.placePos(), target.facing(), stack)) {
            return InteractionResult.FAIL;
        }

        VerticalCarpetEntity carpet = new VerticalCarpetEntity(level, target.placePos(), target.facing(), color);
        if (!carpet.survives()) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            carpet.playPlacementSound();
            level.gameEvent(player, GameEvent.ENTITY_PLACE, carpet.position());
            level.addFreshEntity(carpet);
        }

        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public record PlacementTarget(BlockPos placePos, Direction facing) {
    }

    public static PlacementTarget resolvePlacementTarget(
            LevelReader level, Player player, BlockPos clickedPos, Direction clickedFace) {
        Direction lookDir = player != null ? player.getDirection() : Direction.NORTH;
        return resolvePlacementTarget(level, player, clickedPos, clickedFace, lookDir);
    }

    public static PlacementTarget resolvePlacementTarget(
            LevelReader level, Player player, BlockPos clickedPos, Direction clickedFace, Direction horizontalDirection) {
        if (clickedFace.getAxis().isHorizontal()) {
            BlockPos placePos = clickedPos.relative(clickedFace);
            if (!level.getBlockState(clickedPos).isAir()) {
                return new PlacementTarget(placePos, clickedFace);
            }
        }

        // If player clicked top/bottom face of an adjacent block, try snapping to a nearby wall face.
        // Uses context.getHorizontalDirection() so Sable/Aeronautics SubLevel orientation is respected.
        BlockPos basePos = clickedPos.relative(clickedFace);
        Direction safeHoriz = horizontalDirection != null && horizontalDirection.getAxis().isHorizontal()
                ? horizontalDirection
                : Direction.NORTH;
        Direction preferred = safeHoriz.getOpposite();
        Direction[] order = new Direction[]{
                preferred,
                preferred.getClockWise(),
                preferred.getCounterClockWise(),
                preferred.getOpposite()
        };
        for (Direction facing : order) {
            BlockPos support = basePos.relative(facing.getOpposite());
            if (!level.getBlockState(support).isAir()) {
                return new PlacementTarget(basePos, facing);
            }
        }
        return null;
    }
}
