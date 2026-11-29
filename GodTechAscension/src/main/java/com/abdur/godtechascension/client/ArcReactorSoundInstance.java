package com.abdur.godtechascension.client;

import com.abdur.godtechascension.registry.ModBlocks;
import com.abdur.godtechascension.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Seamlessly looping Arc Reactor sound that monitors the block every client tick
 * and stops immediately with zero delay as soon as the reactor turns off or is removed.
 */
public class ArcReactorSoundInstance extends AbstractTickableSoundInstance {

    private final BlockPos pos;

    public ArcReactorSoundInstance(BlockPos pos) {
        super(ModSounds.ARC_REACTOR_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.pos = pos.immutable();
        this.looping = true;
        this.delay = 0;
        this.volume = 1.0F;
        this.pitch = 1.0F;
        this.x = pos.getX() + 0.5D;
        this.y = pos.getY() + 0.5D;
        this.z = pos.getZ() + 0.5D;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        Level level = Minecraft.getInstance().level;
        if (level == null || !level.isLoaded(pos)) {
            forceStop();
            ArcReactorSoundManager.remove(pos, this);
            return;
        }
        BlockState state = level.getBlockState(pos);
        boolean active = state.is(ModBlocks.ARC_REACTOR.get())
                && state.getOptionalValue(BlockStateProperties.LIT).orElse(false);
        if (!active) {
            forceStop();
            ArcReactorSoundManager.remove(pos, this);
        }
    }

    public void forceStop() {
        this.stop();
    }
}
