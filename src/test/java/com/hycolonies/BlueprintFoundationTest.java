package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.colonist.ColonistRecord;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Colony foundation and discovered native villages use blueprints (construction sites raised by the
 * Builder) instead of the old procedural builder.
 */
class BlueprintFoundationTest {

    @Test
    void playerFoundationCreatesTownHallAndBuilderHutAsConstructionSites() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(11L);
        ColonySite site = reg.registerPlayerColony("nova", "Nova", 100, 64, 100, ColonySpecialization.FARMING);
        assertTrue(site.getBuildings().isEmpty());

        assertTrue(NativeVillageDevelopment.seedPlayerColonyFoundation(site, reg.getCurrentDay()));

        ColonyBuilding th = site.findTownHall().orElseThrow();
        assertEquals(0, th.getLevel(), "Town Hall starts as level-0 construction site");
        assertEquals(ColonyBuilding.State.CONSTRUCTING, th.getState());
        ColonyBuilding hut = site.getBuildings().stream()
                .filter(b -> b.getType() == BuildingType.BUILDER_HUT).findFirst().orElseThrow();
        assertEquals(0, hut.getLevel());
        assertEquals(ColonyBuilding.State.CONSTRUCTING, hut.getState());
        assertEquals(2, site.getBuildings().size());
        assertEquals(2, site.getBuildOrderQueue().getActiveOrders().size());
        assertTrue(site.getColonists().stream().anyMatch(c -> c.getRole() == WorkerRole.BUILDER), "a Builder exists");
        assertNull(site.getLastBuiltStage(), "no procedural stage was materialized");

        // Idempotent
        assertFalse(NativeVillageDevelopment.seedPlayerColonyFoundation(site, reg.getCurrentDay()));
        assertEquals(2, site.getBuildings().size());
    }

    @Test
    void foundationDoesNotTouchNpcVillages() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(12L);
        ColonySite v = reg.registerNativeVillage("vila", "Vila", 0, 64, 0, ColonySpecialization.FARMING);
        assertFalse(NativeVillageDevelopment.seedPlayerColonyFoundation(v, 0L));
        assertTrue(v.getBuildings().isEmpty());
    }

    @Test
    void discoveredVillageGetsTownHallUnderConstructionBeforeDailyTick() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(13L);
        ColonySite v = reg.registerNativeVillage("descoberta", "Descoberta", 300, 64, 300, ColonySpecialization.LOGGING);
        assertTrue(v.getBuildings().isEmpty());

        assertTrue(NativeVillageDevelopment.prepareOnDiscovery(v, reg.getCurrentDay()));
        ColonyBuilding th = v.findTownHall().orElseThrow();
        assertEquals(BuildingType.TOWN_HALL, th.getType());
        assertEquals(0, th.getLevel());
        assertEquals(ColonyBuilding.State.CONSTRUCTING, th.getState());
        assertNull(v.getLastBuiltStage(), "no procedural stage was materialized");
        assertTrue(v.getColonists().stream().anyMatch((ColonistRecord c) -> c.getRole() == WorkerRole.BUILDER));

        // Second visit does nothing
        assertFalse(NativeVillageDevelopment.prepareOnDiscovery(v, reg.getCurrentDay()));
        assertEquals(1, v.getBuildings().size());
    }

    @Test
    void dormantRuinIsNotSeededOnDiscovery() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(14L);
        ColonySite ruin = reg.registerAbandonedRuin("ruina", "Ruina", 0, 64, 0, 0.0, ColonySpecialization.MINING);
        ruin.setStage(ColonyStage.DORMANT_RUIN);
        assertFalse(NativeVillageDevelopment.prepareOnDiscovery(ruin, 0L));
        assertTrue(ruin.getBuildings().isEmpty());
    }

    @Test
    void legacyProceduralSiteStillMigratesToBlueprintBuildings() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(15L);
        ColonySite old = reg.registerPlayerColony("antiga", "Antiga", 0, 64, 0, ColonySpecialization.MIXED);
        assertTrue(old.getBuildings().isEmpty());
        assertTrue(BuildingManager.migrateLegacySite(old));
        assertFalse(old.getBuildings().isEmpty());
        assertTrue(old.findTownHall().isPresent());
    }

    @Test
    void foundingAndBuildCommandsNoLongerUseProceduralBuilder() throws Exception {
        for (String f : new String[]{
                "src/main/java/com/hycolonies/hytale/HyColoniesCommand.java",
                "src/main/java/com/hycolonies/hytale/BirdEyePlacementController.java",
                "src/main/java/com/hycolonies/hytale/HyColoniesOverviewPage.java",
                "src/main/java/com/hycolonies/hytale/WorldProximityCoordinator.java"}) {
            String src = Files.readString(Path.of(f));
            assertFalse(src.contains("materializeColonyNow"), f + " still calls materializeColonyNow");
            assertFalse(src.contains("materializeIncremental"), f + " still calls materializeIncremental");
        }
        String cmd = Files.readString(Path.of("src/main/java/com/hycolonies/hytale/HyColoniesCommand.java"));
        assertTrue(cmd.contains("DebugBuildService.execute"), "/hycolonies build must go through DebugBuildService");
    }
}
