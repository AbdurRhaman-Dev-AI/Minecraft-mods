package com.abdur.necromancy.arsenal;

import com.abdur.necromancy.client.arsenal.NecroRenderers;
import com.abdur.necromancy.registry.ModArsenal;
import com.abdur.necromancy.registry.ModSets;
import com.abdur.necromancy.registry.ModSounds;
import com.mojang.serialization.MapCodec;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A storage block with an animated lid and 3 or 6 rows of slots. */
public class NecroCrate extends BaseEntityBlock {
    public static final MapCodec<NecroCrate> CODEC = simpleCodec(NecroCrate::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private final String model;
    private final int rows;

    public NecroCrate(Properties properties) {
        this(properties, "necro_crate", 3);
    }

    /** The name is used for the block, its model and its animations. */
    public NecroCrate(Properties properties, String model, int rows) {
        super(properties);
        this.model = model;
        this.rows = rows;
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
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Storage storage)
            player.openMenu(storage);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Storage storage)
            storage.recheckOpen();
    }

    private RawAnimation idle() {
        return RawAnimation.begin().thenLoop("animation." + model + ".idle");
    }

    private BlockEntityType<Storage> storageType() {
        return switch (model) {
            case "inferno_crate" -> ModSets.INFERNO_CRATE_ENTITY.get();
            case "inferno_chest" -> ModSets.INFERNO_CHEST_ENTITY.get();
            default -> ModArsenal.CRATE_ENTITY.get();
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Storage(pos, state);
    }

    public static class Storage extends RandomizableContainerBlockEntity implements GeoBlockEntity {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
        private final NecroCrate crate;
        private NonNullList<ItemStack> items;
        private final ContainerOpenersCounter openers = new ContainerOpenersCounter() {
            @Override
            protected void onOpen(Level level, BlockPos pos, BlockState state) {
                level.playSound(null, pos, ModSounds.CRATE_OPEN.get(), SoundSource.BLOCKS, .6f, 1);
                triggerAnim("lid", "open");
            }

            @Override
            protected void onClose(Level level, BlockPos pos, BlockState state) {
                level.playSound(null, pos, ModSounds.CRATE_CLOSE.get(), SoundSource.BLOCKS, .6f, 1);
                triggerAnim("lid", "close");
            }

            @Override
            protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int before, int now) {}

            @Override
            protected boolean isOwnContainer(Player player) {
                return player.containerMenu instanceof ChestMenu menu && menu.getContainer() == (Container) Storage.this;
            }
        };

        public Storage(BlockPos pos, BlockState state) {
            super(((NecroCrate) state.getBlock()).storageType(), pos, state);
            crate = (NecroCrate) state.getBlock();
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            RawAnimation idle = crate.idle();
            controllers.add(new AnimationController<>(this, "lid", 0, state -> state.setAndContinue(idle))
                    .triggerableAnim("open", RawAnimation.begin().thenPlayAndHold("animation." + crate.model + ".open"))
                    .triggerableAnim("close", RawAnimation.begin().thenPlay("animation." + crate.model + ".close")));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (!trySaveLootTable(tag))
                ContainerHelper.saveAllItems(tag, items, registries);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
            if (!tryLoadLootTable(tag))
                ContainerHelper.loadAllItems(tag, items, registries);
        }

        @Override
        public int getContainerSize() {
            return crate.rows * 9;
        }

        @Override
        protected NonNullList<ItemStack> getItems() {
            return items;
        }

        @Override
        protected void setItems(NonNullList<ItemStack> items) {
            this.items = items;
        }

        @Override
        protected Component getDefaultName() {
            return crate.getName();
        }

        @Override
        protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return crate.rows == 6 ? ChestMenu.sixRows(id, inventory, this) : ChestMenu.threeRows(id, inventory, this);
        }

        @Override
        public void startOpen(Player player) {
            if (!remove && !player.isSpectator())
                openers.incrementOpeners(player, getLevel(), getBlockPos(), getBlockState());
        }

        @Override
        public void stopOpen(Player player) {
            if (!remove && !player.isSpectator())
                openers.decrementOpeners(player, getLevel(), getBlockPos(), getBlockState());
        }

        void recheckOpen() {
            if (!remove)
                openers.recheckOpeners(getLevel(), getBlockPos(), getBlockState());
        }
    }

    public static class CrateItem extends BlockItem implements GeoItem {
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        public CrateItem(Block block, Properties properties) {
            super(block, properties);
        }

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
            RawAnimation idle = ((NecroCrate) getBlock()).idle();
            controllers.add(new AnimationController<>(this, "lid", 0, state -> state.setAndContinue(idle)));
        }

        @Override
        public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
            consumer.accept(NecroRenderers.crateItem(((NecroCrate) getBlock()).model));
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }
    }
}
