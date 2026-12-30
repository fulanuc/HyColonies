package com.hycolonies.core.housing;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.eventlog.ColonyEventCategory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Source of truth for who lives where. Each colonist has at most one house.
 * House capacity = level (1..4). Keeps {@code residentColonistIds} and {@code homeBuildingId} in sync.
 */
public final class HousingRegistry {

    public enum Kind { MOVED_IN, LEFT, HOMELESS, DEMOLISHED }

    public record Change(Kind kind, String colonistId, String houseId, String message) {
    }

    private HousingRegistry() {
    }

    public static int capacity(ColonyBuilding house) {
        if (house == null || house.getType() == null || !house.getType().isResidential() || house.getLevel() <= 0) {
            return 0;
        }
        if (house.getType().isTavern()) {
            return PopulationCap.bedsOf(house);
        }
        return Math.max(0, Math.min(4, house.getLevel()));
    }

    private static boolean readyHouse(ColonySite site, String id) {
        if (id == null) {
            return false;
        }
        return site.findBuilding(id).map(b -> capacity(b) > 0).orElse(false);
    }

    public static List<ColonyBuilding> houses(ColonySite site) {
        List<ColonyBuilding> out = new ArrayList<>();
        if (site == null) {
            return out;
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (capacity(b) > 0) {
                out.add(b);
            }
        }
        return out;
    }

    public static List<String> residentsOf(ColonySite site, ColonyBuilding house) {
        List<String> out = new ArrayList<>();
        if (house == null) {
            return out;
        }
        for (String id : house.getResidentColonistIds()) {
            if (id != null && !out.contains(id) && site.findColonist(id).isPresent()) {
                out.add(id);
            }
        }
        return out;
    }

