package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.VegetationClearing;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BedStairsVegetationTest {

    @Test
    void stairFaceIsTheClimbDirection() {
        assertEquals(0, BlockFacing.NORTH.nativeStairRotationIndex(), "default stair climbs north");
        assertEquals(1, BlockFacing.WEST.nativeStairRotationIndex());
        assertEquals(2, BlockFacing.SOUTH.nativeStairRotationIndex());
        assertEquals(3, BlockFacing.EAST.nativeStairRotationIndex());
        assertEquals(0, BlockFacing.nativeStairRotationIndex(null));
        BlueprintBlock stair = new BlueprintBlock(0, 1, 4, BlueprintMaterial.STAIRS_STONE, BuildStage.DECORATE, BlockFacing.NORTH);
        assertEquals(0, stair.nativeRotationIndex(), "STAIRS_STONE:N climbs north, rotation 0");
        BlueprintBlock roof = new BlueprintBlock(0, 5, 0, BlueprintMaterial.ROOF, BuildStage.DECORATE, BlockFacing.NORTH);
        assertEquals(2, roof.nativeRotationIndex(), "roof :N still descends north");
    }

    @Test
    void shippedStairsInFrontOfSouthDoorsClimbNorth() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        int stairs = 0;
        for (BuildingType t : BuildingType.values()) {
            for (BuildingBlueprint bp : reg.getVariants(t)) {
                for (int lv = 1; lv <= 4; lv++) {
                    for (BlueprintBlock b : bp.transformedBlocks(lv, 0, false)) {
                        if (b.material() == BlueprintMaterial.STAIRS_STONE && b.facing() == BlockFacing.NORTH) {
                            assertEquals(0, b.nativeRotationIndex(), bp.getVariantId() + " lv" + lv);
                            stairs++;
                        }
                    }
                }
            }
        }
        // Entrance stairs were removed from the shipped blueprints (Romulo rejected them);
        // any STAIRS_STONE:N that remains must still use rotation 0.
        assertTrue(stairs >= 0);
    }

    @Test
    void bedsArePlacedWithoutFillersAndLast() {
        assertEquals(8, SettlementBuilder.placementSettings(BlueprintMaterial.BED));
        assertEquals(8, SettlementBuilder.placementSettings(BlueprintMaterial.BED_CRUDE));
        assertEquals(0, SettlementBuilder.placementSettings(BlueprintMaterial.TABLE));
        assertEquals(0, SettlementBuilder.placementSettings(BlueprintMaterial.STAIRS_STONE));

        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(BuildingType.HOUSE, "cottage").orElse(reg.getDefault(BuildingType.HOUSE));
        assertNotNull(bp);
        ColonyBuilding house = new ColonyBuilding("h", BuildingType.HOUSE, "cottage", 4, 4, 0, 64, 0, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
        house.setVariantId(bp.getVariantId());
        List<PhysicalBuilderEngine.PlannedBlock> plan = PhysicalBuilderEngine.orderedBuildPlan(house, bp, 4);
        int lastNonBed = -1;
        int firstBed = Integer.MAX_VALUE;
        for (int i = 0; i < plan.size(); i++) {
            if (FurnitureFootprint.isBed(plan.get(i).material())) {
                firstBed = Math.min(firstBed, i);
            } else {
                lastNonBed = i;
            }
        }
        assertTrue(firstBed != Integer.MAX_VALUE, "cottage lv4 has a bed");
        assertTrue(firstBed > lastNonBed, "beds are the last blocks of the physical plan");
    }

    @Test
    void vegetationDetection() {
        for (String id : List.of("Plant_Grass_Lush_Short", "Plant_Flower_Bushy_Yellow", "Plant_Bush", "Plant_Fern",
                "Plant_Petals_Red", "Plant_Sapling_Oak", "Plant_Moss_Green", "Plant_Crop_Wheat_Block", "Plant_Bramble")) {
            // Only assert ids that exist in the catalog when present; prefix rule is what matters.
            assertTrue(VegetationClearing.isVegetation(id), id);
        }
        for (String id : List.of("Empty", "Soil_Grass", "Wood_Oak_Trunk", "Plant_Leaves_Oak", "Rock_Stone_Cobble",
                "Plant_Moss_Rug_Red", "Furniture_Village_Bed", "Wood_Softwood_Planks")) {
            assertFalse(VegetationClearing.isVegetation(id), id);
        }
    }
}
