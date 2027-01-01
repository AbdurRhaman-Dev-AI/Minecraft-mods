package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.IceRarity;
import com.abdur.necromancy.overworld.Ornamental;
import com.mojang.datafixers.util.Pair;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The ornamental mod's own regions still hand much of their climate to plain vanilla land. Those places go to the mod's
 * nearest landscape instead; oceans, beaches, peaks and caves stay as they are.
 */
@Pseudo
@Mixin(targets = {
        "com.jinlan.moreornplants.worldgen.biome.OverworldBiomesRegion",
        "com.jinlan.moreornplants.worldgen.biome.SecondOverworldBiomesRegion",
        "com.jinlan.moreornplants.worldgen.biome.ThirdOverworldBiomesRegion"}, remap = false)
public class OrnamentalRegionMixin {
    @Unique
    private static final Map<ResourceKey<Biome>, String> necromancy$LAND = Map.ofEntries(
            Map.entry(Biomes.PLAINS, "miscanthus_fields"),
            Map.entry(Biomes.SUNFLOWER_PLAINS, "crops_green"),
            Map.entry(Biomes.FOREST, "colored_forest"),
            Map.entry(Biomes.BIRCH_FOREST, "ginkgo_forest"),
            Map.entry(Biomes.OLD_GROWTH_BIRCH_FOREST, "ginkgo_forest"),
            Map.entry(Biomes.DARK_FOREST, "sweetgum_woods"),
            Map.entry(Biomes.FLOWER_FOREST, "wisteria_valley"),
            Map.entry(Biomes.TAIGA, "evergreen_forest"),
            Map.entry(Biomes.OLD_GROWTH_PINE_TAIGA, "evergreen_forest"),
            Map.entry(Biomes.OLD_GROWTH_SPRUCE_TAIGA, "chinaberry_woods"),
            Map.entry(Biomes.SNOWY_TAIGA, "snow_woods"),
            Map.entry(Biomes.SNOWY_PLAINS, "snow_greets_spring"),
            Map.entry(Biomes.ICE_SPIKES, "handong_layue"),
            Map.entry(Biomes.MEADOW, "white_land"),
            Map.entry(Biomes.CHERRY_GROVE, "pink_land"),
            Map.entry(Biomes.JUNGLE, "the_land_of_abundance"),
            Map.entry(Biomes.BAMBOO_JUNGLE, "the_land_of_abundance"),
            Map.entry(Biomes.SPARSE_JUNGLE, "ten_mile_gallery"),
            Map.entry(Biomes.SWAMP, "yunmeng_marsh"),
            Map.entry(Biomes.MANGROVE_SWAMP, "yunmeng_marsh"),
            Map.entry(Biomes.SAVANNA, "wutong_forest"),
            Map.entry(Biomes.SAVANNA_PLATEAU, "the_apricot_spring_plateau"),
            Map.entry(Biomes.WINDSWEPT_HILLS, "mount_mei"),
            Map.entry(Biomes.WINDSWEPT_FOREST, "ten_mile_gallery"),
            Map.entry(Biomes.WINDSWEPT_GRAVELLY_HILLS, "mount_mei"),
            Map.entry(Biomes.WINDSWEPT_SAVANNA, "red_highlands"),
            Map.entry(Biomes.GROVE, "jiangtian_muxue"),
            Map.entry(Biomes.SNOWY_SLOPES, "jiangtian_muxue"),
            Map.entry(Biomes.DESERT, "gold_country"),
            Map.entry(Biomes.BADLANDS, "red_highlands"),
            Map.entry(Biomes.ERODED_BADLANDS, "red_highlands"),
            Map.entry(Biomes.WOODED_BADLANDS, "red_highlands"),
            Map.entry(Biomes.RIVER, "spring_river"));

    @ModifyVariable(method = "addBiomes", at = @At("HEAD"), argsOnly = true, remap = false, require = 0)
    private Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> necromancy$ornamentalLand(
            Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> original) {
        return pair -> {
            Climate.ParameterPoint point = IceRarity.tightenFrozenBand(pair.getFirst());
            String path = necromancy$LAND.get(pair.getSecond());
            original.accept(Pair.of(point, path == null ? pair.getSecond() :
                    ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(Ornamental.ID, path))));
        };
    }
}