    public static List<ColonistRecord> homeless(ColonySite site) {
        List<ColonistRecord> out = new ArrayList<>();
        if (site == null) {
            return out;
        }
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && !readyHouse(site, c.getHomeBuildingId())) {
                out.add(c);
            }
        }
        return out;
    }

    /** Index of the resident in the house list, or -1. Bed index equals this index. */
    public static int bedIndexOf(ColonySite site, String colonistId) {
        ColonistRecord c = site.findColonist(colonistId).orElse(null);
        if (c == null || !readyHouse(site, c.getHomeBuildingId())) {
            return -1;
        }
        ColonyBuilding house = site.findBuilding(c.getHomeBuildingId()).orElse(null);
        return residentsOf(site, house).indexOf(colonistId);
    }

    private static void log(ColonySite site, String message) {
        if (site.getEventLog() != null) {
            site.getEventLog().add(currentDay(site), ColonyEventCategory.COLONIST, message, null, null);
        }
    }

    private static long currentDay(ColonySite site) {
        try {
            var entries = site.getEventLog().getEntries();
            return entries.isEmpty() ? 0 : entries.get(entries.size() - 1).getGameDay();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static String houseLabel(ColonyBuilding h) {
        return h.getType().getDisplayName() + " (" + h.getId() + ")";
    }

    private static void removeFromAll(ColonySite site, String colonistId) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null) {
                b.removeResident(colonistId);
            }
        }
    }

    /**
     * Repairs old saves: missing colonists, duplicates, colonist in two houses, homeBuildingId without list,
     * house missing or unfinished, excess over capacity. Then houses the homeless.
     */
    public static List<Change> reconcile(ColonySite site) {
        List<Change> changes = new ArrayList<>();
        if (site == null) {
            return changes;
        }
        // 1. Drop missing colonists and duplicates inside each list. Unfinished or non-residential lists are cleared.
        Map<String, List<String>> lists = new LinkedHashMap<>();
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
            List<String> kept = new ArrayList<>();
            if (capacity(b) > 0) {
                for (String id : b.getResidentColonistIds()) {
                    if (id != null && site.findColonist(id).isPresent() && !kept.contains(id)) {
                        kept.add(id);
                    }
                }
            }
            lists.put(b.getId(), kept);
        }
        // 2. Choose one house per colonist.
        Map<String, String> chosen = new LinkedHashMap<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            String preferred = c.getHomeBuildingId();
            List<String> listed = new ArrayList<>();
            for (ColonyBuilding h : houses(site)) {
                if (lists.get(h.getId()).contains(c.getId())) {
                    listed.add(h.getId());
                }
            }
            if (readyHouse(site, preferred)) {
                chosen.put(c.getId(), preferred);
            } else if (!listed.isEmpty()) {
                chosen.put(c.getId(), listed.get(0));
            }
        }
        // 3. Rebuild each house in its own resident order, then colonists who point here but were not listed.
        Map<String, List<String>> rebuilt = new LinkedHashMap<>();
        Set<String> homelessNow = new HashSet<>();
        for (ColonyBuilding h : houses(site)) {
            List<String> order = new ArrayList<>();
            for (String id : lists.get(h.getId())) {
                if (h.getId().equals(chosen.get(id)) && !order.contains(id)) {
                    order.add(id);
                }
            }
            for (ColonistRecord c : site.getColonists()) {
                if (c != null && h.getId().equals(chosen.get(c.getId())) && !order.contains(c.getId())) {
                    order.add(c.getId());
                }
            }
            int cap = capacity(h);
            List<String> keep = new ArrayList<>(order.subList(0, Math.min(cap, order.size())));
            for (int i = cap; i < order.size(); i++) {
                homelessNow.add(order.get(i));
            }
            rebuilt.put(h.getId(), keep);
        }
        // 4. Write back only when something changed, so a consistent save stays identical.
        for (ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
            List<String> want = rebuilt.getOrDefault(b.getId(), List.of());
            if (!want.equals(new ArrayList<>(b.getResidentColonistIds()))) {
                for (String id : new ArrayList<>(b.getResidentColonistIds())) {
                    b.removeResident(id);
                }
                for (String id : want) {
                    b.addResident(id);
                }
            }
        }
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            String houseId = null;
            for (Map.Entry<String, List<String>> e : rebuilt.entrySet()) {
                if (e.getValue().contains(c.getId())) {
                    houseId = e.getKey();
                    break;
                }
            }
            boolean had = c.getHomeBuildingId() != null || chosen.containsKey(c.getId());
            if (houseId != null) {
                ColonyBuilding h = site.findBuilding(houseId).orElse(null);
                c.setHomeBuildingId(houseId);
                if (h != null) {
                    c.setHousingLevel(h.getLevel());
                }
            } else {
                c.setHomeBuildingId(null);
                c.setHousingLevel(0);
                if (had) {
                    changes.add(new Change(Kind.HOMELESS, c.getId(), null, c.getName() + " está sem casa."));
                }
            }
        }
        return changes;
    }

    /** Houses homeless colonists. Builders first, then roster order. Does not move anyone who already has a house. */
    public static List<Change> autoAssign(ColonySite site) {
        return autoAssign(site, true);
    }

    /** Same as {@link #autoAssign(ColonySite)} but does not write event-log entries (save migration). */
    public static List<Change> autoAssignSilently(ColonySite site) {
        return autoAssign(site, false);
    }

    private static List<Change> autoAssign(ColonySite site, boolean logEvents) {
        List<Change> changes = new ArrayList<>();
        if (site == null) {
            return changes;
        }
        List<ColonistRecord> waiting = new ArrayList<>();
        for (ColonistRecord c : homeless(site)) {
            if (c.getRole() == WorkerRole.BUILDER) {
                waiting.add(c);
            }
        }
        for (ColonistRecord c : homeless(site)) {
            if (c.getRole() != WorkerRole.BUILDER && !isGuardHousedAtPost(site, c)) {
                waiting.add(c);
            }
        }
        for (ColonistRecord c : waiting) {
            for (ColonyBuilding house : houses(site)) {
                if (residentsOf(site, house).size() < capacity(house)) {
                    removeFromAll(site, c.getId());
                    house.addResident(c.getId());
                    c.setHomeBuildingId(house.getId());
                    c.setHousingLevel(house.getLevel());
                    int bed = residentsOf(site, house).indexOf(c.getId()) + 1;
                    String msg = c.getName() + " mudou-se para a " + houseLabel(house) + ", cama " + bed + ".";
                    changes.add(new Change(Kind.MOVED_IN, c.getId(), house.getId(), msg));
                    if (logEvents) {
                        log(site, msg);
                    }
                    break;
                }
            }
        }
        return changes;
    }

    /**
     * Hook for guards: when a guard post exists, guards live there instead of a house.
     * No guard post building exists yet, so this returns false.
     */
    public static boolean isGuardHousedAtPost(ColonySite site, ColonistRecord c) {
        return false;
    }

    public static String assign(ColonySite site, String houseId, String colonistId, boolean moveFromOtherHouse) {
        ColonyBuilding house = site.findBuilding(houseId).orElse(null);
        ColonistRecord c = site.findColonist(colonistId).orElse(null);
        if (house == null || c == null) {
            return "Casa ou colono não encontrado.";
        }
        if (capacity(house) <= 0) {
            return "A casa ainda não terminou de ser construida.";
        }
        if (house.getId().equals(c.getHomeBuildingId()) && house.getResidentColonistIds().contains(c.getId())) {
            return c.getName() + " já mora em " + house.getId() + ".";
        }
        boolean housedElsewhere = readyHouse(site, c.getHomeBuildingId());
        if (housedElsewhere && !moveFromOtherHouse) {
            return c.getName() + " mora em outra casa. Use Trazer.";
        }
        if (residentsOf(site, house).size() >= capacity(house)) {
            return "Casa lotada (capacidade: " + capacity(house) + ").";
        }
        removeFromAll(site, c.getId());
        house.addResident(c.getId());
        c.setHomeBuildingId(house.getId());
        c.setHousingLevel(house.getLevel());
        int bed = residentsOf(site, house).indexOf(c.getId()) + 1;
        String msg = c.getName() + " mudou-se para a " + houseLabel(house) + ", cama " + bed + ".";
        log(site, msg);
        return msg;
    }

    public static String unassign(ColonySite site, String colonistId, String actor) {
        ColonistRecord c = site.findColonist(colonistId).orElse(null);
        if (c == null) {
            return "Colono não encontrado.";
        }
        String prev = c.getHomeBuildingId();
        removeFromAll(site, c.getId());
        c.setHomeBuildingId(null);
        c.setHousingLevel(0);
        if (prev != null) {
            String msg = actor == null
                    ? c.getName() + " saiu da Casa (" + prev + ")."
                    : c.getName() + " foi tirado da Casa (" + prev + ") por " + actor + ".";
            log(site, msg);
            log(site, c.getName() + " está sem casa.");
            return msg;
        }
        return c.getName() + " já estava sem casa.";
    }

    /** Called before a house is removed. Residents become homeless, then homeless are rehoused if there is room. */
    public static List<Change> onDemolished(ColonySite site, ColonyBuilding building) {
        List<Change> changes = new ArrayList<>();
        if (site == null || building == null) {
            return changes;
        }
        List<String> residents = new ArrayList<>(building.getResidentColonistIds());
        int n = 0;
        for (String id : residents) {
            ColonistRecord c = site.findColonist(id).orElse(null);
            if (c != null) {
                c.setHomeBuildingId(null);
                c.setHousingLevel(0);
                n++;
            }
        }
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && building.getId().equals(c.getHomeBuildingId())) {
                c.setHomeBuildingId(null);
                c.setHousingLevel(0);
            }
        }
        for (String id : new ArrayList<>(building.getResidentColonistIds())) {
            building.removeResident(id);
        }
        if (n > 0) {
            String msg = "Casa (" + building.getId() + ") demolida: " + n + " moradores ficaram sem casa.";
            changes.add(new Change(Kind.DEMOLISHED, null, building.getId(), msg));
            log(site, msg);
        }
        return changes;
    }
}
