package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/** The violet crystal under the throne room that calls the earlier levels back while the last one stands. */
public class VoidAnchorBlock extends Block {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public VoidAnchorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    /** Wakes or stills the anchors of the arena around {@code around}. */
    public static void set(ServerLevel level, Vec3 around, boolean active) {
        BlockPos center = BlockPos.containing(around);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-24, -8, -24), center.offset(24, 2, 24))) {
            if (!level.isLoaded(pos))
                continue;
            BlockState state = level.getBlockState(pos);
            if (!state.is(ModRealm.VOID_ANCHOR.get()) || state.getValue(ACTIVE) == active)
                continue;
            level.setBlock(pos, state.setValue(ACTIVE, active), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY() + 1.5, pos.getZ() + .5, 80, .6, .8, .6, .1);
            level.playSound(null, pos, active ? SoundEvents.RESPAWN_ANCHOR_CHARGE : SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(),
                    SoundSource.HOSTILE, 4, active ? .6f : 1);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE))
            level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1.2,
                    pos.getZ() + random.nextDouble(), 0, .05, 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }
}
