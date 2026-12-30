package com.hycolonies.core.map;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.FlagService;
import com.hycolonies.core.permission.PermissionService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable top-down view of one colony: building footprints (reserved final area + current level),
 * colonist positions and roles, colony area and flag. Shared by the ASCII map, the Town Hall
 * "Planta da cidade" page and the native world-map markers. Pure logic, no Hytale types.
 */
public final class ColonyMapSnapshot {

    public record BuildingView(String id, BuildingType type, String name, int level, int targetLevel,
                               ColonyBuilding.State state, int minX, int maxX, int minZ, int maxZ,
                               int anchorX, int anchorY, int anchorZ, int index) {
        public int centerX() { return (minX + maxX) / 2; }
        public int centerZ() { return (minZ + maxZ) / 2; }
        public boolean contains(int x, int z) { return x >= minX && x <= maxX && z >= minZ && z <= maxZ; }
        public boolean built() { return level > 0; }
    }

    public record ColonistView(String id, String name, WorkerRole role, String roleName, double x, double y, double z,
                               boolean livePosition) {
    }

    /** Supplies live world positions of colonist NPCs (null when the NPC is not loaded). */
    public interface ColonistPositionSource {
        double[] positionOf(ColonistRecord colonist);
    }

    private final String colonyId;
    private final String colonyName;
    private final int centerX;
    private final int centerY;
    private final int centerZ;
    private final int areaMinX;
    private final int areaMaxX;
    private final int areaMinZ;
    private final int areaMaxZ;
    private final List<BuildingView> buildings;
    private final List<ColonistView> colonists;
    private final ColonyFlag flag;

    private ColonyMapSnapshot(ColonySite site, List<BuildingView> buildings, List<ColonistView> colonists) {
        this.colonyId = site.getId();
        this.colonyName = site.getName();
        this.centerX = site.getX();
        this.centerY = site.getY();
        this.centerZ = site.getZ();
        int minX = centerX - PermissionService.MIN_AREA_HALF_SIZE;
        int maxX = centerX + PermissionService.MIN_AREA_HALF_SIZE;
        int minZ = centerZ - PermissionService.MIN_AREA_HALF_SIZE;
        int maxZ = centerZ + PermissionService.MIN_AREA_HALF_SIZE;
        for (BuildingView b : buildings) {
            minX = Math.min(minX, b.minX() - 4);
            maxX = Math.max(maxX, b.maxX() + 4);
            minZ = Math.min(minZ, b.minZ() - 4);
            maxZ = Math.max(maxZ, b.maxZ() + 4);
        }
        this.areaMinX = minX;
        this.areaMaxX = maxX;
        this.areaMinZ = minZ;
        this.areaMaxZ = maxZ;
        this.buildings = List.copyOf(buildings);
        this.colonists = List.copyOf(colonists);
        this.flag = FlagService.flagOf(site).copy();
    }

    public static ColonyMapSnapshot of(ColonySite site, ColonistPositionSource live) {
        site.ensureBuildingsInitialized();
        site.ensureColonistsInitialized();
        List<BuildingView> bs = new ArrayList<>();
        Map<String, ColonyBuilding> byId = new HashMap<>();
        int idx = 1;
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null || b.getType() == null) {
                continue;
            }
            FootprintBox f = b.getFootprint();
            bs.add(new BuildingView(b.getId(), b.getType(), b.getType().getDisplayName(), b.getLevel(),
                    b.getTargetLevel(), b.getState(), f.minX(), f.maxX(), f.minZ(), f.maxZ(),
                    b.getAnchorX(), b.getAnchorY(), b.getAnchorZ(), idx++));
            byId.put(b.getId(), b);
        }
        List<ColonistView> cs = new ArrayList<>();
        Map<String, Integer> slotPerBuilding = new HashMap<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            double[] p = live != null ? live.positionOf(c) : null;
            boolean livePos = p != null;
            if (p == null) {
                // Not loaded: stand at the workplace, otherwise at home, otherwise at the colony centre.
                String bid = c.getWorkBuildingId() != null && byId.containsKey(c.getWorkBuildingId())
                        ? c.getWorkBuildingId()
                        : (c.getHomeBuildingId() != null && byId.containsKey(c.getHomeBuildingId())
                        ? c.getHomeBuildingId() : null);
                if (bid != null) {
                    ColonyBuilding b = byId.get(bid);
                    FootprintBox f = b.getFootprint();
                    int slot = slotPerBuilding.merge(bid, 1, Integer::sum) - 1;
                    int w = Math.max(1, f.width());
                    p = new double[]{f.minX() + 0.5 + (slot % w), b.getAnchorY(), f.maxZ() + 1.5 + (slot / w)};
                } else {
                    int slot = slotPerBuilding.merge("@center", 1, Integer::sum) - 1;
                    p = new double[]{site.getX() + 0.5 + (slot % 5) - 2, site.getY(), site.getZ() + 3.5 + (slot / 5)};
                }
            }
            String roleName = c.getRole() != null ? ColonistRecord.roleDisplayName(c.getRole()) : "Colono";
            cs.add(new ColonistView(c.getId(), c.getName(), c.getRole(), roleName, p[0], p[1], p[2], livePos));
        }
        return new ColonyMapSnapshot(site, bs, cs);
    }

    public String getColonyId() { return colonyId; }
    public String getColonyName() { return colonyName; }
    public int getCenterX() { return centerX; }
    public int getCenterY() { return centerY; }
    public int getCenterZ() { return centerZ; }
    public int getAreaMinX() { return areaMinX; }
    public int getAreaMaxX() { return areaMaxX; }
    public int getAreaMinZ() { return areaMinZ; }
    public int getAreaMaxZ() { return areaMaxZ; }
    public List<BuildingView> getBuildings() { return buildings; }
    public List<ColonistView> getColonists() { return colonists; }
    public ColonyFlag getFlag() { return flag; }

    /** Building whose reserved footprint contains (x, z), if any. */
    public BuildingView buildingAt(int x, int z) {
        for (BuildingView b : buildings) {
            if (b.contains(x, z)) {
                return b;
            }
        }
        return null;
    }

    public static char symbolFor(BuildingType type) {
        if (type == null) {
            return '?';
        }
        return switch (type) {
            case TOWN_HALL -> 'P';
            case HOUSE -> 'C';
            case BUILDER_HUT -> 'B';
            case FARM -> 'F';
            case LUMBER_CAMP -> 'M';
            case WAREHOUSE -> 'A';
            case COURIER_HUT -> 'E';
            case TAVERN -> 'V';
        };
    }

    public static char symbolFor(WorkerRole role) {
        if (role == null) {
            return 'o';
        }
        return switch (role) {
            case FARMER -> 'f';
            case MINER -> 'm';
            case LOGGER -> 'l';
            case SMITH -> 's';
            case GUARD -> 'g';
            case COURIER -> 'e';
            case MERCHANT -> 't';
            case BUILDER -> 'b';
        };
    }

    /** UI colour (hex) for a building type on the Town Hall plan. */
    public static String uiColorFor(BuildingType type) {
        if (type == null) {
            return "#888888";
        }
        return switch (type) {
            case TOWN_HALL -> "#d9a93a";
            case HOUSE -> "#c98b5a";
            case BUILDER_HUT -> "#b5651d";
            case FARM -> "#6fae3c";
            case LUMBER_CAMP -> "#3f7d3a";
            case WAREHOUSE -> "#5b7fa6";
            case COURIER_HUT -> "#9a6fc0";
            case TAVERN -> "#c98b3c";
        };
    }
}
