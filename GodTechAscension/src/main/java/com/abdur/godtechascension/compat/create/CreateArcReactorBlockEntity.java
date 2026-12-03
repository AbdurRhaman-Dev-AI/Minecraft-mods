package com.abdur.godtechascension.compat.create;

import com.abdur.godtechascension.block.ArcReactorBlock;
import com.abdur.godtechascension.block.ArcReactorClientHooks;
import com.abdur.godtechascension.item.AscensionJetpackItem;
import com.abdur.godtechascension.registry.ModBlockEntities;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.motor.KineticScrollValueBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Pure Create rotational SU generator producing 1,474,560 su (5x Max Steam Engines)
 * with an interactive Create RPM & direction Speed Controller (-256 to +256 RPM),
 * Redstone/Lever ON/OFF control, Blaze Cake fueling (600s/cake, max 64),
 * 30-second steam puffs, and a 16-block audible generator loop.
 */
public class CreateArcReactorBlockEntity extends GeneratingKineticBlockEntity implements Clearable {

    public static final int DEFAULT_SPEED = 256;
    public static final float TARGET_STRESS_CAPACITY = 1_474_560.0F;
    public static final float STRESS_CAPACITY_PER_RPM = TARGET_STRESS_CAPACITY / DEFAULT_SPEED; // 5760.0F
    public static final int MAX_BLAZE_CAKES = 64;
    public static final int FUEL_PER_BLAZE_CAKE = 600 * 20; // 600 seconds = 12,000 ticks
    public static final int MAX_FUEL_TICKS = MAX_BLAZE_CAKES * FUEL_PER_BLAZE_CAKE;
    private static final int STEAM_INTERVAL_TICKS = 5 * 20; // 5 seconds = 100 ticks

    private ScrollValueBehaviour generatedSpeed;
    private boolean active;
    private boolean creativeFuel;
    private int fuelTicks;
    private int steamTimer;

