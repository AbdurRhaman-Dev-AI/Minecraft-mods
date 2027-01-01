package com.abdur.necromancy.overworld.mixin;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Avoids building a large flat compound across cliffs or water. */
@Mixin(JigsawStructure.class)
public class OverworldSiteMixin {
    @Shadow @Final private Holder<StructureTemplatePool> startPool;

    @Inject(method = "findGenerationPoint", at = @At("RETURN"), cancellable = true)
    private void necromancy$checkSite(Structure.GenerationContext context,
                                     CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        var key = startPool.unwrapKey();
        if (key.isEmpty() || cir.getReturnValue().isEmpty()) return;
        String id = key.get().location().toString();
        boolean castle = id.equals("necromancy:overworld_castle");
        if (!castle && !id.equals("necromancy:overworld_village")) return;
        var center = cir.getReturnValue().get().position();
        int radius = castle ? 56 : 44;
        var generator = context.chunkGenerator();
        int baseline = center.getY() + 3;
        int maxDiff = castle ? 7 : 5;
        // Check outer 4 corners first for fast rejection, sampling each column once via getBaseColumn
        if (!flatEnough(generator, center.getX() - radius, center.getZ() - radius, baseline, maxDiff, context)
                || !flatEnough(generator, center.getX() + radius, center.getZ() - radius, baseline, maxDiff, context)
                || !flatEnough(generator, center.getX() - radius, center.getZ() + radius, baseline, maxDiff, context)
                || !flatEnough(generator, center.getX() + radius, center.getZ() + radius, baseline, maxDiff, context)) {
            cir.setReturnValue(Optional.empty());
            return;
        }
        for (int x = -radius; x <= radius; x += radius / 2) {
            for (int z = -radius; z <= radius; z += radius / 2) {
                if (Math.abs(x) == radius && Math.abs(z) == radius) continue;
                if (!flatEnough(generator, center.getX() + x, center.getZ() + z, baseline, maxDiff, context)) {
                    cir.setReturnValue(Optional.empty());
                    return;
                }
            }
        }
    }

    private static boolean flatEnough(net.minecraft.world.level.chunk.ChunkGenerator generator, int x, int z,
            int baseline, int maxDiff, Structure.GenerationContext context) {
        var col = generator.getBaseColumn(x, z, context.heightAccessor(), context.randomState());
        int minY = context.heightAccessor().getMinBuildHeight();
        int maxY = minY + context.heightAccessor().getHeight() - 1;
        int h = minY, floor = minY;
        boolean foundSurface = false;
        for (int y = maxY; y >= minY; y--) {
            if (!foundSurface && y < baseline - maxDiff - 2) {
                return false;
            }
            var state = col.getBlock(y);
            if (!state.isAir()) {
                if (!foundSurface) {
                    h = y + 1;
                    foundSurface = true;
                }
                if (state.getFluidState().isEmpty()) {
                    floor = y + 1;
                    break;
                }
            }
        }
        return h - floor <= 1 && Math.abs(h - baseline) <= maxDiff;
    }
}
