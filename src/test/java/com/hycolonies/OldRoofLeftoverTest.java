package com.hycolonies;

import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.building.RoofPieceFootprint;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ribeira-house-3, debugbuild Nv4: old straw roof stayed on the pillow of a 2nd-floor bed
 * and in the corner behind a lantern. Those cells are furniture occupancy, not blueprint blocks.
 */
class OldRoofLeftoverTest {

    @Tag("fast")
    @Test
    void cellsAboveBedsAndBesideFurnitureAreNotKeptWhenTheNewPlanIsAir() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        int checked = 0;
        for (String variant : new String[]{"cottage", "l_shape", "manor"}) {
            BuildingBlueprint bp = reg.getBlueprint(BuildingType.HOUSE, variant).orElseThrow();
            ColonyBuilding building = new ColonyBuilding(
                    "h", BuildingType.HOUSE, variant, 3, 4,
                    0, 64, 0, 0, false,
                    bp.getFootprintWidth(), bp.getFootprintDepth(), bp.getMaxHeight(),
                    ColonyBuilding.State.ACTIVE);
            Set<String> kept = SettlementBuilder.blueprintSolidCells(building, bp, 4, 64);
            Set<String> placed = new HashSet<>();
            for (BlueprintBlock b : bp.transformedBlocks(4, 0, false)) {
                placed.add(b.dx() + "," + (64 + b.dy()) + "," + b.dz());
                int[] filler = RoofPieceFootprint.fillerCell(b);
                if (filler != null) {
                    placed.add(filler[0] + "," + (64 + filler[1]) + "," + filler[2]);
                }
            }
            for (BlueprintBlock b : bp.transformedBlocks(4, 0, false)) {
                if (!FurnitureFootprint.isBed(b.material())) {
                    continue;
                }
                for (int[] off : FurnitureFootprint.occupiedOffsets(b.material(), b.facing())) {
                    if (off[0] == 0 && off[1] == 0 && off[2] == 0) {
                        continue;
                    }
                    String key = (b.dx() + off[0]) + "," + (64 + b.dy() + off[1]) + "," + (b.dz() + off[2]);
                    if (placed.contains(key)) {
                        continue;
                    }
                    assertFalse(kept.contains(key), variant + " keeps leftover cell " + key + " beside/above bed");
                    checked++;
                }
            }
            assertTrue(kept.containsAll(placed.stream().filter(k -> {
                // every placed non-air cell stays
                return true;
            }).toList()) || kept.containsAll(placed));
        }
        assertTrue(checked > 0, "expected furniture occupancy cells that the new plan leaves as air");
    }

    @Tag("fast")
    @Test
    void upgradeScanRemovesOldRoofAboveABedInsideTheFootprint() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(BuildingType.HOUSE, "cottage").orElseThrow();
        ColonyBuilding building = new ColonyBuilding(
                "h", BuildingType.HOUSE, "cottage", 3, 4,
                0, 64, 0, 0, false,
                bp.getFootprintWidth(), bp.getFootprintDepth(), bp.getMaxHeight(),
                ColonyBuilding.State.ACTIVE);
        Set<String> placed = new HashSet<>();
        for (BlueprintBlock b : bp.transformedBlocks(4, 0, false)) {
            placed.add(b.dx() + "," + (64 + b.dy()) + "," + b.dz());
            int[] filler = RoofPieceFootprint.fillerCell(b);
            if (filler != null) {
                placed.add(filler[0] + "," + (64 + filler[1]) + "," + filler[2]);
            }
        }
        int[] target = null;
        outer:
        for (BlueprintBlock b : bp.transformedBlocks(4, 0, false)) {
            if (!FurnitureFootprint.isBed(b.material())) {
                continue;
            }
            for (int[] off : FurnitureFootprint.occupiedOffsets(b.material(), b.facing())) {
                if (off[1] != 1) {
                    continue;
                }
                String key = (b.dx() + off[0]) + "," + (64 + b.dy() + off[1]) + "," + (b.dz() + off[2]);
                if (!placed.contains(key)) {
                    target = new int[]{b.dx() + off[0], 64 + b.dy() + off[1], b.dz() + off[2]};
                    break outer;
                }
            }
        }
        assertTrue(target != null, "cottage Nv4 should have air above a bed");
        int tx = target[0], ty = target[1], tz = target[2];
        var scan = BuildingManager.scanFootprintForUpgrade(building, bp, (x, y, z) ->
                x == tx && y == ty && z == tz ? "Wood_Softwood_Roof" : "Empty");
        boolean found = scan.blockers().stream().anyMatch(b -> b.x() == tx && b.y() == ty && b.z() == tz);
        assertTrue(found, "upgrade must queue the old roof above the bed at " + tx + "," + ty + "," + tz);

        var outside = BuildingManager.scanFootprintForUpgrade(building, bp, (x, y, z) ->
                x == building.getFootprint().minX() - 3 && y == ty && z == tz ? "Wood_Planks_Player" : "Empty");
        boolean touched = outside.blockers().stream().anyMatch(b -> b.x() == building.getFootprint().minX() - 3);
        assertFalse(touched, "player blocks outside the footprint must not be queued");
    }
}
