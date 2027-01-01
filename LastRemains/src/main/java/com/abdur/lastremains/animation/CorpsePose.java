package com.abdur.lastremains.animation;

import net.minecraft.util.RandomSource;

/**
 * The five grounded death poses a corpse can settle into.
 */
public enum CorpsePose {
    BACK_DEATH(0, "back"),
    FACE_DOWN(1, "face_down"),
    SIDE_DEATH(2, "side"),
    KNEELING_DEATH(3, "kneeling"),
    COMBAT_DEATH(4, "combat");

    private static final CorpsePose[] VALUES = values();
    private final int id;
    private final String serializedName;

    CorpsePose(int id, String serializedName) {
        this.id = id;
        this.serializedName = serializedName;
    }

    public int getId() {
        return id;
    }

    public String getSerializedName() {
        return serializedName;
    }

    public static CorpsePose byId(int id) {
        if (id < 0 || id >= VALUES.length) {
            return BACK_DEATH;
        }
        return VALUES[id];
    }

    public static CorpsePose random(RandomSource random) {
        return VALUES[random.nextInt(VALUES.length)];
    }
}
