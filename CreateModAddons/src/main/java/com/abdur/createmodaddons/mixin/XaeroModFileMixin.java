package com.abdur.createmodaddons.mixin;

import com.abdur.createmodaddons.CreateModAddons;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

/**
 * Prevents Xaero's Minimap from throwing NullPointerException when loaded via JarInJar
 * where ModFile.getFilePath().toFile().toPath().getParent() is null.
 */
@Pseudo
@Mixin(targets = "xaero.common.platform.services.NeoForgePlatformHelper", remap = false)
public class XaeroModFileMixin {
    @Inject(method = "getModFile(Ljava/lang/String;)Ljava/nio/file/Path;", at = @At("RETURN"), cancellable = true, remap = false)
    private void createmodaddons$resolveOuterModFile(String modId, CallbackInfoReturnable<Path> cir) {
        Path resolved = CreateModAddons.resolveOuterBundlePath(cir.getReturnValue());
        if (resolved != cir.getReturnValue()) {
            cir.setReturnValue(resolved);
        }
    }
}
