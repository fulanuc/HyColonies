package com.hycolonies.core.movement;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Resolves ground-level standing positions and spawn spots for colonists so they never spawn
 * or get teleported onto building roofs, canopies, or fences.
 */
public final class ColonistGroundResolver {

    private ColonistGroundResolver() {
    }

    /** True for air and soft ground-cover foliage that a colonist can stand inside. */
    public static boolean isPassableBlock(String blockId) {
        if (blockId == null || blockId.isBlank() || blockId.equals("Empty") || blockId.equalsIgnoreCase("air")) {
            return true;
        }
        String low = blockId.toLowerCase(Locale.ROOT);
        return low.contains("grass") && low.startsWith("plant_")
                || low.contains("flower")
                || low.contains("fern")
                || low.contains("weed")
                || low.contains("mushroom")
                || low.contains("snow_layer")
                || (low.startsWith("plant_") && !low.contains("trunk") && !low.contains("log") && !low.contains("wood") && !low.contains("leaves"));
    }

    /** True for roof, canopy, banner, and thin elevated blocks that colonists must never stand on. */
    public static boolean isRoofOrOverheadBlock(String blockId) {
        if (blockId == null || blockId.isBlank()) {
            return false;
        }
        String low = blockId.toLowerCase(Locale.ROOT);
        return low.contains("roof")
                || low.contains("leaves")
                || low.contains("banner")
                || low.contains("fence")
                || low.contains("lantern")
                || low.contains("torch");
    }

    /**
     * Resolves a safe standing Y (feet block) at (x, z) near {@code referenceY}.
     *
     * <p>If (x, z) falls inside a colony building's horizontal footprint, returns that building's
     * ground-floor standing Y ({@code anchorY + 1}) so colonists stay inside/at entrance level
     * rather than being lifted onto the roof. Otherwise scans around {@code referenceY} for a
     * solid non-roof floor block with two passable blocks of headroom.</p>
     */
    public static int resolveWalkableY(
            BuildingManager.BlockReader reader,
            ColonySite site,
            int x,
            int z,
            int referenceY
    ) {
        if (site != null) {
            for (ColonyBuilding b : site.getBuildings()) {
                if (b == null) {
                    continue;
                }
                FootprintBox f = b.getFootprint();
                if (x >= f.minX() && x <= f.maxX() && z >= f.minZ() && z <= f.maxZ()) {
                    return b.getAnchorY() + 1;
                }
            }
            if (site.getBuildings().isEmpty() && isInsideLegacyStructure(site, x, z)) {
                return site.getY() + 1;
            }
        }
        if (reader == null) {
            return referenceY + 1;
        }
        // Check outward offsets around referenceY first (keeps colonists on ground level, not roofs)
        int[] offsets = {0, -1, 1, -2, 2, -3, 3, -4, 4};
        for (int dy : offsets) {
            int y = referenceY + dy;
            if (isValidStandingFloor(reader, x, y, z)) {
                return y + 1;
            }
        }
        // Wider downward scan if terrain slopes down
        for (int y = referenceY - 5; y >= referenceY - 12; y--) {
            if (isValidStandingFloor(reader, x, y, z)) {
                return y + 1;
            }
        }
        return referenceY + 1;
    }

    private static boolean isValidStandingFloor(BuildingManager.BlockReader reader, int x, int y, int z) {
        if (y <= 1 || y >= 295) {
            return false;
        }
        String floor = reader.getBlockId(x, y, z);
        if (isPassableBlock(floor) || isRoofOrOverheadBlock(floor)) {
            return false;
        }
        String head1 = reader.getBlockId(x, y + 1, z);
        String head2 = reader.getBlockId(x, y + 2, z);
        return isPassableBlock(head1) && isPassableBlock(head2);
    }

    /** True if (x, z) lies inside one of the legacy SettlementBuilder procedural pads. */
    public static boolean isInsideLegacyStructure(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        int dx = x - site.getX();
        int dz = z - site.getZ();
        // Town Hall: [-4..4, -4..4]
        if (Math.abs(dx) <= 4 && Math.abs(dz) <= 4) {
            return true;
        }
        // Workshop: [6..10, -2..2]
        if (dx >= 6 && dx <= 10 && Math.abs(dz) <= 2) {
            return true;
        }
        // Warehouse: [-10..-6, -2..2]
        if (dx >= -10 && dx <= -6 && Math.abs(dz) <= 2) {
            return true;
        }
        // Defenses: [-2..2, -11..-7]
        if (Math.abs(dx) <= 2 && dz >= -11 && dz <= -7) {
            return true;
        }
        return false;
    }

    /** True if (x, z) is inside any known building footprint or legacy structure pad. */
    public static boolean isInsideAnyBuilding(ColonySite site, int x, int z) {
        if (site == null) {
            return false;
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
            FootprintBox f = b.getFootprint();
            if (x >= f.minX() && x <= f.maxX() && z >= f.minZ() && z <= f.maxZ()) {
                return true;
            }
        }
        return site.getBuildings().isEmpty() && isInsideLegacyStructure(site, x, z);
    }

    /**
     * Picks an outdoor ground-level spawn spot {x, standY, z} for colonist {@code index},
     * preferring the Town Hall entrance plaza and avoiding all building footprints.
     */
    public static int[] pickSpawnSpot(ColonySite site, int index, int total) {
        if (site == null) {
            return new int[]{0, 65, 0};
        }
        int baseX = site.getX();
        int baseY = site.getY();
        int baseZ = site.getZ() + 6; // South plaza just outside a 9x9 Town Hall

        Optional<ColonyBuilding> th = site.findTownHall();
        if (th.isPresent()) {
            FootprintBox f = th.get().getFootprint();
            int[] door = BuildingEntrances.entranceOutside(th.get());
            baseY = th.get().getAnchorY();
            if (door != null && !isInsideAnyBuilding(site, door[0], door[2])) {
                baseX = door[0];
                baseZ = door[2];
            } else {
                baseX = th.get().getAnchorX();
                baseZ = f.maxZ() + 2;
            }
        } else {
            List<ColonyBuilding> list = site.getBuildings();
            if (!list.isEmpty()) {
                ColonyBuilding b = list.get(Math.floorMod(index, list.size()));
                int[] door = BuildingEntrances.entranceOutside(b);
                if (door != null) {
                    baseX = door[0];
                    baseY = b.getAnchorY();
                    baseZ = door[2];
                }
            }
        }

        // Fan out cleanly in front of the entrance without overlapping any building footprint
        int[][] offsets = {
                {0, 0}, {-2, 1}, {2, 1}, {0, 2}, {-3, 2}, {3, 2},
                {-1, 3}, {1, 3}, {-4, 1}, {4, 1}, {0, 4}, {-2, 4}, {2, 4}
        };
        for (int attempt = 0; attempt < offsets.length; attempt++) {
            int[] off = offsets[(index + attempt) % offsets.length];
            int cx = baseX + off[0];
            int cz = baseZ + off[1];
            if (!isInsideAnyBuilding(site, cx, cz)) {
                return new int[]{cx, baseY + 1, cz};
            }
        }
        return new int[]{baseX, baseY + 1, baseZ + 2};
    }
}
