package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.PanelOrientation;
import com.hycolonies.core.building.VegetationClearing;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WindowWaterVegetationTest {

    @Tag("fast")
    @Test
    void windowsFollowTheWallPlaneAfterRotation() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        int alongX = 0;
        int alongZ = 0;
        for (BuildingType t : BuildingType.values()) {
            for (BuildingBlueprint bp : reg.getVariants(t)) {
                for (int lv = 1; lv <= 4; lv++) {
                    for (int rot = 0; rot < 4; rot++) {
                        List<BlueprintBlock> raw = bp.transformedBlocks(lv, rot, false);
                        List<BlueprintBlock> oriented = PanelOrientation.orient(raw);
                        for (int i = 0; i < raw.size(); i++) {
                            BlueprintBlock b = oriented.get(i);
                            if (b.material() != BlueprintMaterial.GLASS || raw.get(i).facing() != null || b.facing() == null) {
                                continue;
                            }
                            int idx = BlockFacing.nativeRoofRotationIndex(b.facing());
                            if (idx == 0 || idx == 2) {
                                alongX++;
                            } else {
                                alongZ++;
                            }
                        }
                    }
                }
            }
        }
        assertTrue(alongX > 0, "some windows sit in walls running along X");
        assertTrue(alongZ > 0, "some windows sit in walls running along Z");
    }

    @Tag("fast")
    @Test
    void rotatingTheBuildingSwapsWindowPlane() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(BuildingType.HOUSE, "cottage").orElse(reg.getDefault(BuildingType.HOUSE));
        int changed = 0;
        int compared = 0;
        List<BlueprintBlock> a = PanelOrientation.orient(bp.transformedBlocks(4, 0, false));
        List<BlueprintBlock> b = PanelOrientation.orient(bp.transformedBlocks(4, 1, false));
        for (int i = 0; i < a.size() && i < b.size(); i++) {
            if ((a.get(i).material() != BlueprintMaterial.GLASS && a.get(i).material() != BlueprintMaterial.WINDOW_TAVERN)
                    || a.get(i).facing() == null || b.get(i).facing() == null) {
                continue;
            }
            compared++;
            int ia = BlockFacing.nativeRoofRotationIndex(a.get(i).facing()) % 2;
            int ib = BlockFacing.nativeRoofRotationIndex(b.get(i).facing()) % 2;
            if (ia != ib) {
                changed++;
            }
        }
        assertTrue(compared > 0, "cottage lv4 has windows");
        assertEquals(compared, changed, "a 90 degree building rotation swaps every window plane");
    }

    @Tag("fast")
    @Test
    void explicitGlassFaceIsKept() {
        BlueprintBlock glass = new BlueprintBlock(0, 1, 0, BlueprintMaterial.GLASS, null, BlockFacing.EAST);
        BlueprintBlock wallA = new BlueprintBlock(-1, 1, 0, BlueprintMaterial.WOOD_PLANK, null);
        BlueprintBlock wallB = new BlueprintBlock(1, 1, 0, BlueprintMaterial.WOOD_PLANK, null);
        List<BlueprintBlock> out = PanelOrientation.orient(List.of(glass, wallA, wallB));
        assertEquals(BlockFacing.EAST, out.get(0).facing());
        assertEquals(1, BlockFacing.nativeRoofRotationIndex(BlockFacing.EAST));
        assertEquals(0, BlockFacing.nativeRoofRotationIndex(BlockFacing.SOUTH));
    }

    @Tag("fast")
    @Test
    void doorWithoutFaceAlignsWithWallAlongZ() {
        BlueprintBlock door = new BlueprintBlock(0, 1, 0, BlueprintMaterial.DOOR, null);
        BlueprintBlock north = new BlueprintBlock(0, 1, -1, BlueprintMaterial.PLASTER, null);
        BlueprintBlock south = new BlueprintBlock(0, 1, 1, BlueprintMaterial.PLASTER, null);
        List<BlueprintBlock> out = PanelOrientation.orient(List.of(door, north, south));
        assertEquals(BlockFacing.EAST, out.get(0).facing(), "wall along Z -> yaw Ninety, index 1");
    }

    @Tag("fast")
    @Test
    void leavesCountAsPlantsToClear() {
        assertTrue(VegetationClearing.isPlantOrLeaves("Plant_Leaves_Oak"));
        assertTrue(VegetationClearing.isVegetation("Plant_Grass_Tall"));
        assertFalse(VegetationClearing.isPlantOrLeaves("Plant_Moss_Rug"));
        assertTrue(SettlementBuilder.isWaterFluidId("Water_Source"));
        assertTrue(SettlementBuilder.isWaterFluidId("Water"));
        assertFalse(SettlementBuilder.isWaterFluidId("Empty"));
        for (String id : List.of("Plant_Grass_Lush_Short", "Plant_Flower_Bushy_Yellow", "Plant_Bush", "Plant_Fern",
                "Plant_Petals_Red", "Plant_Sapling_Oak", "Plant_Moss_Green", "Plant_Crop_Wheat_Block", "Plant_Bramble")) {
            assertTrue(VegetationClearing.isVegetation(id), id);
        }
        for (String id : List.of("Empty", "Soil_Grass", "Wood_Oak_Trunk", "Plant_Leaves_Oak", "Rock_Stone_Cobble",
                "Plant_Moss_Rug_Red", "Furniture_Village_Bed", "Wood_Softwood_Planks")) {
            assertFalse(VegetationClearing.isVegetation(id), id);
        }
    }
}
