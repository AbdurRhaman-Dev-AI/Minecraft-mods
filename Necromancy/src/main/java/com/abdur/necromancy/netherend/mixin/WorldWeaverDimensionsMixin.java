package com.abdur.necromancy.netherend.mixin;

import com.abdur.necromancy.netherend.Companions;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * WorldWeaver (the library under BetterEnd and BetterNether) swaps its own generator into the Nether and the End of
 * every world. Those two keep the generator the world was made with when another mod owns them.
 */
@Pseudo
@Mixin(targets = "org.betterx.wover.generator.impl.chunkgenerator.WorldGeneratorConfigImpl", remap = false)
public class WorldWeaverDimensionsMixin {
    @Inject(method = "enforceBetterXNetherAndEnd", at = @At("RETURN"), cancellable = true, remap = false)
    private static void necromancy$keepOwners(RegistryAccess access, Map<ResourceKey<LevelStem>, ChunkGenerator> selected,
            CallbackInfoReturnable<Map<ResourceKey<LevelStem>, ChunkGenerator>> cir) {
        Map<ResourceKey<LevelStem>, ChunkGenerator> result = new HashMap<>(cir.getReturnValue());
        if (Companions.stellarity() && selected.containsKey(LevelStem.END))
            result.put(LevelStem.END, selected.get(LevelStem.END));
        if (Companions.azazel() && selected.containsKey(LevelStem.NETHER))
            result.put(LevelStem.NETHER, selected.get(LevelStem.NETHER));
        cir.setReturnValue(result);
    }
}
