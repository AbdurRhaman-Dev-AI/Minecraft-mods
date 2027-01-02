package com.abdur.lastremains.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common (server-authoritative) and client configuration for Last Remains.
 * All getters safely return validated defaults if read before configs finish loading
 * (for example, inside unit tests).
 */
public final class CorpseConfig {
    public enum AccessMode {
        OWNER_ONLY,
        TEAM_OR_OWNER,
        OWNER_THEN_PUBLIC,
        PUBLIC
    }

    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    private static final ModConfigSpec.BooleanValue ENABLED;
    private static final ModConfigSpec.IntValue LOOT_PROTECTION_SECONDS;
    private static final ModConfigSpec.EnumValue<AccessMode> ACCESS_MODE;
    private static final ModConfigSpec.IntValue CORPSE_LIFETIME_MINUTES;
    private static final ModConfigSpec.IntValue DECAY_STAGE_2_MINUTES;
    private static final ModConfigSpec.IntValue DECAY_STAGE_3_MINUTES;
    private static final ModConfigSpec.BooleanValue GRAVE_CONVERSION_ENABLED;
    private static final ModConfigSpec.BooleanValue BURIAL_ENABLED;
    private static final ModConfigSpec.BooleanValue SPAWN_ON_EMPTY_INVENTORY;
    private static final ModConfigSpec.IntValue AUTO_DESPAWN_EMPTY_SECONDS;
    private static final ModConfigSpec.BooleanValue SAFE_PLACEMENT_ENABLED;
    private static final ModConfigSpec.BooleanValue FLOAT_ON_FLUIDS;
    private static final ModConfigSpec.BooleanValue NOTIFY_COORDS_ON_DEATH;

    private static final ModConfigSpec.BooleanValue DEATH_ANIMATION_ENABLED;
    private static final ModConfigSpec.BooleanValue RANDOM_POSES_ENABLED;
    private static final ModConfigSpec.BooleanValue ARMOR_RENDERING_ENABLED;
    private static final ModConfigSpec.BooleanValue ANIMATED_SOUL_ENABLED;
    private static final ModConfigSpec.BooleanValue SOUL_RUNE_CIRCLE_ENABLED;
    private static final ModConfigSpec.BooleanValue SOUL_MIST_BEAM_ENABLED;
    private static final ModConfigSpec.BooleanValue SOUL_AMBIENT_SOUND_ENABLED;
    private static final ModConfigSpec.BooleanValue SOUL_PARTICLES_ENABLED;
    private static final ModConfigSpec.IntValue SOUL_PARTICLE_INTERVAL_TICKS;

