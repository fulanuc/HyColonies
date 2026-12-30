package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;

import java.util.Locale;

/** Town Hall level required to start a new building. Existing buildings and orders are unaffected. */
public final class BuildingUnlocks {
    private BuildingUnlocks() {
    }

    public static int requiredTownHallLevel(BuildingType type) {
        if (type == null) return BuildingType.MAX_LEVEL;
        return switch (type) {
            case TOWN_HALL, HOUSE, BUILDER_HUT, FARM, WAREHOUSE, LUMBER_CAMP -> 1;
            case COURIER_HUT, TAVERN -> 2;
        };
    }

    /** Same progression for categories that do not have a building type yet. */
    public static int requiredTownHallLevel(String category) {
        if (category == null) return BuildingType.MAX_LEVEL;
        String c = category.trim().toUpperCase(Locale.ROOT);
        var existing = BuildingType.parse(c);
        if (existing.isPresent()) return requiredTownHallLevel(existing.get());
        return switch (c) {
            case "MINE", "MINER", "MINERS_HUT", "QUARRY" -> 2;
            case "CRAFT", "CRAFTS", "BLACKSMITH", "FORGE", "SAWMILL_CRAFT", "STONE_MASON",
                 "CARPENTER", "BAKERY", "GUARD", "GUARD_POST", "GUARD_TOWER" -> 3;
            default -> 4;
        };
    }

    public static boolean unlocked(int townHallLevel, BuildingType type) {
        if (type == null) return false;
        int required = requiredTownHallLevel(type);
        // Initial buildings remain available while the first Town Hall is being built.
        return required <= 1 || townHallLevel >= required;
    }

    public static boolean unlocked(ColonySite site, BuildingType type) {
        return site != null && unlocked(site.getTownHallLevel(), type);
    }

    /** Null when the building can be started. */
    public static String lockReason(ColonySite site, BuildingType type) {
        if (unlocked(site, type)) return null;
        return "Requer Prefeitura Nv " + requiredTownHallLevel(type);
    }
}
