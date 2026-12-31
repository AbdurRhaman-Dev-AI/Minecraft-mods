package com.abdur.necromancy.demon;

import com.abdur.necromancy.demonworld.DemonCastle;
import com.abdur.necromancy.realm.Act;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.realm.RealmPortalBlock;
import com.abdur.necromancy.registry.ModDemon;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** What is built in the Demon Realm: the General's war court, the shrine of the trial and a seam of rare metal. */
public final class DemonPlaces {
    private static final int RADIUS = 32;

    public static final Act.Arena ARENA = new Act.Arena() {
        @Override
        public int floor(Brush brush) {
            int top = 68;
            for (int x = -RADIUS; x <= RADIUS; x += 8)
                for (int z = -RADIUS; z <= RADIUS; z += 8)
                    top = Math.max(top, brush.surface(x, z));
            return Math.min(top + 4, 220);
        }

        @Override
        public void build(Brush brush, int floor) {
            court(brush, floor);
            DemonCastle.build(brush, floor);
        }

        @Override
        public BlockPos trial(Brush brush, Act act) {
            return shrine(brush);
        }

        @Override
        public BlockPos seam(Brush brush) {
            return ore(brush);
        }
    };

    private DemonPlaces() {
    }

    private static BlockState block(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState();
    }

    /** A red gate: two posts and two beams, running east to west. */
    static void torii(Brush brush, int x, int ground, int z, int half, int height) {
        BlockState post = block(Blocks.STRIPPED_MANGROVE_LOG), beam = block(Blocks.RED_NETHER_BRICKS), cap = block(Blocks.POLISHED_BLACKSTONE);
        for (int side : new int[] {-half, half})
            brush.fill(x + side, x + side, ground + 1, ground + height, z, z, post);
        brush.fill(x - half - 1, x + half + 1, ground + height - 1, ground + height - 1, z, z, beam);
        brush.fill(x - half - 2, x + half + 2, ground + height + 1, ground + height + 1, z, z, cap);
    }

    private static void court(Brush brush, int floor) {
        BlockState black = block(Blocks.POLISHED_BLACKSTONE_BRICKS), red = block(Blocks.RED_NETHER_BRICKS),
                slate = block(Blocks.DEEPSLATE_TILES), magma = block(Blocks.MAGMA_BLOCK), gold = block(Blocks.GILDED_BLACKSTONE),
                light = block(Blocks.SHROOMLIGHT);
        brush.clear(-RADIUS - 2, RADIUS + 2, floor + 1, floor + 36, -RADIUS - 2, RADIUS + 2);
        for (int x = -RADIUS; x <= RADIUS; x++)
            for (int z = -RADIUS; z <= RADIUS; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > RADIUS)
                    continue;
                boolean ring = Math.abs(r - 11) < .7 || Math.abs(r - 22) < .7;
                brush.set(x, floor, z, ring ? red : (Math.abs(x) < 2 && z > 0 ? gold : slate));
                for (int down = 1; down <= 8; down++)
                    if (r <= RADIUS - down * 2)
                        brush.set(x, floor - down, z, black);
                // A low wall with an opening to the south
                if (r > RADIUS - 1.5 && !(z > 0 && Math.abs(x) < 5)) {
                    brush.set(x, floor + 1, z, black);
                    brush.set(x, floor + 2, z, (x + z & 3) == 0 ? magma : red);
                }
            }
        // Fire bowls round the court
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10 + Math.PI / 10;
            int x = (int) Math.round(Math.cos(a) * 26), z = (int) Math.round(Math.sin(a) * 26);
            brush.fill(x, x, floor + 1, floor + 4, z, z, black);
            brush.set(x, floor + 5, z, light);
        }
        // The dais and the banner behind it
        brush.fill(-7, 7, floor + 1, floor + 1, -28, -20, black);
        brush.fill(-5, 5, floor + 2, floor + 2, -27, -21, red);
        brush.set(0, floor + 3, -23, block(ModDemon.WAR_BANNER.get()));
        for (int x : new int[] {-9, 9}) {
            brush.fill(x, x, floor + 1, floor + 14, -27, -27, block(Blocks.STRIPPED_MANGROVE_LOG));
            brush.fill(x, x, floor + 6, floor + 13, -26, -26, block(Blocks.RED_WOOL));
            brush.set(x, floor + 15, -27, light);
        }
        torii(brush, 0, floor, 24, 6, 12);
        // The way home, by the south opening
        for (int x = 11; x <= 12; x++) {
            brush.set(x, floor, 24, block(Blocks.MAGMA_BLOCK));
            brush.set(x, floor + 4, 24, light);
        }
        for (int up = 1; up <= 3; up++) {
            brush.set(10, floor + up, 24, red);
            brush.set(13, floor + up, 24, red);
        }
        RealmPortalBlock.fill(brush.level(), ModDemon.DEMON_PORTAL.get(), brush.at(11, floor + 1, 24), Direction.Axis.X);
    }

    /** The trial ground: a ring of stone with four soul lanterns, the only light in which the Wanderer can be hurt. */
    private static BlockPos shrine(Brush brush) {
        int floor = Math.max(brush.level().getSeaLevel(), brush.surface(0, 0) - 1);
        BlockState stone = block(Blocks.POLISHED_ANDESITE), edge = block(Blocks.CHISELED_STONE_BRICKS), base = block(Blocks.STONE);
        for (int x = -14; x <= 14; x++)
            for (int z = -14; z <= 14; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r > 14)
                    continue;
                brush.clear(x, x, floor + 1, floor + 14, z, z);
                brush.set(x, floor, z, r > 12.5 ? edge : stone);
                for (int down = 1; down <= 5; down++)
                    brush.set(x, floor - down, z, base);
            }
        for (int x : new int[] {-7, 7})
            for (int z : new int[] {-3, 9}) {
                brush.fill(x, x, floor + 1, floor + 1, z, z, block(Blocks.DARK_OAK_FENCE));
                brush.set(x, floor + 2, z, block(Blocks.SOUL_LANTERN));
            }
        torii(brush, 0, floor, 13, 4, 8);
        torii(brush, 0, floor, -11, 3, 6);
        brush.fill(-1, 1, floor + 1, floor + 1, -8, -6, edge);
        brush.set(0, floor + 2, -7, block(ModDemon.ONI_SHRINE.get()));
        return brush.at(0, floor + 2, -7);
    }

    private static BlockPos ore(Brush brush) {
        int ground = brush.surface(0, 0) - 1;
        int middle = Math.max(ground - 9, brush.level().getMinBuildHeight() + 3);
        for (int x = -2; x <= 2; x++)
            for (int z = -2; z <= 2; z++)
                for (int y = -1; y <= 1; y++) {
                    if (x * x + z * z + y * y * 3 > 6)
                        continue;
                    int pick = Math.floorMod(x * 5 + y * 3 + z, 4);
                    brush.set(x, middle + y, z, block(x == 0 && z == 0 ? Blocks.ANCIENT_DEBRIS : pick < 2 ? Blocks.GOLD_ORE : Blocks.MAGMA_BLOCK));
                }
        for (int y = 1; y <= 5; y++)
            brush.set(0, ground + y, 0, block(y == 5 ? Blocks.SHROOMLIGHT : Blocks.BASALT));
        return brush.at(0, middle, 0);
    }
}
