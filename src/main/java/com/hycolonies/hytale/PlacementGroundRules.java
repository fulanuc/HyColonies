package com.hycolonies.hytale;

import java.util.Collection;

/**
 * Pure ground-snapping and placement validation rules for bird's-eye colony founding.
 * Kept free of Hytale runtime dependencies so it is directly unit-testable.
 */
public final class PlacementGroundRules {

    /** Default horizontal distance (in blocks) from the player when no City Cane tier overrides it. */
    public static final double MAX_PLACEMENT_DISTANCE = 72.0;
    /** Minimum horizontal spacing (in blocks) between two registered colony sites. */
    public static final double MIN_SITE_SPACING = 32.0;
    public static final int MIN_WORLD_Y = 2;
    public static final int MAX_WORLD_Y = 250;

    private PlacementGroundRules() {
    }

    public record GroundPoint(int x, int y, int z) {
    }

    public record SitePoint(String name, int x, int z) {
    }

    public enum Verdict {
        OK,
        NO_TARGET,
        OUT_OF_WORLD,
        TOO_FAR,
        TOO_CLOSE
    }

    public record Check(Verdict verdict, GroundPoint point, String conflictName) {
        public boolean ok() {
            return verdict == Verdict.OK;
        }
    }

    /**
     * Snaps a clicked block to the colony anchor: the horizontal center of that block column,
     * with Y moved to the terrain surface when the surface height is known.
     *
     * @param surfaceY terrain surface height at (x, z), or {@code null} when unknown
     */
    public static GroundPoint snap(int blockX, int blockY, int blockZ, Integer surfaceY) {
        int y = surfaceY != null ? surfaceY : blockY;
        return new GroundPoint(blockX, y, blockZ);
    }

    public static double horizontalDistance(double ax, double az, double bx, double bz) {
        double dx = ax - bx;
        double dz = az - bz;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Validates a snapped ground point against world bounds, default reach from the player, and spacing to existing sites.
     */
    public static Check validate(
            GroundPoint point,
            double playerX,
            double playerZ,
            Collection<SitePoint> existingSites
    ) {
        return validate(point, playerX, playerZ, MAX_PLACEMENT_DISTANCE, existingSites);
    }

    /**
     * Validates a snapped ground point against world bounds, tier-specific reach from the player, and spacing to existing sites.
     */
    public static Check validate(
            GroundPoint point,
            double playerX,
            double playerZ,
            double maxPlacementDistance,
            Collection<SitePoint> existingSites
    ) {
        if (point == null) {
            return new Check(Verdict.NO_TARGET, null, null);
        }
        if (point.y() < MIN_WORLD_Y || point.y() > MAX_WORLD_Y) {
            return new Check(Verdict.OUT_OF_WORLD, point, null);
        }
        double effectiveMaxDist = maxPlacementDistance > 0.0 ? maxPlacementDistance : MAX_PLACEMENT_DISTANCE;
        double fromPlayer = horizontalDistance(point.x() + 0.5, point.z() + 0.5, playerX, playerZ);
        if (fromPlayer > effectiveMaxDist) {
            return new Check(Verdict.TOO_FAR, point, null);
        }
        if (existingSites != null) {
            for (SitePoint site : existingSites) {
                if (site == null) {
                    continue;
                }
                if (horizontalDistance(point.x(), point.z(), site.x(), site.z()) < MIN_SITE_SPACING) {
                    return new Check(Verdict.TOO_CLOSE, point, site.name());
                }
            }
        }
        return new Check(Verdict.OK, point, null);
    }
}
