package com.abdur.necromancy.overworld.mixin;

import com.abdur.necromancy.overworld.IceRarity;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reserves a narrow humidity band within existing temperate surface climate ranges. */
@Mixin(MultiNoiseBiomeSourceParameterList.class)
public class OverworldClimateMixin {
    @Shadow @Final @Mutable private Climate.ParameterList<Holder<Biome>> parameters;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void necromancy$floweringRegions(MultiNoiseBiomeSourceParameterList.Preset preset,
                                            HolderGetter<Biome> biomes, CallbackInfo ci) {
        if (!preset.equals(MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD)) return;
        // Always make Overworld ice/snow biomes 2-3x rarer (for both vanilla & ornamental regions)
        var tightened = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>(parameters.values().size());
        for (var entry : parameters.values()) {
            tightened.add(Pair.of(IceRarity.tightenFrozenBand(entry.getFirst()), entry.getSecond()));
        }
        parameters = new Climate.ParameterList<>(tightened);
        // The ornamental mod brings its own blossom country; ours only stands in when it is absent
        if (com.abdur.necromancy.overworld.Ornamental.shapesOverworld()) return;
        // While the vanilla lists are first assembled only vanilla biomes exist: asking for ours there leaves a dangling reference
        if (biomes.getClass().getName().startsWith("net.minecraft.core.RegistrySetBuilder")) return;
        var maple = biomes.get(ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("necromancy", "overworld_crimson_grove")));
        var sakura = biomes.get(ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("necromancy", "overworld_sakura_hills")));
        if (maple.isEmpty() || sakura.isEmpty()) return;
        var result = new ArrayList<Pair<Climate.ParameterPoint, Holder<Biome>>>();
        for (var entry : parameters.values()) {
            var p = entry.getFirst();
            var original = entry.getSecond();
            boolean red = original.is(Biomes.FOREST);
            boolean pink = original.is(Biomes.MEADOW);
            long min = p.humidity().min(), max = p.humidity().max();
            if ((!red && !pink) || max - min < 800) {
                result.add(entry);
                continue;
            }
            long cut = max - (max - min) / 7;
            result.add(Pair.of(withHumidity(p, min, cut - 1), original));
            result.add(Pair.of(withHumidity(p, cut, max), red ? maple.get() : sakura.get()));
        }
        parameters = new Climate.ParameterList<>(result);
    }

    private static Climate.ParameterPoint withHumidity(Climate.ParameterPoint p, long min, long max) {
        return new Climate.ParameterPoint(p.temperature(), new Climate.Parameter(min, max), p.continentalness(),
                p.erosion(), p.depth(), p.weirdness(), p.offset());
    }
}
