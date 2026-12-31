package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.NecromancyMod;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The building blocks of the void villages. */
public final class VVBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    /** A cube with its stairs and slab. */
    public record Family(DeferredBlock<Block> block, DeferredBlock<StairBlock> stairs, DeferredBlock<SlabBlock> slab) {
        public BlockState state() {
            return block.get().defaultBlockState();
        }
    }

    public static final Family BRICKS = family("vv_stone_bricks", MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS);
    public static final Family DARK = family("vv_dark_bricks", MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS);
    public static final Family COBBLE = family("vv_cobblestone", MapColor.COLOR_GRAY, SoundType.STONE);
    public static final Family PLANKS = family("vv_planks", MapColor.COLOR_PURPLE, SoundType.WOOD);
    public static final Family ROOF = family("vv_roof_tiles", MapColor.COLOR_PURPLE, SoundType.NETHER_BRICKS);
    public static final Family TRIM_CYAN = family("vv_trim_cyan", MapColor.COLOR_CYAN, SoundType.NETHER_BRICKS);
    public static final Family TRIM_PINK = family("vv_trim_pink", MapColor.COLOR_PINK, SoundType.NETHER_BRICKS);
    public static final Family TRIM_WHITE = family("vv_trim_white", MapColor.QUARTZ, SoundType.NETHER_BRICKS);
    public static final Family TRIM_AMBER = family("vv_trim_amber", MapColor.COLOR_ORANGE, SoundType.NETHER_BRICKS);

    public static final DeferredBlock<Block> CRACKED = cube("vv_cracked_bricks", MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS, 0);
    public static final DeferredBlock<Block> CARVED = cube("vv_carved_bricks", MapColor.COLOR_BLACK, SoundType.DEEPSLATE_BRICKS, 3);
    public static final DeferredBlock<RotatedPillarBlock> BEAM = block("vv_beam",
            () -> new RotatedPillarBlock(props(MapColor.COLOR_BLACK, SoundType.WOOD)));
    public static final DeferredBlock<WallBlock> WALL = block("vv_stone_wall",
            () -> new WallBlock(props(MapColor.COLOR_PURPLE, SoundType.DEEPSLATE_BRICKS).forceSolidOn()));
    public static final DeferredBlock<FenceBlock> FENCE = block("vv_fence",
            () -> new FenceBlock(props(MapColor.COLOR_PURPLE, SoundType.WOOD).forceSolidOn()));
    public static final DeferredBlock<DoorBlock> DOOR = block("vv_door",
            () -> new DoorBlock(BlockSetType.OAK, props(MapColor.COLOR_PURPLE, SoundType.WOOD).noOcclusion()) {
            });
    public static final DeferredBlock<TransparentBlock> GLASS = block("vv_glass",
            () -> new TransparentBlock(glass()) {
            });
    public static final DeferredBlock<IronBarsBlock> PANE = block("vv_glass_pane",
            () -> new IronBarsBlock(glass()) {
            });

    public static final DeferredBlock<Block> CRYSTAL_CYAN = crystal("vv_crystal_cyan", MapColor.COLOR_CYAN);
    public static final DeferredBlock<Block> CRYSTAL_PINK = crystal("vv_crystal_pink", MapColor.COLOR_PINK);
    public static final DeferredBlock<Block> CRYSTAL_WHITE = crystal("vv_crystal_white", MapColor.QUARTZ);
    public static final DeferredBlock<Block> CRYSTAL_AMBER = crystal("vv_crystal_amber", MapColor.COLOR_ORANGE);

    public static final DeferredBlock<LanternBlock> LANTERN_WARM = lantern("vv_lantern_warm");
    public static final DeferredBlock<LanternBlock> LANTERN_CYAN = lantern("vv_lantern_cyan");
    public static final DeferredBlock<LanternBlock> LANTERN_PINK = lantern("vv_lantern_pink");
    public static final DeferredBlock<LanternBlock> LANTERN_WHITE = lantern("vv_lantern_white");
    public static final DeferredBlock<LanternBlock> LANTERN_PURPLE = lantern("vv_lantern_purple");

    private VVBlocks() {
    }

    private static BlockBehaviour.Properties props(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).sound(sound).strength(2, 6);
    }

    private static BlockBehaviour.Properties glass() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.PURPLE_STAINED_GLASS).lightLevel(state -> 4);
    }

    private static <T extends Block> DeferredBlock<T> block(String name, Supplier<T> make) {
        DeferredBlock<T> block = BLOCKS.register(name, make);
        TAB_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    private static DeferredBlock<Block> cube(String name, MapColor color, SoundType sound, int light) {
        return block(name, () -> new Block(props(color, sound).lightLevel(state -> light)));
    }

    private static Family family(String name, MapColor color, SoundType sound) {
        DeferredBlock<Block> full = cube(name, color, sound, 0);
        String base = name.endsWith("s") ? name.substring(0, name.length() - 1) : name;
        Function<DeferredBlock<Block>, StairBlock> stair = f -> new StairBlock(f.get().defaultBlockState(), props(color, sound)) {
        };
        return new Family(full, block(base + "_stairs", () -> stair.apply(full)),
                block(base + "_slab", () -> new SlabBlock(props(color, sound))));
    }

    private static DeferredBlock<Block> crystal(String name, MapColor color) {
        return cube(name, color, SoundType.AMETHYST, 11);
    }

    private static DeferredBlock<LanternBlock> lantern(String name) {
        return block(name, () -> new LanternBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN).lightLevel(state -> 15)));
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}