    public CreateArcReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARC_REACTOR.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        generatedSpeed = new KineticScrollValueBehaviour(
                Component.literal("Rotation Speed"),
                this,
                new SpeedSlotTransform()
        );
        generatedSpeed.between(-256, 256);
        generatedSpeed.value = DEFAULT_SPEED;
        generatedSpeed.withCallback(i -> updateGeneratedRotation());
        behaviours.add(generatedSpeed);
    }

    public boolean isActive() {
        return active;
    }

    public boolean hasCreativeFuel() {
        return creativeFuel;
    }

    public boolean hasFuel() {
        return creativeFuel || fuelTicks > 0;
    }

    public boolean isRunning() {
        return active && hasFuel();
    }

    public int getFuelTicks() {
        return creativeFuel ? MAX_FUEL_TICKS : fuelTicks;
    }

    public int getBlazeCakeCount() {
        return creativeFuel ? MAX_BLAZE_CAKES : (fuelTicks / FUEL_PER_BLAZE_CAKE);
    }

    public boolean tryAddCreativeBlazeCake(ItemStack stack, boolean consume) {
        if (!AscensionJetpackItem.isCreativeBlazeCake(stack) || creativeFuel) {
            return false;
        }
        boolean wasRunning = isRunning();
        if (consume) {
            stack.shrink(1);
        }
        creativeFuel = true;
        fuelTicks = MAX_FUEL_TICKS;
        setChanged();
        sendData();
        syncLitState();
        if (!wasRunning && isRunning()) {
            updateGeneratedRotation();
        }
        return true;
    }

    public int tryAddBlazeCakes(ItemStack stack, boolean consume) {
        if (creativeFuel || !AscensionJetpackItem.isBlazeCake(stack) || fuelTicks >= MAX_FUEL_TICKS) {
            return 0;
        }
        int neededTicks = MAX_FUEL_TICKS - fuelTicks;
        int maxInsert = neededTicks / FUEL_PER_BLAZE_CAKE;
        if (maxInsert <= 0) {
            return 0;
        }
        int toAdd = Math.min(stack.getCount(), maxInsert);
        if (toAdd <= 0) {
            return 0;
        }

        boolean wasRunning = isRunning();
        if (consume) {
            stack.shrink(toAdd);
        }
        fuelTicks = Math.min(MAX_FUEL_TICKS, fuelTicks + toAdd * FUEL_PER_BLAZE_CAKE);
        setChanged();
        sendData();
        if (!wasRunning && isRunning()) {
            syncLitState();
            updateGeneratedRotation();
        }
        return toAdd;
    }

    public boolean extractCreativeBlazeCake(Player player) {
        if (!creativeFuel) {
            return false;
        }
        Item creativeCake = AscensionJetpackItem.getCreativeBlazeCakeItem();
        if (creativeCake == Items.AIR) {
            return false;
        }
        boolean wasRunning = isRunning();
        creativeFuel = false;
        fuelTicks = 0;
        player.getInventory().placeItemBackInInventory(new ItemStack(creativeCake, 1));
        setChanged();
        sendData();
        syncLitState();
        if (wasRunning && !isRunning()) {
            updateGeneratedRotation();
        }
        return true;
    }

    public int extractAllBlazeCakes(Player player) {
        if (creativeFuel) {
            return extractCreativeBlazeCake(player) ? 1 : 0;
        }
        int cakes = fuelTicks / FUEL_PER_BLAZE_CAKE;
        if (cakes <= 0) {
            return 0;
        }
        Item blazeCake = AscensionJetpackItem.getBlazeCakeItem();
        if (blazeCake == Items.AIR) {
            return 0;
        }
        boolean wasRunning = isRunning();
        fuelTicks -= cakes * FUEL_PER_BLAZE_CAKE;
        player.getInventory().placeItemBackInInventory(new ItemStack(blazeCake, cakes));
        setChanged();
        sendData();
        if (wasRunning && !isRunning()) {
            syncLitState();
            updateGeneratedRotation();
        }
        return cakes;
    }

    public ItemStack drainLeftoverBlazeCakes() {
        if (creativeFuel) {
            creativeFuel = false;
            fuelTicks = 0;
            Item creativeCake = AscensionJetpackItem.getCreativeBlazeCakeItem();
            return creativeCake != Items.AIR ? new ItemStack(creativeCake, 1) : ItemStack.EMPTY;
        }
        int cakes = fuelTicks / FUEL_PER_BLAZE_CAKE;
        if (cakes <= 0) {
            return ItemStack.EMPTY;
        }
        Item blazeCake = AscensionJetpackItem.getBlazeCakeItem();
        if (blazeCake == Items.AIR) {
            return ItemStack.EMPTY;
        }
        fuelTicks = 0;
        return new ItemStack(blazeCake, cakes);
    }

    /**
     * Clears stored fuel silently when assembled into a physics object (Sable SubLevel Clearable hook)
     * so the overworld removal step does not drop duplicate Blaze Cakes after NBT transfer.
     */
    @Override
    public void clearContent() {
        creativeFuel = false;
        fuelTicks = 0;
        active = false;
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level != null && !level.isClientSide) {
            updateRedstoneState();
            if (isRunning() && (!hasSource() || Float.compare(getGeneratedSpeed(), getTheoreticalSpeed()) != 0)) {
                updateGeneratedRotation();
            }
        }
    }

    public void updateRedstoneState() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean powered = ArcReactorBlock.hasReactorRedstonePower(level, worldPosition);
        if (powered != active) {
            active = powered;
            syncLitState();
            updateGeneratedRotation();
            setChanged();
            sendData();
        } else {
            syncLitState();
            if (isRunning() && (!hasSource() || Float.compare(getGeneratedSpeed(), getTheoreticalSpeed()) != 0)) {
                updateGeneratedRotation();
            }
        }
    }

    private void syncLitState() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = getBlockState();
        boolean shouldLit = isRunning();
        if (state.hasProperty(CreateArcReactorBlock.LIT)
                && state.getValue(CreateArcReactorBlock.LIT) != shouldLit) {
            level.setBlock(worldPosition, state.setValue(CreateArcReactorBlock.LIT, shouldLit), Block.UPDATE_ALL);
        }
    }

    @Override
    public float getGeneratedSpeed() {
        if (!isRunning()) {
            return 0.0F;
        }
        return generatedSpeed != null ? generatedSpeed.getValue() : DEFAULT_SPEED;
    }

    @Override
    public float calculateAddedStressCapacity() {
        if (!isRunning()) {
            return 0.0F;
        }
        int speed = generatedSpeed != null ? Math.abs(generatedSpeed.getValue()) : DEFAULT_SPEED;
        return speed > 0 ? TARGET_STRESS_CAPACITY / speed : 0.0F;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null) {
            return;
        }
        if (level.isClientSide) {
            boolean lit = getBlockState().getOptionalValue(CreateArcReactorBlock.LIT).orElse(false);
            ArcReactorClientHooks.syncSound(worldPosition, lit || isRunning());
            return;
        }

        if (level.getGameTime() % 5 == 0) {
            updateRedstoneState();
        }

        if (isRunning()) {
            if (!creativeFuel) {
                fuelTicks--;
                if (fuelTicks <= 0) {
                    fuelTicks = 0;
                    syncLitState();
                    updateGeneratedRotation();
                    setChanged();
                    sendData();
                    return;
                }
                if (level.getGameTime() % 20 == 0) {
                    setChanged();
                }
            } else if (fuelTicks != MAX_FUEL_TICKS) {
                fuelTicks = MAX_FUEL_TICKS;
            }

            if (level.getGameTime() % 10 == 0 && level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        ParticleTypes.GLOW,
                        worldPosition.getX() + 0.5D,
                        worldPosition.getY() + 0.85D,
                        worldPosition.getZ() + 0.5D,
                        2,
                        0.32D,
                        0.18D,
                        0.32D,
                        0.01D
                );
            }

            steamTimer++;
            if (steamTimer >= STEAM_INTERVAL_TICKS) {
                steamTimer = 0;
                emitSteamPuff();
            }
        } else {
            steamTimer = 0;
        }
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (level != null && level.isClientSide) {
            ArcReactorClientHooks.syncSound(worldPosition, false);
        }
    }

    private void emitSteamPuff() {
        if (level instanceof ServerLevel serverLevel) {
            double x = worldPosition.getX() + 0.5D;
            double y = worldPosition.getY() + 1.05D;
            double z = worldPosition.getZ() + 0.5D;
            if (!serverLevel.getFluidState(worldPosition.above()).isEmpty()) {
                serverLevel.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, y, z, 6, 0.14D, 0.08D, 0.14D, 0.04D);
                serverLevel.sendParticles(ParticleTypes.SMOKE, x, y + 0.1D, z, 3, 0.10D, 0.05D, 0.10D, 0.015D);
            } else {
                serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y, z, 5, 0.12D, 0.05D, 0.12D, 0.025D);
                serverLevel.sendParticles(ParticleTypes.CLOUD, x, y, z, 3, 0.10D, 0.04D, 0.10D, 0.015D);
                serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.25F, 1.4F);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        boolean added = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (creativeFuel) {
            tooltip.add(Component.literal("    Blaze Cake Fuel: Creative (Infinite)")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            int cakes = getBlazeCakeCount();
            int totalSecs = fuelTicks / 20;
            int mins = totalSecs / 60;
            int secs = totalSecs % 60;
            tooltip.add(Component.literal(String.format("    Blaze Cake Fuel: %d / %d (%dm %02ds)",
                            cakes, MAX_BLAZE_CAKES, mins, secs))
                    .withStyle(fuelTicks > 0 ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
        return true;
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        compound.putBoolean("Active", active);
        compound.putBoolean("CreativeFuel", creativeFuel);
        compound.putInt("FuelTicks", fuelTicks);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        active = compound.getBoolean("Active");
        creativeFuel = compound.getBoolean("CreativeFuel");
        fuelTicks = creativeFuel ? MAX_FUEL_TICKS : compound.getInt("FuelTicks");
    }

    private static final class SpeedSlotTransform extends ValueBoxTransform.Sided {
        @Override
        protected Vec3 getSouthLocation() {
            return new Vec3(0.5D, 0.375D, 0.96D);
        }

        @Override
        protected boolean isSideActive(BlockState state, Direction side) {
            Direction facing = state.getValue(HorizontalKineticBlock.HORIZONTAL_FACING);
            return side == facing.getClockWise() || side == facing.getCounterClockWise();
        }
    }
}
