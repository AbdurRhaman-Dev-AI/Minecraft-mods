package com.abdur.necromancy.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.ParticleStatus;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Applies safe, one-time low-spec defaults tailored for PCs with 8 GB RAM and integrated GPUs.
 * Respects any changes the player makes after the marker file is written.
 */
public final class LowSpecTuner {
    private static final Logger LOGGER = LogManager.getLogger("BrokenSeal/LowSpecTuner");
    private static final String MARKER_FILE = "broken-seal-lite-v2.marker";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private LowSpecTuner() {
    }

    public static boolean isFirstRunPending() {
        return !Files.exists(FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE));
    }

    public static void applyEarlyConfigDefaultsIfFirstRun() {
        if (!FMLLoader.getDist().isClient() || !isFirstRunPending()) {
            return;
        }
        Path cfg = FMLPaths.CONFIGDIR.get();
        try {
            Files.createDirectories(cfg);
        } catch (IOException e) {
            LOGGER.warn("Could not create config directory for low-spec tuning", e);
            return;
        }

        tuneFerriteCore(cfg.resolve("ferritecore-mixin.toml"));
        tuneSodium(cfg.resolve("sodium-options.json"));
        tuneImmediatelyFast(cfg.resolve("immediatelyfast.json"));
        tuneEntityCulling(cfg.resolve("entityculling.json"));
        tuneIris(cfg.resolve("iris.properties"));
        tuneWover(cfg.resolve("wover"));
        tuneFlywheel(cfg.resolve("flywheel-client.toml"));
        tuneSable(cfg.resolve("sable-client.toml"));
        tuneAquamirae(cfg.resolve("obscuria/aquamirae-common.toml"));
        LOGGER.info("Applied one-time low-spec config defaults for 8 GB RAM / integrated GPU systems");
    }

    public static void applyClientOptionsIfFirstRun() {
        if (!isFirstRunPending()) {
            return;
        }
        try {
            Minecraft mc = Minecraft.getInstance();
            Options opts = mc.options;
            if (opts != null) {
                boolean changed = false;
                if (opts.renderDistance().get() > 8) { opts.renderDistance().set(8); changed = true; }
                if (opts.simulationDistance().get() > 6) { opts.simulationDistance().set(6); changed = true; }
                if (opts.entityDistanceScaling().get() > 0.75D) { opts.entityDistanceScaling().set(0.75D); changed = true; }
                if (opts.mipmapLevels().get() > 1) { opts.mipmapLevels().set(1); changed = true; }
                if (opts.graphicsMode().get() != GraphicsStatus.FAST) { opts.graphicsMode().set(GraphicsStatus.FAST); changed = true; }
                if (opts.cloudStatus().get() == CloudStatus.FANCY) { opts.cloudStatus().set(CloudStatus.FAST); changed = true; }
                if (opts.particles().get() == ParticleStatus.ALL) { opts.particles().set(ParticleStatus.DECREASED); changed = true; }
                if (Boolean.TRUE.equals(opts.entityShadows().get())) { opts.entityShadows().set(false); changed = true; }
                if (opts.biomeBlendRadius().get() > 1) { opts.biomeBlendRadius().set(1); changed = true; }
                if (opts.framerateLimit().get() > 60) { opts.framerateLimit().set(60); changed = true; }
                if (Boolean.TRUE.equals(opts.enableVsync().get())) { opts.enableVsync().set(false); changed = true; }
                if (changed) {
                    opts.save();
                }
            }
            Path marker = FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE);
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "Applied Broken Seal low-spec defaults v2 (8 GB RAM / integrated GPU safe).\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            LOGGER.warn("Could not apply client low-spec options", t);
        }
    }

    private static void tuneFerriteCore(Path file) {
        updateTomlKey(file, "compactFastMap", "true");
    }

    private static void tuneFlywheel(Path file) {
        updateTomlKey(file, "limitUpdates", "true");
        updateTomlKey(file, "workerThreads", "2");
        updateTomlKey(file, "lightSmoothness", "\"FLAT\"");
    }

    private static void tuneSable(Path file) {
        updateTomlKey(file, "sub_level_dynamic_shading", "false");
        updateTomlKey(file, "sub_level_water_occlusion", "false");
        updateTomlKey(file, "sub_level_skylight_shadows", "false");
    }

    private static void tuneAquamirae(Path file) {
        updateTomlKey(file, "ice_maze_biomes", "[\"minecraft:deep_frozen_ocean\"]");
    }

    private static void tuneSodium(Path file) {
        updateJson(file, root -> {
            JsonObject quality = ensureObj(root, "quality");
            quality.addProperty("weather_quality", "FAST");
            quality.addProperty("leaves_quality", "FAST");
            quality.addProperty("enable_vignette", false);

            JsonObject adv = ensureObj(root, "advanced");
            adv.addProperty("cpu_render_ahead_limit", 2);

            JsonObject perf = ensureObj(root, "performance");
            perf.addProperty("chunk_builder_threads", 2);
            perf.addProperty("chunk_build_defer_mode", "ALWAYS");
            perf.addProperty("animate_only_visible_textures", true);
            perf.addProperty("use_entity_culling", true);
            perf.addProperty("use_fog_occlusion", true);
            perf.addProperty("use_block_face_culling", true);
            perf.addProperty("use_no_error_g_l_context", true);
        });
    }

    private static void tuneImmediatelyFast(Path file) {
        updateJson(file, root -> {
            root.addProperty("font_atlas_resizing", true);
            root.addProperty("hud_batching", true);
            root.addProperty("fast_text_lookup", true);
            root.addProperty("fast_buffer_upload", true);
            root.addProperty("experimental_sign_text_buffering", true);
        });
    }

    private static void tuneEntityCulling(Path file) {
        updateJson(file, root -> {
            root.addProperty("tracingDistance", 64);
            root.addProperty("sleepDelay", 10);
            root.addProperty("hitboxLimit", 50);
            root.addProperty("tickCulling", true);
        });
    }

    private static void tuneWover(Path dir) {
        updateJson(dir.resolve("client.json"), root -> {
            JsonObject general = ensureObj(root, "general");
            general.addProperty("check_for_new_versions", false);
        });
        updateJson(dir.resolve("main.json"), root -> {
            JsonObject log = ensureObj(root, "log");
            log.addProperty("verbose", false);
        });
    }

    private static void tuneIris(Path file) {
        try {
            if (!Files.exists(file)) {
                Files.writeString(file, "enableShaders=false\nshaderPack=\n", StandardCharsets.UTF_8);
                return;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            // Only disable shaders if player has NOT actively chosen a shader pack
            Matcher pack = Pattern.compile("(?m)^shaderPack=(.*)$").matcher(text);
            boolean hasPack = pack.find() && !pack.group(1).trim().isEmpty();
            if (!hasPack) {
                String updated = text.replaceAll("(?m)^enableShaders=.*$", "enableShaders=false");
                if (!updated.equals(text)) {
                    Files.writeString(file, updated, StandardCharsets.UTF_8);
                }
            }
        } catch (IOException e) {
            LOGGER.warn("Could not tune {}", file, e);
        }
    }

    private static void updateTomlKey(Path file, String key, String value) {
        try {
            if (!Files.exists(file)) {
                return;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            Pattern p = Pattern.compile("(?m)^(\\s*" + Pattern.quote(key) + "\\s*=\\s*)([^\\r\\n]+)$");
            Matcher m = p.matcher(text);
            if (!m.find()) {
                return;
            }
            String updated = m.replaceFirst(Matcher.quoteReplacement(m.group(1) + value));
            if (!updated.equals(text)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not tune TOML key {} in {}", key, file, e);
        }
    }

    private static void updateJson(Path file, java.util.function.Consumer<JsonObject> mutator) {
        try {
            JsonObject root;
            if (Files.exists(file)) {
                String raw = Files.readString(file, StandardCharsets.UTF_8);
                root = JsonParser.parseString(raw).getAsJsonObject();
            } else {
                Files.createDirectories(file.getParent());
                root = new JsonObject();
            }
            mutator.accept(root);
            Files.writeString(file, PRETTY_GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        } catch (Throwable t) {
            LOGGER.warn("Could not tune JSON {}", file, t);
        }
    }

    private static JsonObject ensureObj(JsonObject parent, String key) {
        if (parent.has(key) && parent.get(key).isJsonObject()) {
            return parent.getAsJsonObject(key);
        }
        JsonObject child = new JsonObject();
        parent.add(key, child);
        return child;
    }
}
