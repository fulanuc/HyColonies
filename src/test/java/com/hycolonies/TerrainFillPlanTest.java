package com.hycolonies;

import com.hycolonies.core.building.FootprintBox;
import com.hycolonies.core.building.TerrainFillPlan;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TerrainFillPlanTest {

    private static final FootprintBox BOX = new FootprintBox(0, 8, 64, 74, 0, 8);

    @Tag("fast")
    @Test
    void marginStaysLevelWithFloorThenRampDropsOnePerRing() {
        assertEquals(1, TerrainFillPlan.ringOf(BOX, -1, 4));
        assertEquals(3, TerrainFillPlan.ringOf(BOX, 11, 4));
        assertEquals(0, TerrainFillPlan.ringOf(BOX, 4, 4));
        for (int ring = 1; ring <= 3; ring++) {
            assertEquals(64, TerrainFillPlan.targetTop(64, ring, 3, 1), "ring " + ring);
        }
        assertEquals(63, TerrainFillPlan.targetTop(64, 4, 3, 1));
        assertEquals(62, TerrainFillPlan.targetTop(64, 5, 3, 1));
    }

    @Tag("fast")
    @Test
    void tightSpaceUsesSmallerMarginAndSteeperRamp() {
        assertEquals(3, TerrainFillPlan.chooseMargin(false));
        assertEquals(1, TerrainFillPlan.chooseStep(false));
        assertEquals(1, TerrainFillPlan.chooseMargin(true));
        assertEquals(2, TerrainFillPlan.chooseStep(true));
        assertEquals(64, TerrainFillPlan.targetTop(64, 1, 1, 2));
        assertEquals(62, TerrainFillPlan.targetTop(64, 2, 1, 2));
    }

    @Tag("fast")
    @Test
    void deepWaterIsRejectedAndShallowWaterMayBeFilled() {
        assertTrue(TerrainFillPlan.isDeepWater(true, true));
        assertFalse(TerrainFillPlan.isDeepWater(true, false));
        assertFalse(TerrainFillPlan.isDeepWater(false, true));
    }

    @Tag("fast")
    @Test
    void surfaceUsesSampledBiomeTop() {
        assertEquals("Soil_Grass_Cold", TerrainFillPlan.surfaceBlock("Soil_Grass_Cold"));
        assertEquals("Sand_White", TerrainFillPlan.surfaceBlock("Sand_White"));
        assertEquals("Soil_Grass", TerrainFillPlan.surfaceBlock(null));
    }

    @Tag("fast")
    @Test
    void entranceStepsOnlyWhereEmbankmentDoesNotCover() {
        assertFalse(TerrainFillPlan.needsEntranceStep(true));
        assertTrue(TerrainFillPlan.needsEntranceStep(false));
    }
}
