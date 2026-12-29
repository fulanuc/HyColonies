package com.hycolonies;

import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.TerrainFillPlan;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.housing.HousingRegistry;
import com.hycolonies.core.colonist.ColonistRecord;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CaneMenuAndTextContractTest {

    @Tag("fast")
    @Test
    void riverFaceBesideFootprintIsFilledEvenWhenWaterIsDeep() {
        assertFalse(TerrainFillPlan.skipWater(1, 8));
        assertFalse(TerrainFillPlan.skipWater(2, 3));
        assertTrue(TerrainFillPlan.skipWater(2, 4));
    }

    @Tag("content")
    @Test
    void visibleUiAndLangDoNotSayBlueprint() throws Exception {
        Path root = Path.of("src/main/resources");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path p : files.filter(f -> {
                String n = f.getFileName().toString();
                return n.endsWith(".ui") || n.endsWith(".lang");
            }).toList()) {
                String text = Files.readString(p).toLowerCase(Locale.ROOT);
                assertFalse(text.contains("blueprint"), p.toString());
            }
        }
    }

    @Tag("fast")
    @Test
    void townHallCourtyardIsNotTreatedAsAnotherBuildingForGathering() {
        ColonySite site = new ColonySite("c", "C", com.hycolonies.core.SiteOriginType.PLAYER_COLONY,
                com.hycolonies.core.ColonyStage.PIONEERS_ARRIVED, com.hycolonies.core.ColonySpecialization.FARMING, 0, 64, 0, 0L);
        ColonyBuilding hall = new ColonyBuilding(
                "th", BuildingType.TOWN_HALL, "classic", 4, 4,
                0, 64, 0, 0, false, 13, 13, 12, ColonyBuilding.State.ACTIVE);
        site.addBuilding(hall);
        assertFalse(NightGatheringPlanner.insideOtherBuilding(site, 0, 4));
        assertTrue(NightGatheringPlanner.insideBuilding(site, 0, 4));
    }
}
