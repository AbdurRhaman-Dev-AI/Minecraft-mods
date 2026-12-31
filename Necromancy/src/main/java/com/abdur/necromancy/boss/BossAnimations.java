package com.abdur.necromancy.boss;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Which animations a boss model really has. A missing file or name is not an error: the boss just uses a simpler one. */
public final class BossAnimations {
    private static final Map<String, Set<String>> FOUND = new ConcurrentHashMap<>();

    private BossAnimations() {
    }

    public static Set<String> of(String boss) {
        return FOUND.computeIfAbsent(boss, BossAnimations::read);
    }

    public static boolean has(String boss, String name) {
        return of(boss).contains(name);
    }

    /** The wanted animation, or the plain cast or attack, or null when there is nothing to play. */
    public static String pick(String boss, String wanted) {
        for (String name : new String[] {wanted, "cast", "attack"})
            if (has(boss, name))
                return name;
        return null;
    }

    private static Set<String> read(String boss) {
        // Every level has its own model file, all with the same animation names
        String path = "/assets/necromancy/animations/entity/" + boss + "_basic.animation.json";
        try (InputStream in = BossAnimations.class.getResourceAsStream(path)) {
            if (in == null)
                return Set.of();
            JsonObject all = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("animations");
            String prefix = "animation." + boss + "_basic.";
            return all.keySet().stream().filter(k -> k.startsWith(prefix)).map(k -> k.substring(prefix.length())).collect(java.util.stream.Collectors.toUnmodifiableSet());
        } catch (Exception broken) {
            return Set.of();
        }
    }
}
