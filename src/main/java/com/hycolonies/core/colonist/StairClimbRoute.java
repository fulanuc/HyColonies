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
