package com.abdur.necromancy.realm;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.mobs.VoidCreature;
import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** The altar of a serpent arena: kind 0 wakes the Red Leviathan below, kind 1 the Golden one above. */
public class SerpentAltarBlock extends Block {
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 1);
    /** From the altar to where the serpent rises, to the south. */
    public static final int AHEAD = 14;

    public SerpentAltarBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, 0));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Component refusal = touch(server, pos, state, player);
            if (refusal != null)
                player.displayClientMessage(refusal, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Wakes the arena's serpent; returns why not, or null when it came. */
    @Nullable
    public Component touch(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return Component.translatable("block.necromancy.throne.peaceful");
        int kind = state.getValue(KIND);
        if (kind == 1) {
            Component locked = VoidSites.unlock(level, 1, player.getInventory().contains(ModVoid.BLOOD_ESSENCE.toStack()));
            if (locked != null)
                return locked;
        }
        if (!level.getEntitiesOfClass(VoidCreature.class, new AABB(pos).inflate(48), c -> c.isAlive() && c.serpent()).isEmpty())
            return Component.translatable("block.necromancy.throne.busy");
        RealmCreature serpent = (kind == 0 ? ModVoid.RED_LEVIATHAN : ModVoid.GOLDEN_LEVIATHAN).get().create(level);
        if (!(serpent instanceof VoidCreature guardian))
            return Component.translatable("block.necromancy.throne.busy");
        guardian.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5 + AHEAD, 180, 0);
        guardian.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        guardian.claimForArena();
        level.addFreshEntity(guardian);
        level.sendParticles(ParticleTypes.PORTAL, guardian.getX(), guardian.getY() + 4, guardian.getZ(), 300, 2, 4, 2, 1);
        level.playSound(null, pos, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 2, kind == 0 ? .6f : 1.2f);
        return null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND);
    }
}
