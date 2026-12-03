package com.abdur.godtechascension.client;

import com.abdur.godtechascension.oil.OilScannerHelper;
import com.abdur.godtechascension.oil.OilScannerHelper.OilReserveTarget;
import com.abdur.godtechascension.oil.OilScannerHelper.SteerDirection;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Ascension Helmet visor HUD overlay displaying:
 * 1) Live Surface Scanner exact oil coordinates when looking at a TFMG Surface Scanner.
 * 2) Top-center GPS navigation bar guiding the player straight to the locked Oil Reserve.
 */
public final class OilGuidanceHudOverlay {

    private static final int MAX_LISTED_RESERVES = 6;

    private OilGuidanceHudOverlay() {
    }

    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.options.hideGui) {
            return;
        }
        if (!OilGuidanceState.isWearingAscensionHelmet(player)) {
            return;
        }

        Font font = mc.font;
        if (OilGuidanceState.isTargetInCurrentDimension(level)) {
            renderTopNavigationBar(g, font, player, OilGuidanceState.getActiveTarget());
        }
        if (OilGuidanceState.isLookingAtScanner()) {
            renderScannerTelemetryCard(g, font, player);
        }
    }

    private static void renderTopNavigationBar(GuiGraphics g, Font font, Player player, BlockPos target) {
        double hDistD = OilScannerHelper.horizontalDistance(player.getX(), player.getZ(), target);
        int hDist = (int) Math.round(hDistD);
        int dy = target.getY() - MthFloor(player.getY());
        String cardinal = OilScannerHelper.cardinalDirection(player.getX(), player.getZ(), target);
        SteerDirection steer = OilScannerHelper.steerDirection(player.getYRot(), player.getX(), player.getZ(), target);

        String coordLine = String.format(
                "OIL RESERVE  X: %d   Y: %d   Z: %d",
                target.getX(), target.getY(), target.getZ());

        String depthCue;
        if (dy < -3) {
            depthCue = "DOWN " + (-dy) + "m";
        } else if (dy > 3) {
            depthCue = "UP " + dy + "m";
        } else {
            depthCue = "AT DEPTH";
        }

        String guideLine;
        int accentColor;
        if (hDistD <= 3.5D && Math.abs(dy) <= 4) {
            guideLine = "ARRIVED AT OIL RESERVE!  (Shift+Right-Click air to clear)";
            accentColor = 0xFF4CFF7A;
        } else if (hDistD <= 4.5D) {
            guideLine = String.format("OVER DEPOSIT (%dm %s)  |  DIG %s TO Y:%d",
                    hDist, cardinal, depthCue, target.getY());
            accentColor = 0xFFFFD147;
        } else {
            guideLine = String.format("%s  |  %dm %s  |  %s",
                    steer.label(), hDist, cardinal, depthCue);
            accentColor = steer == SteerDirection.STRAIGHT ? 0xFF4CFF7A : 0xFF39C5E8;
        }

        int width = Math.max(font.width(coordLine), font.width(guideLine)) + 20;
        width = Math.max(width, 210);
        int height = 28;
        int x = (g.guiWidth() - width) / 2;
        int y = 6;

        g.fill(x, y, x + width, y + height, 0xCC0C1420);
        g.renderOutline(x, y, width, height, accentColor);

        int cx = g.guiWidth() / 2;
        g.drawCenteredString(font, coordLine, cx, y + 4, 0xFFE6FAFF);
        g.drawCenteredString(font, guideLine, cx, y + 15, accentColor);
    }

    private static void renderScannerTelemetryCard(GuiGraphics g, Font font, Player player) {
        String header = "GODTECH SURFACE SCANNER";
        List<String> lines = new java.util.ArrayList<>();
        List<Integer> colors = new java.util.ArrayList<>();

        if (!OilGuidanceState.isLastScannerPowered()) {
            lines.add("Status: OFFLINE (Needs >= 64 RPM)");
            colors.add(0xFFFF6666);
        } else {
            List<OilReserveTarget> reserves = OilGuidanceState.getLastScanResults();
            if (reserves.isEmpty()) {
                lines.add("0 Oil Reserves in 5x5 chunks");
                colors.add(0xFFFFCC55);
            } else {
                BlockPos locked = OilGuidanceState.getActiveTarget();
                int limit = Math.min(reserves.size(), MAX_LISTED_RESERVES);
                for (int i = 0; i < limit; i++) {
                    OilReserveTarget r = reserves.get(i);
                    String dir = OilScannerHelper.cardinalDirection(player.getX(), player.getZ(), r.pos());
                    boolean isLocked = r.pos().equals(locked);
                    String marker = isLocked ? ">" : " ";
                    String suffix = isLocked ? " [GPS]" : "";
                    lines.add(String.format(
                            "%s #%d  X:%d  Y:%d  Z:%d  (%dm %s)%s",
                            marker, i + 1,
                            r.pos().getX(), r.pos().getY(), r.pos().getZ(),
                            r.horizontalDistance(), dir, suffix));
                    colors.add(isLocked ? 0xFF4CFF7A : 0xFFD9F3FF);
                }
                if (reserves.size() > limit) {
                    lines.add("+" + (reserves.size() - limit) + " more chunk(s) in range");
                    colors.add(0xFF8AA8C0);
                }
                lines.add("R-Click: Next Target | Sneak+Click: Clear");
                colors.add(0xFF7FA6C4);
            }
        }

        int maxW = font.width(header);
        for (String s : lines) {
            maxW = Math.max(maxW, font.width(s));
        }
        int boxW = maxW + 14;
        int boxH = 18 + lines.size() * 11;
        int x = 10;
        int y = Math.max(40, (g.guiHeight() - boxH) / 2);

        g.fill(x, y, x + boxW, y + boxH, 0xCC0C1420);
        g.renderOutline(x, y, boxW, boxH, 0xFF39C5E8);
        g.drawString(font, header, x + 7, y + 5, 0xFF39C5E8, false);

        for (int i = 0; i < lines.size(); i++) {
            g.drawString(font, lines.get(i), x + 7, y + 17 + i * 11, colors.get(i), false);
        }
    }

    private static int MthFloor(double value) {
        int i = (int) value;
        return value < i ? i - 1 : i;
    }
}
