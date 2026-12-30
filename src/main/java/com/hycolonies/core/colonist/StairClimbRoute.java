package com.hycolonies.core.colonist;

import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Waypoints along the internal stairs of a house, from the bottom step to the top step. */
public final class StairClimbRoute {

    public record Point(double x, double y, double z) {
    }

    private StairClimbRoute() {
    }

    public static List<Point> stairsOf(ColonyBuilding house) {
        List<Point> out = new ArrayList<>();
        if (house == null || house.getLevel() <= 0) {
            return out;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(house.getType(), house.getVariantId()).orElse(reg.getDefault(house.getType()));
        if (bp == null) {
            return out;
        }
        List<BlueprintBlock> stairs = new ArrayList<>();
        for (BlueprintBlock b : bp.transformedBlocks(house.getLevel(), house.getRotationSteps(), house.isMirrored())) {
            if (b.material() == BlueprintMaterial.STAIRS_WOOD || b.material() == BlueprintMaterial.STAIRS_STONE) {
                stairs.add(b);
            }
        }
        stairs.sort(Comparator.comparingInt(BlueprintBlock::dy));
        for (BlueprintBlock b : stairs) {
            out.add(new Point(
                    house.getAnchorX() + b.dx() + 0.5,
                    house.getAnchorY() + b.dy() + 1.0,
                    house.getAnchorZ() + b.dz() + 0.5));
        }
        return out;
    }

    /** True when the colonist is on the outer side of the building's door plane. */
    public static boolean outsideDoor(ColonyBuilding building, double x, double z) {
        int[] outside = com.hycolonies.core.movement.BuildingEntrances.entranceOutside(building);
        int[] inside = com.hycolonies.core.movement.BuildingEntrances.entranceInside(building);
        if (outside == null || inside == null) return false;
        double doorX = (outside[0] + inside[0]) / 2.0 + 0.5;
        double doorZ = (outside[2] + inside[2]) / 2.0 + 0.5;
        double ox = (outside[0] - inside[0]) / 2.0;
        double oz = (outside[2] - inside[2]) / 2.0;
        return (x - doorX) * ox + (z - doorZ) * oz > 0.5;
    }

    /** Whether the colonist has actually stepped onto this stair (horizontal and vertical). */
    public static boolean reached(Point step, double x, double y, double z) {
        return Math.hypot(step.x() - x, step.z() - z) <= 0.85 && y >= step.y() - 0.75 && y <= step.y() + 1.1;
    }

    /**
     * Steering point for a straight staircase. Aiming several steps ahead keeps the native leash
     * sensor (which ignores targets within 1 block) active while the colonist climbs.
     */
    public static Point steering(List<Point> route, int idx, double x, double y, double z) {
        Point current = route.get(idx);
        int lastStair = route.size() - 2;
        if (idx == 0 && Math.hypot(current.x() - x, current.z() - z) > 1.6) {
            return current;
        }
        int end = idx;
        while (end + 1 <= lastStair) {
            Point a = route.get(end);
            Point b = route.get(end + 1);
            if (Math.abs(b.x() - a.x()) + Math.abs(b.z() - a.z()) > 1.01) break;
            if (end > idx) {
                Point prev = route.get(end - 1);
                if (Math.abs((a.x() - prev.x()) - (b.x() - a.x())) > 0.01
                        || Math.abs((a.z() - prev.z()) - (b.z() - a.z())) > 0.01) break;
            }
            end++;
        }
        Point target = route.get(end);
        // The top stair may itself be close: extend along the staircase onto the upper landing.
        if (end == lastStair && end > 0) {
            Point prev = route.get(end - 1);
            double dx = target.x() - prev.x(), dz = target.z() - prev.z();
            if (Math.abs(dx) + Math.abs(dz) <= 1.01 && Math.hypot(target.x() - x, target.z() - z) <= 1.6) {
                return new Point(target.x() + dx, target.y() + 1.0, target.z() + dz);
            }
        }
        return target;
    }

    /**
     * Route from the colonist's position to an upstairs bed: stair base, each step, stair top, then the bed.
     * Empty when the bed is not above the colonist or the house has no stairs.
     */
    public static List<Point> routeToBed(ColonyBuilding house, double fromY, BedSleepPlanner.BedSlot bed) {
        List<Point> stairs = stairsOf(house);
        if (stairs.size() < 2 || bed == null || bed.y() <= fromY + 1.5) {
            return List.of();
        }
        List<Point> route = new ArrayList<>(stairs);
        route.add(new Point(bed.x() + 0.5, bed.y(), bed.z() + 0.5));
        return route;
    }
}
