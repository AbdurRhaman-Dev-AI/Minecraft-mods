package com.abdur.necromancy.story;

import com.abdur.necromancy.ending.EndingRoom;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The Vault of the Seal: a keyhole door on the surface, a stair going down and the Grand Archive under the ground, north
 * of the world's spawn. It holds knowledge only: no loot chests.
 */
final class Vault {
    /** From the middle of the hall to roughly where the door stands, to the south. */
    static final int ENTRANCE = 36;
    private static final int HALF_WIDTH = 10, HALF_LENGTH = 15, HEIGHT = 13, DEPTH = 20;
    /** Where the chest stands, counted from the hall's middle. */
    private static final int CHEST_Z = -11;
    /** The five lecterns: x and z counted from the hall's middle, in the order of {@link Books#LORE}. */
    private static final int[][] LECTERNS = {{-3, 7}, {3, 7}, {-3, 1}, {3, 1}, {-3, -5}};

    private Vault() {
    }

    /** A spot on dry land, some 300 blocks north of spawn, taken from the terrain itself so no chunk is loaded. */
    static BlockPos choose(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        RandomSource random = RandomSource.create(level.getSeed() ^ "vault".hashCode());
        BlockPos spot = spawn;
        for (int attempt = 0; attempt < 12; attempt++) {
            spot = new BlockPos(spawn.getX() + random.nextInt(201) - 100, 0, spawn.getZ() - 260 - random.nextInt(120));
            int sea = level.getChunkSource().getGenerator().getSeaLevel();
            if (ground(level, spot.getX(), spot.getZ()) > sea && ground(level, spot.getX(), spot.getZ() + ENTRANCE) > sea)
                break;
        }
        return spot;
    }

