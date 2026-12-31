package com.abdur.necromancy.realm;

import com.abdur.necromancy.people.RealmVillager;
import com.abdur.necromancy.registry.ModVoid;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The void realm's further villages and places to find. Each village has its own shape: a mining camp of round huts
 * about a pit, terraced gardens with long glass houses, and a market town with stalls and a watch tower.
 */
public final class VoidPlaces {
    public static final ResourceKey<LootTable> RUIN_LOOT = loot("chests/void_ruin"), STORE_LOOT = loot("chests/void_store");

    private VoidPlaces() {
    }

    private static ResourceKey<LootTable> loot(String path) {
        return ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath("necromancy", path));
    }

    public static void register() {
        Outposts.register("void",
                new Outposts.Site("crystal_hollow", 460, .12, VoidPlaces::miningCamp),
                new Outposts.Site("moonbloom_terraces", 520, .45, VoidPlaces::gardens),
                new Outposts.Site("astral_market", 560, .78, VoidPlaces::market),
                new Outposts.Site("ruin_north", 180, .25, VoidPlaces::ruin),
                new Outposts.Site("ruin_far", 380, .62, VoidPlaces::ruin),
                new Outposts.Site("ruin_edge", 640, .02, VoidPlaces::ruin),
                new Outposts.Site("geode_west", 260, .55, VoidPlaces::geode),
                new Outposts.Site("geode_east", 480, .93, VoidPlaces::geode),
                new Outposts.Site("star_crater", 350, .33, VoidPlaces::crater));
    }

    // ------------------------------------------------------------------ shared pieces

    private static BlockState state(Block block) {
        return block.defaultBlockState();
    }

    /** A level round piece of ground with a rough underside. */
    private static void ground(Brush brush, int floor, int radius, BlockState top, BlockState under) {
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > radius)
                    continue;
                brush.clear(x, x, floor + 1, floor + 14, z, z);
                brush.set(x, floor, z, top);
                for (int down = 1; down <= 2 + (int) ((1 - r / radius) * 8); down++)
                    brush.set(x, floor - down, z, under);
            }
    }

    private static void person(Brush brush, int x, int y, int z, Supplier<EntityType<RealmVillager>> who, BlockPos home) {
        RealmVillager villager = who.get().create(brush.level());
        if (villager == null)
            return;
        BlockPos at = brush.at(x, y, z);
        villager.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, 0, 0);
        villager.finalizeSpawn(brush.level(), brush.level().getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        villager.live(home);
        villager.setPersistenceRequired();
        brush.level().addFreshEntity(villager);
    }

    private static void chest(Brush brush, int x, int y, int z, ResourceKey<LootTable> loot) {
        brush.set(x, y, z, state(Blocks.CHEST));
        RandomizableContainer.setBlockEntityLootTable(brush.level(), brush.level().random, brush.at(x, y, z), loot);
    }

    private static void lamp(Brush brush, int x, int floor, int z, BlockState post) {
        brush.fill(x, x, floor + 1, floor + 3, z, z, post);
        brush.set(x, floor + 4, z, state(Blocks.SEA_LANTERN));
    }

    private static void well(Brush brush, int x, int floor, int z, BlockState wall, BlockState roof) {
        for (int i = -1; i <= 1; i++)
            for (int k = -1; k <= 1; k++) {
                brush.set(x + i, floor + 1, z + k, i == 0 && k == 0 ? state(Blocks.WATER) : wall);
                brush.set(x + i, floor + 4, z + k, roof);
            }
        for (int i : new int[] {-1, 1})
            for (int k : new int[] {-1, 1})
                brush.fill(x + i, x + i, floor + 2, floor + 3, z + k, z + k, state(Blocks.NETHER_BRICK_FENCE));
    }

    /**
     * A house of half width {@code w} and half depth {@code d}, its door in the middle of the wall that faces
     * {@code front}. Inside: a bed, a light, the work block and sometimes a chest.
     */
    private static void house(Brush brush, int cx, int floor, int cz, int w, int d, int height, Direction front, BlockState wall,
            BlockState corner, BlockState roof, BlockState window, BlockState work) {
        for (int x = -w; x <= w; x++)
            for (int z = -d; z <= d; z++) {
                boolean side = Math.abs(x) == w, end = Math.abs(z) == d;
                brush.set(cx + x, floor, cz + z, state(Blocks.POLISHED_BLACKSTONE));
                for (int up = 1; up <= height; up++)
                    brush.set(cx + x, floor + up, cz + z, side && end ? corner : side || end
                            ? up == 2 && (x == 0 || z == 0) ? window : wall : Blocks.AIR.defaultBlockState());
                brush.set(cx + x, floor + height + 1, cz + z, roof);
                if (!side && !end)
                    brush.set(cx + x, floor + height + 2, cz + z, roof);
            }
        int dx = front.getStepX() * w, dz = front.getStepZ() * d;
        BlockState door = state(Blocks.WARPED_DOOR).setValue(DoorBlock.FACING, front.getOpposite());
        brush.set(cx + dx, floor + 1, cz + dz, door);
        brush.set(cx + dx, floor + 2, cz + dz, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        brush.set(cx, floor + height, cz, state(Blocks.PEARLESCENT_FROGLIGHT));
        BlockState bed = state(Blocks.PURPLE_BED).setValue(BedBlock.FACING, Direction.NORTH);
        brush.set(cx - w + 1, floor + 1, cz - d + 2, bed.setValue(BedBlock.PART, BedPart.FOOT));
        brush.set(cx - w + 1, floor + 1, cz - d + 1, bed.setValue(BedBlock.PART, BedPart.HEAD));
        brush.set(cx + w - 1, floor + 1, cz - d + 1, work);
    }

    // ------------------------------------------------------------------ the villages

    /** Crystal Hollow: round stone huts about an open pit with ore in its walls, and a crane over it. */
    private static void miningCamp(Brush brush, int floor) {
        ground(brush, floor, 30, state(Blocks.BLACKSTONE), state(Blocks.DEEPSLATE));
        BlockState ore = state(ModVoid.VOID_ORE.get());
        for (int step = 0; step <= 4; step++) {
            int r = 10 - step * 2;
            for (int x = -r; x <= r; x++)
                for (int z = -r; z <= r; z++)
                    if (x * x + z * z <= r * r) {
                        brush.set(x, floor - step, z, Blocks.AIR.defaultBlockState());
                        brush.set(x, floor - step - 1, z, (x * 7 + z * 11 + step & 7) == 0 ? ore : state(Blocks.COBBLED_DEEPSLATE));
                    }
        }
        BlockState wood = state(Blocks.DARK_OAK_LOG);
        brush.fill(11, 11, floor + 1, floor + 8, 0, 0, wood);
        brush.fill(2, 11, floor + 8, floor + 8, 0, 0, state(Blocks.DARK_OAK_PLANKS));
        brush.fill(2, 2, floor + 4, floor + 7, 0, 0, state(Blocks.CHAIN));
        brush.set(2, floor + 3, 0, state(Blocks.BARREL));
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i + Math.PI / 4;
            int cx = (int) Math.round(Math.cos(a) * 20), cz = (int) Math.round(Math.sin(a) * 20);
            for (int x = -4; x <= 4; x++)
                for (int z = -4; z <= 4; z++)
                    for (int up = 1; up <= 6; up++) {
                        double r = Math.sqrt(x * x + z * z + Math.max(0, up - 2) * Math.max(0, up - 2));
                        if (r > 3.4 && r <= 4.6)
                            brush.set(cx + x, floor + up, cz + z, state(Blocks.COBBLED_DEEPSLATE));
                    }
            // The way in faces the pit
            int dx = cx > 0 ? -1 : 1;
            for (int k = 3; k <= 4; k++)
                brush.clear(cx + dx * k, cx + dx * k, floor + 1, floor + 2, cz, cz);
            brush.set(cx, floor + 4, cz, state(Blocks.SHROOMLIGHT));
            brush.set(cx - dx * 2, floor + 1, cz, state(i % 2 == 0 ? Blocks.BLAST_FURNACE : Blocks.STONECUTTER));
            if (i % 2 == 0)
                chest(brush, cx - dx * 2, floor + 1, cz + 1, STORE_LOOT);
            person(brush, cx, floor + 1, cz, i < 3 ? ModVoid.QUARRIER : ModVoid.NAVIGATOR, brush.at(0, floor + 1, 0));
        }
        for (int[] at : new int[][] {{0, -15}, {0, 15}, {-15, 0}, {17, 6}})
            lamp(brush, at[0], floor, at[1], state(Blocks.DARK_OAK_FENCE));
        well(brush, -18, floor, 0, state(Blocks.COBBLED_DEEPSLATE_WALL), state(Blocks.DEEPSLATE_TILES));
    }

    /** Moonbloom Terraces: beds of void bloom stepping up to the north, long glass-roofed houses below. */
    private static void gardens(Brush brush, int floor) {
        ground(brush, floor, 34, state(ModVoid.TURF.get()), state(Blocks.END_STONE));
        BlockState wall = state(Blocks.END_STONE_BRICKS), soil = state(ModVoid.TURF.get()), bloom = state(ModVoid.VOID_BLOOM.get());
        for (int terrace = 0; terrace < 3; terrace++) {
            int z = -8 - terrace * 7, y = floor + terrace * 2;
            int half = 22 - terrace * 4;
            brush.fill(-half, half, floor + 1, y, z - 6, z, state(Blocks.END_STONE));
            brush.fill(-half, half, y, y, z - 6, z, soil);
            brush.fill(-half, half, y + 1, y + 1, z, z, state(Blocks.END_STONE_BRICK_WALL));
            for (int x = -half + 1; x < half; x += 2)
                for (int k = z - 5; k < z; k += 2)
                    brush.set(x, y + 1, k, bloom);
            brush.clear(-1, 1, y + 1, y + 1, z, z);
            // Steps up through the middle
            brush.fill(-1, 1, y - 1, y - 1, z + 1, z + 1, state(Blocks.PURPUR_SLAB));
        }
        BlockState glass = state(Blocks.MAGENTA_STAINED_GLASS);
        house(brush, -16, floor, 8, 4, 6, 4, Direction.EAST, wall, state(Blocks.PURPUR_PILLAR), glass,
                state(Blocks.PURPLE_STAINED_GLASS_PANE), state(Blocks.COMPOSTER));
        house(brush, 16, floor, 8, 4, 6, 4, Direction.WEST, wall, state(Blocks.PURPUR_PILLAR), glass,
                state(Blocks.PURPLE_STAINED_GLASS_PANE), state(Blocks.BREWING_STAND));
        house(brush, 0, floor, 22, 6, 4, 4, Direction.NORTH, wall, state(Blocks.PURPUR_PILLAR), state(Blocks.PURPUR_BLOCK),
                state(Blocks.PURPLE_STAINED_GLASS_PANE), state(Blocks.COMPOSTER));
        chest(brush, 4, floor + 1, 23, STORE_LOOT);
        well(brush, 0, floor, 6, state(Blocks.END_STONE_BRICK_WALL), state(Blocks.PURPUR_SLAB));
        for (int[] at : new int[][] {{-8, 0}, {8, 0}, {-8, 14}, {8, 14}})
            lamp(brush, at[0], floor, at[1], state(Blocks.END_STONE_BRICK_WALL));
        BlockPos square = brush.at(0, floor + 1, 8);
        person(brush, -14, floor + 1, 8, ModVoid.GARDENER, square);
        person(brush, 14, floor + 1, 8, ModVoid.ALCHEMIST, square);
        person(brush, 0, floor + 1, 20, ModVoid.GARDENER, square);
    }

    /** Astral Market: a paved ring of bright stalls, a tall watch tower and tall houses round about. */
    private static void market(Brush brush, int floor) {
        ground(brush, floor, 34, state(Blocks.POLISHED_BLACKSTONE_BRICKS), state(Blocks.BLACKSTONE));
        for (int x = -14; x <= 14; x++)
            for (int z = -14; z <= 14; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r <= 14)
                    brush.set(x, floor, z, state(Math.abs(r - 8) < .7 ? Blocks.CRYING_OBSIDIAN : r > 13 ? Blocks.PURPUR_BLOCK : Blocks.END_STONE_BRICKS));
            }
        // The watch tower in the middle, with a ladder of slabs inside and a lit crown
        for (int up = 1; up <= 18; up++)
            for (int x = -3; x <= 3; x++)
                for (int z = -3; z <= 3; z++) {
                    boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
                    if (Math.abs(x) == 3 && Math.abs(z) == 3)
                        brush.set(x, floor + up, z, state(Blocks.PURPUR_PILLAR));
                    else if (edge)
                        brush.set(x, floor + up, z, up % 5 == 3 && (x == 0 || z == 0) ? state(Blocks.PURPLE_STAINED_GLASS_PANE)
                                : state(Blocks.END_STONE_BRICKS));
                }
        brush.clear(0, 0, floor + 1, floor + 2, 3, 3);
        brush.fill(-4, 4, floor + 19, floor + 19, -4, 4, state(Blocks.PURPUR_BLOCK));
        brush.set(0, floor + 20, 0, state(ModVoid.CRYSTAL_BLOCK.get()));
        chest(brush, 0, floor + 1, -2, STORE_LOOT);
        Block[] cloth = {Blocks.MAGENTA_WOOL, Blocks.CYAN_WOOL, Blocks.YELLOW_WOOL, Blocks.LIME_WOOL};
        Block[] goods = {Blocks.BARREL, Blocks.CARTOGRAPHY_TABLE, Blocks.BREWING_STAND, Blocks.COMPOSTER};
        @SuppressWarnings("unchecked")
        Supplier<EntityType<RealmVillager>>[] sellers = new Supplier[] {ModVoid.QUARRIER, ModVoid.NAVIGATOR, ModVoid.ALCHEMIST, ModVoid.GARDENER};
        for (int i = 0; i < 4; i++) {
            Direction side = Direction.from2DDataValue(i);
            int cx = side.getStepX() * 11, cz = side.getStepZ() * 11;
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++) {
                    brush.set(cx + x, floor + 4, cz + z, state(((x + z) & 1) == 0 ? cloth[i] : Blocks.WHITE_WOOL));
                    if (Math.abs(x) == 2 && Math.abs(z) == 2)
                        brush.fill(cx + x, cx + x, floor + 1, floor + 3, cz + z, cz + z, state(Blocks.NETHER_BRICK_FENCE));
                }
            brush.set(cx + side.getStepX(), floor + 1, cz + side.getStepZ(), state(goods[i]));
            person(brush, cx, floor + 1, cz, sellers[i], brush.at(0, floor + 1, 8));
        }
        for (int[] at : new int[][] {{-21, -21}, {21, -21}, {-21, 21}, {21, 21}}) {
            house(brush, at[0], floor, at[1], 4, 4, 6, at[0] < 0 ? Direction.EAST : Direction.WEST, state(Blocks.PURPUR_BLOCK),
                    state(Blocks.PURPUR_PILLAR), state(Blocks.DEEPSLATE_TILES), state(Blocks.PURPLE_STAINED_GLASS_PANE), state(Blocks.LECTERN));
            lamp(brush, at[0] * 2 / 3, floor, at[1] * 2 / 3, state(Blocks.NETHER_BRICK_FENCE));
        }
        well(brush, 0, floor, 24, state(Blocks.PURPUR_BLOCK), state(Blocks.PURPUR_SLAB));
    }

    // ------------------------------------------------------------------ places to find

    /** A fallen hall: broken pillars and a chest among them. */
    private static void ruin(Brush brush, int floor) {
        ground(brush, floor, 10, state(Blocks.END_STONE_BRICKS), state(Blocks.END_STONE));
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 4 * i;
            int x = (int) Math.round(Math.cos(a) * 7), z = (int) Math.round(Math.sin(a) * 7);
            brush.fill(x, x, floor + 1, floor + 1 + (i * 3 + 2) % 6, z, z, state(Blocks.PURPUR_PILLAR));
        }
        for (int[] at : new int[][] {{-3, 1}, {4, -2}, {1, 4}, {-2, -5}})
            brush.set(at[0], floor + 1, at[1], state(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS));
        brush.set(0, floor, 0, state(Blocks.CRYING_OBSIDIAN));
        chest(brush, 0, floor + 1, 0, RUIN_LOOT);
    }

    /** A cracked stone egg of crystal and ore. */
    private static void geode(Brush brush, int floor) {
        ground(brush, floor, 9, state(Blocks.BLACKSTONE), state(Blocks.DEEPSLATE));
        for (int x = -7; x <= 7; x++)
            for (int z = -7; z <= 7; z++)
                for (int y = 0; y <= 8; y++) {
                    double r = Math.sqrt(x * x + z * z + (y - 2) * (y - 2) * 1.4);
                    if (r > 7 || y > 2 && x > 1 && Math.abs(z) < 3)
                        continue;
                    int roll = Math.floorMod(x * 13 + y * 7 + z * 5, 9);
                    BlockState block = r > 5.8 ? state(Blocks.SMOOTH_BASALT)
                            : r > 4.4 ? state(roll < 3 ? ModVoid.VOID_ORE.get() : roll < 5 ? ModVoid.CRYSTAL_BLOCK.get() : Blocks.AMETHYST_BLOCK)
                            : Blocks.AIR.defaultBlockState();
                    brush.set(x, floor + y, z, block);
                }
    }

    /** Where a star came down: a bowl with a little treasure at the bottom. */
    private static void crater(Brush brush, int floor) {
        ground(brush, floor, 16, state(ModVoid.TURF.get()), state(Blocks.END_STONE));
        for (int x = -12; x <= 12; x++)
            for (int z = -12; z <= 12; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 12)
                    continue;
                int depth = (int) Math.round((1 - r * r / 144) * 6);
                brush.clear(x, x, floor - depth + 1, floor, z, z);
                brush.set(x, floor - depth, z, state(r < 3 ? Blocks.OBSIDIAN : Math.floorMod(x * 5 + z * 9, 13) == 0 ? Blocks.MAGMA_BLOCK
                        : Blocks.BLACKSTONE));
            }
        brush.set(0, floor - 5, 0, state(ModVoid.CRYSTAL_BLOCK.get()));
        brush.set(0, floor - 4, 0, state(ModVoid.CRYSTAL_BLOCK.get()));
        for (int[] at : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            brush.set(at[0], floor - 5, at[1], state(ModVoid.VOID_ORE.get()));
        chest(brush, 2, floor - 5, 2, RUIN_LOOT);
    }
}
