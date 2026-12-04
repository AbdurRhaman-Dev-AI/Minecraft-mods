package com.abdur.godtechascension.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.List;

/**
 * Endgame enlarged Ice God Pickaxe with 3x3 area mining (hold Sneak for 1x1),
 * Bedrock breaking capability, and blue spark bursts on mining impacts.
 */
public class GodPickaxeItem extends PickaxeItem {

    private static final ThreadLocal<Boolean> MINING_AREA = ThreadLocal.withInitial(() -> false);
    public static final int BEDROCK_BREAK_TICKS = 14;

    private static final DustParticleOptions BLUE_SPARK_DUST =
            new DustParticleOptions(new Vector3f(0.10F, 0.80F, 1.0F), 0.90F);

    public GodPickaxeItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (state.is(Blocks.BEDROCK)) {
            return 180.0F;
        }
        return super.getDestroySpeed(stack, state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return state.is(Blocks.BEDROCK) || super.isCorrectToolForDrops(stack, state);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity entity) {
        boolean result = super.mineBlock(stack, level, state, pos, entity);

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            spawnMiningSparksServer(sl, Vec3.atCenterOf(pos), Direction.UP, 10);
        }

        if (!level.isClientSide && !MINING_AREA.get() && entity instanceof ServerPlayer player && !player.isShiftKeyDown()) {
            if (isCorrectToolForDrops(stack, state)) {
                mine3x3(level, pos, player);
            }
        }

        return result;
    }

    /**
     * Breaks Bedrock cleanly when mined with the God Pickaxe and drops the Bedrock block in Survival.
     */
    public static boolean breakBedrock(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(Blocks.BEDROCK)) {
            return false;
        }
        if (!player.mayInteract(level, pos) || !player.mayBuild()) {
            return false;
        }
        double maxReach = player.blockInteractionRange() + 2.0D;
        if (player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) > maxReach * maxReach) {
            return false;
        }

        boolean destroyed = level.destroyBlock(pos, false, player);
        if (destroyed) {
            if (!player.isCreative()) {
                Block.popResource(level, pos, new ItemStack(Blocks.BEDROCK));
            }
            player.awardStat(Stats.BLOCK_MINED.get(Blocks.BEDROCK));
            spawnMiningSparksServer(level, Vec3.atCenterOf(pos), Direction.UP, 22);
            level.playSound(null, pos, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 1.1F);
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.85F, 1.35F);
        }
        return destroyed;
    }

    public static void spawnMiningSparksClient(Level level, Vec3 hitPos, Direction face, int count) {
        var rng = level.getRandom();
        Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        for (int i = 0; i < count; i++) {
            double px = hitPos.x + n.x * 0.04D + (rng.nextDouble() - 0.5D) * 0.28D;
            double py = hitPos.y + n.y * 0.04D + (rng.nextDouble() - 0.5D) * 0.28D;
            double pz = hitPos.z + n.z * 0.04D + (rng.nextDouble() - 0.5D) * 0.28D;
            double vx = n.x * 0.14D + (rng.nextDouble() - 0.5D) * 0.18D;
            double vy = n.y * 0.14D + rng.nextDouble() * 0.15D;
            double vz = n.z * 0.14D + (rng.nextDouble() - 0.5D) * 0.18D;
            level.addParticle(BLUE_SPARK_DUST, px, py, pz, vx, vy, vz);
            if (i % 2 == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, px, py, pz, vx * 1.4D, vy * 1.4D, vz * 1.4D);
            }
        }
    }

    public static void spawnMiningSparksServer(ServerLevel level, Vec3 pos, Direction face, int count) {
        Vec3 n = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        level.sendParticles(BLUE_SPARK_DUST, pos.x + n.x * 0.45D, pos.y + n.y * 0.45D, pos.z + n.z * 0.45D,
                count, 0.25D, 0.25D, 0.25D, 0.08D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x + n.x * 0.45D, pos.y + n.y * 0.45D, pos.z + n.z * 0.45D,
                Math.max(4, count / 2), 0.25D, 0.25D, 0.25D, 0.12D);
    }

    private void mine3x3(Level level, BlockPos center, ServerPlayer player) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.NONE);
        Direction face = hit.getType() == HitResult.Type.BLOCK ? hit.getDirection() : player.getDirection();

        MINING_AREA.set(true);
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) {
                        continue;
                    }
                    BlockPos target = offsetOnPlane(center, face, a, b);
                    BlockState targetState = level.getBlockState(target);
                    if (targetState.isAir()
                            || targetState.getDestroySpeed(level, target) < 0
                            || targetState.hasBlockEntity()) {
                        continue;
                    }
                    if (isCorrectToolForDrops(player.getMainHandItem(), targetState)) {
                        player.gameMode.destroyBlock(target);
                    }
                }
            }
        } finally {
            MINING_AREA.set(false);
        }
    }

    private static BlockPos offsetOnPlane(BlockPos center, Direction face, int a, int b) {
        return switch (face.getAxis()) {
            case Y -> center.offset(a, 0, b);
            case X -> center.offset(0, a, b);
            case Z -> center.offset(a, b, 0);
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.godtechascension.god_pickaxe").withStyle(ChatFormatting.AQUA));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
