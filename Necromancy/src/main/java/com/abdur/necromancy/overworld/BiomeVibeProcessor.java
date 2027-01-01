package com.abdur.necromancy.overworld;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.common.Tags;

/**
 * Adapts curated Overworld schematic structures to their surrounding biome vibe
 * using deterministic position-hashed weathering and foliage accents.
 * Strictly leaves non-Overworld structures untouched.
 */
public final class BiomeVibeProcessor extends StructureProcessor {
    public static final MapCodec<BiomeVibeProcessor> CODEC = MapCodec.unit(new BiomeVibeProcessor());

    @Override
    public StructureTemplate.StructureBlockInfo process(
            LevelReader level,
            BlockPos offset,
            BlockPos pos,
            StructureTemplate.StructureBlockInfo original,
            StructureTemplate.StructureBlockInfo placed,
            StructurePlaceSettings settings,
            StructureTemplate template
    ) {
        BlockState state = placed.state();
        Block block = state.getBlock();
        if (block != Blocks.COBBLESTONE
                && block != Blocks.STONE_BRICKS
                && block != Blocks.OAK_LEAVES
                && block != Blocks.BIRCH_LEAVES) {
            return placed;
        }

        Holder<Biome> biomeHolder = level.getBiome(placed.pos());
        String biomePath = biomeHolder.unwrapKey()
                .map(k -> k.location().toString())
                .orElse("");
        int h = Math.floorMod(hashPos(placed.pos()), 100); // true 0..99 deterministic roll

        BlockState swapped = state;
        if (biomeHolder.is(Tags.Biomes.IS_SWAMP) || biomePath.contains("swamp")) {
            if (block == Blocks.COBBLESTONE && h < 22) {
                swapped = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            } else if (block == Blocks.STONE_BRICKS) {
                if (h < 22) {
                    swapped = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                } else if (h < 32) {
                    swapped = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                }
            } else if (block == Blocks.OAK_LEAVES) {
                swapped = copyLeafProps(state, Blocks.MANGROVE_LEAVES);
            }
        } else if (isBlossomBiome(biomePath)) {
            if (block == Blocks.OAK_LEAVES || block == Blocks.BIRCH_LEAVES) {
                BlockState blossom = FloweringTree.foliage(false);
                if (blossom.hasProperty(LeavesBlock.PERSISTENT)) {
                    blossom = blossom.setValue(LeavesBlock.PERSISTENT, true);
                }
                if (state.hasProperty(LeavesBlock.WATERLOGGED) && blossom.hasProperty(LeavesBlock.WATERLOGGED)) {
                    blossom = blossom.setValue(LeavesBlock.WATERLOGGED, state.getValue(LeavesBlock.WATERLOGGED));
                }
                swapped = blossom;
            }
        } else if (biomeHolder.is(Tags.Biomes.IS_TAIGA)
                || biomeHolder.is(Tags.Biomes.IS_SNOWY)
                || biomeHolder.is(Tags.Biomes.IS_MOUNTAIN)) {
            if (block == Blocks.STONE_BRICKS) {
                if (h < 9) {
                    swapped = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                } else if (h < 14) {
                    swapped = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                }
            } else if (block == Blocks.OAK_LEAVES) {
                swapped = copyLeafProps(state, Blocks.SPRUCE_LEAVES);
            }
        } else if (biomeHolder.is(Tags.Biomes.IS_FOREST)) {
            if (block == Blocks.COBBLESTONE && h < 14) {
                swapped = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            } else if (block == Blocks.STONE_BRICKS && h < 12) {
                swapped = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
            }
        } else if (biomeHolder.is(Tags.Biomes.IS_BEACH) || biomeHolder.is(Tags.Biomes.IS_RIVER)) {
            if (block == Blocks.STONE_BRICKS) {
                if (h < 9) {
                    swapped = Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
                } else if (h < 15) {
                    swapped = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
                }
            }
        }

        if (swapped == state) {
            return placed;
        }
        return new StructureTemplate.StructureBlockInfo(placed.pos(), swapped, placed.nbt());
    }

    private static boolean isBlossomBiome(String id) {
        return id.equals("minecraft:cherry_grove")
                || id.equals("necromancy:overworld_sakura_hills")
                || id.equals("necromancy:overworld_crimson_grove")
                || id.startsWith("more_orn_plants:");
    }

    private static BlockState copyLeafProps(BlockState src, Block target) {
        BlockState dst = target.defaultBlockState();
        if (dst.hasProperty(LeavesBlock.PERSISTENT)) {
            dst = dst.setValue(LeavesBlock.PERSISTENT, true);
        }
        if (src.hasProperty(LeavesBlock.WATERLOGGED) && dst.hasProperty(LeavesBlock.WATERLOGGED)) {
            dst = dst.setValue(LeavesBlock.WATERLOGGED, src.getValue(LeavesBlock.WATERLOGGED));
        }
        return dst;
    }

    private static int hashPos(BlockPos pos) {
        int h = pos.getX() * 374761393 + pos.getY() * 668265263 + pos.getZ() * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    @Override
    protected StructureProcessorType<?> getType() {
        return OverworldRegistry.BIOME_VIBE.get();
    }
}
