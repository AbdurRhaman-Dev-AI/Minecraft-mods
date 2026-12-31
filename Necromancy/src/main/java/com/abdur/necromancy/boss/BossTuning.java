package com.abdur.necromancy.boss;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The balance numbers of the four boss fights: change them here. BOSS_DESIGN.md is generated from this file by
 * scripts/build_boss_design.py, so run that after a change. Only the geometry of an attack (angles, spacing, rhythm) is
 * written in the ability itself.
 *
 * <p>Damage is in half hearts before armor. Distances are in blocks. Times in the ability table are in ticks
 * (20 ticks = 1 second), except the cooldown, which is in seconds.
 */
public final class BossTuning {
    /** Boss-wide numbers. Max health is {@code effectiveHealth * damageTaken} and must stay at or below 1024. */
    public record Stats(String id, float effectiveHealth, float damageTaken, double speed, double preferredRange) {
        public float maxHealth() {
            return effectiveHealth * damageTaken;
        }
    }

    public enum Tier {
        NORMAL, SPECIAL, ULTIMATE
    }

    /**
     * One ability.
     *
     * @param phase    first phase that may use it
     * @param cooldown seconds before it can be picked again
     * @param windup   ticks between the first warning and the first damage
     * @param min      the target must be at least this far away
     * @param max      and at most this far away
     * @param damage   per hit
     * @param size     main radius, half width or length, see the ability
     * @param duration ticks of the lasting part (zones, channels, statuses)
     * @param count    number of projectiles, waves or summons
     */
    public record Move(String id, Tier tier, int phase, int cooldown, int windup, double min, double max, float damage, double size, int duration, int count) {
        public int cooldownTicks() {
            return cooldown * 20;
        }

        /** How often it is picked compared to the others. */
        public int weight() {
            return switch (tier) {
                case NORMAL -> 10;
                case SPECIAL -> 6;
                case ULTIMATE -> 8;
            };
        }
    }

    // ------------------------------------------------------------------ fight rules
    /** Health of level 1, 2 and 3 as shown on the bar, and how hard each hits compared with the ability table. */
    public static final float[] LEVEL_HEALTH = {600, 800, 1100};
    public static final float[] LEVEL_DAMAGE = {1.3f, 1.5f, 1.7f};
    /** Every boss takes this many times its bar's blows to bring down, and more for each player beyond the first. */
    public static final float TOUGHNESS = 2, PER_EXTRA_FIGHTER = .7f;
    /** Bosses walk this much faster than the numbers below. */
    public static final double PACE = 1.3;
    /** An echo's share of its level's health and damage; ticks until the first one comes, and until a fallen one returns. */
    public static final float ECHO_HEALTH = .3f, ECHO_DAMAGE = .6f;
    public static final int ECHO_FIRST = 60, ECHO_RETURN = 160;
    /** Below this fraction the boss is enraged: shorter cooldowns and pauses, faster walking. Warnings never get shorter. */
    public static final float ENRAGE_AT = .15f, ENRAGE_COOLDOWN = .7f, ENRAGE_SPEED = 1.2f;
    /** Ticks a boss is untouchable while it changes phase. */
    public static final int TRANSFORM_TICKS = 70;
    /** Pause after an ability, by phase 1, 2, 3 (ticks). */
    public static final int[] PAUSE = {30, 22, 14};
    /** No two ultimates closer together than this, and no two special powers (ticks). */
    public static final int ULTIMATE_LOCKOUT = 45 * 20, SPECIAL_LOCKOUT = 8 * 20;
    /** One hit can take at most this much of the max health, so very strong weapons cannot skip the fight. */
    public static final float MAX_HIT_FRACTION = .05f;
    /** Damage multiplier while a boss is staggered (interrupted channel or missed execution) and its ticks. */
    public static final float STAGGER_DAMAGE = 1.25f;
    public static final int STAGGER_TICKS = 60;
    /** A rooted or frozen target cannot be caught again for this long after it gets free (ticks). */
    public static final int SNARE_IMMUNITY = 100;
    /** Radius of the arena around the boss: the widest attacks end here. */
    public static final double ARENA = 28;
    /** Players further than this are ignored. */
    public static final double FOLLOW_RANGE = 64;
    /** Without any target the boss heals this fraction per second after {@link #CALM_AFTER} ticks, never back past a phase. */
    public static final float CALM_HEAL = .02f;
    public static final int CALM_AFTER = 400;
    /** A target that is further than {@link #REPOSITION_RANGE} or hidden this many ticks makes the boss move to it. */
    public static final int REPOSITION_AFTER = 160;
    public static final double REPOSITION_RANGE = 34;
    /** Experience for bringing down each level. */
    public static final int[] LEVEL_EXPERIENCE = {200, 350, 1000};
    /** Most temporary blocks one boss keeps track of. */
    public static final int MAX_TEMP_BLOCKS = 2500;

    // ------------------------------------------------------------------ bosses
    public static final Stats FROST_QUEEN = new Stats("frost_queen", 1500, .6f, .24, 14);

    public static final Stats DEMON_GENERAL = new Stats("demon_general", 2000, .6f, .3, 5);

    // ------------------------------------------------------------------ summons: health, melee damage
    public static final float ICE_MIRROR_HEALTH = 30, ICE_MIRROR_DAMAGE = 6;
    public static final int MINION_LIFETIME = 90 * 20;

