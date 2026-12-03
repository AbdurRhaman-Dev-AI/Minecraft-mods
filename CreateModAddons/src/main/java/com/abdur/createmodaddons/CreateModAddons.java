package com.abdur.createmodaddons;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModFileInfo;

import java.nio.file.FileSystems;
import java.nio.file.Path;

/**
 * Entry point and runtime compatibility/performance helpers for the Create Mod Addons bundle.
 */
@Mod(CreateModAddons.MOD_ID)
public class CreateModAddons {
    public static final String MOD_ID = "createmodaddons";

    public CreateModAddons(IEventBus modEventBus) {
        if (FMLLoader.getDist().isClient()) {
            ClientOptionsTuner.register(modEventBus);
        }
    }

    /**
     * Resolves virtual JarInJar mod paths back to the outer bundle JAR on the default filesystem
     * when callers require a real parent directory (e.g. Xaero's Minimap legacy folder lookup).
     */
    public static Path resolveOuterBundlePath(Path candidate) {
        if (candidate == null) {
            return null;
        }
        if (candidate.getFileSystem() != FileSystems.getDefault() || candidate.toAbsolutePath().getParent() == null) {
            ModFileInfo outer = LoadingModList.get().getModFileById(MOD_ID);
            if (outer != null) {
                return outer.getFile().getFilePath();
            }
        }
        return candidate;
    }
}