    static {
        ModConfigSpec.Builder common = new ModConfigSpec.Builder();
        common.push("general");
        ENABLED = common.comment("Master toggle for the player corpse system.")
                .define("enabled", true);
        SPAWN_ON_EMPTY_INVENTORY = common.comment("Spawn a corpse even if the player died with zero items.")
                .define("spawnOnEmptyInventory", false);
        SAFE_PLACEMENT_ENABLED = common.comment("Clamp corpses out of the void, lava, and mid-air onto safe nearby ground.")
                .define("safePlacementEnabled", true);
        FLOAT_ON_FLUIDS = common.comment("Float corpses safely on water and hover above lava so bodies and items never drown, sink, or burn.")
                .define("floatOnFluids", true);
        NOTIFY_COORDS_ON_DEATH = common.comment("Send the player their exact death coordinates and dimension in chat.")
                .define("notifyCoordinatesOnDeath", true);
        RANDOM_POSES_ENABLED = common.comment("Use one of 5 random death poses. When false, always uses BACK_DEATH.")
                .define("randomPosesEnabled", true);
        AUTO_DESPAWN_EMPTY_SECONDS = common.comment("Seconds after becoming empty before a corpse fades away (0 = stay until buried or expired).")
                .defineInRange("autoDespawnEmptySeconds", 0, 0, 3600);
        common.pop();

        common.push("protection");
        ACCESS_MODE = common.comment("Who can loot a corpse/grave: OWNER_ONLY, TEAM_OR_OWNER, OWNER_THEN_PUBLIC, or PUBLIC.")
                .defineEnum("accessMode", AccessMode.OWNER_THEN_PUBLIC);
        LOOT_PROTECTION_SECONDS = common.comment("Protection duration in seconds before OWNER_THEN_PUBLIC unlocks for others (default: 300 = 5 minutes).")
                .defineInRange("lootProtectionSeconds", 300, 0, 86400);
        common.pop();

        common.push("decay_and_grave");
        DECAY_STAGE_2_MINUTES = common.comment("Minutes after death when the corpse enters Stage 2 (Decayed Body).")
                .defineInRange("decayStage2Minutes", 20, 1, 10080);
        DECAY_STAGE_3_MINUTES = common.comment("Minutes after death when the corpse enters Stage 3 (Skeleton Remains).")
                .defineInRange("decayStage3Minutes", 40, 1, 10080);
        CORPSE_LIFETIME_MINUTES = common.comment("Minutes after death before the corpse converts into a persistent grave (when graveConversionEnabled is true).")
                .defineInRange("corpseLifetimeMinutes", 60, 1, 10080);
        GRAVE_CONVERSION_ENABLED = common.comment("Automatically convert expired corpses into persistent graves (default: false so the body and floating animated soul remain until manually buried).")
                .define("graveConversionEnabled", false);
        BURIAL_ENABLED = common.comment("Allow players to bury a corpse into a grave using a shovel or the Bury button.")
                .define("burialEnabled", true);
        common.pop();
        COMMON_SPEC = common.build();

        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        client.push("visuals");
        DEATH_ANIMATION_ENABLED = client.comment("Play the short falling/settling animation when a corpse spawns.")
                .define("deathAnimationEnabled", true);
        ARMOR_RENDERING_ENABLED = client.comment("Render equipped armor layers on the corpse (supports dyed leather armor).")
                .define("armorRenderingEnabled", true);
        ANIMATED_SOUL_ENABLED = client.comment("Render the glowing 3D animated floating soul spirit, swirling ribbons, and orbiting wisps above unburied corpses.")
                .define("animatedSoulEnabled", true);
        SOUL_RUNE_CIRCLE_ENABLED = client.comment("Render the slowly rotating glowing cyan pixel rune circle beneath unburied corpses.")
                .define("soulRuneCircleEnabled", true);
        SOUL_MIST_BEAM_ENABLED = client.comment("Render a subtle vertical translucent cyan mist column above corpses that still hold items.")
                .define("soulMistBeamEnabled", true);
        SOUL_AMBIENT_SOUND_ENABLED = client.comment("Play a very soft ethereal chime occasionally when standing near an unburied corpse.")
                .define("soulAmbientSoundEnabled", true);
        SOUL_PARTICLES_ENABLED = client.comment("Spawn subtle floating soul marker particles above corpses.")
                .define("soulParticlesEnabled", true);
        SOUL_PARTICLE_INTERVAL_TICKS = client.comment("Ticks between soul marker particles (higher = lighter on FPS).")
                .defineInRange("soulParticleIntervalTicks", 12, 4, 100);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    private CorpseConfig() {
    }

    public static boolean isEnabled() {
        return COMMON_SPEC.isLoaded() ? ENABLED.get() : true;
    }

    public static int getLootProtectionSeconds() {
        return COMMON_SPEC.isLoaded() ? LOOT_PROTECTION_SECONDS.get() : 300;
    }

    public static AccessMode getAccessMode() {
        return COMMON_SPEC.isLoaded() ? ACCESS_MODE.get() : AccessMode.OWNER_THEN_PUBLIC;
    }

    public static int getCorpseLifetimeMinutes() {
        int stage3 = getDecayStage3Minutes();
        int raw = COMMON_SPEC.isLoaded() ? CORPSE_LIFETIME_MINUTES.get() : 60;
        return Math.max(raw, stage3);
    }

    public static int getDecayStage2Minutes() {
        return COMMON_SPEC.isLoaded() ? DECAY_STAGE_2_MINUTES.get() : 20;
    }

    public static int getDecayStage3Minutes() {
        int stage2 = getDecayStage2Minutes();
        int raw = COMMON_SPEC.isLoaded() ? DECAY_STAGE_3_MINUTES.get() : 40;
        return Math.max(raw, stage2);
    }

    public static boolean isGraveConversionEnabled() {
        return COMMON_SPEC.isLoaded() ? GRAVE_CONVERSION_ENABLED.get() : false;
    }

    public static boolean isBurialEnabled() {
        return COMMON_SPEC.isLoaded() ? BURIAL_ENABLED.get() : true;
    }

    public static boolean isSpawnOnEmptyInventory() {
        return COMMON_SPEC.isLoaded() ? SPAWN_ON_EMPTY_INVENTORY.get() : false;
    }

    public static int getAutoDespawnEmptySeconds() {
        return COMMON_SPEC.isLoaded() ? AUTO_DESPAWN_EMPTY_SECONDS.get() : 0;
    }

    public static boolean isSafePlacementEnabled() {
        return COMMON_SPEC.isLoaded() ? SAFE_PLACEMENT_ENABLED.get() : true;
    }

    public static boolean isFloatOnFluidsEnabled() {
        return COMMON_SPEC.isLoaded() ? FLOAT_ON_FLUIDS.get() : true;
    }

    public static boolean isNotifyCoordsOnDeath() {
        return COMMON_SPEC.isLoaded() ? NOTIFY_COORDS_ON_DEATH.get() : true;
    }

    public static boolean isDeathAnimationEnabled() {
        return CLIENT_SPEC.isLoaded() ? DEATH_ANIMATION_ENABLED.get() : true;
    }

    public static boolean isRandomPosesEnabled() {
        return COMMON_SPEC.isLoaded() ? RANDOM_POSES_ENABLED.get() : true;
    }

    public static boolean isArmorRenderingEnabled() {
        return CLIENT_SPEC.isLoaded() ? ARMOR_RENDERING_ENABLED.get() : true;
    }

    public static boolean isAnimatedSoulEnabled() {
        return CLIENT_SPEC.isLoaded() ? ANIMATED_SOUL_ENABLED.get() : true;
    }

    public static boolean isSoulRuneCircleEnabled() {
        return CLIENT_SPEC.isLoaded() ? SOUL_RUNE_CIRCLE_ENABLED.get() : true;
    }

    public static boolean isSoulMistBeamEnabled() {
        return CLIENT_SPEC.isLoaded() ? SOUL_MIST_BEAM_ENABLED.get() : true;
    }

    public static boolean isSoulAmbientSoundEnabled() {
        return CLIENT_SPEC.isLoaded() ? SOUL_AMBIENT_SOUND_ENABLED.get() : true;
    }

    public static boolean isSoulParticlesEnabled() {
        return CLIENT_SPEC.isLoaded() ? SOUL_PARTICLES_ENABLED.get() : true;
    }

    public static int getSoulParticleIntervalTicks() {
        return CLIENT_SPEC.isLoaded() ? SOUL_PARTICLE_INTERVAL_TICKS.get() : 12;
    }
}
