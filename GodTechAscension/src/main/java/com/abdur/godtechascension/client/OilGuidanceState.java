package com.abdur.godtechascension.client;

import com.abdur.godtechascension.oil.OilScannerHelper;
import com.abdur.godtechascension.oil.OilScannerHelper.OilReserveTarget;
import com.abdur.godtechascension.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * Client-side state manager for reading TFMG Surface Scanners via the Ascension Helmet
 * and guiding the player to exact Oil Deposit coordinates.
 */
public final class OilGuidanceState {

    private static final long RESCAN_INTERVAL_MS = 500L;

    private static BlockPos lastLookedScannerPos;
    private static boolean lastScannerPowered;
    private static List<OilReserveTarget> lastScanResults = List.of();
    private static long lastScanTimeMs;

    private static BlockPos activeTarget;
    private static String activeDimension;
    private static int selectedIndex;
    private static boolean arrivedAnnounced;

    private OilGuidanceState() {
    }

    public static boolean isWearingAscensionHelmet(Player player) {
        return player != null && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.ASCENSION_HELMET.get());
    }

    public static boolean hasActiveTarget() {
        return activeTarget != null;
    }

    public static BlockPos getActiveTarget() {
        return activeTarget;
    }

    public static String getActiveDimension() {
        return activeDimension;
    }

    public static boolean isTargetInCurrentDimension(Level level) {
        return level != null
                && activeTarget != null
                && activeDimension != null
                && activeDimension.equals(level.dimension().location().toString());
    }

    public static boolean isLookingAtScanner() {
        return lastLookedScannerPos != null;
    }

    public static boolean isLastScannerPowered() {
        return lastScannerPowered;
    }

    public static List<OilReserveTarget> getLastScanResults() {
        return lastScanResults;
    }

    public static void clearAll() {
        clearLookState();
        clearTarget();
    }

    public static void clearLookState() {
        lastLookedScannerPos = null;
        lastScannerPowered = false;
        lastScanResults = List.of();
        lastScanTimeMs = 0L;
    }

    public static void clearTarget() {
        activeTarget = null;
        activeDimension = null;
        selectedIndex = 0;
        arrivedAnnounced = false;
    }

    public static void tickClient() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || !isWearingAscensionHelmet(player)) {
            clearLookState();
            return;
        }

        HitResult hit = mc.hitResult;
        if (hit instanceof BlockHitResult bhr) {
            BlockPos pos = bhr.getBlockPos();
            if (OilScannerHelper.isSurfaceScanner(level.getBlockState(pos))) {
                long now = System.currentTimeMillis();
                if (!pos.equals(lastLookedScannerPos) || (now - lastScanTimeMs) >= RESCAN_INTERVAL_MS) {
                    refreshScannerScan(level, player, pos, now, false);
                }
            } else {
                clearLookState();
            }
        } else {
            clearLookState();
        }

        if (isTargetInCurrentDimension(level)) {
            double hDist = OilScannerHelper.horizontalDistance(player.getX(), player.getZ(), activeTarget);
            double dy = Math.abs((activeTarget.getY() + 0.5D) - player.getY());
            if (hDist <= 3.5D && dy <= 4.0D) {
                if (!arrivedAnnounced) {
                    arrivedAnnounced = true;
                    player.playSound(SoundEvents.PLAYER_LEVELUP, 0.5F, 1.4F);
                    player.displayClientMessage(
                            Component.literal(String.format(
                                    "Arrived at Oil Reserve (%d, %d, %d)! Shift+Right-Click empty air to clear GPS.",
                                    activeTarget.getX(), activeTarget.getY(), activeTarget.getZ()))
                                    .withStyle(ChatFormatting.GREEN),
                            true
                    );
                }
            } else {
                arrivedAnnounced = false;
            }
        }
    }

    private static void refreshScannerScan(
            Level level, Player player, BlockPos scannerPos, long now, boolean forceRescan) {
        lastLookedScannerPos = scannerPos.immutable();
        lastScanTimeMs = now;
        lastScannerPowered = OilScannerHelper.isScannerPowered(level, scannerPos);
        if (!lastScannerPowered) {
            lastScanResults = List.of();
            return;
        }
        List<OilReserveTarget> found = OilScannerHelper.scanDepositsAroundScanner(
                level, scannerPos, player.blockPosition());
        lastScanResults = found;

        // Auto-acquire nearest Oil Reserve by default when looking at an active Surface Scanner
        if (!found.isEmpty() && (!isTargetInCurrentDimension(level) || forceRescan && activeTarget == null)) {
            setActiveTarget(found.get(0).pos(), level.dimension().location().toString(), 0);
        }
    }

    public static void setActiveTarget(BlockPos pos, String dimension, int index) {
        activeTarget = pos.immutable();
        activeDimension = dimension;
        selectedIndex = index;
        arrivedAnnounced = false;
    }

    /**
     * Handles Right-Click on a TFMG Surface Scanner while wearing the Ascension Helmet:
     * prints exact coordinates for all scanned oil reserves and locks/cycles GPS guidance.
     */
    public static void onRightClickScanner(Player player, Level level, BlockPos scannerPos) {
        if (player == null || level == null || !isWearingAscensionHelmet(player)) {
            return;
        }
        if (player.isShiftKeyDown()) {
            if (hasActiveTarget()) {
                clearTarget();
                player.displayClientMessage(
                        Component.literal("Oil Reserve GPS cleared.").withStyle(ChatFormatting.YELLOW),
                        true
                );
            }
            return;
        }

        refreshScannerScan(level, player, scannerPos, System.currentTimeMillis(), true);
        if (!lastScannerPowered) {
            player.displayClientMessage(
                    Component.literal("Surface Scanner needs >= 64 RPM rotation to scan Oil Reserves.")
                            .withStyle(ChatFormatting.RED),
                    true
            );
            return;
        }
        if (lastScanResults.isEmpty()) {
            player.displayClientMessage(
                    Component.literal("Surface Scanner detected 0 Oil Reserves in range.")
                            .withStyle(ChatFormatting.YELLOW),
                    true
            );
            return;
        }

        int currentIdx = -1;
        if (isTargetInCurrentDimension(level)) {
            for (int i = 0; i < lastScanResults.size(); i++) {
                if (lastScanResults.get(i).pos().equals(activeTarget)) {
                    currentIdx = i;
                    break;
                }
            }
        }
        int nextIdx = (currentIdx + 1) % lastScanResults.size();
        OilReserveTarget chosen = lastScanResults.get(nextIdx);
        setActiveTarget(chosen.pos(), level.dimension().location().toString(), nextIdx);

        level.playSound(player, scannerPos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7F, 1.35F);

        player.displayClientMessage(
                Component.literal(String.format(
                        "[GodTech Oil GPS] Locked Reserve #%d/%d (%dm %s)",
                        nextIdx + 1,
                        lastScanResults.size(),
                        chosen.horizontalDistance(),
                        OilScannerHelper.cardinalDirection(player.getX(), player.getZ(), chosen.pos())))
                        .withStyle(ChatFormatting.AQUA),
                false
        );
        for (int i = 0; i < lastScanResults.size(); i++) {
            OilReserveTarget r = lastScanResults.get(i);
            String dir = OilScannerHelper.cardinalDirection(player.getX(), player.getZ(), r.pos());
            boolean locked = i == nextIdx;
            player.displayClientMessage(
                    Component.literal(String.format(
                            "  %s #%d: X: %d, Y: %d, Z: %d (%dm %s)%s",
                            locked ? ">" : "-",
                            i + 1,
                            r.pos().getX(),
                            r.pos().getY(),
                            r.pos().getZ(),
                            r.horizontalDistance(),
                            dir,
                            locked ? " [ACTIVE]" : ""))
                            .withStyle(locked ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    false
            );
        }
    }

    public static int getSelectedIndex() {
        return selectedIndex;
    }
}
