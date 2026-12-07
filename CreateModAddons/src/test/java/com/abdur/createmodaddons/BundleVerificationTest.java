package com.abdur.createmodaddons;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BundleVerificationTest {
    private static final Pattern MOD_ID_PATTERN = Pattern.compile("modId\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern PATH_PATTERN = Pattern.compile("\"path\"\\s*:\\s*\"([^\"]+)\"");

    @Test
    void stagedJarJarHasValidEntriesAndNoDuplicateModIds() throws IOException {
        Path jarJarRoot = Path.of("build/generated/bundleJarJar");
        Path metadataPath = jarJarRoot.resolve("META-INF/jarjar/metadata.json");
        assertTrue(Files.isRegularFile(metadataPath), "Expected prepared metadata.json at " + metadataPath);

        String metadataJson = Files.readString(metadataPath, StandardCharsets.UTF_8);
        Matcher pathMatcher = PATH_PATTERN.matcher(metadataJson);

        int entryCount = 0;
        Map<String, String> modIdOwners = new HashMap<>();

        while (pathMatcher.find()) {
            String relPath = pathMatcher.group(1);
            Path jarPath = jarJarRoot.resolve(relPath);
            assertTrue(Files.isRegularFile(jarPath), "Missing JarInJar archive: " + relPath);
            entryCount++;

            try (ZipFile zf = new ZipFile(jarPath.toFile())) {
                ZipEntry tomlEntry = zf.getEntry("META-INF/neoforge.mods.toml");
                if (tomlEntry == null) {
                    continue;
                }
                String toml = new String(zf.getInputStream(tomlEntry).readAllBytes(), StandardCharsets.UTF_8);
                String modsHeader = toml.split("\\[\\[dependencies")[0];
                String[] blocks = modsHeader.split("(?m)^\\[\\[mods\\]\\]");
                for (int i = 1; i < blocks.length; i++) {
                    String modBlock = blocks[i].split("(?m)^\\[")[0];
                    Matcher idMatcher = MOD_ID_PATTERN.matcher(modBlock);
                    if (idMatcher.find()) {
                        String modId = idMatcher.group(1);
                        String previousOwner = modIdOwners.putIfAbsent(modId, jarPath.getFileName().toString());
                        assertTrue(previousOwner == null,
                                "Duplicate modId '" + modId + "' between " + previousOwner + " and " + jarPath.getFileName());
                    }
                }
            }
        }

        assertEquals(37, entryCount, "Expected 37 JarInJar archives (32 mods + Sodium split into 6 entries)");
        for (String requiredMod : List.of(
                "create", "aeronautics_bundled", "sable", "sodium",
                "ferritecore", "entityculling", "immediatelyfast",
                "godtechascension", "simulatedcoasters", "tfmg", "jei", "xaerominimap",
                "geckolib", "create_flight_control", "aeronautics_utility_objects"
        )) {
            assertNotNull(modIdOwners.get(requiredMod), "Expected embedded modId: " + requiredMod);
        }
        assertFalse(modIdOwners.containsKey("createmodaddons"));
    }

    @Test
    void topLevelModTomlUsesJavaFmlWithMixin() throws IOException {
        Path tomlPath = Path.of("build/resources/main/META-INF/neoforge.mods.toml");
        assertTrue(Files.isRegularFile(tomlPath), "Missing processed neoforge.mods.toml at " + tomlPath);
        String content = Files.readString(tomlPath, StandardCharsets.UTF_8);
        assertTrue(content.contains("modLoader = \"javafml\""));
        assertTrue(content.contains("modId = \"createmodaddons\""));
        assertTrue(content.contains("displayName = \"Create Mod\""));
        assertTrue(content.contains("createmodaddons.mixins.json"));
    }
}
