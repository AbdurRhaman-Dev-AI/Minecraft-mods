package com.abdur.necromancy.realm;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * A dark beacon. Feed it void crystals and hold the ground beside it while it takes light: the things of the void come
 * to put it out. Held to the end it gives a shard of the broken seal; left alone it goes dark again.
 */
public class VoidBeaconBlock extends Block {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 12);
    public static final int CRYSTALS = 4, FULL = 12;
    /** Ticks between two steps of charge, and how close someone has to stay. */
    public static final int STEP = 100, HOLD = 16;

    public VoidBeaconBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Component said = light(server, pos, state, player);
            if (said != null)
                player.displayClientMessage(said, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Starts the lighting; returns what to tell the player. */
    @Nullable
    public Component light(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (state.getValue(CHARGE) > 0)
            return Component.translatable("block.necromancy.void_beacon.charging", state.getValue(CHARGE), FULL);
        if (!player.getAbilities().instabuild) {
            if (player.getInventory().countItem(ModVoid.VOID_CRYSTAL.get()) < CRYSTALS)
                return Component.translatable("block.necromancy.void_beacon.needs", CRYSTALS);
            player.getInventory().clearOrCountMatchingItems(s -> s.is(ModVoid.VOID_CRYSTAL.get()), CRYSTALS,
                    player.inventoryMenu.getCraftSlots());
        }
        level.setBlockAndUpdate(pos, state.setValue(CHARGE, 1));
        level.scheduleTick(pos, this, STEP);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 2, .7f);
        wave(level, pos);
        return Component.translatable("block.necromancy.void_beacon.lit");
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        step(level, pos, state, level.hasNearbyAlivePlayer(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, HOLD));
    }

    /** One step of charge, or the light going out when nobody held the ground. */
    public void step(ServerLevel level, BlockPos pos, BlockState state, boolean held) {
        int charge = state.getValue(CHARGE);
        if (charge == 0)
            return;
        if (!held) {
            level.setBlockAndUpdate(pos, state.setValue(CHARGE, 0));
            level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 2, .7f);
            return;
        }
        if (charge >= FULL) {
            level.setBlockAndUpdate(pos, state.setValue(CHARGE, 0));
            level.addFreshEntity(new ItemEntity(level, pos.getX() + .5, pos.getY() + 1.4, pos.getZ() + .5,
                    new ItemStack(ModVoid.SEAL_SHARD.get())));
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + 2, pos.getZ() + .5, 200, .5, 6, .5, .05);
            level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 3, 1);
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(CHARGE, charge + 1));
        level.scheduleTick(pos, this, STEP);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY() + 1.5, pos.getZ() + .5, 10 + charge * 6, .4, .8, .4, .05);
        if (charge == 4 || charge == 8)
            wave(level, pos);
    }

    private void wave(ServerLevel level, BlockPos pos) {
        if (level.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL)
            return;
        double turn = level.random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 2; i++) {
            RealmCreature foe = (i == 0 ? ModVoid.RIFT_STALKER : ModVoid.VOID_JELLY).get().create(level);
            if (foe == null)
                continue;
            double x = pos.getX() + .5 + Math.cos(turn + i * Math.PI) * 8, z = pos.getZ() + .5 + Math.sin(turn + i * Math.PI) * 8;
            foe.moveTo(x, pos.getY() + .5, z, 0, 0);
            foe.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            level.addFreshEntity(foe);
            level.sendParticles(ParticleTypes.PORTAL, x, pos.getY() + 1, z, 40, .5, .8, .5, .2);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CHARGE);
    }
}
