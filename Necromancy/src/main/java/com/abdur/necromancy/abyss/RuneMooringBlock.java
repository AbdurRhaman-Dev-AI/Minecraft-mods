package com.abdur.necromancy.abyss;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModRealm;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The mooring on the near shore of the Void Ocean. A tap of the Dragon's Seal Key wakes the rune skiff on the water to
 * the west, with the traveller, and Luma if she is at their side, aboard.
 */
public class RuneMooringBlock extends Block {
    static final String SKIFF = "necromancy_skiff";

    public RuneMooringBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || player.isPassenger())
            return InteractionResult.sidedSuccess(level.isClientSide);
        if (!player.isCreative() && !player.getInventory().contains(ModRealm.DRAGONS_SEAL_KEY.toStack())) {
            player.displayClientMessage(Component.translatable("block.necromancy.rune_mooring.key"), true);
            return InteractionResult.CONSUME;
        }
        // One skiff at a time: an empty one left behind sinks
        for (Boat old : server.getEntitiesOfClass(Boat.class, new AABB(pos).inflate(128),
                b -> b.getTags().contains(SKIFF) && b.getPassengers().isEmpty()))
            old.discard();
        Boat skiff = new Boat(server, pos.getX() - 6.5, pos.getY(), pos.getZ() + .5);
        skiff.setVariant(Boat.Type.CHERRY);
        skiff.setYRot(90);
        skiff.setCustomName(Component.translatable("entity.necromancy.rune_skiff"));
        // It cannot be broken into an ordinary boat
        skiff.setInvulnerable(true);
        skiff.addTag(SKIFF);
        server.addFreshEntity(skiff);
        player.startRiding(skiff);
        for (RealmCreature luma : server.getEntitiesOfClass(RealmCreature.class, player.getBoundingBox().inflate(12),
                c -> c.isAlive() && c.kind().id().equals("frost_cacel") && player.getUUID().equals(c.owner()) && !c.sitting())) {
            luma.startRiding(skiff);
            break;
        }
        server.sendParticles(ParticleTypes.ENCHANT, skiff.getX(), skiff.getY() + 1, skiff.getZ(), 80, 1, .5, 1, .5);
        server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1, 1.4f);
        player.displayClientMessage(Component.translatable("block.necromancy.rune_mooring.launch"), true);
        return InteractionResult.CONSUME;
    }
}
