package com.abdur.godtechascension.oil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Common helper for reading Create: TFMG Surface Scanners and locating exact
 * Oil Deposit coordinates without requiring a compile-time dependency on TFMG.
 */
public final class OilScannerHelper {

    public static final ResourceLocation SURFACE_SCANNER_ID =
            ResourceLocation.fromNamespaceAndPath("tfmg", "surface_scanner");
    public static final ResourceLocation OIL_DEPOSIT_ID =
            ResourceLocation.fromNamespaceAndPath("tfmg", "oil_deposit");
    public static final TagKey<Block> OIL_FINDABLE_TAG =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("tfmg", "surface_scanner_findable"));

    public static final int SCANNER_CHUNK_RADIUS = 2; // 5x5 chunk grid (-2..+2)
    public static final float MIN_SCANNER_RPM = 64.0F;

    private static volatile Field cachedGridField;
    private static volatile boolean searchedGridField;
    private static volatile Method cachedGetSpeedMethod;
    private static volatile boolean searchedGetSpeedMethod;

    public record OilReserveTarget(BlockPos pos, String dimension, int horizontalDistance, int depositBlocksInChunk) {
    }

    public enum SteerDirection {
        STRAIGHT("^ STRAIGHT AHEAD ^"),
        SLIGHT_LEFT("< SLIGHT LEFT"),
        LEFT("<< TURN LEFT"),
        SLIGHT_RIGHT("SLIGHT RIGHT >"),
        RIGHT("TURN RIGHT >>"),
        BEHIND("v BEHIND YOU v");

        private final String label;

        SteerDirection(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private OilScannerHelper() {
    }

    public static boolean isSurfaceScanner(BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        return SURFACE_SCANNER_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    public static boolean isOilDeposit(BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        return state.is(OIL_FINDABLE_TAG) || OIL_DEPOSIT_ID.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /**
     * Checks whether a TFMG Surface Scanner has >= 64 RPM (either populated client grid
     * or MachineInput block below rotating at >= 64 RPM).
     */
    public static boolean isScannerPowered(Level level, BlockPos scannerPos) {
        if (level == null || scannerPos == null) {
            return false;
        }
        BlockEntity scannerBe = level.getBlockEntity(scannerPos);
        if (scannerBe != null) {
            Boolean[][] grid = readScannerGrid(scannerBe);
            if (grid != null) {
                for (Boolean[] col : grid) {
                    if (col == null) {
                        continue;
                    }
                    for (Boolean cell : col) {
                        if (cell != null) {
                            return true;
                        }
                    }
                }
            }
        }

        BlockEntity below = level.getBlockEntity(scannerPos.below());
        if (below != null) {
            Float speed = readKineticSpeed(below);
            if (speed != null && Math.abs(speed) >= MIN_SCANNER_RPM) {
                return true;
            }
        }
        return false;
    }

    private static Boolean[][] readScannerGrid(BlockEntity be) {
        try {
            if (!searchedGridField) {
                searchedGridField = true;
                try {
                    Field f = be.getClass().getField("grid");
                    cachedGridField = f;
                } catch (NoSuchFieldException ignored) {
                }
            }
            if (cachedGridField != null && cachedGridField.getDeclaringClass().isInstance(be)) {
                Object val = cachedGridField.get(be);
                if (val instanceof Boolean[][] grid) {
                    return grid;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Float readKineticSpeed(BlockEntity be) {
        try {
            if (!searchedGetSpeedMethod) {
                searchedGetSpeedMethod = true;
                try {
                    cachedGetSpeedMethod = be.getClass().getMethod("getSpeed");
                } catch (NoSuchMethodException ignored) {
                }
            }
            if (cachedGetSpeedMethod != null && cachedGetSpeedMethod.getDeclaringClass().isInstance(be)) {
                Object val = cachedGetSpeedMethod.invoke(be);
                if (val instanceof Number num) {
                    return num.floatValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Scans the 5x5 chunk area covered by a TFMG Surface Scanner using palette-accelerated
     * section filtering (`maybeHas`) and returns one exact centroid deposit BlockPos per
     * oil-containing chunk, sorted nearest-first to {@code referencePos}.
     */
    public static List<OilReserveTarget> scanDepositsAroundScanner(Level level, BlockPos scannerPos, BlockPos referencePos) {
        if (level == null || scannerPos == null) {
            return List.of();
        }
        String dim = level.dimension().location().toString();
        ChunkPos centerChunk = new ChunkPos(scannerPos);
        List<OilReserveTarget> results = new ArrayList<>();

        for (int dx = -SCANNER_CHUNK_RADIUS; dx <= SCANNER_CHUNK_RADIUS; dx++) {
            for (int dz = -SCANNER_CHUNK_RADIUS; dz <= SCANNER_CHUNK_RADIUS; dz++) {
                int cx = centerChunk.x + dx;
                int cz = centerChunk.z + dz;
                if (!level.hasChunk(cx, cz)) {
                    continue;
                }
                LevelChunk chunk = level.getChunk(cx, cz);
                OilReserveTarget target = findChunkOilTarget(level, chunk, dim, referencePos);
                if (target != null) {
                    results.add(target);
                }
            }
        }

        results.sort(Comparator.comparingInt(OilReserveTarget::horizontalDistance));
        return results;
    }

    private static OilReserveTarget findChunkOilTarget(Level level, LevelChunk chunk, String dim, BlockPos referencePos) {
        LevelChunkSection[] sections = chunk.getSections();
        int minSectionY = chunk.getMinSection();
        ChunkPos cp = chunk.getPos();

        List<BlockPos> found = new ArrayList<>();
        for (int secIdx = 0; secIdx < sections.length; secIdx++) {
            LevelChunkSection section = sections[secIdx];
            if (section == null || section.hasOnlyAir() || !section.maybeHas(OilScannerHelper::isOilDeposit)) {
                continue;
            }
            int baseY = (minSectionY + secIdx) << 4;
            for (int ly = 0; ly < 16; ly++) {
                int wy = baseY + ly;
                if (wy < level.getMinBuildHeight() || wy >= level.getMaxBuildHeight()) {
                    continue;
                }
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        BlockState state = section.getBlockState(lx, ly, lz);
                        if (isOilDeposit(state)) {
                            found.add(new BlockPos(cp.getMinBlockX() + lx, wy, cp.getMinBlockZ() + lz));
                        }
                    }
                }
            }
        }

        if (found.isEmpty()) {
            return null;
        }
        BlockPos centroidBlock = selectRepresentativeBlock(found);
        int horizDist = (int) Math.round(horizontalDistance(
                referencePos.getX() + 0.5D, referencePos.getZ() + 0.5D, centroidBlock));
        return new OilReserveTarget(centroidBlock, dim, horizDist, found.size());
    }

    /**
     * Picks the deposit block closest to the geometric centroid of all detected deposit blocks
     * in a chunk so the returned coordinates always point at a real oil_deposit block.
     */
    public static BlockPos selectRepresentativeBlock(List<BlockPos> depositBlocks) {
        if (depositBlocks == null || depositBlocks.isEmpty()) {
            return null;
        }
        double sumX = 0.0D;
        double sumY = 0.0D;
        double sumZ = 0.0D;
        for (BlockPos p : depositBlocks) {
            sumX += p.getX();
            sumY += p.getY();
            sumZ += p.getZ();
        }
        double meanX = sumX / depositBlocks.size();
        double meanY = sumY / depositBlocks.size();
        double meanZ = sumZ / depositBlocks.size();

        BlockPos best = depositBlocks.get(0);
        double bestDistSq = Double.MAX_VALUE;
        for (BlockPos p : depositBlocks) {
            double dx = p.getX() - meanX;
            double dy = p.getY() - meanY;
            double dz = p.getZ() - meanZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = p;
            }
        }
        return best.immutable();
    }

    public static double horizontalDistance(double playerX, double playerZ, BlockPos target) {
        double dx = (target.getX() + 0.5D) - playerX;
        double dz = (target.getZ() + 0.5D) - playerZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    public static String cardinalDirection(double playerX, double playerZ, BlockPos target) {
        double dx = (target.getX() + 0.5D) - playerX;
        double dz = (target.getZ() + 0.5D) - playerZ;
        // 0 deg = North (-Z), 90 deg = East (+X), 180 deg = South (+Z), 270 deg = West (-X)
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        if (deg < 0.0D) {
            deg += 360.0D;
        }
        int sector = ((int) Math.round(deg / 45.0D)) & 7;
        return switch (sector) {
            case 0 -> "N";
            case 1 -> "NE";
            case 2 -> "E";
            case 3 -> "SE";
            case 4 -> "S";
            case 5 -> "SW";
            case 6 -> "W";
            default -> "NW";
        };
    }

    /**
     * Computes signed horizontal turn angle in [-180, 180] degrees relative to Minecraft player yaw
     * (positive = turn right, negative = turn left, 0 = dead ahead).
     */
    public static float relativeYawDelta(float playerYawDeg, double playerX, double playerZ, BlockPos target) {
        double dx = (target.getX() + 0.5D) - playerX;
        double dz = (target.getZ() + 0.5D) - playerZ;
        double targetYawDeg = Math.toDegrees(Math.atan2(-dx, dz));
        return Mth.wrapDegrees((float) (targetYawDeg - playerYawDeg));
    }

    public static SteerDirection steerDirection(float playerYawDeg, double playerX, double playerZ, BlockPos target) {
        float delta = relativeYawDelta(playerYawDeg, playerX, playerZ, target);
        float abs = Math.abs(delta);
        if (abs <= 12.0F) {
            return SteerDirection.STRAIGHT;
        }
        if (abs > 135.0F) {
            return SteerDirection.BEHIND;
        }
        if (delta > 0.0F) {
            return abs <= 45.0F ? SteerDirection.SLIGHT_RIGHT : SteerDirection.RIGHT;
        }
        return abs <= 45.0F ? SteerDirection.SLIGHT_LEFT : SteerDirection.LEFT;
    }
}
