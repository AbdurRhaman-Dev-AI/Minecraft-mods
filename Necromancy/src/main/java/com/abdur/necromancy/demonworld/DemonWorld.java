package com.abdur.necromancy.demonworld;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The land of the Demon Realm: its red trees, glowing river beds and plants. */
public final class DemonWorld {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NecromancyMod.MODID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NecromancyMod.MODID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, NecromancyMod.MODID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, NecromancyMod.MODID);
    public static final List<DeferredItem<? extends Item>> TAB_ITEMS = new ArrayList<>();

    public static final DeferredBlock<RotatedPillarBlock> LOG = block("demonworld_scarlet_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG).mapColor(MapColor.CRIMSON_STEM)));
    public static final DeferredBlock<LeavesBlock> LEAVES = block("demonworld_scarlet_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_RED)
                    .lightLevel(state -> 5)));
    /** The bed of rivers and lakes: its light comes up through the water and makes it glow red. */
    public static final DeferredBlock<Block> SILT = block("demonworld_ember_silt",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).strength(.6f).sound(SoundType.SOUL_SOIL)
                    .lightLevel(state -> 15).emissiveRendering((s, l, p) -> true)));
    public static final DeferredBlock<Block> MOSS = block("demonworld_scarlet_moss",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).strength(.6f).sound(SoundType.NYLIUM)));
    public static final DeferredBlock<DemonworldPlant> LANTERN = block("demonworld_blood_lantern",
            () -> new DemonworldPlant(plant(14)));
    public static final DeferredBlock<DemonworldPlant> REED = block("demonworld_ember_reed",
            () -> new DemonworldPlant(plant(10)));
    public static final DeferredBlock<DemonworldWeed> WEED = block("demonworld_ember_weed",
            () -> new DemonworldWeed(plant(12)));
    public static final DeferredBlock<DemonworldVine> VINE = block("demonworld_blood_vine",
            () -> new DemonworldVine(plant(11)));

    public static final DeferredHolder<Feature<?>, DemonworldTreeFeature> TREE =
            FEATURES.register("demonworld_tree", DemonworldTreeFeature::new);

    public static final DeferredHolder<Feature<?>, DemonworldFloraFeature> FLORA =
            FEATURES.register("demonworld_foreign_flora", DemonworldFloraFeature::new);

    private DemonWorld() {
    }

    private static BlockBehaviour.Properties plant(int light) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.FIRE).noCollission().noOcclusion().instabreak()
                .sound(SoundType.GRASS).lightLevel(state -> light).emissiveRendering((s, l, p) -> true)
                .pushReaction(PushReaction.DESTROY);
    }

    private static <T extends Block> DeferredBlock<T> block(String name, Supplier<T> supplier) {
        DeferredBlock<T> block = BLOCKS.register(name, supplier);
        TAB_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }

    public static void register(IEventBus bus) {
        BIOME_SOURCES.register("demon_biomes", () -> DemonBiomeSource.CODEC);
        BIOME_SOURCES.register(bus);
        CHUNK_GENERATORS.register("demon_terrain", () -> DemonChunkGenerator.CODEC);
        CHUNK_GENERATORS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FEATURES.register(bus);
    }
}
