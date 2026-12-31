package com.abdur.necromancy.ending;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A pedestal that takes its one relic, shows it, and gives it back to an empty hand. */
public class RelicPedestalBlock extends Block implements EntityBlock {
    public static final EnumProperty<Relic> RELIC = EnumProperty.create("relic", Relic.class);
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 3, 14), Block.box(4, 3, 4, 12, 11, 12),
            Block.box(2, 11, 2, 14, 14, 14));

    public RelicPedestalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RELIC, Relic.CROWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RELIC);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RelicPedestalBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(state.getValue(RELIC).item()) || !(level.getBlockEntity(pos) instanceof RelicPedestalBlockEntity pedestal)
                || !pedestal.relic().isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            pedestal.place(stack.copyWithCount(1), player.getUUID());
            if (!player.isCreative())
                stack.shrink(1);
            server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5f, .8f);
            server.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + 1.3, pos.getZ() + .5, 20, .2, .3, .2, .03);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof RelicPedestalBlockEntity pedestal) {
            if (pedestal.relic().isEmpty()) {
                player.displayClientMessage(Component.translatable("ending.necromancy.pedestal.waits",
                        state.getValue(RELIC).item().getDescription()), true);
            } else {
                give(player, pedestal.take());
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, .6f);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static void give(Player player, @Nullable ItemStack stack) {
        if (stack != null && !stack.isEmpty() && !player.getInventory().add(stack))
            player.drop(stack, false);
    }

    /** Commands and creative players can still remove a pedestal; the relic is not lost with it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RelicPedestalBlockEntity pedestal
                && !pedestal.relic().isEmpty())
            Block.popResource(level, pos, pedestal.relic().copy());
        super.onRemove(state, level, pos, newState, moved);
    }
}
