package com.abdur.necromancy.netherend.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * GodTech's arc reactor has a glass chamber but is registered as a solid cube, so the blocks around it lose their
 * faces and the world shows through. It must not hide its neighbours.
 */
@Mixin(BlockBehaviour.class)
public class ReactorOcclusionMixin {
    @Unique
    private static volatile Block necromancy$reactor;
    @Unique
    private static volatile boolean necromancy$done;
    @Unique
    private static final ResourceLocation necromancy$reactorId = ResourceLocation.fromNamespaceAndPath("godtechascension", "arc_reactor");

    @Inject(method = "getOcclusionShape", at = @At("HEAD"), cancellable = true)
    private void necromancy$openReactor(BlockState state, BlockGetter level, BlockPos pos,
            CallbackInfoReturnable<VoxelShape> cir) {
        if (!necromancy$done) {
            ModList mods = ModList.get();
            if (mods != null) {
                if (!mods.isLoaded("godtechascension")) {
                    necromancy$done = true;
                } else {
                    Block found = BuiltInRegistries.BLOCK.getOptional(necromancy$reactorId).orElse(null);
                    if (found != null) {
                        necromancy$reactor = found;
                        necromancy$done = true;
                    } else if (level != EmptyBlockGetter.INSTANCE) {
                        necromancy$done = true;
                    }
                }
            }
        }
        Block reactor = necromancy$reactor;
        if (reactor != null && (Object) this == reactor)
            cir.setReturnValue(Shapes.empty());
    }
}
