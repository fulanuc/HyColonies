package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.movement.BuildingEntrances;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class InteriorFurnitureTest {

    private static final List<BlueprintMaterial> FURNITURE = List.of(
            BlueprintMaterial.BED_CRUDE, BlueprintMaterial.BED, BlueprintMaterial.TABLE, BlueprintMaterial.CHAIR,
            BlueprintMaterial.STOOL, BlueprintMaterial.SHELF, BlueprintMaterial.BOOKCASE, BlueprintMaterial.BARREL,
            BlueprintMaterial.WARDROBE, BlueprintMaterial.BUILDER_BENCH, BlueprintMaterial.WORKBENCH,
            BlueprintMaterial.SAW_BENCH, BlueprintMaterial.FARM_BENCH, BlueprintMaterial.MAP, BlueprintMaterial.RUG,
            BlueprintMaterial.CANDLE, BlueprintMaterial.PLANTER);

    private static Set<String> vanilla() throws Exception {
        Set<String> ids = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                InteriorFurnitureTest.class.getResourceAsStream("/vanilla_block_ids_0.8.3.txt"), StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) {
                ids.add(l.trim());
            }
        }
        return ids;
    }

    @Test
    void everyFurnitureIdAndAlternativeExistsInVanilla() throws Exception {
        Set<String> ids = vanilla();
        assertEquals(17, FURNITURE.size());
        for (BlueprintMaterial m : FURNITURE) {
            assertTrue(FurnitureFootprint.isFurniture(m), m.name());
            NativeBlockPalette.Entry e = NativeBlockPalette.entry(m);
            assertNotNull(e, m.name());
            for (String id : e.resolutionOrder()) {
                assertTrue(ids.contains(id), m + " -> " + id);
            }
            assertEquals(BuildStage.INTERIOR, m.defaultBuildStage(0), m + " on floor layer");
            assertEquals(BuildStage.INTERIOR, m.defaultBuildStage(1), m.name());
        }
        assertEquals("Furniture_Crude_Bed", NativeBlockPalette.primaryId(BlueprintMaterial.BED_CRUDE));
        assertEquals("Bench_Lumbermill", NativeBlockPalette.primaryId(BlueprintMaterial.SAW_BENCH));
        assertEquals("Plant_Moss_Rug_Red", NativeBlockPalette.primaryId(BlueprintMaterial.RUG));
    }

    @Test
    void interiorStageComesAfterDecorateAndBeforeComplete() {
        assertEquals(BuildStage.INTERIOR, BuildStage.DECORATE.next());
        assertEquals(BuildStage.COMPLETE, BuildStage.INTERIOR.next());
        assertTrue(BuildStage.INTERIOR.getOrder() > BuildStage.DECORATE.getOrder());
    }

    @Test
    void paletteAcceptsFaceOnFurniture() {
        var e = BlueprintRegistry.parsePaletteEntry("BED:E", "j", "test");
        assertEquals(BlueprintMaterial.BED, e.material());
        assertEquals(BlockFacing.EAST, e.facing());
        var w = BlueprintRegistry.parsePaletteEntry("WARDROBE:w", "M", "test");
        assertEquals(BlockFacing.WEST, w.facing());
    }

    @Test
    void footprintsMatchTheArteiroConventionAndRotateWithFace() {
        // Village bed FACE south: real Bed_Village hitbox, 2 columns (x 0..1) by 3 rows toward +Z (z 0..2), height 2.
        List<int[]> bed = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.BED, null);
        assertEquals(12, bed.size());
        assertTrue(has(bed, 1, 0, 2));
        assertTrue(has(bed, 0, 1, 0));
        assertFalse(has(bed, 0, 0, -1), "the bed no longer reserves the cell opposite FACE");
        // Crude bed FACE south: anchor and (0,+1), toward FACE.
        List<int[]> crude = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.BED_CRUDE, BlockFacing.SOUTH);
        assertEquals(2, crude.size());
        assertArrayEquals(new int[]{0, 1}, new int[]{crude.get(1)[0], crude.get(1)[2]});
        // Crude bed FACE east: (0,+1) -> (1, 0)
        List<int[]> bedE = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.BED_CRUDE, BlockFacing.EAST);
        assertArrayEquals(new int[]{1, 0}, new int[]{bedE.get(1)[0], bedE.get(1)[2]});
        // Village bed FACE north: extends toward -Z and -X.
        List<int[]> bedN = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.BED, BlockFacing.NORTH);
        assertTrue(has(bedN, -1, 0, -2));
        assertFalse(has(bedN, 1, 0, 1));
        // Table 2x2
        assertEquals(4, FurnitureFootprint.occupiedOffsets(BlueprintMaterial.TABLE, BlockFacing.SOUTH).size());
        // Wardrobe south: (0,0), (-1,0); plus the cell above each (height 2)
        List<int[]> wr = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.WARDROBE, BlockFacing.SOUTH);
        assertEquals(4, wr.size());
        // Wardrobe east: (-1,0) -> (0,1)
        List<int[]> wrE = FurnitureFootprint.occupiedOffsets(BlueprintMaterial.WARDROBE, BlockFacing.EAST);
        assertArrayEquals(new int[]{0, 1}, new int[]{wrE.get(1)[0], wrE.get(1)[2]});
        // Chair hitbox reaches Y 1.25: the cell above is reserved.
        assertEquals(2, FurnitureFootprint.occupiedOffsets(BlueprintMaterial.CHAIR, BlockFacing.WEST).size());
        assertEquals(1, FurnitureFootprint.occupiedOffsets(BlueprintMaterial.BOOKCASE, BlockFacing.SOUTH).size());
    }

    @Test
    void validationReportsOverlapInsideReservedCells() {
        List<BlueprintBlock> ok = List.of(
                new BlueprintBlock(0, 1, 0, BlueprintMaterial.BED, BuildStage.INTERIOR, BlockFacing.SOUTH));
        assertTrue(FurnitureFootprint.findOverlaps(ok).isEmpty());
        List<BlueprintBlock> bad = new ArrayList<>(ok);
        bad.add(new BlueprintBlock(0, 1, 1, BlueprintMaterial.CRATE, BuildStage.DECORATE));
        assertEquals(1, FurnitureFootprint.findOverlaps(bad).size());
    }

    @Test
    void shippedBlueprintsHaveNoFurnitureOverlap() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (BuildingType t : BuildingType.values()) {
            for (BuildingBlueprint bp : reg.getVariants(t)) {
                for (int lv = 1; lv <= 4; lv++) {
                    List<String> problems = FurnitureFootprint.findOverlaps(bp.transformedBlocks(lv, 0, false));
                    assertTrue(problems.isEmpty(), bp.getVariantId() + " lv" + lv + ": " + problems);
                }
            }
        }
    }

    @Test
    void builderPlanSkipsBlocksInsideReservedFurnitureCells() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(5L);
        ColonySite site = registry.registerPlayerColony("casa", "Casa", 0, 64, 0, ColonySpecialization.FARMING);
        ColonyBuilding house = BuildingManager.placeBuilding(site, BuildingType.HOUSE, null, 0, 64, 0, 0, false, 0L).building();
        house.setLevel(1);
        BuildingBlueprint bp = BlueprintRegistry.getInstance().getDefault(BuildingType.HOUSE);
        List<PhysicalBuilderEngine.PlannedBlock> plan = PhysicalBuilderEngine.orderedBuildPlan(house, bp, 1);
        assertFalse(plan.isEmpty());
        // Interior blocks, when present, are planned after every non-interior block.
        int lastOther = -1;
        int firstInterior = Integer.MAX_VALUE;
        for (int i = 0; i < plan.size(); i++) {
            if (plan.get(i).stage() == BuildStage.INTERIOR) {
                firstInterior = Math.min(firstInterior, i);
            } else {
                lastOther = i;
            }
        }
        assertTrue(firstInterior > lastOther);
    }

    @Test
    void rugIsNotAWallForDoorDetection() {
        assertTrue(BlueprintMaterial.RUG.isSoftDecor());
        assertTrue(FurnitureFootprint.isWalkable(BlueprintMaterial.RUG));
        assertFalse(FurnitureFootprint.isWalkable(BlueprintMaterial.TABLE));
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (BuildingBlueprint bp : reg.getVariants(BuildingType.HOUSE)) {
            assertNotNull(BuildingEntrances.localDoor(bp, 1));
        }
    }

    @Test
    void colonistsWithoutBedsAreNotAssignedSleep() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(6L);
        ColonySite site = registry.registerPlayerColony("sono", "Sono", 0, 64, 0, ColonySpecialization.FARMING);
        assertTrue(BedSleepPlanner.assign(site).isEmpty());
        assertTrue(BedSleepPlanner.bedsOf(null).isEmpty());
    }

    private static boolean has(List<int[]> cells, int dx, int dy, int dz) {
        for (int[] c : cells) {
            if (c[0] == dx && c[1] == dy && c[2] == dz) {
                return true;
            }
        }
        return false;
    }
}
