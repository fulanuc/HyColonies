package com.hycolonies.core.flag;

import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.movement.BuildingEntrances;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Where the automatic colony banner stands for a building.
 * <ol>
 *   <li>If the blueprint of the current level has a BANNER, use that cell (already rotated/mirrored).</li>
 *   <li>Otherwise stand 2 blocks outside the front face, 3 blocks to the side of the door axis,
 *       so the entrance stays clear. The side follows the building rotation and mirror.</li>
 * </ol>
 * Candidates that fall on a blueprint block or on a reserved furniture cell are skipped.
 */
public final class ColonyBannerSpot {

    public static final int SIDE_OFFSET = 3;
    public static final int OUTSIDE_OFFSET = 2;

    private ColonyBannerSpot() {
    }

    /** World position {x, y, z}. */
    public static int[] spot(ColonyBuilding b) {
        FootprintBox f = b.getFootprint();
        int level = Math.max(1, b.getLevel() > 0 ? b.getLevel() : b.getTargetLevel());
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId()).orElse(reg.getDefault(b.getType()));
        if (bp == null) {
            return new int[]{b.getAnchorX(), b.getAnchorY(), f.maxZ() + OUTSIDE_OFFSET};
        }
        List<BlueprintBlock> blocks = bp.transformedBlocks(level, b.getRotationSteps(), b.isMirrored());

        for (BlueprintBlock blk : blocks) {
            if (blk.material() == BlueprintMaterial.BANNER) {
                return new int[]{b.getAnchorX() + blk.dx(), b.getAnchorY() + blk.dy(), b.getAnchorZ() + blk.dz()};
            }
        }

        Set<String> occupied = new HashSet<>();
        for (BlueprintBlock blk : blocks) {
            occupied.add(blk.dx() + "," + blk.dy() + "," + blk.dz());
            for (int[] c : FurnitureFootprint.reservedCells(blk)) {
                occupied.add(c[0] + "," + c[1] + "," + c[2]);
            }
        }

        // Front direction and door axis, in transformed local coordinates.
        int[] outside = BuildingEntrances.entranceOutside(b);
        int doorX = outside[0] - b.getAnchorX();
        int doorZ = outside[2] - b.getAnchorZ();
        int fx = Integer.signum(doorX);
        int fz = Integer.signum(doorZ);
        if (fx == 0 && fz == 0) {
            fz = 1;
        }
        if (fx != 0) {
            fz = 0;
        }
        // Lateral axis perpendicular to the front.
        int lx = fz != 0 ? 1 : 0;
        int lz = fx != 0 ? 1 : 0;
        int axisLat = fx != 0 ? doorZ : doorX;

        int frontEdge = fx != 0
                ? (fx > 0 ? f.maxX() - b.getAnchorX() : f.minX() - b.getAnchorX())
                : (fz > 0 ? f.maxZ() - b.getAnchorZ() : f.minZ() - b.getAnchorZ());
        int front = frontEdge + (fx != 0 ? fx : fz) * OUTSIDE_OFFSET;

        List<int[]> candidates = new ArrayList<>();
        for (int side : new int[]{1, -1}) {
            int lat = axisLat + side * SIDE_OFFSET;
            int dx = fx != 0 ? front : lat;
            int dz = fx != 0 ? lat : front;
            candidates.add(new int[]{dx, dz});
        }
        for (int side : new int[]{1, -1}) {
            int lat = axisLat + side * (SIDE_OFFSET + 1);
            int dx = fx != 0 ? front : lat;
            int dz = fx != 0 ? lat : front;
            candidates.add(new int[]{dx, dz});
        }
        for (int[] c : candidates) {
            if (!occupied.contains(c[0] + ",0," + c[1]) && !occupied.contains(c[0] + ",1," + c[1])) {
                return new int[]{b.getAnchorX() + c[0], b.getAnchorY(), b.getAnchorZ() + c[1]};
            }
        }
        int[] c = candidates.get(0);
        return new int[]{b.getAnchorX() + c[0], b.getAnchorY(), b.getAnchorZ() + c[1]};
    }
}