    private static final Map<String, Move> MOVES = new LinkedHashMap<>();

    private static final Map<String, Move> LATER = new LinkedHashMap<>();

    /** Numbers of a later act's boss, kept in that boss's own class. */
    static void define(Move move) {
        LATER.put(move.id(), move);
    }

    public static Move move(String id) {
        Move move = MOVES.getOrDefault(id, LATER.get(id));
        if (move == null)
            throw new IllegalArgumentException("No numbers for boss ability " + id);
        return move;
    }

    public static Collection<Move> moves() {
        return MOVES.values();
    }

    private static void normal(String id, int phase, int cooldown, int windup, double min, double max, float damage, double size, int duration, int count) {
        MOVES.put(id, new Move(id, Tier.NORMAL, phase, cooldown, windup, min, max, damage, size, duration, count));
    }

    private static void special(String id, int phase, int cooldown, int windup, double min, double max, float damage, double size, int duration, int count) {
        MOVES.put(id, new Move(id, Tier.SPECIAL, phase, cooldown, windup, min, max, damage, size, duration, count));
    }

    private static void ultimate(String id, int phase, int cooldown, int windup, double min, double max, float damage, double size, int duration, int count) {
        MOVES.put(id, new Move(id, Tier.ULTIMATE, phase, cooldown, windup, min, max, damage, size, duration, count));
    }

    static {
        //      id                       phase cd  windup  min  max  damage size  duration count
        // Frost Queen
        normal("frost_spike",               1,  5,  24,    0,   20,    9,  20,     60,    1);
        normal("ice_lance",                 1,  4,  24,    3,   32,   13,  32,     40,    1);
        normal("blizzard_beam",             2, 13,  28,    0,   24,    3,  24,     60,    1);
        normal("frozen_ring",               1, 16,  24,    0,   24,   12, 4.5,     40,    1);
        normal("crystal_barrage",           1, 10,  30,    3,   30,    7,  30,     80,    5);
        normal("snowstorm",                 2, 25,  30,    0,   30,    2,   6,    200,    1);  // size = calm radius around her
        normal("ice_shards",                1,  6,  18,    0,   11,    4,  11,      0,    9);
        normal("frost_nova",                1, 11,  26,    0,    7,    8,   7,     30,    1);
        normal("frozen_chains",             2, 18,  40,    0,   14,    8,  14,     40,    3);
        normal("arctic_explosion",          2, 14,  30,    0,   28,   12,   5,      0,    3);
        special("absolute_zero",            3, 40,  60,    0,   30,   10,  24,     60,    1);
        special("ice_mirror",               2, 40,  24,    0,   30,    6,  10,    100,    3);
        special("frozen_domain",            3, 45,  40,    0,   30,    4,  18,    240,    3);
        special("crystal_wings",            2, 35,  20,    0,   30,   10,   3,    160,    8);
        special("eternal_frost_aura",       2, 35,  20,    0,   20,    2,   5,    240,    1);
        ultimate("eternal_winter",          3, 75,  40,    0,   30,    6, 1.6,    120,    4);
        ultimate("glacial_apocalypse",      2, 80,  60,    0,   30,   24,   9,      0,    3);
        ultimate("heart_of_the_frozen_world", 3, 90, 80,   0,   30,   26, 2.2,    100,    4);
        // Demon General
        normal("crimson_slash",             1,  4,  18,    0,   10,   11,   9,      0,    1);
        normal("hellfire_blade",            1,  7,  20,    0,   24,    9,  10,     40,    3);
        normal("demon_dash",                1,  7,  18,    6,   24,   12,  18,      0,    1);
        normal("shadow_cleave",             1,  9,  22,    0,    9,   12,   9,      0,    1);
        normal("infernal_cross",            1, 10,  26,    0,   24,   11,  11,      0,    2);
        normal("blood_moon_strike",         1, 12,  30,    4,   28,   14,   4,      0,    1);
        normal("soul_reaper",               2, 12,  24,    0,   10,   10,   9,      0,    1);
        normal("flame_tornado",             2, 16,  30,    0,   28,    5, 2.5,    100,    1);
        normal("demonic_roar",              1, 18,  24,    0,    9,    6,  10,      0,    1);
        normal("abyssal_explosion",         2, 14,  26,    0,   30,   11, 3.5,      0,    6);
        special("hellfire_domain",          2, 45,  40,    0,   30,    4,  24,    140,    3);
        special("shadow_clone",             2, 30,  26,    0,   30,   12,   8,      0,    3);
        special("soul_absorption",          2, 40,  30,    0,   20,    3,  12,     60,    1);
        special("demonic_regeneration",     2, 60,  30,    0,   30,    0,   1,    100,    1);
        special("infernal_meteor",          3, 35,  36,    0,   30,   16,   4,      0,    7);
        ultimate("thousand_demon_blades",   3, 75,  40,    0,   30,    6,   1,     80,   12);
        ultimate("apocalypse_execution",    3, 70,  60,    0,   30,   34,   5,      0,    1);
        ultimate("eternal_hellstorm",       2, 90,  50,    0,   30,    8,   3,    120,    6);
    }

    private BossTuning() {
    }
}
