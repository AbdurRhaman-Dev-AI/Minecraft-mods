package com.abdur.necromancy.realm;

import com.abdur.necromancy.registry.ModParticles;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
        String id = act.get().id();
        boolean alongX = state.getValue(AXIS) == Direction.Axis.X;
        double sign = random.nextBoolean() ? 1.0D : -1.0D;
        double baseX = pos.getX() + 0.5D;
        double baseY = pos.getY() + random.nextDouble();
        double baseZ = pos.getZ() + 0.5D;

        if ("frost".equals(id)) {
            // Outward-blowing snowflakes streaming from both portal faces
            int flakes = random.nextBoolean() ? 2 : 1;
            for (int i = 0; i < flakes; i++) {
                double s = (i == 0 ? sign : -sign);
                double px = baseX + (alongX ? (random.nextDouble() - 0.5D) * 0.9D : s * 0.16D);
                double py = pos.getY() + random.nextDouble();
                double pz = baseZ + (alongX ? s * 0.16D : (random.nextDouble() - 0.5D) * 0.9D);
                double speed = 0.035D + random.nextDouble() * 0.030D;
                double vx = alongX ? (random.nextDouble() - 0.5D) * 0.018D : s * speed;
                double vy = -0.008D + (random.nextDouble() - 0.5D) * 0.014D;
                double vz = alongX ? s * speed : (random.nextDouble() - 0.5D) * 0.018D;
                level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz, vx, vy, vz);
            }
            // Chilled frost mist drifting outward and sinking softly
            if (random.nextFloat() < 0.45F) {
                boolean lavender = random.nextInt(3) == 0;
                ColorParticleOption mist = ColorParticleOption.create(
                        ModParticles.GLOW_SMOKE.get(),
                        lavender ? 0.78F : 0.38F,
                        lavender ? 0.56F : 0.92F,
                        1.0F
                );
                double px = baseX + (alongX ? (random.nextDouble() - 0.5D) * 0.85D : sign * 0.18D);
                double pz = baseZ + (alongX ? sign * 0.18D : (random.nextDouble() - 0.5D) * 0.85D);
                double out = 0.022D + random.nextDouble() * 0.018D;
                level.addParticle(mist, px, baseY, pz,
                        alongX ? 0.0D : sign * out, -0.012D, alongX ? sign * out : 0.0D);
            }
            // Sparkling cyan & ice-white glints shimmering outward
            if (random.nextFloat() < 0.55F) {
                boolean white = random.nextBoolean();
                ColorParticleOption spark = ColorParticleOption.create(
                        ModParticles.GLOW_SPARK.get(),
                        white ? 0.85F : 0.35F,
                        white ? 0.98F : 0.90F,
                        1.0F
                );
                double px = baseX + (alongX ? (random.nextDouble() - 0.5D) * 0.9D : sign * 0.14D);
                double pz = baseZ + (alongX ? sign * 0.14D : (random.nextDouble() - 0.5D) * 0.9D);
                double out = 0.032D + random.nextDouble() * 0.028D;
                level.addParticle(spark, px, baseY, pz,
                        alongX ? (random.nextDouble() - 0.5D) * 0.01D : sign * out,
                        0.008D + random.nextDouble() * 0.012D,
                        alongX ? sign * out : (random.nextDouble() - 0.5D) * 0.01D);
            }
            // Tiny packed-ice crystal flecks popping out of the frozen veil
            if (random.nextFloat() < 0.25F) {
                double px = baseX + (alongX ? (random.nextDouble() - 0.5D) * 0.8D : sign * 0.15D);
                double pz = baseZ + (alongX ? sign * 0.15D : (random.nextDouble() - 0.5D) * 0.8D);
                double out = 0.035D + random.nextDouble() * 0.025D;
                level.addParticle(
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PACKED_ICE.defaultBlockState()),
                        px, baseY, pz,
                        alongX ? 0.0D : sign * out, 0.02D, alongX ? sign * out : 0.0D);
            }
            // Occasional delicate frost-crystal chime
            if (random.nextInt(120) == 0) {
                level.playLocalSound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS,
                        0.28F, 1.35F + random.nextFloat() * 0.35F, false);
            }
        } else if ("demon".equals(id)) {
            if (random.nextFloat() < 0.5F) {
                level.addParticle(ParticleTypes.FLAME,
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        alongX ? 0.0D : sign * 0.025D, 0.02D, alongX ? sign * 0.025D : 0.0D);
            }
            if (random.nextFloat() < 0.45F) {
                level.addParticle(ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 1.0F, 0.45F, 0.2F),
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        alongX ? 0.0D : sign * 0.035D, 0.015D, alongX ? sign * 0.035D : 0.0D);
            }
            if (random.nextFloat() < 0.25F) {
                level.addParticle(ColorParticleOption.create(ModParticles.GLOW_SMOKE.get(), 0.95F, 0.22F, 0.28F),
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        alongX ? 0.0D : sign * 0.02D, 0.01D, alongX ? sign * 0.02D : 0.0D);
            }
        } else if ("ancient".equals(id)) {
            if (random.nextFloat() < 0.45F) {
                level.addParticle(ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 0.45F, 1.0F, 0.72F),
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        alongX ? 0.0D : sign * 0.03D, 0.015D, alongX ? sign * 0.03D : 0.0D);
            }
            if (random.nextFloat() < 0.3F) {
                level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        0.0D, -0.01D, 0.0D);
            }
        } else if ("void".equals(id)) {
            if (random.nextFloat() < 0.55F) {
                level.addParticle(ParticleTypes.PORTAL,
                        baseX + (random.nextDouble() - 0.5D), baseY, baseZ + (random.nextDouble() - 0.5D),
                        alongX ? (random.nextDouble() - 0.5D) * 0.2D : sign * 0.35D,
                        (random.nextDouble() - 0.5D) * 0.2D,
                        alongX ? sign * 0.35D : (random.nextDouble() - 0.5D) * 0.2D);
            }
            if (random.nextFloat() < 0.4F) {
                level.addParticle(ColorParticleOption.create(ModParticles.GLOW_SPARK.get(), 0.72F, 0.38F, 1.0F),
                        pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(),
                        alongX ? 0.0D : sign * 0.03D, 0.01D, alongX ? sign * 0.03D : 0.0D);
            }
        } else if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SNOWFLAKE,
                    pos.getX() + random.nextDouble(), baseY, pos.getZ() + random.nextDouble(), 0, -0.02, 0);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }
}
