package com.hycolonies.core.building;

/**
 * Pure shape of the embankment around a building.
 * Rings 1..margin stay level with the floor (baseY). After that the top drops {@code step} blocks per ring.
 * If space is tight the margin shrinks toward 1 and the ramp drops 2 blocks per ring.
 */
public final class TerrainFillPlan {

    public static final int MIN_MARGIN = 1;
    public static final int MAX_MARGIN = 3;
    public static final int MAX_RINGS = 12;
    public static final int MAX_DEPTH = 12;

    private TerrainFillPlan() {
    }

    /** Deep water is fluid at the fill top and immediately below. Shallow shore water can be drained. */
    public static boolean isDeepWater(boolean fluidAtTarget, boolean fluidBelow) {
        return fluidAtTarget && fluidBelow;
    }

    public static final int SHALLOW_WATER_MAX = 3;

    /**
     * Water blocks the embankment only past the foundation face and only when the column is deeper than 3.
     * Ring 1 beside the footprint is always filled so the stone face is covered.
     */
    public static boolean skipWater(int ring, int waterDepth) {
        if (ring <= 1) {
            return false;
        }
        return waterDepth > SHALLOW_WATER_MAX;
    }

    /** Entrance stairs stay only where the embankment does not already reach the step. */
    public static boolean needsEntranceStep(boolean embankmentReachesStep) {
        return !embankmentReachesStep;
    }

    /** Surface of the fill is the neighbouring biome top, never a fixed grass when that sample exists. */
    public static String surfaceBlock(String sampledBiomeTop) {
        if (sampledBiomeTop == null || sampledBiomeTop.isBlank() || "Empty".equalsIgnoreCase(sampledBiomeTop)
                || "Soil_Dirt".equalsIgnoreCase(sampledBiomeTop)) {
            return "Soil_Grass";
        }
        return sampledBiomeTop;
    }

    /** Chebyshev distance from the footprint edge. 0 inside, 1 on the first ring outside. */
    public static int ringOf(FootprintBox box, int x, int z) {
        int dx = 0;
        if (x < box.minX()) {
            dx = box.minX() - x;
        } else if (x > box.maxX()) {
            dx = x - box.maxX();
        }
        int dz = 0;
        if (z < box.minZ()) {
            dz = box.minZ() - z;
        } else if (z > box.maxZ()) {
            dz = z - box.maxZ();
        }
        return Math.max(dx, dz);
    }

    /** Top solid y of the embankment on this ring. */
    public static int targetTop(int baseY, int ring, int margin, int step) {
        if (ring <= 0) {
            return baseY;
        }
        if (ring <= margin) {
            return baseY;
        }
        return baseY - (ring - margin) * Math.max(1, step);
    }

    /**
     * @param blockedOuterRings true when rings 2 or 3 cannot be filled (deep water, another building, player block)
     */
    public static int chooseMargin(boolean blockedOuterRings) {
        return blockedOuterRings ? MIN_MARGIN : MAX_MARGIN;
    }

    public static int chooseStep(boolean blockedOuterRings) {
        return blockedOuterRings ? 2 : 1;
    }
}
