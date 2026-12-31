package com.abdur.necromancy.realm;

import com.abdur.necromancy.boss.BossEntity;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A boss throne: touching it wakes the act's boss in front of it. */
public class ThroneBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 8, 15), Block.box(1, 8, 1, 15, 16, 5));

    private final Supplier<Act> act;

    public ThroneBlock(Supplier<Act> act, Properties properties) {
        super(properties);
        this.act = act;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            Component refusal = touch(server, pos);
            if (refusal != null)
                player.displayClientMessage(refusal, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    protected Component touch(ServerLevel level, BlockPos pos) {
        return wake(level, pos, act.get());
    }

    protected Act act() {
        return act.get();
    }

    /** Calls the boss in front (south) of a throne; returns why not, or null when it came. */
    public static Component wake(ServerLevel level, BlockPos throne, Act act) {
        return wake(level, throne, act, 9, boss -> {
        });
    }

    /** As above, with how far in front the boss appears and a last say on what it is. */
    static Component wake(ServerLevel level, BlockPos throne, Act act, int ahead, java.util.function.Consumer<BossEntity> shape) {
        if (level.getDifficulty() == Difficulty.PEACEFUL)
            return Component.translatable("block.necromancy.throne.peaceful");
        if (!level.getEntitiesOfClass(BossEntity.class, new AABB(throne).inflate(BossEntity.ABANDON_RANGE)).isEmpty())
            return Component.translatable("block.necromancy.throne.busy");
        BossEntity boss = act.boss().get().create(level);
        if (boss == null)
            return Component.translatable("block.necromancy.throne.busy");
        Vec3 front = Vec3.atBottomCenterOf(throne).add(0, 0, ahead);
        boss.moveTo(front.x, boss.groundY(front.x, front.y, front.z), front.z, 0, 0);
        boss.bind();
        shape.accept(boss);
        level.addFreshEntity(boss);
        boss.appear(1);
        return null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
