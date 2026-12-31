package com.abdur.necromancy.realm;

import com.abdur.necromancy.mobs.RealmCreature;
import com.abdur.necromancy.registry.ModAncient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The heart of a shrine. Touching it calls its keepers; once they have all fallen, touching it again gives its rune.
 * The three kinds give the three runes of the Heartward Charm.
 */
public class TrialStoneBlock extends Block {
    public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 2);
    public static final BooleanProperty WOKEN = BooleanProperty.create("woken");

    public TrialStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(KIND, 0).setValue(WOKEN, false));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server)
            player.displayClientMessage(touch(server, pos, state), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static String tag(BlockPos pos) {
        return "necromancy_trial_" + pos.asLong();
    }

    /** Wakes the trial, counts who is left, or pays out. Returns what the player is told. */
    public Component touch(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return Component.translatable("block.necromancy.throne.peaceful");
        int kind = state.getValue(KIND);
        if (!state.getValue(WOKEN)) {
            int n = 0;
            for (EntityType<RealmCreature> type : keepers(kind)) {
                RealmCreature keeper = type.create(level);
                if (keeper == null)
                    continue;
                double a = Math.PI * 2 * n / keepers(kind).size();
                int x = pos.getX() + (int) Math.round(Math.cos(a) * 6), z = pos.getZ() + (int) Math.round(Math.sin(a) * 6);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                keeper.moveTo(x + .5, Math.abs(y - pos.getY()) > 6 ? pos.getY() : y, z + .5, 0, 0);
                keeper.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
                if (n++ == 0)
                    keeper.setForm(Math.max(keeper.form(), 1));
                keeper.setPersistenceRequired();
                keeper.addTag(tag(pos));
                level.addFreshEntity(keeper);
                level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, keeper.getX(), keeper.getY(.5), keeper.getZ(), 30, .6, .8, .6, .2);
            }
            level.setBlock(pos, state.setValue(WOKEN, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2, .7f);
            return Component.translatable("block.necromancy.trial_stone.woken." + kind);
        }
        int left = level.getEntitiesOfClass(RealmCreature.class, new AABB(pos).inflate(64),
                c -> c.isAlive() && c.getTags().contains(tag(pos))).size();
        if (left > 0)
            return Component.translatable("block.necromancy.trial_stone.left", left);
        level.setBlock(pos, state.setValue(WOKEN, false), Block.UPDATE_ALL);
        ItemEntity rune = new ItemEntity(level, pos.getX() + .5, pos.getY() + 1.2, pos.getZ() + .5, new ItemStack(rune(kind)), 0, .2, 0);
        rune.setUnlimitedLifetime();
        rune.setGlowingTag(true);
        level.addFreshEntity(rune);
        net.minecraft.world.entity.ExperienceOrb.award(level, pos.getCenter().add(0, 1, 0), 40);
        level.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.BLOCKS, 1, 1);
        return Component.translatable("block.necromancy.trial_stone.won");
    }

    public static Item rune(int kind) {
        return (kind == 0 ? ModAncient.VERDANT_RUNE : kind == 1 ? ModAncient.SUN_RUNE : ModAncient.DUSK_RUNE).get();
    }

    private static List<EntityType<RealmCreature>> keepers(int kind) {
        List<EntityType<RealmCreature>> list = new ArrayList<>();
        if (kind == 0) {
            list.add(ModAncient.MOSS_SENTINEL.get());
            list.add(ModAncient.MOSS_SENTINEL.get());
        } else if (kind == 1) {
            for (int i = 0; i < 3; i++)
                list.add(ModAncient.THORN_STALKER.get());
        } else {
            list.add(ModAncient.ANCESTRAL_SPIRIT.get());
            list.add(ModAncient.ANCESTRAL_SPIRIT.get());
            list.add(ModAncient.CRYSTAL_SHARDLING.get());
            list.add(ModAncient.CRYSTAL_SHARDLING.get());
        }
        return list;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, WOKEN);
    }
}
