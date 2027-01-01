package com.abdur.necromancy.overworld;

import net.minecraft.world.level.biome.Climate;

/**
 * Narrows the Overworld frozen climate band from {@code [-1.0, -0.45]} to {@code [-1.0, -0.68]}
 * and expands the adjacent cool band down to {@code -0.68} with zero climate gaps.
 * Under Minecraft's temperature noise curve, this makes all Overworld ice &amp; snow biomes
 * roughly 2–3× rarer while keeping every biome and mob intact.
 */
public final class IceRarity {
    public static final long OLD_FROZEN_MAX = Climate.quantizeCoord(-0.45F);
    public static final long NEW_FROZEN_MAX = Climate.quantizeCoord(-0.68F);

    private IceRarity() {
    }

    public static Climate.ParameterPoint tightenFrozenBand(Climate.ParameterPoint point) {
        Climate.Parameter temp = point.temperature();
        if (temp.max() == OLD_FROZEN_MAX && temp.min() < NEW_FROZEN_MAX) {
            return withTemperature(point, temp.min(), NEW_FROZEN_MAX);
        }
        if (temp.min() == OLD_FROZEN_MAX && temp.max() > NEW_FROZEN_MAX) {
            return withTemperature(point, NEW_FROZEN_MAX, temp.max());
        }
        return point;
    }

    private static Climate.ParameterPoint withTemperature(Climate.ParameterPoint p, long min, long max) {
        return new Climate.ParameterPoint(
                new Climate.Parameter(min, max),
                p.humidity(),
                p.continentalness(),
                p.erosion(),
                p.depth(),
                p.weirdness(),
                p.offset()
        );
    }
}
