package com.abdur.godtechascension.registry;

import com.abdur.godtechascension.GodTechAscension;
import com.abdur.godtechascension.block.AlloySynthesizerBlock;
import com.abdur.godtechascension.block.ArcReactorBlock;
import com.abdur.godtechascension.block.MkvReactorFallbackBlock;
import com.abdur.godtechascension.block.QuantumWarpBeaconBlock;
import com.abdur.godtechascension.block.VerticalCarpetBlock;
import com.abdur.godtechascension.compat.create.CreateCompat;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/**
 * Registers all blocks and machines for GodTech: Ascension.
 */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(GodTechAscension.MODID);

    public static final DeferredBlock<Block> TITANIUM_ORE = BLOCKS.register(
            "titanium_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(2, 5),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.STONE)
                            .instrument(NoteBlockInstrument.BASEDRUM)
                            .requiresCorrectToolForDrops()
                            .strength(3.5F, 3.0F)
            )
    );

    public static final DeferredBlock<Block> DEEPSLATE_TITANIUM_ORE = BLOCKS.register(
            "deepslate_titanium_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(2, 5),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.DEEPSLATE)
                            .instrument(NoteBlockInstrument.BASEDRUM)
                            .requiresCorrectToolForDrops()
                            .strength(4.5F, 3.0F)
                            .sound(SoundType.DEEPSLATE)
            )
    );

    public static final DeferredBlock<Block> TITANIUM_CASING = BLOCKS.register(
            "titanium_casing",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .requiresCorrectToolForDrops()
                            .strength(65.0F, 2400.0F)
                            .sound(SoundType.METAL)
            )
    );

    public static final DeferredBlock<Block> REACTOR_CORE = BLOCKS.register(
            "reactor_core",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_RED)
                            .requiresCorrectToolForDrops()
                            .strength(4.5F, 10.0F)
                            .lightLevel(state -> 12)
                            .sound(SoundType.METAL)
            )
    );

    public static final DeferredBlock<Block> ARC_REACTOR = BLOCKS.register(
            "arc_reactor",
            () -> {
                BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_CYAN)
                        .requiresCorrectToolForDrops()
                        .strength(5.0F, 12.0F)
                        .lightLevel(state -> state.hasProperty(BlockStateProperties.LIT)
                                && state.getValue(BlockStateProperties.LIT) ? 15 : 0)
                        .forceSolidOn()
                        .noOcclusion()
                        .sound(SoundType.COPPER);
                return ModList.get().isLoaded("create")
                        ? CreateCompat.createArcReactorBlock(props)
                        : new ArcReactorBlock(props);
            }
    );

    public static final DeferredBlock<Block> ALLOY_SYNTHESIZER = BLOCKS.register(
            "alloy_synthesizer",
            () -> new AlloySynthesizerBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .requiresCorrectToolForDrops()
                            .strength(4.5F, 8.0F)
                            .lightLevel(state -> 8)
                            .sound(SoundType.METAL)
            )
    );

    public static final DeferredBlock<Block> QUANTUM_WARP_BEACON = BLOCKS.register(
            "quantum_warp_beacon",
            () -> new QuantumWarpBeaconBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_PURPLE)
                            .requiresCorrectToolForDrops()
                            .strength(4.0F, 10.0F)
                            .lightLevel(state -> 12)
                            .sound(SoundType.AMETHYST)
            )
    );

    public static final DeferredBlock<Block> MKV_REACTOR_CORE = BLOCKS.register(
            "mkv_reactor_core",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_CYAN)
                            .requiresCorrectToolForDrops()
                            .strength(5.0F, 12.0F)
                            .lightLevel(state -> 15)
                            .sound(SoundType.COPPER)
            )
    );

    public static final DeferredBlock<Block> MKV_REACTOR_CONTROLLER = BLOCKS.register(
            "mkv_reactor_controller",
            () -> {
                BlockBehaviour.Properties props = BlockBehaviour.Properties.of()
                        .mapColor(MapColor.COLOR_ORANGE)
                        .requiresCorrectToolForDrops()
                        .strength(5.0F, 12.0F)
                        .lightLevel(state -> 12)
                        .sound(SoundType.COPPER);
                return ModList.get().isLoaded("create")
                        ? CreateCompat.createMkvControllerBlock(props)
                        : new MkvReactorFallbackBlock(props);
            }
    );

    public static final Map<DyeColor, DeferredBlock<Block>> VERTICAL_CARPETS = registerVerticalCarpets();

    private static Map<DyeColor, DeferredBlock<Block>> registerVerticalCarpets() {
        Map<DyeColor, DeferredBlock<Block>> map = new EnumMap<>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            map.put(color, BLOCKS.register(
                    color.getName() + "_vertical_carpet",
                    () -> new VerticalCarpetBlock(
                            color,
                            BlockBehaviour.Properties.of()
                                    .mapColor(color.getMapColor())
                                    .strength(0.1F)
                                    .sound(SoundType.WOOL)
                                    .noOcclusion()
                                    .ignitedByLava()
                    )
            ));
        }
        return Map.copyOf(map);
    }

    private ModBlocks() {
    }
}
