package com.abdur.necromancy.overworld;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** The optional Ornamental Plants mod: whether it is here, and its blocks by name. */
public final class Ornamental {
    public static final String ID = "more_orn_plants";

    private Ornamental() {
    }

    /** Its biomes only reach the world when TerraBlender is installed as well. */
    public static boolean shapesOverworld() {
        // The loading list, not ModList: vanilla builds its biome tables before ModList exists
        var mods = net.neoforged.fml.loading.LoadingModList.get();
        return mods.getModFileById(ID) != null && mods.getModFileById("terrablender") != null;
    }

    private static final java.util.Map<String, java.util.Optional<Block>> BLOCK_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    /** The mod's block in the place of this state, keeping its facing and the like; the state itself without the mod. */
    public static BlockState swap(BlockState original, String path) {
        Block block = BLOCK_CACHE.computeIfAbsent(path,
                p -> BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(ID, p))).orElse(null);
        return block == null ? original : block.withPropertiesOf(original);
    }
}
