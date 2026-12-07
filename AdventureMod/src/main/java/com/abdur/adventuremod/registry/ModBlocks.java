package com.abdur.adventuremod.registry;

import com.abdur.adventuremod.AdventureMod;
import com.abdur.adventuremod.block.ClimbingRopeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers lightweight decorative, trench, and adventure utility blocks.
 */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AdventureMod.MODID);

    public static final DeferredBlock<Block> ABYSSAL_STONE = BLOCKS.register(
            "abyssal_stone",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.DEEPSLATE)
                            .requiresCorrectToolForDrops()
                            .strength(3.0F, 9.0F)
                            .sound(SoundType.DEEPSLATE)
            )
    );

    public static final DeferredBlock<Block> ABYSSAL_VENT_CRYSTAL = BLOCKS.register(
            "abyssal_vent_crystal",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.COLOR_CYAN)
                            .requiresCorrectToolForDrops()
                            .strength(1.8F, 6.0F)
                            .lightLevel(state -> 12)
                            .sound(SoundType.AMETHYST)
            )
    );

    public static final DeferredBlock<Block> EXPLORER_LANTERN = BLOCKS.register(
            "explorer_lantern",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.GOLD)
                            .strength(1.5F, 4.0F)
                            .lightLevel(state -> 15)
                            .sound(SoundType.LANTERN)
            )
    );

    public static final DeferredBlock<Block> CLIMBING_ROPE = BLOCKS.register(
            "climbing_rope",
            () -> new ClimbingRopeBlock(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOD)
                            .strength(0.4F)
                            .noOcclusion()
                            .sound(SoundType.WOOL)
            )
    );

    public static final DeferredBlock<Block> ADVENTURE_CRATE = BLOCKS.register(
            "adventure_crate",
            () -> new Block(
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOD)
                            .strength(2.0F, 4.0F)
                            .sound(SoundType.WOOD)
            )
    );

    private ModBlocks() {
    }
}
