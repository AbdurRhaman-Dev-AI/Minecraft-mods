package com.abdur.godtechascension.client;

import com.abdur.godtechascension.client.PlayerTrackerState.Mode;
import com.abdur.godtechascension.network.GodTechNetwork.TrackedPlayerEntry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the 3-mode Player Direction Tracker HUD:
 * - Mode 1 (NAMES_AND_ARROWS): 360-degree directional arrows + player names + distances (cannot be hidden by crouching).
 * - Mode 2 (ARROWS_ONLY): distinct colored directional arrows + distances without player names.
 * - Mode 3 (OFF): hidden.
 */
public final class PlayerTrackerOverlay {

    private static final int RING_RADIUS = 72;

    private PlayerTrackerOverlay() {
    }

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Mode mode = PlayerTrackerState.getMode();
        if (mode == Mode.OFF) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player viewer = mc.player;
        Level level = mc.level;
        if (viewer == null || level == null || mc.options.hideGui) {
            return;
        }

        Font font = mc.font;
        String viewerDim = level.dimension().location().toString();
        List<TrackedPlayerEntry> others = new ArrayList<>();
        for (TrackedPlayerEntry entry : PlayerTrackerState.getTrackedPlayers()) {
            if (!entry.id().equals(viewer.getUUID())) {
                others.add(entry);
            }
        }

        int topY = (OilGuidanceState.isWearingAscensionHelmet(viewer)
                && OilGuidanceState.isTargetInCurrentDimension(level)) ? 40 : 8;

        String header = mode == Mode.NAMES_AND_ARROWS
                ? "TRACKER: NAMES (" + others.size() + ")"
                : "TRACKER: ARROWS (" + others.size() + ")";
        int headerW = font.width(header) + 12;
        int headerX = (g.guiWidth() - headerW) / 2;
        g.fill(headerX, topY, headerX + headerW, topY + 13, 0xB80A111C);
        g.renderOutline(headerX, topY, headerW, 13, 0xFF39C5E8);
        g.drawCenteredString(font, header, g.guiWidth() / 2, topY + 3, 0xFFEAF8FF);

        if (others.isEmpty()) {
            return;
        }

        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        boolean showNames = (mode == Mode.NAMES_AND_ARROWS);

        int listY = topY + 16;
        for (TrackedPlayerEntry target : others) {
            int color = PlayerTrackerState.colorForPlayer(target.id());
            boolean sameDim = viewerDim.equals(target.dimension());

            if (!sameDim) {
                String dimShort = shortDimName(target.dimension());
                String line = showNames ? (target.name() + " [" + dimShort + "]") : ("[" + dimShort + "]");
                int w = font.width(line) + 10;
                int x = cx - w / 2;
                g.fill(x, listY, x + w, listY + 11, 0xA80A111C);
                g.drawString(font, line, x + 5, listY + 2, color, true);
                listY += 13;
                continue;
            }

            double relYaw = PlayerTrackerState.relativeYawDegrees(
                    viewer.getYRot(), viewer.getX(), viewer.getZ(), target.x(), target.z());
            double rad = Math.toRadians(relYaw);
            int mx = cx + (int) Math.round(Math.sin(rad) * RING_RADIUS);
            int my = cy - (int) Math.round(Math.cos(rad) * RING_RADIUS);

            double dx = target.x() - viewer.getX();
            double dy = target.y() - viewer.getY();
            double dz = target.z() - viewer.getZ();
            int dist = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
            String vert = dy > 6.0D ? "↑" : (dy < -6.0D ? "↓" : "");

            // Draw directional colored arrow marker rotated toward the target player
            drawDirectionalMarker(g, mx, my, rad, color);

            String label = showNames
                    ? (target.name() + " " + dist + "m" + vert)
                    : (dist + "m" + vert);
            int textW = font.width(label);
            int lx = mx - textW / 2;
            int ly = my + (Math.cos(rad) >= 0 ? -16 : 9);
            g.fill(lx - 2, ly - 1, lx + textW + 2, ly + 9, 0x99080E18);
            g.drawString(font, label, lx, ly, color, true);
        }
    }

    private static void drawDirectionalMarker(GuiGraphics g, int cx, int cy, double rad, int color) {
        // Tip points outward toward target player, base points inward
        int tipX = cx + (int) Math.round(Math.sin(rad) * 6.0D);
        int tipY = cy - (int) Math.round(Math.cos(rad) * 6.0D);
        int backX = cx - (int) Math.round(Math.sin(rad) * 4.0D);
        int backY = cy + (int) Math.round(Math.cos(rad) * 4.0D);
        double perpX = Math.cos(rad);
        double perpY = Math.sin(rad);
        int leftX = backX - (int) Math.round(perpX * 4.0D);
        int leftY = backY - (int) Math.round(perpY * 4.0D);
        int rightX = backX + (int) Math.round(perpX * 4.0D);
        int rightY = backY + (int) Math.round(perpY * 4.0D);

        // Thick crisp colored chevron + center dot
        drawSegment(g, leftX, leftY, tipX, tipY, color);
        drawSegment(g, rightX, rightY, tipX, tipY, color);
        drawSegment(g, cx, cy, tipX, tipY, 0xFFFFFFFF);
        g.fill(tipX - 1, tipY - 1, tipX + 2, tipY + 2, color);
    }

    private static void drawSegment(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) {
            g.fill(x0 - 1, y0 - 1, x0 + 1, y0 + 1, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int px = x0 + Math.round((x1 - x0) * (i / (float) steps));
            int py = y0 + Math.round((y1 - y0) * (i / (float) steps));
            g.fill(px - 1, py - 1, px + 1, py + 1, color);
        }
    }

    private static String shortDimName(String dimId) {
        int idx = dimId.indexOf(':');
        return idx >= 0 ? dimId.substring(idx + 1) : dimId;
    }
}
