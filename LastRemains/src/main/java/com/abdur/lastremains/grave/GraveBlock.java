package com.abdur.lastremains.grave;

import com.abdur.lastremains.entity.PlayerCorpseEntity;
import com.abdur.lastremains.inventory.CorpseInventory;
import com.abdur.lastremains.inventory.CorpseMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Persistent decorative grave headstone block created when a corpse expires or is buried.
 * Preserves all remaining items and owner metadata across server restarts with zero entity lag.
 */
public final class GraveBlock extends BaseEntityBlock {
    public static final MapCodec<GraveBlock> CODEC = simpleCodec(GraveBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    private static final VoxelShape SHAPE_NORTH = Shapes.or(
            Block.box(2.0D, 0.0D, 1.0D, 14.0D, 2.0D, 15.0D),
            Block.box(3.0D, 2.0D, 11.0D, 13.0D, 14.0D, 14.0D)
    );
    private static final VoxelShape SHAPE_EAST = Shapes.or(
            Block.box(1.0D, 0.0D, 2.0D, 15.0D, 2.0D, 14.0D),
            Block.box(2.0D, 2.0D, 3.0D, 5.0D, 14.0D, 13.0D)
    );
    private static final VoxelShape SHAPE_SOUTH = Shapes.or(
            Block.box(2.0D, 0.0D, 1.0D, 14.0D, 2.0D, 15.0D),
            Block.box(3.0D, 2.0D, 2.0D, 13.0D, 14.0D, 5.0D)
    );
    private static final VoxelShape SHAPE_WEST = Shapes.or(
            Block.box(1.0D, 0.0D, 2.0D, 15.0D, 2.0D, 14.0D),
            Block.box(11.0D, 2.0D, 3.0D, 14.0D, 14.0D, 13.0D)
    );

    public GraveBlock() {
        this(BlockBehaviour.Properties.of()
                .mapColor(MapColor.STONE)
                .strength(3.0F, 1200.0F)
                .sound(SoundType.STONE)
                .noOcclusion());
    }

    public GraveBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case EAST -> SHAPE_EAST;
            case WEST -> SHAPE_WEST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GraveBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof GraveBlockEntity grave) {
            long now = level.getGameTime();
            if (!grave.getCorpseData().canAccess(serverPlayer, now)) {
                PlayerCorpseEntity.sendProtectionMessage(serverPlayer, grave.getCorpseData(), now);
                return InteractionResult.FAIL;
            }
            serverPlayer.openMenu(grave, buf -> CorpseMenu.writeOpenData(buf, grave, now));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof GraveBlockEntity grave) {
            long now = player.level().getGameTime();
            if (!grave.getCorpseData().canAccess(player, now) && grave.hasStoredItems()) {
                return 0.0F;
            }
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof GraveBlockEntity grave) {
            CorpseInventory inv = grave.getCorpseInventory();
            for (int i = 0; i < CorpseInventory.SLOT_COUNT; i++) {
                ItemStack stack = inv.getItem(i);
                if (!stack.isEmpty()) {
                    Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack);
                    inv.setItem(i, ItemStack.EMPTY);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
