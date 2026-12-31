package com.abdur.necromancy.overworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import java.util.Map;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Resolves optional ornamental foliage for template gardens at placement time. */
public final class GardenProcessor extends StructureProcessor {
    public static final MapCodec<GardenProcessor> CODEC = MapCodec.unit(new GardenProcessor());

    /** The timber of our villages and castles, and what stands in for it from the ornamental mod. */
    private static final Map<Block, String> WOOD = Map.of(
            Blocks.CHERRY_LOG, "double_pink_mei_log",
            Blocks.CHERRY_PLANKS, "double_pink_mei_planks",
            Blocks.DARK_OAK_LOG, "camphor_log",
            Blocks.DARK_OAK_PLANKS, "camphor_planks",
            Blocks.DARK_OAK_SLAB, "camphor_slab",
            Blocks.SPRUCE_LOG, "ginkgo_log",
            Blocks.SPRUCE_PLANKS, "ginkgo_planks");

    @Override
    public StructureTemplate.StructureBlockInfo process(LevelReader level, BlockPos offset, BlockPos pos,
            StructureTemplate.StructureBlockInfo original, StructureTemplate.StructureBlockInfo placed,
            StructurePlaceSettings settings, StructureTemplate template) {
        BlockState state = placed.state();
        BlockState swapped = state;
        if (state.is(Blocks.NETHER_WART_BLOCK) || state.is(Blocks.CHERRY_LEAVES)) {
            swapped = FloweringTree.foliage(state.is(Blocks.NETHER_WART_BLOCK));
        } else {
            String replacement = WOOD.get(state.getBlock());
            if (replacement != null)
                swapped = Ornamental.swap(state, replacement);
        }
        return swapped == state ? placed : new StructureTemplate.StructureBlockInfo(placed.pos(), swapped, placed.nbt());
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return OverworldRegistry.GARDENS.get();
    }
}
