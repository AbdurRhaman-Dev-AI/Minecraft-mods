package com.abdur.necromancy.realm;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The way into an act's realm and back. The frame is 2 wide and 3 tall inside, with the act's own blocks at the sides,
 * below and above; corners do not matter.
 */
public class RealmPortalBlock extends Block implements Portal {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final int WIDTH = 2, HEIGHT = 3;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10), ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);
    /** Where a player came from, kept on the player. */
    private static final String RETURN = "necromancy_return_";

    private final Supplier<Act> act;

    public RealmPortalBlock(Supplier<Act> act, Properties properties) {
        super(properties);
        this.act = act;
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    // ------------------------------------------------------------------ frame

    private static Direction along(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
    }

    /** The lower north or west corner of the empty inside of a finished frame around {@code inside}, or null. */
    @Nullable
    public static BlockPos findFrame(Level level, Act act, BlockPos inside, Direction.Axis axis) {
        for (int down = 0; down < HEIGHT; down++)
            for (int back = 0; back < WIDTH; back++) {
                BlockPos corner = inside.below(down).relative(along(axis), -back);
                if (frameAt(level, act, corner, axis))
                    return corner;
            }
        return null;
    }

    private static boolean frameAt(Level level, Act act, BlockPos corner, Direction.Axis axis) {
        Direction way = along(axis);
        for (int i = 0; i < WIDTH; i++) {
            if (!act.bottom().test(level.getBlockState(corner.relative(way, i).below()))
                    || !act.top().test(level.getBlockState(corner.relative(way, i).above(HEIGHT))))
                return false;
            for (int up = 0; up < HEIGHT; up++) {
                BlockState interior = level.getBlockState(corner.relative(way, i).above(up));
                if (!interior.isAir() && !(interior.canBeReplaced() && interior.getFluidState().isEmpty()))
                    return false;
            }
        }
        for (int up = 0; up < HEIGHT; up++)
            if (!act.side().test(level.getBlockState(corner.above(up).relative(way, -1)))
                    || !act.side().test(level.getBlockState(corner.above(up).relative(way, WIDTH))))
                return false;
        return true;
    }

    public static void fill(Level level, Block portal, BlockPos corner, Direction.Axis axis) {
        BlockState state = portal.defaultBlockState().setValue(AXIS, axis);
        for (int i = 0; i < WIDTH; i++)
            for (int up = 0; up < HEIGHT; up++)
                level.setBlock(corner.relative(along(axis), i).above(up), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private boolean holds(BlockState neighbor, Direction direction) {
        if (neighbor.is(this))
            return true;
        if (direction == Direction.DOWN)
            return act.get().bottom().test(neighbor);
        if (direction == Direction.UP)
            return act.get().top().test(neighbor);
        return act.get().side().test(neighbor);
    }

    /** Breaking any part of the frame breaks the portal. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        boolean inPlane = direction.getAxis().isVertical() || direction.getAxis() == state.getValue(AXIS);
        return inPlane && !holds(neighbor, direction) ? Blocks.AIR.defaultBlockState() : state;
    }

    // ------------------------------------------------------------------ travel

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity.canUsePortal(false))
            entity.setAsInsidePortal(this, pos);
    }

    @Override
    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return entity instanceof net.minecraft.world.entity.player.Player player ? (player.getAbilities().invulnerable ? 1 : 60) : 0;
    }

    @Override
    public Portal.Transition getLocalTransition() {
        return Portal.Transition.CONFUSION;
    }

    @Override
    @Nullable
    public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        DimensionTransition.PostDimensionTransition after = DimensionTransition.PLAY_PORTAL_SOUND.then(DimensionTransition.PLACE_PORTAL_TICKET);
        String key = RETURN + act.get().id();
        if (level.dimension() != act.get().dimension()) {
            ServerLevel realm = act.get().level(level);
            if (realm == null)
                return null;
            // The first time, the traveller waits in the portal while the realm is got ready
            if (!RealmSites.ready(realm, act.get())) {
                if (entity instanceof net.minecraft.world.entity.player.Player waiting)
                    waiting.displayClientMessage(net.minecraft.network.chat.Component.translatable("block.necromancy.portal.forming"), true);
                return null;
            }
            CompoundTag from = new CompoundTag();
            Vec3 outside = besidePortal(level, entity, pos);
            from.putString("dim", level.dimension().location().toString());
            from.putDouble("x", outside.x);
            from.putDouble("y", outside.y);
            from.putDouble("z", outside.z);
            entity.getPersistentData().put(key, from);
            return new DimensionTransition(realm, RealmSites.ensure(realm, act.get()), Vec3.ZERO, 180, 0, after);
        }
        ServerLevel home = level.getServer().overworld();
        CompoundTag from = entity.getPersistentData().getCompound(key);
        boolean useSavedCoords = !from.isEmpty();
        if (!from.isEmpty() && from.contains("dim")) {
            ResourceLocation dimLoc = ResourceLocation.tryParse(from.getString("dim"));
            ServerLevel origin = dimLoc == null ? null : level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimLoc));
            if (origin != null)
                home = origin;
            else
                useSavedCoords = false;
        }
        Vec3 spot = !useSavedCoords ? Vec3.atBottomCenterOf(home.getSharedSpawnPos())
                : new Vec3(from.getDouble("x"), from.getDouble("y"), from.getDouble("z"));
        return new DimensionTransition(home, spot, Vec3.ZERO, entity.getYRot(), entity.getXRot(), after);
    }

    /**
     * A free spot just in front of the portal, on the side the traveller is nearer to, so that coming back does not put
     * them inside it and send them straight off again. Where they stand, when both sides are walled up.
     */
    private Vec3 besidePortal(ServerLevel level, Entity entity, BlockPos pos) {
        BlockPos bottom = pos;
        while (level.getBlockState(bottom.below()).is(this))
            bottom = bottom.below();
        boolean alongX = level.getBlockState(pos).getOptionalValue(AXIS).orElse(Direction.Axis.X) == Direction.Axis.X;
        double offset = alongX ? entity.getZ() - (pos.getZ() + .5) : entity.getX() - (pos.getX() + .5);
        int near = offset < 0 ? -1 : 1;
        for (int side : new int[] {near, -near}) {
            Vec3 spot = Vec3.atBottomCenterOf(bottom).add(alongX ? 0 : side * 1.5, 0, alongX ? side * 1.5 : 0);
            if (level.noCollision(entity, entity.getDimensions(entity.getPose()).makeBoundingBox(spot)))
                return spot;
        }
        return entity.position();
    }

    // ------------------------------------------------------------------ looks

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.Z ? ALONG_Z : ALONG_X;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(4) == 0)
            level.addParticle(ParticleTypes.SNOWFLAKE, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(),
                    pos.getZ() + random.nextDouble(), 0, -.02, 0);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }
}
