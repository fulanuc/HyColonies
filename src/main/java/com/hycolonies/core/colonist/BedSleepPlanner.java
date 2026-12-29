package com.hycolonies.core.colonist;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Night sleep assignment: each colonist whose home (HOUSE) is finished and contains a BED or
 * BED_CRUDE gets one bed. Beds are read from the house blueprint, so no extra save data is needed.
 */
public final class BedSleepPlanner {

    private BedSleepPlanner() {
    }

    /** A bed: anchor block position and a standing spot beside it. */
    public record BedSlot(String buildingId, int x, int y, int z, int standX, int standY, int standZ) {
    }

    public static List<BedSlot> bedsOf(ColonyBuilding house) {
        List<BedSlot> out = new ArrayList<>();
        if (house == null || house.getLevel() <= 0) {
            return out;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(house.getType(), house.getVariantId()).orElse(reg.getDefault(house.getType()));
        if (bp == null) {
            return out;
        }
        for (BlueprintBlock b : bp.transformedBlocks(house.getLevel(), house.getRotationSteps(), house.isMirrored())) {
            if (!FurnitureFootprint.isBed(b.material())) {
                continue;
            }
            int x = house.getAnchorX() + b.dx();
            int y = house.getAnchorY() + b.dy();
            int z = house.getAnchorZ() + b.dz();
            // Stand on the foot side (opposite the front/head), outside the bed footprint.
            BlockFacing face = b.facing() == null ? BlockFacing.SOUTH : b.facing();
            // Foot side is opposite the head; the head is at (0,-1) for FACE South, so the foot side is +dz.
            int[] off = FurnitureFootprint.rotate(0, 1, face);
            out.add(new BedSlot(house.getId(), x, y, z, x + off[0], y, z + off[1]));
        }
        return out;
    }

    /** colonistId -> bed. Residents of a house first, then colonists whose homeBuildingId is that house. */
    public static Map<String, BedSlot> assign(ColonySite site) {
        Map<String, BedSlot> out = new LinkedHashMap<>();
        if (site == null) {
            return out;
        }
        Set<String> taken = new HashSet<>();
        for (ColonyBuilding house : site.getBuildings()) {
            if (house == null || !house.getType().isResidential() || house.getLevel() <= 0) {
                continue;
            }
            List<BedSlot> beds = bedsOf(house);
            if (beds.isEmpty()) {
                continue;
            }
            List<String> residents = new ArrayList<>();
            for (String id : house.getResidentColonistIds()) {
                if (id != null && !residents.contains(id)) {
                    residents.add(id);
                }
            }
            for (ColonistRecord c : site.getColonists()) {
                if (c != null && house.getId().equals(c.getHomeBuildingId()) && !residents.contains(c.getId())) {
                    residents.add(c.getId());
                }
            }
            int next = 0;
            for (String id : residents) {
                if (next >= beds.size()) {
                    break;
                }
                if (out.containsKey(id) || site.findColonist(id).isEmpty()) {
                    continue;
                }
                BedSlot bed = beds.get(next++);
                String key = bed.x() + "," + bed.y() + "," + bed.z();
                if (!taken.add(key)) {
                    continue;
                }
                out.put(id, bed);
            }
        }
        return out;
    }

    public static Optional<BedSlot> bedFor(ColonySite site, String colonistId) {
        return Optional.ofNullable(assign(site).get(colonistId));
    }

    /**
     * Residents of a finished house who did not get a bed: they sleep inside their own house
     * (anchor cell, one above the floor), never at the Town Hall gathering.
     */
    public static Map<String, BedSlot> homelessInOwnHouse(ColonySite site, Map<String, BedSlot> withBed) {
        Map<String, BedSlot> out = new LinkedHashMap<>();
        if (site == null) {
            return out;
        }
        for (ColonyBuilding house : site.getBuildings()) {
            if (house == null || !house.getType().isResidential() || house.getLevel() <= 0) {
                continue;
            }
            List<String> residents = new ArrayList<>(house.getResidentColonistIds());
            for (ColonistRecord c : site.getColonists()) {
                if (c != null && house.getId().equals(c.getHomeBuildingId()) && !residents.contains(c.getId())) {
                    residents.add(c.getId());
                }
            }
            int slot = 0;
            for (String id : residents) {
                if (withBed != null && withBed.containsKey(id)) {
                    continue;
                }
                if (out.containsKey(id) || site.findColonist(id).isEmpty()) {
                    continue;
                }
                int dx = (slot % 3) - 1;
                int dz = (slot / 3) % 3 - 1;
                slot++;
                out.put(id, new BedSlot(house.getId(),
                        house.getAnchorX() + dx, house.getAnchorY() + 1, house.getAnchorZ() + dz,
                        house.getAnchorX() + dx, house.getAnchorY() + 1, house.getAnchorZ() + dz));
            }
        }
        return out;
    }

    /** Every colonist who lives in a finished house (bed or not). */
    public static Set<String> housedColonists(ColonySite site) {
        Set<String> out = new HashSet<>();
        out.addAll(assign(site).keySet());
        out.addAll(homelessInOwnHouse(site, assign(site)).keySet());
        return out;
    }
}
