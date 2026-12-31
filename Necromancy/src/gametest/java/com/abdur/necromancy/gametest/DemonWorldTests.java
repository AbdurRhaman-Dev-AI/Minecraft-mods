package com.abdur.necromancy.gametest;

import com.abdur.necromancy.NecromancyMod;
import com.abdur.necromancy.demon.DemonPlaces;
import com.abdur.necromancy.demonworld.DemonCastle;
import com.abdur.necromancy.demonworld.DemonTown;
import com.abdur.necromancy.demonworld.DemonWorld;
import com.abdur.necromancy.demonworld.DemonworldTreeFeature;
import com.abdur.necromancy.realm.Brush;
import com.abdur.necromancy.registry.ModDemon;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The land of the Demon Realm: biomes, loot, red trees, water weed, the castle and the bigger villages. */
@GameTestHolder(NecromancyMod.MODID)
@PrefixGameTestTemplate(false)
public class DemonWorldTests {
    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(NecromancyMod.MODID, path);
    }

    @GameTest(template = "empty", batch = "demonworld")
    public static void theBiomesAndLootAreThere(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (String name : new String[] {"crimson_province", "scarlet_forest", "ember_marsh", "ashen_highlands"})
            helper.assertTrue(biomes.containsKey(id(name)), "No biome " + name);
        for (String name : new String[] {"house", "supplies", "armory", "treasury"}) {
            var table = helper.getLevel().getServer().reloadableRegistries().getLootTable(
                    ResourceKey.create(Registries.LOOT_TABLE, id("chests/demonworld_" + name)));
            helper.assertTrue(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "No loot " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "demonworld_tree")
    public static void redTreesGrowAndTheWeedStandsInWater(GameTestHelper helper) {
        var level = helper.getLevel();
        Brush brush = new Brush(level, 12000, 12000);
        int y = 100;
        brush.fill(-12, 12, y, y + 32, -12, 12, Blocks.AIR.defaultBlockState());
        brush.set(0, y, 0, DemonWorld.MOSS.get().defaultBlockState());
        brush.set(1, y, 0, DemonWorld.MOSS.get().defaultBlockState());
        brush.set(0, y, 1, DemonWorld.MOSS.get().defaultBlockState());
        brush.set(1, y, 1, DemonWorld.MOSS.get().defaultBlockState());
        helper.assertTrue(DemonworldTreeFeature.grow(level, brush.at(0, y + 1, 0), level.getRandom()), "No tree");
        helper.assertTrue(level.getBlockState(brush.at(0, y + 5, 0)).is(DemonWorld.LOG.get()), "No trunk");
        helper.assertTrue(DemonWorld.WEED.get().defaultBlockState().getFluidState().is(Fluids.WATER), "Weed is dry");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "demonworld_castle", timeoutTicks = 6000)
    public static void theCastleStandsAroundTheCourt(GameTestHelper helper) {
        Brush brush = new Brush(helper.getLevel(), 13000, 13000);
        int floor = DemonPlaces.ARENA.floor(brush);
        DemonPlaces.ARENA.build(brush, floor);
        helper.assertTrue(helper.getLevel().getBlockState(brush.at(0, floor + 3, -23)).is(ModDemon.WAR_BANNER.get()), "No banner");
        int chests = 0;
        int far = DemonCastle.HALF;
        for (int x = -far; x <= far; x++)
            for (int z = -far; z <= far; z++)
                for (int y = 1; y <= 30; y++)
                    if (helper.getLevel().getBlockEntity(brush.at(x, floor + y, z)) instanceof ChestBlockEntity chest
                            && chest.getLootTable() != null)
                        chests++;
        helper.assertTrue(chests >= 25, "Only " + chests + " chests");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "demonworld_town", timeoutTicks = 6000)
    public static void theTownHasManyHousesOfSeveralKinds(GameTestHelper helper) {
        for (int i = 0; i < 2; i++) {
            Brush brush = new Brush(helper.getLevel(), 14000 + i * 160, 14000);
            var houses = DemonTown.build(brush, brush.surface(0, 0));
            helper.assertTrue(houses.size() >= 8, "Only " + houses.size() + " houses");
            helper.assertTrue(new HashSet<>(houses).size() == 5, "Designs: " + new HashSet<>(houses));
        }
        helper.succeed();
    }
}
