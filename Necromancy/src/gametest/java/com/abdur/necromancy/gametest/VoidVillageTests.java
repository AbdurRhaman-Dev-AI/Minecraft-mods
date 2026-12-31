package com.abdur.necromancy.gametest;

import com.abdur.necromancy.voidvillage.Canvas;
import com.abdur.necromancy.voidvillage.Construction;
import com.abdur.necromancy.voidvillage.Folk;
import com.abdur.necromancy.voidvillage.Theme;
import com.abdur.necromancy.voidvillage.VillageLayout;
import com.abdur.necromancy.voidvillage.VoidVillage;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The void village: its layout for many seeds, and one built in the world. */
@GameTestHolder("necromancy")
@PrefixGameTestTemplate(false)
public class VoidVillageTests {
    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    @GameTest(template = "empty", batch = "void_village_layout", timeoutTicks = 2000)
    public static void everyVoidVillageIsWholeAndConnected(GameTestHelper helper) {
        for (VillageLayout.Size size : VillageLayout.Size.values())
            for (int seed = 0; seed < 15; seed++) {
                Theme theme = Theme.values()[seed % Theme.values().length];
                BlockPos plaza = new BlockPos(0, 100, 0);
                VillageLayout.Village village = VillageLayout.design(plaza, seed * 7919L, theme, size);
                String name = size + " " + theme + " seed " + seed;
                List<VillageLayout.Building> buildings = village.buildings();
                long counted = buildings.stream().filter(b -> !b.kind().equals("gate") && !b.kind().equals("garden")).count();
                helper.assertTrue(counted >= size.minBuildings && counted <= size.maxBuildings, name + ": " + counted + " buildings");
                for (int i = 0; i < buildings.size(); i++)
                    for (int j = i + 1; j < buildings.size(); j++)
                        helper.assertTrue(!buildings.get(i).overlaps(buildings.get(j)),
                                name + ": " + buildings.get(i).kind() + " overlaps " + buildings.get(j).kind());
                long people = village.canvas().residents.stream()
                        .filter(r -> !r.kind().equals("vv_guard") && !r.kind().equals("vv_golem")).count();
                helper.assertTrue(people >= size.minPeople && people <= size.maxPeople, name + ": " + people + " villagers");
                // Every door is reached from the square along the paths
                Set<Long> reached = new HashSet<>();
                ArrayDeque<int[]> open = new ArrayDeque<>();
                open.add(new int[] {0, 4});
                reached.add(key(0, 4));
                while (!open.isEmpty()) {
                    int[] at = open.poll();
                    for (Direction dir : Direction.Plane.HORIZONTAL) {
                        int x = at[0] + dir.getStepX(), z = at[1] + dir.getStepZ();
                        if (village.paths().contains(key(x, z)) && reached.add(key(x, z)))
                            open.add(new int[] {x, z});
                    }
                }
                for (VillageLayout.Building b : buildings)
                    helper.assertTrue(reached.contains(key(b.approach().getX(), b.approach().getZ())),
                            name + ": no way to the " + b.kind() + " at " + b.approach());
            }
        helper.assertTrue(VoidVillage.first(42).equals(VoidVillage.first(42)), "The first village moves about");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "void_village_build", timeoutTicks = 3000)
    public static void aVoidVillageIsBuiltAndLivedIn(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos plaza = new BlockPos(12000, helper.absolutePos(BlockPos.ZERO).getY() + 30, 12000);
        VillageLayout.Village village = VillageLayout.design(plaza, 5, Theme.AURORA, VillageLayout.Size.MEDIUM);
        List<Entity> arrived = Construction.build(level, village);
        Canvas canvas = village.canvas();
        helper.assertTrue(arrived.size() == canvas.residents.size(), "Not everyone moved in");
        helper.assertTrue(arrived.stream().filter(e -> e instanceof Folk).count() >= 8, "Too few villagers");
        for (BlockPos bed : canvas.beds)
            helper.assertTrue(level.getBlockState(bed).is(BlockTags.BEDS), "No bed at " + bed);
        for (var block : canvas.blocks.entrySet())
            if (block.getValue().getBlock() instanceof DoorBlock)
                helper.assertTrue(level.getBlockState(block.getKey()).getBlock() instanceof DoorBlock, "A door fell at " + block.getKey());
        for (BlockPos chest : canvas.loot.keySet())
            helper.assertTrue(level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null,
                    "No loot at " + chest);
        arrived.forEach(Entity::discard);
        helper.succeed();
    }
}
