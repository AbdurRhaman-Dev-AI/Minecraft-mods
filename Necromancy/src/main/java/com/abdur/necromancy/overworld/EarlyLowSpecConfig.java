package com.abdur.necromancy.overworld;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Pure file-only low-spec config tuner with ZERO {@code net.minecraft.client.*} imports,
 * safe to call from Mixin bootstrap and from dedicated servers. Never creates stub configs
 * for uninstalled mods and safely handles multiline TOML arrays.
 */
public final class EarlyLowSpecConfig {
    private static final Logger LOGGER = LogManager.getLogger("BrokenSeal/LowSpecConfig");
    public static final String MARKER_FILE = "broken-seal-lite-v6.marker";
    public static final String BUSHY_TREES_PACK_ID = "mod/necromancy:resourcepacks/bushy_trees";
    private static final Gson PRETTY_GSON = new GsonBuilder().setPrettyPrinting().create();

    private EarlyLowSpecConfig() {
    }

    public static boolean isLowRamJvm() {
        return Runtime.getRuntime().maxMemory() <= 4_300_000_000L;
    }

    public static boolean isFirstRunPending() {
        return !Files.exists(FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE));
    }

    private static boolean hasMod(String modId) {
        return FMLLoader.getLoadingModList().getModFileById(modId) != null;
    }

    public static void applyEarlyIfFirstRun() {
        if (!isFirstRunPending()) {
            return;
        }
        applyCommonDefaults();
        if (FMLLoader.getDist().isClient()) {
            applyClientConfigDefaults(isLowRamJvm());
        }
    }

    /** Safe on BOTH client and dedicated servers. */
    public static void applyCommonDefaults() {
        Path cfg = FMLPaths.CONFIGDIR.get();
        if (hasMod("aquamirae")) {
            updateTomlKey(cfg.resolve("obscuria/aquamirae-common.toml"),
                    "ice_maze_biomes", "[\"minecraft:deep_frozen_ocean\"]");
        }
        if (hasMod("ferritecore")) {
            updateTomlKey(cfg.resolve("ferritecore-mixin.toml"), "compactFastMap", "true");
        }
        updateTomlKey(cfg.resolve("fml.toml"), "maxThreads", "4");
    }

    /** Tunes client mod configs for 8 GB RAM / integrated GPU PCs (only for installed mods). */
    public static void applyClientConfigDefaults(boolean lowRam) {
        Path cfg = FMLPaths.CONFIGDIR.get();
        try {
            Files.createDirectories(cfg);
        } catch (IOException e) {
            LOGGER.warn("Could not create config directory for low-spec tuning", e);
            return;
        }

        if (hasMod("ferritecore")) {
            updateTomlKey(cfg.resolve("ferritecore-mixin.toml"), "compactFastMap", "true");
        }
        if (hasMod("sodium")) {
            tuneSodium(cfg.resolve("sodium-options.json"), lowRam);
        }
        if (hasMod("immediatelyfast")) {
            updateJsonIfExists(cfg.resolve("immediatelyfast.json"), root -> {
                root.addProperty("font_atlas_resizing", true);
                root.addProperty("hud_batching", true);
                root.addProperty("fast_text_lookup", true);
                root.addProperty("fast_buffer_upload", true);
                root.addProperty("experimental_sign_text_buffering", true);
            });
        }
        if (hasMod("entityculling")) {
            updateJsonIfExists(cfg.resolve("entityculling.json"), root -> {
                root.addProperty("tracingDistance", lowRam ? 48 : 64);
                root.addProperty("sleepDelay", 15);
                root.addProperty("hitboxLimit", 50);
                root.addProperty("tickCulling", true);
            });
        }
        if (hasMod("jei")) {
            // Saves ~80-150 MB of suffix-tree heap on large modpacks
            updateIniKey(cfg.resolve("jei/client/jei-client.ini"), "tooltipSearchMode", "REQUIRE_PREFIX");
        }
        if (hasMod("xaerominimap")) {
            Path xaeroCfg = cfg.resolve("xaero/minimap/profiles/default.cfg");
            updateIniKey(xaeroCfg, "minimap_terrain_depth", "false");
            updateIniKey(xaeroCfg, "minimap_terrain_slopes", "0");
            updateIniKey(xaeroCfg, "minimap_display_flowers", "false");
            updateIniKey(xaeroCfg, "minimap_biome_blending", "false");
            updateIniKey(xaeroCfg, "minimap_anti_aliasing", "false");
            updateIniKey(xaeroCfg, "minimap_block_transparency", "false");
        }
        if (hasMod("flywheel") || hasMod("create")) {
            Path fw = cfg.resolve("flywheel-client.toml");
            updateTomlKey(fw, "limitUpdates", "true");
            updateTomlKey(fw, "workerThreads", lowRam ? "1" : "2");
            updateTomlKey(fw, "lightSmoothness", "\"FLAT\"");
        }
        if (hasMod("sable")) {
            Path sb = cfg.resolve("sable-client.toml");
            updateTomlKey(sb, "sub_level_dynamic_shading", "false");
            updateTomlKey(sb, "sub_level_water_occlusion", "false");
            updateTomlKey(sb, "sub_level_skylight_shadows", "false");
        }
        if (hasMod("iris")) {
            tuneIris(cfg.resolve("iris.properties"));
        }
        if (hasMod("wover")) {
            updateJsonIfExists(cfg.resolve("wover/client.json"), root ->
                    ensureObj(root, "general").addProperty("check_for_new_versions", false));
            updateJsonIfExists(cfg.resolve("wover/main.json"), root ->
                    ensureObj(root, "log").addProperty("verbose", false));
        }
        Path vortex = cfg.resolve("create_submarine-vortex.toml");
        updateTomlKey(vortex, "enabled", "false");
        updateTomlKey(vortex, "lights", "false");
        updateTomlKey(vortex, "shadows", "false");
        updateTomlKey(vortex, "bloom", "false");
        updateTomlKey(vortex, "mist", "false");
        updateTomlKey(vortex, "haze", "false");
        updateTomlKey(cfg.resolve("fml.toml"), "maxThreads", "4");
        Path optionsFile = FMLPaths.GAMEDIR.get().resolve("options.txt");
        setOptionKey(optionsFile, "syncChunkWrites", "false");
        enableBuiltInPackInOptions(optionsFile, BUSHY_TREES_PACK_ID);
    }

    /** Updates an existing {@code key:value} line in {@code options.txt} without touching other settings. */
    public static boolean setOptionKey(Path optionsFile, String key, String value) {
        try {
            if (!Files.exists(optionsFile)) {
                return false;
            }
            List<String> lines = Files.readAllLines(optionsFile, StandardCharsets.UTF_8);
            String prefix = key + ":";
            String target = prefix + value;
            boolean found = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).startsWith(prefix)) {
                    if (lines.get(i).equals(target)) {
                        return false;
                    }
                    lines.set(i, target);
                    found = true;
                    break;
                }
            }
            if (!found) {
                lines.add(target);
            }
            Files.write(optionsFile, lines, StandardCharsets.UTF_8);
            return true;
        } catch (IOException e) {
            LOGGER.warn("Could not set option {} in {}", key, optionsFile, e);
            return false;
        }
    }

    /**
     * Appends {@code packId} to the {@code resourcePacks:[...]} line in {@code options.txt}
     * once (idempotent) so players upgrading from earlier versions get the built-in pack
     * enabled automatically without overriding future manual toggles.
     */
    public static boolean enableBuiltInPackInOptions(Path optionsFile, String packId) {
        try {
            if (!Files.exists(optionsFile)) {
                return false;
            }
            List<String> lines = Files.readAllLines(optionsFile, StandardCharsets.UTF_8);
            boolean found = false;
            boolean changed = false;
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                if (!line.startsWith("resourcePacks:")) {
                    continue;
                }
                found = true;
                String jsonPart = line.substring("resourcePacks:".length()).trim();
                JsonElement parsed = JsonParser.parseString(jsonPart);
                if (!parsed.isJsonArray()) {
                    return false;
                }
                JsonArray arr = parsed.getAsJsonArray();
                for (JsonElement el : arr) {
                    if (el.isJsonPrimitive() && packId.equals(el.getAsString())) {
                        return false;
                    }
                }
                arr.add(packId);
                lines.set(i, "resourcePacks:" + arr);
                changed = true;
                break;
            }
            if (!found) {
                JsonArray arr = new JsonArray();
                arr.add("vanilla");
                arr.add(packId);
                lines.add("resourcePacks:" + arr);
                changed = true;
            }
            if (changed) {
                Files.write(optionsFile, lines, StandardCharsets.UTF_8);
                return true;
            }
            return false;
        } catch (RuntimeException | IOException e) {
            LOGGER.warn("Could not enable built-in pack {} in {}", packId, optionsFile, e);
            return false;
        }
    }

    public static void writeMarker() {
        try {
            Path marker = FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE);
            Files.createDirectories(marker.getParent());
            Files.writeString(marker,
                    "Applied Broken Seal low-spec defaults v6 (low-RAM commit & atlas safe + Vortex off + FML threads 4 + async chunk writes + zero menu blur + light Xaero + Bushy Trees).\n",
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Could not write marker {}", MARKER_FILE, e);
        }
    }

    private static void tuneSodium(Path file, boolean lowRam) {
        updateJsonIfExists(file, root -> {
            JsonObject quality = ensureObj(root, "quality");
            quality.addProperty("weather_quality", "FAST");
            quality.addProperty("leaves_quality", "FANCY");
            quality.addProperty("enable_vignette", false);

            JsonObject adv = ensureObj(root, "advanced");
            adv.addProperty("use_advanced_staging_buffers", !lowRam);
            adv.addProperty("cpu_render_ahead_limit", lowRam ? 1 : 2);

            JsonObject perf = ensureObj(root, "performance");
            perf.addProperty("chunk_builder_threads", lowRam ? 1 : 2);
            perf.addProperty("chunk_build_defer_mode", "ALWAYS");
            perf.addProperty("animate_only_visible_textures", true);
            perf.addProperty("use_entity_culling", true);
            perf.addProperty("use_fog_occlusion", true);
            perf.addProperty("use_block_face_culling", true);
            // Disabled for stability on older Intel/AMD integrated GPU drivers
            perf.addProperty("use_no_error_g_l_context", false);
        });
    }

    private static void tuneIris(Path file) {
        try {
            if (!Files.exists(file)) {
                return;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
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

    /** Replaces a TOML key value safely, including multiline {@code [...]} arrays. */
    public static void updateTomlKey(Path file, String key, String value) {
        try {
            if (!Files.exists(file)) {
                return;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            // First handle multiline array syntax: key = [ ... ]
            Pattern multiArray = Pattern.compile("(?ms)^([ \\t]*" + Pattern.quote(key) + "[ \\t]*=[ \\t]*)\\[[^\\]]*\\]");
            Matcher ma = multiArray.matcher(text);
            if (ma.find()) {
                String updated = ma.replaceFirst(Matcher.quoteReplacement(ma.group(1) + value));
                if (!updated.equals(text)) {
                    Files.writeString(file, updated, StandardCharsets.UTF_8);
                }
                return;
            }
            Pattern single = Pattern.compile("(?m)^([ \\t]*" + Pattern.quote(key) + "[ \\t]*=[ \\t]*)([^\\r\\n]+)$");
            Matcher m = single.matcher(text);
            if (!m.find()) {
                return;
            }
            String rhs = m.group(2).trim();
            // Do not corrupt an unclosed multiline structure if somehow unmatched
            if (rhs.startsWith("[") && !rhs.contains("]")) {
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

    private static void updateIniKey(Path file, String key, String value) {
        try {
            if (!Files.exists(file)) {
                return;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            Pattern p = Pattern.compile("(?m)^([ \\t]*" + Pattern.quote(key) + "[ \\t]*[:=][ \\t]*)([^\\r\\n]+)$");
            Matcher m = p.matcher(text);
            if (!m.find()) {
                return;
            }
            String updated = m.replaceFirst(Matcher.quoteReplacement(m.group(1) + value));
            if (!updated.equals(text)) {
                Files.writeString(file, updated, StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not tune INI key {} in {}", key, file, e);
        }
    }

    private static void updateJsonIfExists(Path file, Consumer<JsonObject> mutator) {
        try {
            if (!Files.exists(file)) {
                return;
            }
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonObject root = JsonParser.parseString(raw).getAsJsonObject();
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
