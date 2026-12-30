package com.hycolonies.core.housing;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Single source of the population cap: min(beds in completed homes and taverns,
 * Town Hall cap by level, server config). Homeless colonists never increase the cap.
 * This service never removes existing colonists.
 */
public final class PopulationCap {
    public static final int DEFAULT_CONFIG_CAP = 250;
    public static final int FOUNDING_PIONEERS = 4;

    private static volatile int configuredCap = DEFAULT_CONFIG_CAP;
    private static final Map<BuildingBlueprint.LevelBlueprint, Integer> BED_COUNTS =
            Collections.synchronizedMap(new IdentityHashMap<>());

    private PopulationCap() {
    }

    public static void configure(int cap) {
        configuredCap = Math.max(0, cap);
    }

    public static int configuredCap() {
        return configuredCap;
    }

    public static int townHallCap(int level) {
        if (level <= 0) return 0;
        return switch (Math.min(4, level)) {
            case 1 -> 10;
            case 2 -> 20;
            case 3 -> 35;
            default -> 50;
        };
    }

    public static int calculate(int beds, int townHallLevel, int configCap) {
        return Math.max(0, Math.min(Math.max(0, beds), Math.min(townHallCap(townHallLevel), Math.max(0, configCap))));
    }

    /** Beds that provide housing in one completed building. */
    public static int bedsOf(ColonyBuilding b) {
        if (b == null || b.getType() == null || b.getLevel() <= 0
                || !(b.getType().isResidential() || b.getType().isTavern())) {
            return 0;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId()).orElseGet(() -> reg.getDefault(b.getType()));
        if (bp == null) {
            return 0;
        }
        BuildingBlueprint.LevelBlueprint lv = bp.getLevel(b.getLevel());
        if (lv == null) {
            return 0;
        }
        Integer cached = BED_COUNTS.get(lv);
        if (cached != null) {
            return cached;
        }
        int count = 0;
        for (BlueprintBlock block : lv.localBlocks()) {
            if (FurnitureFootprint.isBed(block.material())) {
                count++;
            }
        }
        BED_COUNTS.put(lv, count);
        return count;
    }

    public static int beds(ColonySite site) {
        if (site == null) {
            return 0;
        }
        int total = 0;
        for (ColonyBuilding b : site.getBuildings()) {
            total += bedsOf(b);
        }
        return total;
    }

    public static int of(ColonySite site) {
        return site == null ? 0 : of(site, configuredCap);
    }

    public static int of(ColonySite site, int configCap) {
        if (site == null) {
            return 0;
        }
        return calculate(beds(site), site.getTownHallLevel(), configCap);
    }

    public static int population(ColonySite site) {
        if (site == null) {
            return 0;
        }
        return Math.max(site.getEconomy().getTotalPopulation(), site.getColonists().size());
    }

    /** Every existing colonist, including homeless ones, reserves one bed before newcomers. */
    public static int freeBeds(ColonySite site) {
        return site == null ? 0 : Math.max(0, beds(site) - population(site));
    }

    public static int availableArrivals(ColonySite site) {
        if (site == null) {
            return 0;
        }
        int beds = beds(site);
        int pop = population(site);
        int cap = calculate(beds, site.getTownHallLevel(), configuredCap);
        return Math.max(0, Math.min(beds - pop, cap - pop));
    }

    public static boolean canArrive(ColonySite site) {
        return availableArrivals(site) > 0;
    }

    /** Adds up to {@code requested} colonists within the cap. Returns how many were admitted. */
    public static int admit(ColonySite site, int requested, boolean nativeResidents) {
        if (site == null || requested <= 0) {
            return 0;
        }
        int n = Math.min(requested, availableArrivals(site));
        if (n <= 0) {
            return 0;
        }
        ColonyEconomyState eco = site.getEconomy();
        // Align with a roster that may be ahead of the counters, without dropping anyone.
        int missing = site.getColonists().size() - eco.getTotalPopulation();
        if (missing > 0) {
            eco.setColonists(eco.getColonists() + missing);
        }
        if (nativeResidents) {
            eco.setNativeResidents(eco.getNativeResidents() + n);
        } else {
            eco.setColonists(eco.getColonists() + n);
        }
        return n;
    }

    public static double ratio(ColonySite site, int people) {
        int cap = of(site);
        return cap <= 0 ? 0.0 : (double) people / cap;
    }

    public static String format(ColonySite site) {
        return population(site) + "/" + of(site);
    }
}