    /** The height of the highest ground block the terrain has there, water and trees not counted. */
    private static int ground(ServerLevel level, int x, int z) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        return generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState()) - 1;
    }

    /** The key pulls: the way and a short trail of light. */
    static void point(ServerLevel level, ServerPlayer player, StoryData data) {
        if (data.vault == null)
            return;
        BlockPos to = data.vault.offset(0, 0, ENTRANCE);
        double x = to.getX() + .5 - player.getX(), z = to.getZ() + .5 - player.getZ();
        if (x * x + z * z < 24 * 24) {
            player.displayClientMessage(Component.translatable("compass.necromancy.vault.here"), true);
            return;
        }
        player.displayClientMessage(Component.translatable("compass.necromancy.vault", RealmSites.way(player, to)), true);
        Vec3 from = player.getEyePosition().add(0, -.3, 0);
        Vec3 step = new Vec3(x, 0, z).normalize();
        for (int i = 2; i <= 16; i++) {
            Vec3 light = from.add(step.scale(i * .75));
            level.sendParticles(player, ParticleTypes.END_ROD, false, light.x, light.y, light.z, 1, 0, 0, 0, 0);
        }
    }

    static void build(ServerLevel level, BlockPos middle) {
        Brush brush = new Brush(level, middle.getX(), middle.getZ());
        int ground = ground(level, middle.getX(), middle.getZ() + ENTRANCE);
        int floor = floor(level, middle);
        int depth = Math.max(1, ground - floor);
        hall(brush, floor);
        stair(brush, floor, depth);
        entrance(brush, floor + depth, HALF_LENGTH + 1 + depth);
        furnish(level, middle);
    }

    private static int floor(ServerLevel level, BlockPos middle) {
        return Math.max(level.getMinBuildHeight() + 2, ground(level, middle.getX(), middle.getZ() + ENTRANCE) - DEPTH);
    }

    /** The relic pedestals and the Dragon Egg nest. The terrain decides the height, so old Vaults give the same one. */
    static void furnish(ServerLevel level, BlockPos middle) {
        EndingRoom.place(level, new BlockPos(middle.getX(), floor(level, middle), middle.getZ()));
    }

    private static void hall(Brush brush, int floor) {
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState(), tile = Blocks.DEEPSLATE_TILES.defaultBlockState(),
                wood = Blocks.DARK_OAK_PLANKS.defaultBlockState(), log = Blocks.DARK_OAK_LOG.defaultBlockState(),
                glow = Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++)
            for (int z = -HALF_LENGTH; z <= HALF_LENGTH; z++)
                for (int y = 0; y <= HEIGHT; y++) {
                    boolean side = Math.abs(x) == HALF_WIDTH || Math.abs(z) == HALF_LENGTH;
                    BlockState state = y == 0 ? tile : side ? wall : y == HEIGHT ? (x % 5 == 0 && z % 6 == 0 ? glow : wall) : air;
                    brush.set(x, floor + y, z, state);
                }
        // Empty shelves along both long walls, between dark pillars
        for (int z = -HALF_LENGTH + 1; z < HALF_LENGTH; z++)
            for (int side : new int[] {-1, 1}) {
                int x = side * (HALF_WIDTH - 1);
                boolean pillar = z % 6 == 0;
                BlockState shelf = Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, side < 0 ? Direction.EAST : Direction.WEST);
                for (int y = 1; y < HEIGHT; y++)
                    brush.set(x, floor + y, z, pillar ? log : y <= 8 ? (y % 3 == 0 ? wood : shelf) : air);
                if (pillar) {
                    brush.set(x - side, floor + 6, z, Blocks.SOUL_LANTERN.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
                    brush.set(x - side, floor + 7, z, wood);
                } else if (Math.floorMod(z, 6) == 3) {
                    // A colourless strip of forgotten banner
                    for (int y = 9; y < HEIGHT; y++)
                        brush.set(x, floor + y, z, Blocks.LIGHT_GRAY_WOOL.defaultBlockState());
                }
            }
        for (int z = -8; z < HALF_LENGTH; z++)
            for (int x = -1; x <= 1; x++)
                brush.set(x, floor + 1, z, Blocks.LIGHT_GRAY_CARPET.defaultBlockState());
        for (int i = 0; i < LECTERNS.length; i++) {
            int x = LECTERNS[i][0], z = LECTERNS[i][1];
            brush.set(x, floor + 1, z, Blocks.LECTERN.defaultBlockState()
                    .setValue(LecternBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST));
        }
        // The pedestal at the far end
        brush.fill(-3, 3, floor, floor, CHEST_Z - 2, CHEST_Z + 2, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        for (int x : new int[] {-3, 3}) {
            brush.fill(x, x, floor + 1, floor + 3, CHEST_Z, CHEST_Z, wall);
            brush.set(x, floor + 4, CHEST_Z, glow);
        }
        brush.set(0, floor + 1, CHEST_Z, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
        brush.set(0, floor + 2, CHEST_Z, ModStory.SEALED_CHEST.get().defaultBlockState());
        for (int y = 3; y < HEIGHT; y++)
            brush.set(0, floor + y, CHEST_Z, Blocks.CHAIN.defaultBlockState());
        shelve(brush.level(), brush.at(0, floor + 2, CHEST_Z));
        // The doorway to the stair
        brush.clear(-1, 1, floor + 1, floor + 4, HALF_LENGTH, HALF_LENGTH);
    }

    /** One step up for each block southwards, from the hall's doorway to the surface. */
    private static void stair(Brush brush, int floor, int depth) {
        BlockState wall = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState step = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int i = 0; i < depth; i++) {
            int z = HALF_LENGTH + 1 + i, y = floor + 1 + i;
            for (int x = -2; x <= 2; x++)
                for (int up = -2; up <= 5; up++) {
                    BlockState state = Math.abs(x) == 2 || up < 0 || up == 5 ? wall
                            : up == 0 ? step : Blocks.AIR.defaultBlockState();
                    brush.set(x, y + up, z, state);
                }
            if (i % 6 == 3)
                brush.set(2, y + 2, z, Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState());
        }
    }

    /** The sunken archway with its sealed door, and a little clear ground in front of it. */
    private static void entrance(Brush brush, int ground, int z) {
        BlockState carved = Blocks.CHISELED_DEEPSLATE.defaultBlockState(), moss = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        brush.clear(-3, 3, ground + 1, ground + 7, z + 1, z + 4);
        for (int x = -3; x <= 3; x++)
            for (int dz = 0; dz <= 4; dz++) {
                brush.set(x, ground, z + dz, moss);
                for (int down = 1; down <= 3; down++)
                    brush.set(x, ground - down, z + dz, Blocks.COBBLESTONE.defaultBlockState());
            }
        for (int x = -2; x <= 2; x++)
            for (int y = 1; y <= 5; y++)
                brush.set(x, ground + y, z, Math.abs(x) < 2 && y < 5 ? ModStory.VAULT_DOOR.get().defaultBlockState() : carved);
        for (int x : new int[] {-3, 3}) {
            brush.fill(x, x, ground + 1, ground + 4, z, z, moss);
            brush.set(x, ground + 5, z, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        for (int x = -1; x <= 1; x++)
            brush.set(x, ground + 6, z, moss);
    }

    /** Puts a lore book back on every lectern that is empty; {@code chest} is where the sealed chest stands. */
    static void shelve(ServerLevel level, BlockPos chest) {
        for (int i = 0; i < LECTERNS.length; i++) {
            BlockPos pos = chest.offset(LECTERNS[i][0], -1, LECTERNS[i][1] - CHEST_Z);
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.LECTERN) && !state.getValue(LecternBlock.HAS_BOOK)) {
                ItemStack book = Books.lore(i);
                LecternBlock.tryPlaceBook(null, level, pos, state, book);
            }
        }
    }
}
