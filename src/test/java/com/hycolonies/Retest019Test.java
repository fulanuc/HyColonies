package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.GatheringGround;
import com.hycolonies.core.colonist.StairClimbRoute;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Retest019Test {

    private static ColonySite siteWithHall() {
        ColonySite site = new ColonySite("ribeira", "Ribeira", SiteOriginType.PLAYER_COLONY,
                ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 0, 118, 0, 0L);
        ColonyBuilding hall = new ColonyBuilding("hall", BuildingType.TOWN_HALL, "classic", 1, 1,
                0, 118, 0, 0, false, 9, 9, 11, ColonyBuilding.State.ACTIVE);
        site.addBuilding(hall);
        return site;
    }

    @Tag("fast")
    @Test
    void homelessSpotsRejectWaterFenceAndOffTerrace() {
        ColonySite site = siteWithHall();
        Map<String, String> blocks = new HashMap<>();
        GatheringGround.Probe probe = new GatheringGround.Probe() {
            @Override public String blockId(int x, int y, int z) {
                return blocks.getOrDefault(x + "," + y + "," + z, y <= 117 ? "Soil_Grass" : "Empty");
            }
            @Override public boolean fluid(int x, int y, int z) {
                return x >= 6 && z <= -4;
            }
        };
        assertTrue(GatheringGround.validSpot(probe, site, 0, 118, 0, 2.5, 118, 1.5));
        assertFalse(GatheringGround.validSpot(probe, site, 0, 118, 0, 6.5, 118, -4.5), "river");
        blocks.put("1,118,0", "Wood_Oak_Fence");
        assertFalse(GatheringGround.validSpot(probe, site, 0, 118, 0, 2.5, 118, 0.5), "fence between spot and fire");
        assertFalse(GatheringGround.onTownHallTerrace(site, 40, 40), "outside terrace");
    }

    @Tag("fast")
    @Test
    void upstairsBedRouteUsesInternalStairsBottomToTop() {
        ColonyBuilding house = new ColonyBuilding("casa", BuildingType.HOUSE, "cottage", 4, 4,
                0, 64, 0, 0, false, 9, 9, 11, ColonyBuilding.State.ACTIVE);
        var stairs = StairClimbRoute.stairsOf(house);
        assertTrue(stairs.size() >= 2, "cottage Nv4 has internal stairs: " + stairs);
        for (int i = 1; i < stairs.size(); i++) {
            assertTrue(stairs.get(i).y() >= stairs.get(i - 1).y(), "stairs ordered bottom to top");
        }
        var beds = BedSleepPlanner.bedsOf(house);
        var upstairs = beds.stream().filter(b -> b.y() >= 64 + 5).findFirst().orElseThrow();
        List<StairClimbRoute.Point> route = StairClimbRoute.routeToBed(house, 65, upstairs);
        assertFalse(route.isEmpty());
        assertEquals(stairs.get(0), route.get(0));
        assertEquals(upstairs.x() + 0.5, route.get(route.size() - 1).x(), 1e-6);
        assertEquals(upstairs.y(), route.get(route.size() - 1).y(), 1e-6);
    }

    @Tag("fast")
    @Test
    void oldSaveHeightIsRewrittenFromCurrentBlueprint() {
        ColonyBuilding old = new ColonyBuilding("h", BuildingType.HOUSE, "cottage", 4, 4,
                0, 64, 0, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
        assertEquals(9, old.getMaxHeight());
        old.syncSavedBoundsFromBlueprint();
        assertEquals(11, old.getMaxHeight());
    }

    @Tag("content")
    @Test
    void caneShortcutCellResolvesTexturesFromPagesFolder() throws Exception {
        String ui = java.nio.file.Files.readString(java.nio.file.Path.of(
                "src/main/resources/Common/UI/Custom/Pages/HyColoniesCaneShortcutCell.ui"));
        assertTrue(ui.contains("../HyColonies/CardBg.png"));
        assertTrue(ui.contains("../HyColonies/Icons/Building_TownHall.png"));
        assertFalse(ui.contains("\"HyColonies/"));
    }
}
