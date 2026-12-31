package com.abdur.necromancy.voidvillage;

import com.abdur.necromancy.registry.ModVoid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The five faces a void village can wear: four tree colours and an ancient, weathered one. */
public enum Theme {
    AURORA, SAKURA, CRYSTAL, ECLIPSE, ANCIENT;

    /** The four colours of the void trees. */
    public enum Glow {
        CYAN, PINK, WHITE, AMBER;

        public BlockState crystal() {
            return (switch (this) {
                case CYAN -> VVBlocks.CRYSTAL_CYAN;
                case PINK -> VVBlocks.CRYSTAL_PINK;
                case WHITE -> VVBlocks.CRYSTAL_WHITE;
                case AMBER -> VVBlocks.CRYSTAL_AMBER;
            }).get().defaultBlockState();
        }

        public BlockState lantern() {
            return (switch (this) {
                case CYAN -> VVBlocks.LANTERN_CYAN;
                case PINK -> VVBlocks.LANTERN_PINK;
                case WHITE -> VVBlocks.LANTERN_WHITE;
                case AMBER -> VVBlocks.LANTERN_WARM;
            }).get().defaultBlockState();
        }
    }

    public Glow glow() {
        return switch (this) {
            case AURORA -> Glow.CYAN;
            case SAKURA -> Glow.PINK;
            case CRYSTAL -> Glow.WHITE;
            case ECLIPSE, ANCIENT -> Glow.AMBER;
        };
    }

    public VVBlocks.Family trim() {
        return switch (this) {
            case AURORA -> VVBlocks.TRIM_CYAN;
            case SAKURA -> VVBlocks.TRIM_PINK;
            case CRYSTAL -> VVBlocks.TRIM_WHITE;
            case ECLIPSE -> VVBlocks.TRIM_AMBER;
            case ANCIENT -> VVBlocks.DARK;
        };
    }

    public Block banner() {
        return switch (this) {
            case AURORA -> Blocks.CYAN_WALL_BANNER;
            case SAKURA -> Blocks.PINK_WALL_BANNER;
            case CRYSTAL -> Blocks.WHITE_WALL_BANNER;
            case ECLIPSE -> Blocks.ORANGE_WALL_BANNER;
            case ANCIENT -> Blocks.PURPLE_WALL_BANNER;
        };
    }

    public Block bed() {
        return switch (this) {
            case AURORA -> Blocks.CYAN_BED;
            case SAKURA -> Blocks.PINK_BED;
            case CRYSTAL -> Blocks.LIGHT_GRAY_BED;
            case ECLIPSE -> Blocks.ORANGE_BED;
            case ANCIENT -> Blocks.PURPLE_BED;
        };
    }

    public Block carpet() {
        return switch (this) {
            case AURORA -> Blocks.CYAN_CARPET;
            case SAKURA -> Blocks.PINK_CARPET;
            case CRYSTAL -> Blocks.LIGHT_GRAY_CARPET;
            case ECLIPSE -> Blocks.ORANGE_CARPET;
            case ANCIENT -> Blocks.PURPLE_CARPET;
        };
    }

    public BlockState path() {
        return switch (this) {
            case CRYSTAL -> Blocks.CALCITE.defaultBlockState();
            case ANCIENT -> VVBlocks.COBBLE.state();
            default -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        };
    }

    /** The purple crystal of the hall beacon and the shrines. */
    public static BlockState purple() {
        return ModVoid.CRYSTAL_BLOCK.get().defaultBlockState();
    }
}
