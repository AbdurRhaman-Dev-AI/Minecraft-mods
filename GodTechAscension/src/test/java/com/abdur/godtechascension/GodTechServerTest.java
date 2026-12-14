package com.abdur.godtechascension;

import com.abdur.godtechascension.block.AlloySynthesizerBlockEntity;
import com.abdur.godtechascension.block.MkvReactorFallbackBlockEntity;
import com.abdur.godtechascension.block.ModEnergyStorage;
import com.abdur.godtechascension.menu.AlloySynthesizerMenu;
import com.abdur.godtechascension.recipe.AlloyRecipe;
import com.abdur.godtechascension.recipe.AlloyRecipeInput;
import com.abdur.godtechascension.registry.ModBlocks;
import com.abdur.godtechascension.registry.ModItems;
import com.abdur.godtechascension.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(EphemeralTestServerProvider.class)
public class GodTechServerTest {

    @Test
    void testGodGearStatsAndComponents(MinecraftServer server) {
        ItemStack sword = new ItemStack(ModItems.GOD_SWORD.get());
        assertTrue(sword.has(DataComponents.UNBREAKABLE), "God Sword must be unbreakable");
        assertTrue(sword.has(DataComponents.FIRE_RESISTANT), "God Sword must be fire/lava resistant");

        AtomicReference<Double> swordDamage = new AtomicReference<>(0.0);
        sword.getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attr, mod) -> {
            if (attr.equals(Attributes.ATTACK_DAMAGE)) {
                swordDamage.updateAndGet(v -> v + mod.amount());
            }
        });
        assertEquals(25.0, 1.0 + swordDamage.get(), 0.01, "God Sword total attack damage must equal 25");

        ItemStack jetpack = new ItemStack(ModItems.ASCENSION_JETPACK.get());
        AtomicBoolean emptyGrantsFlight = new AtomicBoolean(false);
        jetpack.getAttributeModifiers().forEach(EquipmentSlotGroup.CHEST, (attr, mod) -> {
            if (attr.equals(NeoForgeMod.CREATIVE_FLIGHT) && mod.amount() >= 1.0) {
                emptyGrantsFlight.set(true);
            }
        });
        assertFalse(emptyGrantsFlight.get(), "Empty Jetpack (0 fuel) must NOT grant CREATIVE_FLIGHT");

        // Blaze Powder must NOT fuel the Jetpack; Blaze Cake (1200 ticks = 1 min, max 64) is required
        ItemStack powder = new ItemStack(Items.BLAZE_POWDER, 3);
        assertFalse(com.abdur.godtechascension.item.AscensionJetpackItem.tryAddFuelFromStack(jetpack, powder, true));
        assertEquals(1200, com.abdur.godtechascension.item.AscensionJetpackItem.FUEL_PER_BLAZE_CAKE);
        assertEquals(64 * 1200, com.abdur.godtechascension.item.AscensionJetpackItem.MAX_FUEL);

        net.minecraft.world.item.Item blazeCake = com.abdur.godtechascension.item.AscensionJetpackItem.getBlazeCakeItem();
        if (blazeCake != Items.AIR) {
            ItemStack cakes = new ItemStack(blazeCake, 64);
            assertTrue(com.abdur.godtechascension.item.AscensionJetpackItem.tryAddFuelFromStack(jetpack, cakes, true));
            assertEquals(0, cakes.getCount());
            assertEquals(com.abdur.godtechascension.item.AscensionJetpackItem.MAX_FUEL,
                    com.abdur.godtechascension.item.AscensionJetpackItem.getData(jetpack).fuel());
        } else {
            com.abdur.godtechascension.item.AscensionJetpackItem.setData(
                    jetpack,
                    new com.abdur.godtechascension.registry.ModDataComponents.JetpackData(
                            com.abdur.godtechascension.item.AscensionJetpackItem.FUEL_PER_BLAZE_CAKE, 0.0D
                    )
            );
        }

        AtomicBoolean fueledGrantsFlight = new AtomicBoolean(false);
        jetpack.getAttributeModifiers().forEach(EquipmentSlotGroup.CHEST, (attr, mod) -> {
            if (attr.equals(NeoForgeMod.CREATIVE_FLIGHT) && mod.amount() >= 1.0) {
                fueledGrantsFlight.set(true);
            }
        });
        assertTrue(fueledGrantsFlight.get(), "Fueled Jetpack must grant CREATIVE_FLIGHT attribute");

        ItemStack pick = new ItemStack(ModItems.GOD_PICKAXE.get());
        assertTrue(pick.has(DataComponents.UNBREAKABLE), "God Pickaxe must be unbreakable");
        assertTrue(pick.has(DataComponents.FIRE_RESISTANT), "God Pickaxe must be fire/lava resistant");
        assertTrue(pick.getDestroySpeed(Blocks.OBSIDIAN.defaultBlockState()) >= 180.0F,
                "God Pickaxe mining speed must be at least 180.0F");
        assertTrue(pick.isCorrectToolForDrops(Blocks.BEDROCK.defaultBlockState()),
                "God Pickaxe must be able to mine Bedrock");
        assertTrue(pick.getDestroySpeed(Blocks.BEDROCK.defaultBlockState()) >= 180.0F,
                "God Pickaxe Bedrock mining speed must be >= 180.0F");

        assertEquals(30.0F, com.abdur.godtechascension.item.PlasmaRailgunItem.PLASMA_DAMAGE);
        assertEquals(200, com.abdur.godtechascension.item.PlasmaRailgunItem.BLINDNESS_TICKS);
        assertEquals(160, com.abdur.godtechascension.item.GodSwordItem.FREEZE_TICKS);

        for (ItemStack gear : List.of(
                new ItemStack(ModItems.ASCENSION_HELMET.get()),
                new ItemStack(ModItems.ASCENSION_CHESTPLATE.get()),
                new ItemStack(ModItems.ASCENSION_LEGGINGS.get()),
                new ItemStack(ModItems.ASCENSION_BOOTS.get()),
                new ItemStack(ModItems.ASCENSION_JETPACK.get()),
                new ItemStack(ModItems.PLASMA_RAILGUN.get()),
                new ItemStack(ModItems.GOD_CORE.get()),
                new ItemStack(ModItems.ARC_REACTOR.get())
        )) {
            assertTrue(gear.has(DataComponents.FIRE_RESISTANT), gear.getHoverName().getString() + " must be fire resistant");
        }

        // Armor pieces and endgame tools must never stack past 1 (1 armor = 1 slot)
        for (ItemStack singleSlot : List.of(
                new ItemStack(ModItems.ASCENSION_HELMET.get()),
                new ItemStack(ModItems.ASCENSION_CHESTPLATE.get()),
                new ItemStack(ModItems.ASCENSION_LEGGINGS.get()),
                new ItemStack(ModItems.ASCENSION_BOOTS.get()),
                new ItemStack(ModItems.ASCENSION_JETPACK.get()),
                new ItemStack(ModItems.GOD_PICKAXE.get()),
                new ItemStack(ModItems.GOD_SWORD.get()),
                new ItemStack(ModItems.PLASMA_RAILGUN.get())
        )) {
            assertEquals(1, singleSlot.getMaxStackSize(),
                    singleSlot.getHoverName().getString() + " must be unstackable (maxStackSize == 1)");
        }
        assertFalse(com.abdur.godtechascension.item.AscensionArmorItem.isWearingFullSet(null));

        // Verify carved 3D armor textures, emissive overlays, and upgraded icons exist in packaged assets
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        for (String texPath : List.of(
                "assets/godtechascension/textures/models/armor/ascension_layer_1.png",
                "assets/godtechascension/textures/models/armor/ascension_layer_1_emissive.png",
                "assets/godtechascension/textures/models/armor/ascension_layer_2.png",
                "assets/godtechascension/textures/models/armor/ascension_layer_2_emissive.png",
                "assets/godtechascension/textures/models/armor/ascension_jetpack_layer_1.png",
                "assets/godtechascension/textures/item/ascension_helmet.png",
                "assets/godtechascension/textures/item/ascension_chestplate.png",
                "assets/godtechascension/textures/item/ascension_leggings.png",
                "assets/godtechascension/textures/item/ascension_boots.png",
                "assets/godtechascension/models/item/god_sword_mesh.bin",
                "assets/godtechascension/models/item/god_pickaxe_mesh.bin",
                "assets/godtechascension/models/item/plasma_railgun_mesh.bin",
                "assets/godtechascension/textures/item/god_sword_3d.png",
                "assets/godtechascension/textures/item/god_pickaxe_3d.png",
                "assets/godtechascension/textures/item/plasma_railgun_3d.png",
                "assets/godtechascension/textures/item/plasma_railgun_3d_emissive.png"
        )) {
            assertNotNull(cl.getResource(texPath), "Missing armor asset: " + texPath);
        }
        assertNotNull(com.abdur.godtechascension.client.AscensionArmorModel.createOuterLayer().bakeRoot());
        assertNotNull(com.abdur.godtechascension.client.AscensionArmorModel.createInnerLayer().bakeRoot());
        assertTrue(com.abdur.godtechascension.client.WeaponModelData.get("models/item/god_sword_mesh.bin").triangleCount() > 1000);
        assertTrue(com.abdur.godtechascension.client.WeaponModelData.get("models/item/god_pickaxe_mesh.bin").triangleCount() > 100);
        assertTrue(com.abdur.godtechascension.client.WeaponModelData.get("models/item/plasma_railgun_mesh.bin").triangleCount() > 1000);
    }

    @Test
    void testRecipesRegisteredAndMatch(MinecraftServer server) {
        List<RecipeHolder<AlloyRecipe>> alloyRecipes =
                server.getRecipeManager().getAllRecipesFor(ModRecipes.ALLOY_TYPE.get());
        assertEquals(3, alloyRecipes.size(), "Expected 3 Alloy Synthesizer recipes");

        AlloyRecipeInput singularityInput = new AlloyRecipeInput(
                new ItemStack(ModItems.GOD_CRYSTAL.get()),
                new ItemStack(ModItems.VOID_SHARD.get())
        );
        var match = server.getRecipeManager().getRecipeFor(ModRecipes.ALLOY_TYPE.get(), singularityInput, null);
        assertTrue(match.isPresent(), "God Crystal + Void Shard must match Singularity Shard synthesizer recipe");
        assertTrue(match.get().value().output().is(ModItems.SINGULARITY_SHARD.get()));
        assertEquals(2, match.get().value().output().getCount());

        var singCraftInput = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(
                ItemStack.EMPTY, new ItemStack(ModItems.VOID_SHARD.get()), ItemStack.EMPTY,
                new ItemStack(ModItems.GOD_CRYSTAL.get()), new ItemStack(Items.ENDER_EYE), new ItemStack(ModItems.GOD_CRYSTAL.get()),
                ItemStack.EMPTY, new ItemStack(ModItems.VOID_SHARD.get()), ItemStack.EMPTY
        ));
        var singCraft = server.getRecipeManager().getRecipeFor(
                net.minecraft.world.item.crafting.RecipeType.CRAFTING, singCraftInput, server.overworld());
        assertTrue(singCraft.isPresent(), "Singularity Shard Crafting Table recipe must match");
        ItemStack singCraftOut = singCraft.get().value().assemble(singCraftInput, server.registryAccess());
        assertTrue(singCraftOut.is(ModItems.SINGULARITY_SHARD.get()) && singCraftOut.getCount() == 2);

        long godTechCount = server.getRecipeManager().getRecipes().stream()
                .filter(h -> h.id().getNamespace().equals(GodTechAscension.MODID))
                .count();
        assertTrue(godTechCount >= 28, "Expected at least 28 registered GodTech recipes, got " + godTechCount);
    }

    @Test
    void testArcReactorEnergyAndSynthesizer32BitSync(MinecraftServer server) {
        MkvReactorFallbackBlockEntity mkv = new MkvReactorFallbackBlockEntity(
                BlockPos.ZERO, ModBlocks.MKV_REACTOR_CONTROLLER.get().defaultBlockState());
        AlloySynthesizerBlockEntity synth = new AlloySynthesizerBlockEntity(
                BlockPos.ZERO, ModBlocks.ALLOY_SYNTHESIZER.get().defaultBlockState());

        // Test ModEnergyStorage generation & clamping (100k FE/t, 10M FE cap)
        ModEnergyStorage reactorEnergy = (ModEnergyStorage) mkv.getEnergyStorage();
        reactorEnergy.addEnergy(MkvReactorFallbackBlockEntity.GENERATION_PER_TICK);
        assertEquals(100_000, reactorEnergy.getEnergyStored());
        reactorEnergy.addEnergy(20_000_000);
        assertEquals(MkvReactorFallbackBlockEntity.CAPACITY, reactorEnergy.getEnergyStored(), "Capacity must clamp at 10,000,000 FE");

        // Verify 1-block Arc Reactor & MK-V Create stress capacity math = 5x Max Level-18 Steam Engines (1,474,560 su)
        assertEquals(1_474_560.0F,
                com.abdur.godtechascension.compat.create.CreateArcReactorBlockEntity.STRESS_CAPACITY_PER_RPM * 256.0F,
                0.1F);
        assertEquals(1_474_560.0F,
                com.abdur.godtechascension.compat.create.CreateMkvReactorBlockEntity.STRESS_CAPACITY_PER_RPM * 256.0F,
                0.1F);

        // Test automation item handler slot guards (slots 0,1 insert only; slot 2 extract only)
        IItemHandler auto = synth.getAutomationItemHandler();
        assertEquals(1, auto.insertItem(2, new ItemStack(Items.IRON_INGOT), false).getCount(),
                "Output slot 2 must reject external insertion");
        assertTrue(auto.insertItem(0, new ItemStack(ModItems.GOD_CRYSTAL.get()), false).isEmpty());
        assertTrue(auto.insertItem(1, new ItemStack(ModItems.VOID_SHARD.get()), false).isEmpty());
        assertTrue(auto.extractItem(0, 1, false).isEmpty(),
                "Input slot 0 must reject external extraction");

        // Test 32-bit FE sync through AlloySynthesizerMenu past 16-bit signed short max (32,767)
        ModEnergyStorage synthEnergy = (ModEnergyStorage) synth.getEnergyStorage();
        synthEnergy.setEnergy(85_432);
        Inventory dummyInv = new Inventory(null);
        AlloySynthesizerMenu menu = new AlloySynthesizerMenu(0, dummyInv, synth, synth.getData());
        assertEquals(85_432, menu.getEnergyStored(), "32-bit energy sync must not overflow 16-bit short");
        assertEquals(AlloySynthesizerBlockEntity.ENERGY_CAPACITY, menu.getMaxEnergy(), "Max FE sync must equal 100,000");
    }

    @Test
    void testArcReactorSealedWaterproofAndAssets(MinecraftServer server) throws Exception {
        var reactorBlock = ModBlocks.ARC_REACTOR.get();
        var offState = reactorBlock.defaultBlockState();
        var litState = offState.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true);

        assertFalse(reactorBlock instanceof net.minecraft.world.level.block.SimpleWaterloggedBlock,
                "Arc Reactor must NOT be waterloggable");
        assertFalse(reactorBlock instanceof net.minecraft.world.level.block.LiquidBlockContainer,
                "Arc Reactor must NOT accept external fluid inside its chamber");
        assertFalse(offState.canBeReplaced(net.minecraft.world.level.material.Fluids.WATER),
                "Arc Reactor must reject water displacement when OFF");
        assertFalse(litState.canBeReplaced(net.minecraft.world.level.material.Fluids.WATER),
                "Arc Reactor must reject water displacement when LIT");
        assertFalse(litState.canBeReplaced(net.minecraft.world.level.material.Fluids.LAVA),
                "Arc Reactor must not interact as replaceable fluid");
        assertTrue(offState.getFluidState().isEmpty() && litState.getFluidState().isEmpty(),
                "Arc Reactor must keep FluidState.EMPTY so enclosed lava never converts to obsidian underwater");
        assertEquals(0, offState.getLightEmission());
        assertEquals(15, litState.getLightEmission());
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            assertTrue(offState.canRedstoneConnectTo(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO, dir),
                    "Arc Reactor must connect to redstone dust from " + dir);
        }

        // Verify upgraded models and textures are packaged in resources
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        for (String path : List.of(
                "assets/godtechascension/models/block/arc_reactor.json",
                "assets/godtechascension/models/block/arc_reactor_on.json",
                "assets/godtechascension/textures/block/arc_reactor_glass.png",
                "assets/godtechascension/textures/block/arc_reactor_glass_on.png",
                "assets/godtechascension/textures/block/arc_reactor_vent.png",
                "assets/godtechascension/textures/block/arc_reactor_vent_off.png",
                "assets/godtechascension/textures/block/arc_reactor_gauge.png",
                "assets/godtechascension/textures/block/arc_reactor_gauge_off.png",
                "assets/godtechascension/textures/block/arc_reactor_copper.png",
                "assets/godtechascension/textures/block/arc_reactor_brass.png",
                "assets/godtechascension/textures/block/arc_reactor_slate.png"
        )) {
            assertNotNull(cl.getResource(path), "Missing packaged asset: " + path);
        }

        try (var onStream = cl.getResourceAsStream("assets/godtechascension/models/block/arc_reactor_on.json")) {
            assertNotNull(onStream);
            String json = new String(onStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(json.contains("\"minecraft:cutout\""),
                    "arc_reactor_on.json must use cutout render_type so flowing lava shows through glass");
            assertTrue(json.contains("arc_reactor_glass_on"),
                    "arc_reactor_on.json must reference arc_reactor_glass_on");
        }

        try (var recipeStream = cl.getResourceAsStream("data/godtechascension/recipe/arc_reactor.json")) {
            assertNotNull(recipeStream);
            String recipeJson = new String(recipeStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(recipeJson.contains("\"simulated:black_portable_engine\""),
                    "Arc Reactor recipe must use simulated:black_portable_engine in top center");
            assertFalse(recipeJson.contains("\"create:cogwheel\""),
                    "Arc Reactor recipe must no longer use create:cogwheel");
        }
    }

    @Test
    void testAllOresBoosted10xInLoadedBiomes(MinecraftServer server) {
        var biomeRegistry = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var plains = biomeRegistry.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
        var netherWastes = biomeRegistry.getOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES);
        var windsweptHills = biomeRegistry.getOrThrow(net.minecraft.world.level.biome.Biomes.WINDSWEPT_HILLS);

        // Overworld Plains should have 10x boosted ores (first placement modifier = CountPlacement) while excluding dirt/gravel/granite
        var plainsOres = plains.getGenerationSettings().features()
                .get(net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal());
        assertTrue(plainsOres.size() >= 10, "Expected Plains underground ores");

        int boostedCount = 0;
        boolean sawDirtUnboosted = false;
        for (var holder : plainsOres) {
            if (holder.unwrapKey().isPresent() && holder.unwrapKey().get().location().getPath().equals("ore_dirt")) {
                assertFalse(holder.value().placement().isEmpty());
                sawDirtUnboosted = true;
            } else if (holder.unwrapKey().isEmpty()
                    && !holder.value().placement().isEmpty()
                    && holder.value().placement().get(0) instanceof net.minecraft.world.level.levelgen.placement.CountPlacement) {
                boostedCount++;
            }
        }
        assertTrue(sawDirtUnboosted, "ore_dirt must remain unboosted as a reference holder");
        assertTrue(boostedCount >= 8, "Expected vanilla + titanium ores in Plains to be 10x boosted, got " + boostedCount);

        // Windswept Hills should also boost Emerald ore
        var hillsOres = windsweptHills.getGenerationSettings().features()
                .get(net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_ORES.ordinal());
        long hillsBoosted = hillsOres.stream()
                .filter(h -> h.unwrapKey().isEmpty()
                        && !h.value().placement().isEmpty()
                        && h.value().placement().get(0) instanceof net.minecraft.world.level.levelgen.placement.CountPlacement)
                .count();
        assertTrue(hillsBoosted >= 9, "Expected Windswept Hills ores + emerald boosted");

        // Nether Wastes UNDERGROUND_DECORATION should boost Ancient Debris (small & large) + Nether Gold + Quartz
        var netherDeco = netherWastes.getGenerationSettings().features()
                .get(net.minecraft.world.level.levelgen.GenerationStep.Decoration.UNDERGROUND_DECORATION.ordinal());
        long netherBoosted = netherDeco.stream()
                .filter(h -> h.unwrapKey().isEmpty()
                        && !h.value().placement().isEmpty()
                        && h.value().placement().get(0) instanceof net.minecraft.world.level.levelgen.placement.CountPlacement)
                .count();
        assertTrue(netherBoosted >= 4,
                "Expected Nether Wastes Ancient Debris (small & large), Nether Gold, and Quartz to be 10x boosted, got " + netherBoosted);
    }

    @Test
    void testRealWorldChunkGenerationProducesBoostedOres(MinecraftServer server) {
        var biomeReg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var pfReg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE);
        var presetReg = server.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET);
        var normalDimensions = presetReg.getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL).createWorldDimensions();

        var overworldGen = normalDimensions.get(net.minecraft.world.level.dimension.LevelStem.OVERWORLD).orElseThrow().generator();
        var netherGen = normalDimensions.get(net.minecraft.world.level.dimension.LevelStem.NETHER).orElseThrow().generator();
        assertInstanceOf(net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class, overworldGen);
        assertInstanceOf(net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator.class, netherGen);

        record OreCheck(net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome,
                        String placedFeatureId,
                        net.minecraft.world.level.chunk.ChunkGenerator generator,
                        int minY, int height) {}

        var checks = List.of(
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_iron_middle", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_copper", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_gold", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_diamond", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_diamond_large", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_coal_upper", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_redstone", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "minecraft:ore_lapis", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.PLAINS, "godtechascension:titanium_ore", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.WINDSWEPT_HILLS, "minecraft:ore_emerald", overworldGen, -64, 384),
                new OreCheck(net.minecraft.world.level.biome.Biomes.NETHER_WASTES, "minecraft:ore_ancient_debris_large", netherGen, 0, 256),
                new OreCheck(net.minecraft.world.level.biome.Biomes.NETHER_WASTES, "minecraft:ore_debris_small", netherGen, 0, 256),
                new OreCheck(net.minecraft.world.level.biome.Biomes.NETHER_WASTES, "minecraft:ore_gold_nether", netherGen, 0, 256),
                new OreCheck(net.minecraft.world.level.biome.Biomes.NETHER_WASTES, "minecraft:ore_quartz_nether", netherGen, 0, 256)
        );

        Map<String, String> ratios = new java.util.LinkedHashMap<>();
        int chunks = 2000;

        for (var check : checks) {
            var biomeHolder = biomeReg.getHolderOrThrow(check.biome());
            var pfId = net.minecraft.resources.ResourceLocation.parse(check.placedFeatureId());
            var originalPf = pfReg.getOrThrow(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.PLACED_FEATURE, pfId));

            net.minecraft.world.level.levelgen.placement.PlacedFeature boostedPf = null;
            for (var stepList : biomeHolder.value().getGenerationSettings().features()) {
                for (var h : stepList) {
                    if (h.value().feature().equals(originalPf.feature())
                            && !h.value().placement().isEmpty()
                            && h.value().placement().get(0) instanceof net.minecraft.world.level.levelgen.placement.CountPlacement
                            && h.value().placement().subList(1, h.value().placement().size()).equals(originalPf.placement())) {
                        boostedPf = h.value();
                        break;
                    }
                }
                if (boostedPf != null) break;
            }
            assertNotNull(boostedPf, "Expected boosted PlacedFeature for " + check.placedFeatureId());

            var proxyLevel = (net.minecraft.world.level.WorldGenLevel) java.lang.reflect.Proxy.newProxyInstance(
                    GodTechServerTest.class.getClassLoader(),
                    new Class<?>[]{net.minecraft.world.level.WorldGenLevel.class},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "getMinBuildHeight" -> check.minY();
                        case "getHeight" -> check.height();
                        case "getMaxBuildHeight" -> check.minY() + check.height();
                        case "getBiome" -> biomeHolder;
                        case "registryAccess" -> server.registryAccess();
                        default -> throw new UnsupportedOperationException(method.getName());
                    }
            );

            var origCtx = new net.minecraft.world.level.levelgen.placement.PlacementContext(
                    proxyLevel, check.generator(), java.util.Optional.of(originalPf));
            var boostCtx = new net.minecraft.world.level.levelgen.placement.PlacementContext(
                    proxyLevel, check.generator(), java.util.Optional.of(boostedPf));

            var r1 = net.minecraft.util.RandomSource.create(12345L);
            var r2 = net.minecraft.util.RandomSource.create(12345L);
            boolean hasBoost = check.generator().getBiomeGenerationSettings(biomeHolder).hasFeature(boostedPf);
            assertTrue(hasBoost, "Real NoiseBasedChunkGenerator biome settings must contain boosted PlacedFeature for " + check.placedFeatureId());

            long origCount = countPositions(originalPf.placement().stream().filter(m -> !(m instanceof net.minecraft.world.level.levelgen.placement.BiomeFilter)).toList(), origCtx, r1, chunks);
            long boostCount = countPositions(boostedPf.placement(), boostCtx, r2, chunks);
            double ratio = (double) boostCount / (double) Math.max(1, origCount);
            ratios.put(check.placedFeatureId(), origCount + " -> " + boostCount + " (" + String.format("%.2fx", ratio) + ")");

            assertTrue(ratio >= 4.2 && ratio <= 6.2,
                    "Expected ~5x vein placement multiplier for " + check.placedFeatureId() + ", got " + ratios.get(check.placedFeatureId()));
        }

        System.out.println("ORE_MULTIPLIER_VERIFICATION_2000_CHUNKS=" + ratios);
    }

    private static long countPositions(
            List<net.minecraft.world.level.levelgen.placement.PlacementModifier> modifiers,
            net.minecraft.world.level.levelgen.placement.PlacementContext context,
            net.minecraft.util.RandomSource random,
            int chunks) {
        long total = 0;
        for (int i = 0; i < chunks; i++) {
            java.util.stream.Stream<BlockPos> stream = java.util.stream.Stream.of(new BlockPos(i * 16, 0, i * 16));
            for (var mod : modifiers) {
                stream = stream.flatMap(pos -> mod.getPositions(context, random, pos));
            }
            total += stream.count();
        }
        return total;
    }

    @Test
    void testArcReactorPhysicsCreativeBlazeCakeAndClearable() throws Exception {
        // Verify Creative Blaze Cake ResourceLocation
        assertEquals(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "creative_blaze_cake"),
                com.abdur.godtechascension.item.AscensionJetpackItem.CREATIVE_BLAZE_CAKE_ID,
                "Creative Blaze Cake ID must match Create's create:creative_blaze_cake"
        );

        // Verify Create-compat reactor classes compiled cleanly with Clearable, initialize(), and CreativeFuel hooks
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        try (var reactorClsStream = cl.getResourceAsStream(
                "com/abdur/godtechascension/compat/create/CreateArcReactorBlockEntity.class")) {
            assertNotNull(reactorClsStream, "CreateArcReactorBlockEntity.class must exist");
            String bytecodeStrings = new String(reactorClsStream.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
            assertTrue(bytecodeStrings.contains("net/minecraft/world/Clearable"),
                    "CreateArcReactorBlockEntity must implement Clearable so Sable SubLevel assembly doesn't duplicate/drop fuel");
            assertTrue(bytecodeStrings.contains("clearContent"),
                    "CreateArcReactorBlockEntity must implement clearContent()");
            assertTrue(bytecodeStrings.contains("initialize"),
                    "CreateArcReactorBlockEntity must override initialize() so rotation resumes on physics ships");
            assertTrue(bytecodeStrings.contains("CreativeFuel"),
                    "CreateArcReactorBlockEntity must persist CreativeFuel in NBT");
            assertTrue(bytecodeStrings.contains("tryAddCreativeBlazeCake"),
                    "CreateArcReactorBlockEntity must accept Creative Blaze Cake");
            assertTrue(bytecodeStrings.contains("extractCreativeBlazeCake"),
                    "CreateArcReactorBlockEntity must allow extracting Creative Blaze Cake");
        }

        try (var mkvClsStream = cl.getResourceAsStream(
                "com/abdur/godtechascension/compat/create/CreateMkvReactorBlockEntity.class")) {
            assertNotNull(mkvClsStream, "CreateMkvReactorBlockEntity.class must exist");
            String bytecodeStrings = new String(mkvClsStream.readAllBytes(), java.nio.charset.StandardCharsets.ISO_8859_1);
            assertTrue(bytecodeStrings.contains("initialize"),
                    "CreateMkvReactorBlockEntity must override initialize() so rotation resumes cleanly");
        }
    }

    @Test
    void testArcReactorJetpackCreativeBlazeCakeAndSoundDeduplication() {
        ItemStack jetpack = new ItemStack(ModItems.ASCENSION_JETPACK.get());
        net.minecraft.world.item.Item creativeCake = com.abdur.godtechascension.item.AscensionJetpackItem.getCreativeBlazeCakeItem();
        if (creativeCake != Items.AIR) {
            ItemStack stack = new ItemStack(creativeCake, 1);
            assertTrue(com.abdur.godtechascension.item.AscensionJetpackItem.tryAddFuelFromStack(jetpack, stack, false));
            assertEquals(com.abdur.godtechascension.item.AscensionJetpackItem.MAX_FUEL,
                    com.abdur.godtechascension.item.AscensionJetpackItem.getData(jetpack).fuel(),
                    "Creative Blaze Cake must fill Jetpack to MAX_FUEL");
            assertEquals(1, stack.getCount(), "Creative Blaze Cake must not be consumed by Jetpack");
        }

        // Verify Sable MovingSoundInstanceDelegate deduplication & heartbeat auto-stop logic
        long t0 = 10_000L;
        // 1. Even when engineReportsActive=false (Sable delegate), startup grace keeps single instance alive
        assertTrue(com.abdur.godtechascension.block.ArcReactorClientHooks.isManagedSoundAlive(
                false, false, t0 + 200L, t0, t0 + 150L, 0L));
        // 2. After startup grace (>1000ms), recent engine ticks (from MovingSoundInstanceDelegate.tick()) keep it alive without re-spawning
        assertTrue(com.abdur.godtechascension.block.ArcReactorClientHooks.isManagedSoundAlive(
                false, false, t0 + 5_000L, t0, t0 + 4_950L, t0 + 4_950L));
        // 3. When stopped or heartbeat expired (>750ms), sound must stop cleanly
        assertFalse(com.abdur.godtechascension.block.ArcReactorClientHooks.isManagedSoundAlive(
                true, true, t0 + 5_000L, t0, t0 + 4_950L, t0 + 4_950L));
        assertFalse(com.abdur.godtechascension.block.ArcReactorClientHooks.isManagedSoundAlive(
                false, true, t0 + 5_000L, t0, t0 + 4_000L, t0 + 4_950L));
    }

    @Test
    void testOilScannerCoordinatesAndGuidanceMath() {
        assertEquals(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfmg", "surface_scanner"),
                com.abdur.godtechascension.oil.OilScannerHelper.SURFACE_SCANNER_ID
        );
        assertEquals(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfmg", "oil_deposit"),
                com.abdur.godtechascension.oil.OilScannerHelper.OIL_DEPOSIT_ID
        );

        // Centroid block selection from clustered oil_deposit blocks
        List<BlockPos> cluster = List.of(
                new BlockPos(-502, -64, 398),
                new BlockPos(-500, -64, 400),
                new BlockPos(-498, -64, 402),
                new BlockPos(-500, -63, 400)
        );
        BlockPos chosen = com.abdur.godtechascension.oil.OilScannerHelper.selectRepresentativeBlock(cluster);
        assertEquals(new BlockPos(-500, -64, 400), chosen);

        // Compass bearings & Minecraft yaw steering math
        assertEquals("N", com.abdur.godtechascension.oil.OilScannerHelper.cardinalDirection(0.5, 0.5, new BlockPos(0, -64, -50)));
        assertEquals("E", com.abdur.godtechascension.oil.OilScannerHelper.cardinalDirection(0.5, 0.5, new BlockPos(50, -64, 0)));
        assertEquals("S", com.abdur.godtechascension.oil.OilScannerHelper.cardinalDirection(0.5, 0.5, new BlockPos(0, -64, 50)));
        assertEquals("W", com.abdur.godtechascension.oil.OilScannerHelper.cardinalDirection(0.5, 0.5, new BlockPos(-50, -64, 0)));
        assertEquals("NW", com.abdur.godtechascension.oil.OilScannerHelper.cardinalDirection(0.5, 0.5, new BlockPos(-50, -64, -50)));

        // Facing South (yaw = 0): South (+Z) is STRAIGHT, West (-X) is RIGHT, East (+X) is LEFT, North (-Z) is BEHIND
        assertEquals(com.abdur.godtechascension.oil.OilScannerHelper.SteerDirection.STRAIGHT,
                com.abdur.godtechascension.oil.OilScannerHelper.steerDirection(0.0F, 0.5, 0.5, new BlockPos(0, -64, 40)));
        assertEquals(com.abdur.godtechascension.oil.OilScannerHelper.SteerDirection.RIGHT,
                com.abdur.godtechascension.oil.OilScannerHelper.steerDirection(0.0F, 0.5, 0.5, new BlockPos(-40, -64, 0)));
        assertEquals(com.abdur.godtechascension.oil.OilScannerHelper.SteerDirection.LEFT,
                com.abdur.godtechascension.oil.OilScannerHelper.steerDirection(0.0F, 0.5, 0.5, new BlockPos(40, -64, 0)));
        assertEquals(com.abdur.godtechascension.oil.OilScannerHelper.SteerDirection.BEHIND,
                com.abdur.godtechascension.oil.OilScannerHelper.steerDirection(0.0F, 0.5, 0.5, new BlockPos(0, -64, -40)));

        assertEquals(50.0, com.abdur.godtechascension.oil.OilScannerHelper.horizontalDistance(0.5, 0.5, new BlockPos(30, -64, 40)), 0.01);
    }

    @Test
    void testVerticalCarpetsAllColorsRecipesAndWallPlacement(MinecraftServer server) {
        var colors = net.minecraft.world.item.DyeColor.values();
        assertEquals(16, colors.length);
        assertEquals(16, ModBlocks.VERTICAL_CARPETS.size());
        assertEquals(16, ModItems.VERTICAL_CARPETS.size());

        var overworld = server.overworld();
        var recipeManager = server.getRecipeManager();
        var regAccess = server.registryAccess();

        // 1. Verify 1:1 crafting conversion both ways for all 16 colors
        for (var color : colors) {
            var vertBlock = ModBlocks.VERTICAL_CARPETS.get(color).get();
            var vertItem = ModItems.VERTICAL_CARPETS.get(color).get();
            var vanillaCarpetId = net.minecraft.resources.ResourceLocation.withDefaultNamespace(color.getName() + "_carpet");
            var vanillaCarpet = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(vanillaCarpetId);
            assertNotEquals(Items.AIR, vanillaCarpet, "Missing vanilla carpet: " + vanillaCarpetId);

            var forwardInput = net.minecraft.world.item.crafting.CraftingInput.of(
                    1, 1, List.of(new ItemStack(vanillaCarpet)));
            var forwardRecipe = recipeManager.getRecipeFor(
                    net.minecraft.world.item.crafting.RecipeType.CRAFTING, forwardInput, overworld);
            assertTrue(forwardRecipe.isPresent(), "Missing carpet->vertical recipe for " + color);
            ItemStack forwardOut = forwardRecipe.get().value().assemble(forwardInput, regAccess);
            assertTrue(forwardOut.is(vertItem) && forwardOut.getCount() == 1,
                    "Expected 1x " + vertItem + ", got " + forwardOut);

            var reverseInput = net.minecraft.world.item.crafting.CraftingInput.of(
                    1, 1, List.of(new ItemStack(vertItem)));
            var reverseRecipe = recipeManager.getRecipeFor(
                    net.minecraft.world.item.crafting.RecipeType.CRAFTING, reverseInput, overworld);
            assertTrue(reverseRecipe.isPresent(), "Missing vertical->carpet recipe for " + color);
            ItemStack reverseOut = reverseRecipe.get().value().assemble(reverseInput, regAccess);
            assertTrue(reverseOut.is(vanillaCarpet) && reverseOut.getCount() == 1,
                    "Expected 1x " + vanillaCarpet + ", got " + reverseOut);

            // Model, blockstate, loot table packaged cleanly
            String name = color.getName() + "_vertical_carpet";
            ClassLoader cl = GodTechAscension.class.getClassLoader();
            assertNotNull(cl.getResource("assets/godtechascension/blockstates/" + name + ".json"));
            assertNotNull(cl.getResource("assets/godtechascension/models/block/" + name + ".json"));
            assertNotNull(cl.getResource("assets/godtechascension/models/item/" + name + ".json"));
            assertNotNull(vertBlock);
        }

        // 2. Verify vertical placement, flush wall shapes, survival on any non-air block, and break cleanup
        BlockPos wallPos = new BlockPos(40, 72, 40);
        Map<BlockPos, net.minecraft.world.level.block.state.BlockState> worldBlocks = new java.util.HashMap<>();
        worldBlocks.put(wallPos, Blocks.GLASS.defaultBlockState());
        var proxyReader = (net.minecraft.world.level.LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                GodTechServerTest.class.getClassLoader(),
                new Class<?>[]{net.minecraft.world.level.LevelReader.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getBlockState" -> worldBlocks.getOrDefault((BlockPos) args[0], Blocks.AIR.defaultBlockState());
                    default -> throw new UnsupportedOperationException(method.getName());
                }
        );

        var redCarpet = ModBlocks.VERTICAL_CARPETS.get(net.minecraft.world.item.DyeColor.RED).get();
        for (net.minecraft.core.Direction face : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos attachPos = wallPos.relative(face);
            var placedState = redCarpet.defaultBlockState()
                    .setValue(com.abdur.godtechascension.block.VerticalCarpetBlock.FACING, face);
            assertTrue(placedState.canSurvive(proxyReader, attachPos),
                    "Vertical Carpet must survive on non-air block face " + face);

            var bounds = placedState.getShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, attachPos).bounds();
            switch (face) {
                case NORTH -> assertEquals(15.0 / 16.0, bounds.minZ, 0.001);
                case SOUTH -> assertEquals(1.0 / 16.0, bounds.maxZ, 0.001);
                case WEST -> assertEquals(15.0 / 16.0, bounds.minX, 0.001);
                case EAST -> assertEquals(1.0 / 16.0, bounds.maxX, 0.001);
                default -> fail("Unexpected direction: " + face);
            }
        }

        // Pop-off check when wall behind carpet is removed
        BlockPos northPos = wallPos.relative(net.minecraft.core.Direction.NORTH);
        var northCarpet = redCarpet.defaultBlockState()
                .setValue(com.abdur.godtechascension.block.VerticalCarpetBlock.FACING, net.minecraft.core.Direction.NORTH);
        assertTrue(northCarpet.canSurvive(proxyReader, northPos));
        worldBlocks.remove(wallPos);
        assertFalse(northCarpet.canSurvive(proxyReader, northPos),
                "Vertical Carpet must not survive after supporting block behind it is removed");

        // 3. Verify zero-block-space EntityType & VerticalCarpetItem placement target
        assertNotNull(com.abdur.godtechascension.registry.ModEntities.VERTICAL_CARPET.get());
        for (var color : colors) {
            assertInstanceOf(com.abdur.godtechascension.item.VerticalCarpetItem.class,
                    ModItems.VERTICAL_CARPETS.get(color).get(),
                    "Vertical carpet item must be VerticalCarpetItem for zero-space placement: " + color);
        }

        // Verify resolvePlacementTarget places even when the space in front already contains a Torch or other block
        worldBlocks.put(wallPos, Blocks.STONE.defaultBlockState());
        worldBlocks.put(northPos, Blocks.TORCH.defaultBlockState());
        var target = com.abdur.godtechascension.item.VerticalCarpetItem.resolvePlacementTarget(
                proxyReader, null, wallPos, net.minecraft.core.Direction.NORTH);
        assertNotNull(target, "Vertical Carpet must resolve placement even when front cell contains another block");
        assertEquals(northPos, target.placePos());
        assertEquals(net.minecraft.core.Direction.NORTH, target.facing());

        // Verify QuantumWarpBeaconBlock declares useItemOn so holding another block places side-by-side cleanly
        boolean hasUseItemOn = java.util.Arrays.stream(
                com.abdur.godtechascension.block.QuantumWarpBeaconBlock.class.getDeclaredMethods())
                .anyMatch(m -> m.getName().equals("useItemOn"));
        assertTrue(hasUseItemOn, "QuantumWarpBeaconBlock must override useItemOn to allow side-by-side block placement");

        // 4. Verify Sable physics-object wall entity tag includes godtechascension:vertical_carpet
        try (var sableTag = GodTechAscension.class.getClassLoader()
                .getResourceAsStream("data/sable/tags/entity_type/wall_entities.json")) {
            assertNotNull(sableTag, "Missing data/sable/tags/entity_type/wall_entities.json for Sable/Aeronautics physics");
            String tagJson = new String(sableTag.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(tagJson.contains("\"godtechascension:vertical_carpet\""),
                    "Sable wall_entities tag must include godtechascension:vertical_carpet so ships retain & rotate carpets");
        } catch (java.io.IOException ex) {
            fail("Failed reading Sable wall_entities tag", ex);
        }

        // 5. Verify SubLevel-rotated horizontal fallback placement and glue/Create-Wrench contract on VerticalCarpetEntity
        BlockPos multiWallCorner = new BlockPos(44, 72, 44);
        BlockPos cornerWallN = multiWallCorner.north();
        BlockPos cornerWallW = multiWallCorner.west();
        worldBlocks.put(cornerWallN, Blocks.BRICKS.defaultBlockState());
        worldBlocks.put(cornerWallW, Blocks.BRICKS.defaultBlockState());
        worldBlocks.put(multiWallCorner.below(), Blocks.BRICKS.defaultBlockState());
        var rotatedTarget = com.abdur.godtechascension.item.VerticalCarpetItem.resolvePlacementTarget(
                proxyReader,
                null,
                multiWallCorner.below(),
                net.minecraft.core.Direction.UP,
                net.minecraft.core.Direction.NORTH
        );
        assertNotNull(rotatedTarget);
        assertEquals(multiWallCorner, rotatedTarget.placePos());
        assertEquals(net.minecraft.core.Direction.SOUTH, rotatedTarget.facing());

        assertFalse(com.abdur.godtechascension.entity.VerticalCarpetEntity.isCreateWrench(ItemStack.EMPTY));
        assertFalse(com.abdur.godtechascension.entity.VerticalCarpetEntity.isCreateWrench(new ItemStack(Items.STICK)));
        var carpetMethods = java.util.Arrays.stream(
                com.abdur.godtechascension.entity.VerticalCarpetEntity.class.getDeclaredMethods())
                .map(java.lang.reflect.Method::getName)
                .collect(java.util.stream.Collectors.toSet());
        assertTrue(carpetMethods.containsAll(List.of(
                "interact", "removeWithWrench", "skipAttackInteraction", "isInvulnerableTo", "hurt", "isCreateWrench"
        )), "VerticalCarpetEntity must implement glued durability & Create Wrench Shift+Right-Click removal");
    }

    @Test
    void testJetpack64SlotStorageAndUpgraded3dModelAssets() throws Exception {
        assertEquals(64, com.abdur.godtechascension.item.AscensionJetpackItem.STORAGE_SLOTS);
        assertEquals(64, com.abdur.godtechascension.menu.JetpackStorageMenu.STORAGE_SLOTS);
        assertNotNull(com.abdur.godtechascension.registry.ModMenus.JETPACK_STORAGE.get());
        assertNotNull(com.abdur.godtechascension.registry.ModDataComponents.JETPACK_STORAGE.get());

        // 1. Verify 64-slot storage persistence on ItemStack via ItemContainerContents
        ItemStack jetpack = new ItemStack(ModItems.ASCENSION_JETPACK.get());
        assertEquals(0, com.abdur.godtechascension.item.AscensionJetpackItem.countUsedStorageSlots(jetpack));

        net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(64, ItemStack.EMPTY);
        items.set(0, new ItemStack(Items.DIAMOND, 12));
        items.set(31, new ItemStack(ModItems.GOD_CORE.get(), 4));
        items.set(63, new ItemStack(Items.NETHERITE_INGOT, 8));
        com.abdur.godtechascension.item.AscensionJetpackItem.setStorageItems(jetpack, items);

        assertEquals(3, com.abdur.godtechascension.item.AscensionJetpackItem.countUsedStorageSlots(jetpack));
        var loaded = com.abdur.godtechascension.item.AscensionJetpackItem.getStorageItems(jetpack);
        assertEquals(64, loaded.size());
        assertEquals(12, loaded.get(0).getCount());
        assertTrue(loaded.get(31).is(ModItems.GOD_CORE.get()));
        assertEquals(8, loaded.get(63).getCount());

        // 2. Verify JetpackStorageMenu rejects nested Ascension Jetpacks
        var playerInv = new net.minecraft.world.entity.player.Inventory(null);
        playerInv.armor.set(2, jetpack);
        var menu = new com.abdur.godtechascension.menu.JetpackStorageMenu(
                1, playerInv, com.abdur.godtechascension.network.GodTechNetwork.CHEST_INVENTORY_SLOT);
        assertTrue(menu.getSlot(0).mayPlace(new ItemStack(Items.GOLD_INGOT)));
        assertFalse(menu.getSlot(0).mayPlace(new ItemStack(ModItems.ASCENSION_JETPACK.get())),
                "Jetpack storage must reject nested Ascension Jetpacks");

        // 3. Verify upgraded 3D GLB binary mesh & dual textures are packaged properly
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        try (var meshStream = cl.getResourceAsStream("assets/godtechascension/models/armor/jetpack_mesh.bin")) {
            assertNotNull(meshStream, "Missing upgraded GLB binary mesh jetpack_mesh.bin");
            java.io.DataInputStream dis = new java.io.DataInputStream(meshStream);
            assertEquals(-2, dis.readInt(), "jetpack_mesh.bin magic header must match -2");
            assertEquals(2, dis.readInt(), "jetpack_mesh.bin must contain 2 material parts (JetPack + Backpack)");
        }
        assertNotNull(cl.getResource("assets/godtechascension/textures/models/armor/ascension_jetpack_glb_0.png"));
        assertNotNull(cl.getResource("assets/godtechascension/textures/models/armor/ascension_jetpack_glb_1.png"));

        // 4. Verify Jetpack inventory button aligns below inventory-visible effects (even when showIcon=false)
        int[] twoEffects = com.abdur.godtechascension.client.JetpackInventoryButtonOverlay.computeButtonBounds(
                116, 62, 195, 427, 240, 2, 2, 116 + 195 + 2, false);
        assertEquals(313, twoEffects[0]);
        assertEquals(62 + 66, twoEffects[1]);

        int[] crowdedEffects = com.abdur.godtechascension.client.JetpackInventoryButtonOverlay.computeButtonBounds(
                116, 62, 195, 427, 240, 7, 7, 116 + 195 + 2, false);
        assertEquals(116 - 36, crowdedEffects[0]);
        assertEquals(62, crowdedEffects[1]);
    }

    @Test
    @SuppressWarnings("deprecation")
    void testTitaniumCasingStrengthWeightAndDepth() throws Exception {
        var casing = ModBlocks.TITANIUM_CASING.get();
        var casingState = casing.defaultBlockState();
        var netherite = net.minecraft.world.level.block.Blocks.NETHERITE_BLOCK;
        var netheriteState = netherite.defaultBlockState();

        float casingHardness = casingState.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        float netheriteHardness = netheriteState.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        assertTrue(casingHardness > netheriteHardness,
                "Titanium Casing hardness (" + casingHardness + ") must exceed Netherite Block (" + netheriteHardness + ")");

        float casingBlast = casing.getExplosionResistance();
        float netheriteBlast = netherite.getExplosionResistance();
        assertTrue(casingBlast > netheriteBlast,
                "Titanium Casing blast resistance (" + casingBlast + ") must exceed Netherite Block (" + netheriteBlast + ")");

        assertEquals(450, com.abdur.godtechascension.compat.SubmarineCompat.TITANIUM_CASING_DEPTH);

        ClassLoader cl = GodTechAscension.class.getClassLoader();
        try (var tagStream = cl.getResourceAsStream("data/sable/tags/block/super_light.json")) {
            assertNotNull(tagStream, "Missing data/sable/tags/block/super_light.json");
            String tagJson = new String(tagStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(tagJson.contains("godtechascension:titanium_casing"));
        }
        try (var propStream = cl.getResourceAsStream("data/godtechascension/physics_block_properties/titanium_casing.json")) {
            assertNotNull(propStream, "Missing data/godtechascension/physics_block_properties/titanium_casing.json");
            String propJson = new String(propStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(propJson.contains("\"sable:mass\": 0.25"));
        }
    }

    @Test
    void testAscensionArmorOpStatsAndDynamicGlowRecoloring() {
        var mat = com.abdur.godtechascension.registry.ModArmorMaterials.ASCENSION.value();
        var netheriteMat = net.minecraft.world.item.ArmorMaterials.NETHERITE.value();
        assertTrue(mat.getDefense(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE)
                > netheriteMat.getDefense(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
        assertTrue(mat.toughness() > netheriteMat.toughness());
        assertTrue(mat.knockbackResistance() > netheriteMat.knockbackResistance());

        var codec = com.abdur.godtechascension.registry.ModRecipes.ARMOR_GLOW_SMITHING_SERIALIZER.get().codec();
        var decodedFromJson = codec.codec().parse(com.mojang.serialization.JsonOps.INSTANCE,
                com.mojang.serialization.JsonOps.INSTANCE.emptyMap()).getOrThrow();
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        com.abdur.godtechascension.registry.ModRecipes.ARMOR_GLOW_SMITHING_SERIALIZER.get()
                .streamCodec().encode(buf, decodedFromJson);
        var smithing = com.abdur.godtechascension.registry.ModRecipes.ARMOR_GLOW_SMITHING_SERIALIZER.get()
                .streamCodec().decode(buf);
        ItemStack chest = new ItemStack(ModItems.ASCENSION_CHESTPLATE.get());
        chest.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("God Suit"));

        var emeraldInput = new net.minecraft.world.item.crafting.SmithingRecipeInput(
                ItemStack.EMPTY, chest, new ItemStack(Items.EMERALD));
        assertTrue(smithing.matches(emeraldInput, null));
        ItemStack greenChest = smithing.assemble(emeraldInput, null);
        assertEquals(0x00D838, com.abdur.godtechascension.item.ArmorGlowColor.getRgb(greenChest));
        assertEquals("God Suit", greenChest.getHoverName().getString());

        var templateBlocked = new net.minecraft.world.item.crafting.SmithingRecipeInput(
                new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), chest, new ItemStack(Items.REDSTONE));
        assertFalse(smithing.matches(templateBlocked, null), "Template slot must be empty");

        var crafting = new com.abdur.godtechascension.recipe.ArmorGlowCraftingRecipe(
                net.minecraft.world.item.crafting.CraftingBookCategory.EQUIPMENT);
        ItemStack helm = new ItemStack(ModItems.ASCENSION_HELMET.get());
        var craftInput = net.minecraft.world.item.crafting.CraftingInput.of(
                2, 1, List.of(helm, new ItemStack(Items.RED_DYE)));
        assertTrue(crafting.matches(craftInput, null));
        ItemStack redHelm = crafting.assemble(craftInput, null);
        assertEquals(0xE80A0A, com.abdur.godtechascension.item.ArmorGlowColor.getRgb(redHelm));

        ClassLoader cl = GodTechAscension.class.getClassLoader();
        for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
            assertNotNull(cl.getResource("assets/godtechascension/textures/item/ascension_" + piece + "_overlay.png"),
                    "Missing overlay texture for " + piece);
        }
        assertNotNull(cl.getResource("resourcepacks/clean_glass/pack.mcmeta"));
        assertNotNull(cl.getResource("resourcepacks/clean_glass/assets/minecraft/textures/block/glass.png"));
        assertNotNull(cl.getResource("resourcepacks/clean_glass/assets/create/textures/block/palettes/framed_glass_connected.png"));
    }

    @Test
    void testRenameEnchantingTagsAndPlayerTracker() throws Exception {
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        try (var tomlStream = cl.getResourceAsStream("META-INF/neoforge.mods.toml")) {
            assertNotNull(tomlStream);
            String toml = new String(tomlStream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(toml.contains("displayName = \"Create: Godtech\""));
        }

        for (String tag : List.of("sword", "sharp_weapon", "fire_aspect", "weapon",
                "mining", "mining_loot", "head_armor", "chest_armor", "leg_armor", "foot_armor", "armor")) {
            assertNotNull(cl.getResource("data/minecraft/tags/item/enchantable/" + tag + ".json"),
                    "Missing enchantable tag: " + tag);
        }

        com.abdur.godtechascension.client.PlayerTrackerState.clear();
        assertEquals(com.abdur.godtechascension.client.PlayerTrackerState.Mode.OFF,
                com.abdur.godtechascension.client.PlayerTrackerState.getMode());
        assertEquals(com.abdur.godtechascension.client.PlayerTrackerState.Mode.NAMES_AND_ARROWS,
                com.abdur.godtechascension.client.PlayerTrackerState.cycleMode());
        assertEquals(com.abdur.godtechascension.client.PlayerTrackerState.Mode.ARROWS_ONLY,
                com.abdur.godtechascension.client.PlayerTrackerState.cycleMode());
        assertEquals(com.abdur.godtechascension.client.PlayerTrackerState.Mode.OFF,
                com.abdur.godtechascension.client.PlayerTrackerState.cycleMode());

        // Bearing directly ahead (viewer yaw=0 faces +Z, target at (0, +20))
        double relAhead = com.abdur.godtechascension.client.PlayerTrackerState.relativeYawDegrees(0.0F, 0.0, 0.0, 0.0, 20.0);
        assertEquals(0.0D, relAhead, 0.01D);

        var payload = new com.abdur.godtechascension.network.GodTechNetwork.PlayerLocationsPayload(List.of(
                new com.abdur.godtechascension.network.GodTechNetwork.TrackedPlayerEntry(
                        java.util.UUID.randomUUID(), "Alex", 10.5, 64.0, -25.25, "minecraft:overworld")
        ));
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(
                io.netty.buffer.Unpooled.buffer(), net.minecraft.core.RegistryAccess.EMPTY,
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        com.abdur.godtechascension.network.GodTechNetwork.PlayerLocationsPayload.STREAM_CODEC.encode(buf, payload);
        var decoded = com.abdur.godtechascension.network.GodTechNetwork.PlayerLocationsPayload.STREAM_CODEC.decode(buf);
        assertEquals(1, decoded.players().size());
        assertEquals("Alex", decoded.players().get(0).name());
    }

    @Test
    void testDeltaAndEmpireAxesStatsEnchantmentsRepairEffectsAndAssets(MinecraftServer server) throws Exception {
        var overworld = server.overworld();
        var testLevel = overworld != null ? overworld : createTestLevel(server);
        var regAccess = server.registryAccess();
        var enchLookup = regAccess.lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var efficiency = enchLookup.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.EFFICIENCY);
        var silkTouch = enchLookup.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH);
        var unbreaking = enchLookup.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING);

        double diamondAxeSpeed = getMainHandTotalAttribute(new ItemStack(Items.DIAMOND_AXE), Attributes.ATTACK_SPEED, 4.0D);
        assertEquals(1.0D, diamondAxeSpeed, 0.01D, "Sanity check: Diamond Axe speed is 1.0/s");

        for (var axeHolder : List.of(ModItems.DELTA_AXE, ModItems.EMPIRE_AXE)) {
            var axe = axeHolder.get();
            assertInstanceOf(com.abdur.godtechascension.item.GodTechAxeItem.class, axe);

            ItemStack fresh = new ItemStack(axe);
            assertEquals(1, fresh.getMaxStackSize());
            assertFalse(fresh.has(DataComponents.UNBREAKABLE), axe + " must have finite durability so Titanium repair applies");
            assertEquals(2031, fresh.getMaxDamage(), axe + " max damage mismatch");
            assertTrue(fresh.isDamageableItem(), axe + " must be damageable");

            // Titanium repairability like a normal axe
            assertTrue(axe.isValidRepairItem(fresh, new ItemStack(ModItems.TITANIUM_INGOT.get())));
            assertTrue(axe.isValidRepairItem(fresh, new ItemStack(ModItems.TITANIUM_ALLOY.get())));
            assertFalse(axe.isValidRepairItem(fresh, new ItemStack(Items.DIAMOND)));
            assertFalse(axe.isValidRepairItem(fresh, new ItemStack(Items.IRON_INGOT)));

            // Attack speed = 2x Diamond Axe (2.0/s vs 1.0/s) & Damage = 10.0
            double speed = getMainHandTotalAttribute(fresh, Attributes.ATTACK_SPEED, 4.0D);
            double damage = getMainHandTotalAttribute(fresh, Attributes.ATTACK_DAMAGE, 1.0D);
            assertEquals(diamondAxeSpeed * 2.0D, speed, 0.01D, axe + " speed must be 2x Diamond Axe");
            assertEquals(10.0D, damage, 0.01D, axe + " attack damage mismatch");

            // One-time auto-enchant via inventoryTick (handles /give or command stacks)
            fresh.inventoryTick(testLevel, null, 0, true);
            assertEquals(5, fresh.getEnchantmentLevel(efficiency), axe + " must have Efficiency V");
            assertEquals(1, fresh.getEnchantmentLevel(silkTouch), axe + " must have Silk Touch");
            assertEquals(3, fresh.getEnchantmentLevel(unbreaking), axe + " must have Unbreaking III");
            assertFalse(com.abdur.godtechascension.item.GodTechAxeItem.ensureDefaultEnchantments(fresh, regAccess),
                    "Default enchantments must only auto-apply once per axe");

            ItemStack tabStack = com.abdur.godtechascension.item.GodTechAxeItem.createDefaultEnchantedStack(axe, regAccess);
            assertEquals(5, tabStack.getEnchantmentLevel(efficiency));
            assertEquals(1, tabStack.getEnchantmentLevel(silkTouch));
            assertEquals(3, tabStack.getEnchantmentLevel(unbreaking));
        }

        // Verify crafting recipes produce pre-enchanted Delta & Empire axes
        var deltaRecipeInput = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(
                new ItemStack(ModItems.TITANIUM_ALLOY.get()), new ItemStack(Items.EMERALD), ItemStack.EMPTY,
                new ItemStack(ModItems.TITANIUM_ALLOY.get()), new ItemStack(ModItems.GOD_CRYSTAL.get()), ItemStack.EMPTY,
                ItemStack.EMPTY, new ItemStack(ModItems.TITANIUM_INGOT.get()), ItemStack.EMPTY
        ));
        var deltaRecipe = server.getRecipeManager().getRecipeFor(
                net.minecraft.world.item.crafting.RecipeType.CRAFTING, deltaRecipeInput, overworld);
        assertTrue(deltaRecipe.isPresent(), "Delta Axe crafting recipe must match");
        ItemStack deltaOut = deltaRecipe.get().value().assemble(deltaRecipeInput, regAccess);
        assertTrue(deltaOut.is(ModItems.DELTA_AXE.get()));
        assertEquals(5, deltaOut.getEnchantmentLevel(efficiency));
        assertEquals(1, deltaOut.getEnchantmentLevel(silkTouch));
        assertEquals(3, deltaOut.getEnchantmentLevel(unbreaking));

        var empireRecipeInput = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, List.of(
                new ItemStack(ModItems.TITANIUM_ALLOY.get()), new ItemStack(Items.BLUE_ICE), ItemStack.EMPTY,
                new ItemStack(ModItems.TITANIUM_ALLOY.get()), new ItemStack(ModItems.GOD_CORE.get()), new ItemStack(Items.BLAZE_ROD),
                ItemStack.EMPTY, new ItemStack(ModItems.TITANIUM_INGOT.get()), ItemStack.EMPTY
        ));
        var empireRecipe = server.getRecipeManager().getRecipeFor(
                net.minecraft.world.item.crafting.RecipeType.CRAFTING, empireRecipeInput, overworld);
        assertTrue(empireRecipe.isPresent(), "Empire Axe crafting recipe must match");
        ItemStack empireOut = empireRecipe.get().value().assemble(empireRecipeInput, regAccess);
        assertTrue(empireOut.is(ModItems.EMPIRE_AXE.get()));
        assertEquals(5, empireOut.getEnchantmentLevel(efficiency));
        assertEquals(1, empireOut.getEnchantmentLevel(silkTouch));
        assertEquals(3, empireOut.getEnchantmentLevel(unbreaking));

        // Verify Delta Axe 8s Poison (160 ticks) & Empire Axe 5s Instant Freeze (100 ticks)
        assertEquals(160, com.abdur.godtechascension.item.DeltaAxeItem.POISON_TICKS);
        assertEquals(100, com.abdur.godtechascension.item.EmpireAxeItem.FREEZE_TICKS);

        var pillagerA = net.minecraft.world.entity.EntityType.PILLAGER.create(testLevel);
        assertNotNull(pillagerA);
        com.abdur.godtechascension.item.DeltaAxeItem.applyPoisonEffect(pillagerA);
        var poisonEffect = pillagerA.getEffect(net.minecraft.world.effect.MobEffects.POISON);
        assertNotNull(poisonEffect, "Delta Axe must inflict Poison");
        assertEquals(160, poisonEffect.getDuration(), "Delta Axe Poison duration must be 8 seconds (160 ticks)");

        var zombieB = net.minecraft.world.entity.EntityType.ZOMBIE.create(testLevel);
        assertNotNull(zombieB);
        com.abdur.godtechascension.item.EmpireAxeItem.applyInstantFreezeEffect(zombieB);
        assertTrue(zombieB.getTicksFrozen() >= Math.max(zombieB.getTicksRequiredToFreeze(), 140) + 100,
                "Empire Axe must instantly freeze target for 5 seconds (100 ticks)");
        var slowEffect = zombieB.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        assertNotNull(slowEffect, "Empire Axe must inflict Cryo-Slowdown alongside freeze");
        assertEquals(100, slowEffect.getDuration(), "Empire Axe Cryo-Slowdown duration must be 5 seconds (100 ticks)");

        // Verify 3D meshes, textures, models, and vanilla tags exist in resources
        ClassLoader cl = GodTechAscension.class.getClassLoader();
        for (String path : List.of(
                "assets/godtechascension/models/item/delta_axe.json",
                "assets/godtechascension/models/item/empire_axe.json",
                "assets/godtechascension/models/item/delta_axe_mesh.bin",
                "assets/godtechascension/models/item/empire_axe_mesh.bin",
                "assets/godtechascension/textures/item/delta_axe_3d.png",
                "assets/godtechascension/textures/item/delta_axe_3d_emissive.png",
                "assets/godtechascension/textures/item/empire_axe_3d.png",
                "assets/godtechascension/textures/item/empire_axe_3d_emissive.png",
                "data/minecraft/tags/item/axes.json",
                "data/minecraft/tags/item/enchantable/durability.json"
        )) {
            assertNotNull(cl.getResource(path), "Missing axe resource: " + path);
        }
        assertTrue(com.abdur.godtechascension.client.WeaponModelData.get("models/item/delta_axe_mesh.bin").triangleCount() > 1000);
        assertTrue(com.abdur.godtechascension.client.WeaponModelData.get("models/item/empire_axe_mesh.bin").triangleCount() > 1000);
    }

    private static net.minecraft.world.level.Level createTestLevel(MinecraftServer server) {
        var regAccess = server.registryAccess();
        var dimType = regAccess.registryOrThrow(net.minecraft.core.registries.Registries.DIMENSION_TYPE)
                .getHolderOrThrow(net.minecraft.world.level.dimension.BuiltinDimensionTypes.OVERWORLD);
        var levelData = (net.minecraft.world.level.storage.WritableLevelData) java.lang.reflect.Proxy.newProxyInstance(
                GodTechServerTest.class.getClassLoader(),
                new Class<?>[]{net.minecraft.world.level.storage.WritableLevelData.class},
                (p, m, a) -> switch (m.getName()) {
                    case "getDifficulty" -> net.minecraft.world.Difficulty.NORMAL;
                    case "isHardcore" -> false;
                    case "getDayTime", "getGameTime" -> 0L;
                    case "getSpawnPos" -> BlockPos.ZERO;
                    case "getSpawnAngle" -> 0.0F;
                    case "isRaining", "isThundering", "isDifficultyLocked" -> false;
                    case "getGameRules" -> server.getGameRules();
                    default -> null;
                }
        );
        return new net.minecraft.world.level.Level(
                levelData,
                net.minecraft.world.level.Level.OVERWORLD,
                regAccess,
                dimType,
                () -> net.minecraft.util.profiling.InactiveProfiler.INSTANCE,
                false,
                false,
                0L,
                1000000
        ) {
            private final net.minecraft.world.TickRateManager tickRateManager = new net.minecraft.world.TickRateManager();
            private final net.minecraft.world.scores.Scoreboard scoreboard = new net.minecraft.world.scores.Scoreboard();

            @Override public void sendBlockUpdated(BlockPos pos, net.minecraft.world.level.block.state.BlockState o, net.minecraft.world.level.block.state.BlockState n, int f) {}
            @Override public void playSeededSound(net.minecraft.world.entity.player.Player p, double x, double y, double z, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, net.minecraft.sounds.SoundSource src, float v, float pitch, long seed) {}
            @Override public void playSeededSound(net.minecraft.world.entity.player.Player p, net.minecraft.world.entity.Entity e, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> s, net.minecraft.sounds.SoundSource src, float v, float pitch, long seed) {}
            @Override public String gatherChunkSourceStats() { return ""; }
            @Override public net.minecraft.world.entity.Entity getEntity(int id) { return null; }
            @Override public net.minecraft.world.TickRateManager tickRateManager() { return tickRateManager; }
            @Override public net.minecraft.world.level.saveddata.maps.MapItemSavedData getMapData(net.minecraft.world.level.saveddata.maps.MapId id) { return null; }
            @Override public void setMapData(net.minecraft.world.level.saveddata.maps.MapId id, net.minecraft.world.level.saveddata.maps.MapItemSavedData d) {}
            @Override public net.minecraft.world.level.saveddata.maps.MapId getFreeMapId() { return new net.minecraft.world.level.saveddata.maps.MapId(0); }
            @Override public void destroyBlockProgress(int id, BlockPos pos, int p) {}
            @Override public net.minecraft.world.scores.Scoreboard getScoreboard() { return scoreboard; }
            @Override public net.minecraft.world.item.crafting.RecipeManager getRecipeManager() { return server.getRecipeManager(); }
            @Override protected net.minecraft.world.level.entity.LevelEntityGetter<net.minecraft.world.entity.Entity> getEntities() { return null; }
            @Override public net.minecraft.world.item.alchemy.PotionBrewing potionBrewing() { return server.potionBrewing(); }
            @Override public void setDayTimeFraction(float f) {}
            @Override public float getDayTimeFraction() { return 0.0F; }
            @Override public float getDayTimePerTick() { return 0.0F; }
            @Override public void setDayTimePerTick(float f) {}
            @Override public net.minecraft.world.ticks.LevelTickAccess<net.minecraft.world.level.block.Block> getBlockTicks() { return net.minecraft.world.ticks.BlackholeTickAccess.emptyLevelList(); }
            @Override public net.minecraft.world.ticks.LevelTickAccess<net.minecraft.world.level.material.Fluid> getFluidTicks() { return net.minecraft.world.ticks.BlackholeTickAccess.emptyLevelList(); }
            @Override public net.minecraft.world.level.chunk.ChunkSource getChunkSource() { return null; }
            @Override public void levelEvent(net.minecraft.world.entity.player.Player p, int type, BlockPos pos, int data) {}
            @Override public void gameEvent(net.minecraft.core.Holder<net.minecraft.world.level.gameevent.GameEvent> e, net.minecraft.world.phys.Vec3 pos, net.minecraft.world.level.gameevent.GameEvent.Context ctx) {}
            @Override public boolean hasChunk(int x, int z) { return false; }
            @Override public net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> getUncachedNoiseBiome(int x, int y, int z) {
                return regAccess.registryOrThrow(net.minecraft.core.registries.Registries.BIOME).getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
            }
            @Override public net.minecraft.world.flag.FeatureFlagSet enabledFeatures() { return server.getWorldData().enabledFeatures(); }
            @Override public float getShade(net.minecraft.core.Direction d, boolean b) { return 1.0F; }
            @Override public int getBlockTint(BlockPos pos, net.minecraft.world.level.ColorResolver r) { return 0; }
            @Override public List<net.minecraft.world.phys.shapes.VoxelShape> getEntityCollisions(net.minecraft.world.entity.Entity e, net.minecraft.world.phys.AABB aabb) { return List.of(); }
            @Override public List<? extends net.minecraft.world.entity.player.Player> players() { return List.of(); }
        };
    }

    private static double getMainHandTotalAttribute(
            ItemStack stack,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
            double baseValue
    ) {
        AtomicReference<Double> total = new AtomicReference<>(baseValue);
        stack.getAttributeModifiers().forEach(EquipmentSlotGroup.MAINHAND, (attr, mod) -> {
            if (attr.equals(attribute)) {
                total.updateAndGet(v -> v + mod.amount());
            }
        });
        return total.get();
    }
}
