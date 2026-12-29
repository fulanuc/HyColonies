package com.hycolonies.core.map;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.PermissionService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Data for the markers HyColonies adds to Hytale's native world map: the colony centre (named,
 * with the colony emblem icon), each building (type and level) and optionally each colonist.
 * Pure data; {@code ColonyWorldMapMarkerProvider} turns it into protocol markers.
 */
public final class ColonyMapMarkers {

    public enum Kind { COLONY_CENTER, BUILDING, COLONIST }

    public record MarkerSpec(String id, Kind kind, String label, String icon, boolean major,
                             double x, double y, double z) {
    }

    /** Vanilla marker icons. Colony and built-building markers use the custom HyColonies pins
     *  (Common/UI/WorldMap/MapMarkers/HyColonies_*.png); these remain for planned buildings and colonists. */
    public static final String ICON_COLONY_FALLBACK = "Home.png";
    public static final String ICON_BUILDING = "Prefab.png";
    public static final String ICON_BUILDING_PLANNED = "Coordinate.png";
    public static final String ICON_COLONIST = "Player.png";
    public static final String ICON_GUARD = "HuntSite.png";

    private ColonyMapMarkers() {
    }

    public static String prefix(String colonyId) {
        return "hycolonies-" + colonyId + "-";
    }

    public static List<MarkerSpec> generate(ColonySite site, ColonyMapSnapshot snap, boolean includeColonists) {
        List<MarkerSpec> out = new ArrayList<>();
        String p = prefix(site.getId());
        var flag = snap.getFlag();
        String colonyIcon = com.hycolonies.core.flag.FlagAssets.colonyMarkerIcon(flag);
        out.add(new MarkerSpec(p + "center", Kind.COLONY_CENTER,
                snap.getColonyName() + " [" + flag.getColor().getDisplayName() + "]",
                colonyIcon, true, site.getX() + 0.5, site.getY() + 1.0, site.getZ() + 0.5));
        for (ColonyMapSnapshot.BuildingView b : snap.getBuildings()) {
            String label = b.name() + " Nv " + b.level() + (b.built() ? "" : " (planejado)");
            out.add(new MarkerSpec(p + "b-" + b.id(), Kind.BUILDING, label,
                    b.built() ? iconFor(b.type()) : ICON_BUILDING_PLANNED, b.type() == BuildingType.TOWN_HALL,
                    b.centerX() + 0.5, b.anchorY() + 1.0, b.centerZ() + 0.5));
        }
        if (includeColonists) {
            int ci = 0;
            for (ColonyMapSnapshot.ColonistView c : snap.getColonists()) {
                ci++;
                String cid = (c.id() != null && !c.id().isBlank() ? c.id() : "anon") + "-" + ci;
                out.add(new MarkerSpec(p + "c-" + cid, Kind.COLONIST,
                        c.name() + " - " + c.roleName(),
                        c.role() == WorkerRole.GUARD ? ICON_GUARD : ICON_COLONIST, false,
                        c.x(), c.y() + 1.0, c.z()));
            }
        }
        return out;
    }

    /** Custom 24 px pin for the building type; vanilla prefab icon if the type has no art. */
    public static String iconFor(BuildingType type) {
        String custom = com.hycolonies.core.flag.FlagAssets.buildingMarkerIcon(type);
        return custom != null ? custom : ICON_BUILDING;
    }

    /**
     * Who sees a colony's markers: everyone while permissions are not enforced for that colony;
     * otherwise players whose rank allows opening the colony screens (ACCESS_UI).
     */
    public static boolean canView(ColonySite site, UUID player) {
        if (site == null) {
            return false;
        }
        if (!PermissionService.isEnforced(site)) {
            return true;
        }
        return player != null && PermissionService.allows(site, player, ColonyAction.ACCESS_UI);
    }
}
