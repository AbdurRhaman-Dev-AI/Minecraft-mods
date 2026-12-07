package com.abdur.godtechascension.client;

import com.abdur.godtechascension.network.GodTechNetwork.TrackedPlayerEntry;

import java.util.List;
import java.util.UUID;

/**
 * Client-side state for the 3-mode Tab-toggled Player Direction Tracker.
 * Mode 1: Player names + directional arrows.
 * Mode 2: Distinct colored directional arrows only (no names).
 * Mode 3: OFF.
 */
public final class PlayerTrackerState {

    public enum Mode {
        OFF("Player Tracker: OFF"),
        NAMES_AND_ARROWS("Player Tracker: Names + Directions"),
        ARROWS_ONLY("Player Tracker: Colored Arrows Only");

        private final String label;

        Mode(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private static final int[] PLAYER_PALETTE = {
            0xFF36F0FF, // Electric Cyan
            0xFF36FF6A, // Neon Green
            0xFFFF4242, // Crimson Red
            0xFFFFD428, // Solar Gold
            0xFFC44DFF, // Void Purple
            0xFFFF7D26, // Plasma Orange
            0xFFFF5CB8, // Neon Pink
            0xFF4D88FF, // Cobalt Blue
            0xFFA6FF2E, // Acid Lime
            0xFFFFFFFF  // Arctic White
    };

    private static volatile Mode mode = Mode.OFF;
    private static volatile List<TrackedPlayerEntry> trackedPlayers = List.of();

    private PlayerTrackerState() {
    }

    public static Mode getMode() {
        return mode;
    }

    public static Mode cycleMode() {
        mode = switch (mode) {
            case OFF -> Mode.NAMES_AND_ARROWS;
            case NAMES_AND_ARROWS -> Mode.ARROWS_ONLY;
            case ARROWS_ONLY -> Mode.OFF;
        };
        return mode;
    }

    public static void updatePlayers(List<TrackedPlayerEntry> players) {
        trackedPlayers = players == null ? List.of() : List.copyOf(players);
    }

    public static List<TrackedPlayerEntry> getTrackedPlayers() {
        return trackedPlayers;
    }

    public static void clear() {
        mode = Mode.OFF;
        trackedPlayers = List.of();
    }

    public static int colorForPlayer(UUID id) {
        int idx = Math.floorMod(id.hashCode(), PLAYER_PALETTE.length);
        return PLAYER_PALETTE[idx];
    }

    /**
     * Returns relative horizontal angle in degrees [-180, +180]:
     * 0 = straight ahead, +90 = right, -90 = left, +/-180 = directly behind.
     */
    public static double relativeYawDegrees(float viewerYaw, double vx, double vz, double tx, double tz) {
        double dx = tx - vx;
        double dz = tz - vz;
        // Minecraft yaw: 0=+Z (South), 90=-X (West), 180=-Z (North), -90=+X (East)
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        double rel = (targetYaw - viewerYaw) % 360.0D;
        if (rel > 180.0D) {
            rel -= 360.0D;
        }
        if (rel < -180.0D) {
            rel += 360.0D;
        }
        return rel;
    }

    public static String arrowSymbol(double relYawDeg) {
        double norm = (relYawDeg + 360.0D) % 360.0D;
        if (norm < 22.5D || norm >= 337.5D) return "^";
        if (norm < 67.5D) return "/";
        if (norm < 112.5D) return ">";
        if (norm < 157.5D) return "\\";
        if (norm < 202.5D) return "v";
        if (norm < 247.5D) return "/";
        if (norm < 292.5D) return "<";
        return "\\";
    }
}
