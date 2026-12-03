package com.abdur.createmodaddons;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Applies lightweight GPU/CPU-friendly configuration defaults on first client launch
 * so low-end PCs and integrated GPUs run the 26-mod bundle smoothly without manual setup.
 */
public final class LitePerformanceHelper {
    private static final Logger LOGGER = LoggerFactory.getLogger("CreateModAddons-Lite");
    private static final String MARKER_FILE = "createmodaddons-lite-v1.marker";

    private LitePerformanceHelper() {
    }

    public static boolean isFirstRunPending() {
        return !Files.exists(FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE));
    }

    /**
     * Runs early during Mixin initialization (before Vortex Engine & ModConfigs load)
     * on the client side only. Never runs again once the marker file is written.
     */
    public static void applyEarlyConfigDefaultsIfFirstRun() {
        if (!FMLLoader.getDist().isClient() || !isFirstRunPending()) {
            return;
        }
        try {
            Path configDir = FMLPaths.CONFIGDIR.get();
            Files.createDirectories(configDir);

            // Disable Vortex deferred shader/raycast lighting engine (major iGPU load)
            ensureConfigKeyValues(
                    configDir.resolve("create_submarine-vortex.toml"),
                    "[vortex]\n\tenabled = false\n[lights]\n\tlights = false\n\tlightResolution = \"QUARTER\"\n\tshadows = false\n\thaze = false\n\tbloom = false\n\tmaxLights = 16\n\tlightDistance = 16\n[mist]\n\tmist = false\n[styles]\n\twaterStyle = \"NONE\"\n",
                    orderedMap(
                            "enabled", "false",
                            "lights", "false",
                            "lightResolution", "\"QUARTER\"",
                            "shadows", "false",
                            "haze", "false",
                            "bloom", "false",
                            "maxLights", "16",
                            "lightDistance", "16",
                            "mist", "false",
                            "waterStyle", "\"NONE\""
                    )
            );
            disableVortexStartupFlag();

            ensureConfigKeyValues(
                    configDir.resolve("create_submarine-client.toml"),
                    "[client]\n\tdisableStartupScreens = true\n",
                    orderedMap("disableStartupScreens", "true")
            );

            ensureConfigKeyValues(
                    configDir.resolve("flywheel-client.toml"),
                    "backend = \"DEFAULT\"\nlimitUpdates = true\nworkerThreads = 2\n[flw_backends]\n\tlightSmoothness = \"FLAT\"\n",
                    orderedMap(
                            "limitUpdates", "true",
                            "workerThreads", "2",
                            "lightSmoothness", "\"FLAT\""
                    )
            );

            ensureConfigKeyValues(
                    configDir.resolve("sable-client.toml"),
                    "sub_level_dynamic_shading = false\nsub_level_water_occlusion = false\nsub_level_skylight_shadows = false\n",
                    orderedMap(
                            "sub_level_dynamic_shading", "false",
                            "sub_level_water_occlusion", "false",
                            "sub_level_skylight_shadows", "false"
                    )
            );

            ensureConfigKeyValues(
                    configDir.resolve("create-client.toml"),
                    "[client]\n\tfanParticleDensity = 0.25\n\tfilterItemRenderDistance = 6.0\n",
                    orderedMap(
                            "fanParticleDensity", "0.25",
                            "filterItemRenderDistance", "6.0"
                    )
            );

            ensureConfigKeyValues(
                    configDir.resolve("create_high_seas-client.toml"),
                    "[visual]\n\tsailSubdivisions = 2\n",
                    orderedMap("sailSubdivisions", "2")
            );

            ensureConfigKeyValues(
                    configDir.resolve("create_the_air_wars-client.toml"),
                    "[camera_monitor]\n\tdistant_horizons = false\n",
                    orderedMap("distant_horizons", "false")
            );

            ensureConfigKeyValues(
                    configDir.resolve("createpropulsion-client.toml"),
                    "[thrusterPlumes]\n\tveilLight = false\n\tparticlesPerTick = 2\n",
                    orderedMap(
                            "veilLight", "false",
                            "particlesPerTick", "2"
                    )
            );

            ensureSodiumDefaults(configDir.resolve("sodium-options.json"));
            ensureGameOptionsDefaults(FMLPaths.GAMEDIR.get().resolve("options.txt"));

            LOGGER.info("Prepared lightweight iGPU/low-end client config defaults for first launch.");
        } catch (Exception e) {
            LOGGER.warn("Could not pre-write lightweight client configs", e);
        }
    }

    public static void markFirstRunApplied() {
        try {
            Path marker = FMLPaths.CONFIGDIR.get().resolve(MARKER_FILE);
            Files.createDirectories(marker.getParent());
            Files.writeString(marker, "Applied lightweight client defaults (safe for integrated GPUs).\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Failed writing lite preset marker", e);
        }
    }

    private static void disableVortexStartupFlag() {
        try {
            Class<?> startupClass = Class.forName("com.maxenonyme.vortexengine.VortexStartup", false, LitePerformanceHelper.class.getClassLoader());
            Field enabledField = startupClass.getDeclaredField("enabled");
            enabledField.setAccessible(true);
            enabledField.set(null, Boolean.FALSE);
        } catch (Throwable ignored) {
            // create_submarine may not be on unit-test classpath or classloader yet; file write handles it.
        }
    }

    private static void ensureSodiumDefaults(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            String json = """
                    {
                      "quality": {
                        "weather_quality": "FAST",
                        "leaves_quality": "FAST",
                        "enable_vignette": false
                      },
                      "advanced": {
                        "cpu_render_ahead_limit": 2
                      },
                      "performance": {
                        "chunk_builder_threads": 2,
                        "animate_only_visible_textures": true,
                        "use_entity_culling": true,
                        "use_fog_occlusion": true,
                        "use_block_face_culling": true
                      }
                    }
                    """;
            Files.writeString(path, json, StandardCharsets.UTF_8);
            return;
        }
        String text = Files.readString(path, StandardCharsets.UTF_8);
        text = text.replace("\"weather_quality\": \"DEFAULT\"", "\"weather_quality\": \"FAST\"")
                .replace("\"leaves_quality\": \"DEFAULT\"", "\"leaves_quality\": \"FAST\"")
                .replace("\"enable_vignette\": true", "\"enable_vignette\": false")
                .replace("\"cpu_render_ahead_limit\": 3", "\"cpu_render_ahead_limit\": 2")
                .replace("\"chunk_builder_threads\": 0", "\"chunk_builder_threads\": 2");
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

    private static void ensureGameOptionsDefaults(Path optionsPath) throws IOException {
        Map<String, String> desired = orderedMap(
                "maxFps", "60",
                "enableVsync", "false",
                "renderDistance", "8",
                "simulationDistance", "6",
                "mipmapLevels", "1",
                "biomeBlendRadius", "1",
                "entityDistanceScaling", "0.75",
                "particles", "1",
                "graphicsMode", "0",
                "renderClouds", "\"fast\""
        );
        if (!Files.isRegularFile(optionsPath)) {
            StringBuilder sb = new StringBuilder();
            desired.forEach((k, v) -> sb.append(k).append(':').append(v).append('\n'));
            Files.writeString(optionsPath, sb.toString(), StandardCharsets.UTF_8);
            return;
        }
        List<String> lines = Files.readAllLines(optionsPath, StandardCharsets.UTF_8);
        Map<String, Integer> indexByKey = new LinkedHashMap<>();
        for (int i = 0; i < lines.size(); i++) {
            int colon = lines.get(i).indexOf(':');
            if (colon > 0) {
                indexByKey.put(lines.get(i).substring(0, colon), i);
            }
        }
        for (Map.Entry<String, String> entry : desired.entrySet()) {
            Integer idx = indexByKey.get(entry.getKey());
            String replacement = entry.getKey() + ":" + entry.getValue();
            if (idx != null) {
                lines.set(idx, replacement);
            } else {
                lines.add(replacement);
            }
        }
        Files.write(optionsPath, lines, StandardCharsets.UTF_8);
    }

    private static void ensureConfigKeyValues(Path path, String defaultContent, Map<String, String> updates) throws IOException {
        if (!Files.isRegularFile(path)) {
            Files.writeString(path, defaultContent, StandardCharsets.UTF_8);
            return;
        }
        String content = Files.readString(path, StandardCharsets.UTF_8);
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            Pattern pattern = Pattern.compile("(?m)^(\\s*" + Pattern.quote(entry.getKey()) + "\\s*=\\s*).*$");
            Matcher matcher = pattern.matcher(content);
            if (matcher.find()) {
                content = matcher.replaceAll(Matcher.quoteReplacement(matcher.group(1) + entry.getValue()));
            }
        }
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    private static Map<String, String> orderedMap(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
