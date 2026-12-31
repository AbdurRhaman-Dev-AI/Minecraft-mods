package com.abdur.necromancy.voidworld;

import com.abdur.necromancy.NecromancyMod;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class VoidWorldRegistry {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, NecromancyMod.MODID);

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, NecromancyMod.MODID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES = DeferredRegister.create(Registries.BIOME_SOURCE, NecromancyMod.MODID);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NecromancyMod.MODID);
    /** Scenery only: no item, no drops, no fluid ticks. */
    public static final DeferredBlock<VoidWaterfallBlock> WATERFALL = BLOCKS.register("voidworld_waterfall",
            () -> new VoidWaterfallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).noCollission().noOcclusion()
                    .instabreak().noLootTable().sound(SoundType.GLASS).lightLevel(state -> 10)
                    .emissiveRendering((s, l, p) -> true).pushReaction(PushReaction.DESTROY)));
    /** Glossy bed of the dark pools: its coloured glints shine up through the water. */
    public static final DeferredBlock<Block> POOL_BED = BLOCKS.register("voidworld_pool_bed",
            () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f)
                    .sound(SoundType.AMETHYST).lightLevel(state -> 13).emissiveRendering((s, l, p) -> true)));

    static {
        FEATURES.register("voidworld_landscape", VoidLandscape::new);
        GENERATORS.register("void_realm", () -> VoidChunkGenerator.CODEC);
        BIOME_SOURCES.register("void_realm", () -> VoidBiomeSource.CODEC);
    }

    private VoidWorldRegistry() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        FEATURES.register(bus);
        GENERATORS.register(bus);
        BIOME_SOURCES.register(bus);
    }
}
