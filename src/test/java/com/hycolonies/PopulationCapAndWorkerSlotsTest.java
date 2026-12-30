package com.hycolonies;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.JobDefinition;
import com.hycolonies.core.growth.ColonyDevelopmentIndex;
import com.hycolonies.core.growth.OfflineCatchUp;
import com.hycolonies.core.housing.HousingRegistry;
import com.hycolonies.core.housing.PopulationCap;
import com.hycolonies.core.request.CourierEngine;
import com.hycolonies.core.ui.ColonyUiData;
import com.hycolonies.hytale.HyColoniesConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PopulationCapAndWorkerSlotsTest {

    @AfterEach
    void resetConfig() {
        PopulationCap.configure(PopulationCap.DEFAULT_CONFIG_CAP);
    }

    private static ColonyBuilding add(ColonySite s, String id, BuildingType type, int level) {
        ColonyBuilding b = new ColonyBuilding(id, type, null, level, Math.max(1, level),
                s.getBuildings().size() * 20, 64, 0, 0, false, 9, 9, 10,
                level > 0 ? ColonyBuilding.State.ACTIVE : ColonyBuilding.State.PLANNED);
        s.addBuilding(b);
        return b;
    }

    private static void population(ColonySite s, int n) {
        s.getEconomy().setNativeResidents(0);
        s.getEconomy().setColonists(n);
        s.getColonists().clear();
        com.hycolonies.core.colonist.ColonistFactory.syncRosterToPopulation(1L, s, 0L);
    }

    private static WorldTimeCoordinator coordinator(ColonyWorldRegistry r) {
        return new WorldTimeCoordinator(r, new RevitalizationEngine(1000, 0.0, 5),
                new CaravanSystem(0, 1), new ThreatDirector(0.0));
    }

    private static void grow(WorldTimeCoordinator c, ColonySite s, int days) {
        for (int i = 0; i < days; i++) {
            s.getEconomy().setStock(Commodity.FOOD, 1000.0);
            c.tickOneDay();
        }
    }

    @Tag("fast")
    @Test
    void capIsMinimumOfCompletedBedsTownHallAndConfig(@TempDir Path dir) throws Exception {
        ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        population(s, 2);
        assertEquals(250, HyColoniesConfig.defaults().maxPopulationPerColony);
        Path oldConfig = dir.resolve("config.json");
        Files.writeString(oldConfig, "{}");
        assertEquals(250, HyColoniesConfig.loadOrCreate(oldConfig).maxPopulationPerColony);

        ColonyBuilding town = add(s, "th", BuildingType.TOWN_HALL, 1);
        add(s, "planned", BuildingType.HOUSE, 0);
        add(s, "farm", BuildingType.FARM, 4); // work-building beds do not count
        assertEquals(0, PopulationCap.of(s));
        add(s, "home", BuildingType.HOUSE, 3);
        assertEquals(3, PopulationCap.of(s));

        for (int i = 0; i < 15; i++) {
            add(s, "h" + i, BuildingType.HOUSE, 4);
        }
        int[] expected = {10, 20, 35, 50};
        for (int lv = 1; lv <= 4; lv++) {
            town.setLevel(lv);
            assertEquals(expected[lv - 1], PopulationCap.of(s));
        }
        PopulationCap.configure(7);
        assertEquals(7, PopulationCap.of(s));
        assertEquals("2/7", ColonyUiData.kpis(s).populationText());

        PopulationCap.configure(0);
        assertEquals(0, PopulationCap.of(s));
        assertFalse(PopulationCap.canArrive(s));
        assertTrue(Double.isFinite(ColonyDevelopmentIndex.score(s)));
    }

    @Tag("fast")
    @Test
    void arrivalsRequireFreeBedAndRoomUnderCap() {
        for (SiteOriginType origin : new SiteOriginType[]{SiteOriginType.PLAYER_COLONY, SiteOriginType.NATIVE_VILLAGE}) {
            ColonyWorldRegistry r = new ColonyWorldRegistry(2L);
            ColonySite s = origin == SiteOriginType.PLAYER_COLONY
                    ? r.registerPlayerColony("s", "S", 0, 64, 0, ColonySpecialization.FARMING)
                    : r.registerNativeVillage("s", "S", 0, 64, 0, ColonySpecialization.FARMING);
            population(s, 1);
            WorldTimeCoordinator c = coordinator(r);
            var settings = new com.hycolonies.core.growth.NpcGrowthSettings();
            settings.enabled = false;
            c.getGrowthGovernor().setSettings(settings);
            ColonyBuilding town = add(s, "th", BuildingType.TOWN_HALL, 1);
            add(s, "unfinished", BuildingType.HOUSE, 0);

            grow(c, s, 10);
            assertEquals(1, s.getEconomy().getTotalPopulation(), "no arrival without a bed");
            assertEquals(0, PopulationCap.of(s), "homeless colonists do not raise the cap");

            ColonyBuilding house = add(s, "house", BuildingType.HOUSE, 2);
            grow(c, s, 10);
            assertEquals(2, s.getEconomy().getTotalPopulation());
            assertEquals(2, s.getColonists().size());
            assertTrue(HousingRegistry.homeless(s).isEmpty());

            PopulationCap.configure(1);
            house.setLevel(4);
            grow(c, s, 10);
            assertEquals(2, s.getEconomy().getTotalPopulation(), "no arrival at or above the cap");

            PopulationCap.configure(3);
            r.setLastSavedEpochMillis(1_000L);
            s.getEconomy().setStock(Commodity.FOOD, 1000.0);
            OfflineCatchUp.apply(c, 1_000L + 20L * 600_000L, 600L, 20, true);
            grow(c, s, 10);
            assertEquals(3, s.getEconomy().getTotalPopulation());

            PopulationCap.configure(PopulationCap.DEFAULT_CONFIG_CAP);
            house.setLevel(0);
            for (int i = 0; i < 4; i++) {
                add(s, "big" + i, BuildingType.HOUSE, 4);
            }
            population(s, 10);
            grow(c, s, 10);
            assertEquals(10, s.getEconomy().getTotalPopulation(), "Town Hall level 1 stops at 10");
            town.setLevel(2);
            grow(c, s, 5);
            assertEquals(11, s.getEconomy().getTotalPopulation());
        }
    }

    @Tag("fast")
    @Test
    void newPlayerColonyStartsWithFourPioneersAndThenNeedsFreeBeds() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(18L);
        ColonySite s = r.registerPlayerColony("new", "Nova", 0, 64, 0, ColonySpecialization.FARMING);
        assertEquals(4, s.getEconomy().getTotalPopulation());
        assertEquals(4, s.getColonists().size());
        assertEquals(0, PopulationCap.beds(s));
        com.hycolonies.core.building.NativeVillageDevelopment.seedPlayerColonyFoundation(s, 0L);
        assertTrue(s.getColonists().stream().anyMatch(c -> c.getRole() == com.hycolonies.core.WorkerRole.BUILDER));
        assertEquals(4, PopulationCap.population(s));

        WorldTimeCoordinator c = coordinator(r);
        s.findTownHall().orElseThrow().setLevel(1);
        s.findTownHall().orElseThrow().setState(ColonyBuilding.State.ACTIVE);
        add(s, "house", BuildingType.HOUSE, 4);
        grow(c, s, 10);
        assertEquals(4, s.getEconomy().getTotalPopulation(), "the four pioneers keep their places; no arrival without a free bed");

        add(s, "house2", BuildingType.HOUSE, 1);
        grow(c, s, 10);
        assertEquals(5, s.getEconomy().getTotalPopulation(), "one additional bed admits one colonist");

        PopulationCap.configure(2);
        ColonySite small = r.registerPlayerColony("small", "Small", 300, 64, 0, ColonySpecialization.FARMING);
        assertEquals(2, small.getEconomy().getTotalPopulation());
    }

    @Tag("fast")
    @Test
    void revitalizationMilestonesRespectTheCap() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(3L);
        ColonySite ruin = r.registerAbandonedRuin("ruin", "Ruin", 0, 64, 0, 1.0, ColonySpecialization.FARMING);
        RevitalizationEngine engine = new RevitalizationEngine(1, 0.0, 5);
        engine.tickSite(r, ruin, 1);
        int founders = ruin.getEconomy().getTotalPopulation();
        assertTrue(founders > 0);
        engine.tickSite(r, ruin, 2);
        assertEquals(founders, ruin.getEconomy().getTotalPopulation());

        add(ruin, "th", BuildingType.TOWN_HALL, 1);
        add(ruin, "a", BuildingType.HOUSE, 4);
        add(ruin, "b", BuildingType.HOUSE, 1);
        engine.tickSite(r, ruin, 3);
        assertEquals(founders + 1, ruin.getEconomy().getTotalPopulation());
    }

    @Tag("fast")
    @Test
    void everyCompletedWorkBuildingHasOneWorkerAtEveryLevel() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(4L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        int i = 0;
        for (BuildingType type : BuildingType.values()) {
            ColonyBuilding b = add(s, "b" + (i++), type, 0);
            assertEquals(0, b.getWorkerCapacity());
            for (int lv = 1; lv <= 4; lv++) {
                b.setLevel(lv);
                assertEquals(type.isWorkBuilding() ? 1 : 0, b.getWorkerCapacity(), type + " level " + lv);
                if (type.isWorkBuilding()) {
                    assertEquals(1, JobDefinition.forBuilding(type).orElseThrow().slotsForLevel(lv));
                }
            }
            if (type.isWorkBuilding()) {
                String first = s.getColonists().get(0).getId();
                BuildingManager.fireWorker(s, first);
                String second = s.getColonists().get(1).getId();
                assertTrue(BuildingManager.hireWorker(s, b.getId(), first).success());
                assertFalse(BuildingManager.hireWorker(s, b.getId(), second).success());
                BuildingManager.fireWorker(s, first);
            }
        }
    }

    @Tag("fast")
    @Test
    void warehouseAssociatesTwoCouriersPerLevelWithoutCreatingJobs() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(5L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        population(s, 7);
        ColonyBuilding wh = add(s, "wh", BuildingType.WAREHOUSE, 1);
        for (int i = 0; i < 5; i++) {
            ColonyBuilding hut = add(s, "c" + i, BuildingType.COURIER_HUT, 1);
            assertTrue(BuildingManager.hireWorker(s, hut.getId(), s.getColonists().get(i).getId()).success());
        }
        assertEquals(2, CourierEngine.warehouseAssociations(s).size());
        wh.setLevel(2);
        assertEquals(4, CourierEngine.warehouseAssociations(s).size());
        add(s, "wh2", BuildingType.WAREHOUSE, 1);
        assertEquals(5, CourierEngine.warehouseAssociations(s).size());
        assertEquals(0, wh.getWorkerCapacity());
        assertTrue(wh.getWorkerColonistIds().isEmpty());
        assertFalse(BuildingManager.hireWorker(s, wh.getId(), s.getColonists().get(6).getId()).success());
    }

    @Tag("fast")
    @Test
    void mineEmploysEitherMinerOrQuarryWorkerButNotBoth() {
        for (JobDefinition.MineSpecialty first : JobDefinition.MineSpecialty.values()) {
            JobDefinition.MineSpecialty other = first == JobDefinition.MineSpecialty.MINER
                    ? JobDefinition.MineSpecialty.QUARRY : JobDefinition.MineSpecialty.MINER;
            for (int lv = 1; lv <= 4; lv++) {
                // The mine building itself does not exist yet; exercise the shared per-building slot.
                ColonyBuilding mine = new ColonyBuilding("mine" + lv, BuildingType.FARM, null, lv, lv,
                        0, 64, 0, 0, false, 9, 9, 10, ColonyBuilding.State.ACTIVE);
                assertTrue(mine.addMineWorker("a", first));
                assertFalse(mine.addMineWorker("b", other));
                assertFalse(mine.addMineWorker("c", first));
                assertEquals(java.util.List.of("a"), mine.getWorkerColonistIds());
                mine.removeWorker("a");
                assertTrue(mine.addMineWorker("b", other));
            }
        }
    }

    @Tag("fast")
    @Test
    void oldSaveAboveLimitsKeepsResidentsAndWorkersUntilTheyLeave() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(6L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        population(s, 6);
        add(s, "th", BuildingType.TOWN_HALL, 1);
        add(s, "house", BuildingType.HOUSE, 2);
        add(s, "farm", BuildingType.FARM, 4);

        String a = s.getColonists().get(0).getId();
        String b = s.getColonists().get(1).getId();
        String c = s.getColonists().get(2).getId();
        assertTrue(BuildingManager.hireWorker(s, "farm", a).success());

        // Simulate a save written when a level-4 farm had four worker slots.
        JsonObject root = JsonParser.parseString(ColonyPersistenceCodec.toJson(r)).getAsJsonObject();
        JsonObject site = root.getAsJsonObject("sites").getAsJsonObject("p");
        JsonObject savedFarm = null;
        for (var e : site.getAsJsonArray("buildings")) {
            if ("farm".equals(e.getAsJsonObject().get("id").getAsString())) {
                savedFarm = e.getAsJsonObject();
            }
        }
        assertNotNull(savedFarm);
        savedFarm.getAsJsonArray("workerColonistIds").add(b);
        for (var e : site.getAsJsonArray("colonists")) {
            JsonObject col = e.getAsJsonObject();
            if (b.equals(col.get("id").getAsString())) {
                col.addProperty("workBuildingId", "farm");
                col.addProperty("role", "FARMER");
            }
        }

        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(root.toString());
        ColonySite old = loaded.findSite("p").orElseThrow();
        ColonyBuilding oldFarm = old.findBuilding("farm").orElseThrow();
        grow(coordinator(loaded), old, 10);

        assertEquals(6, old.getColonists().size());
        assertEquals(6, old.getEconomy().getTotalPopulation());
        assertEquals(2, PopulationCap.of(old));
        assertEquals(java.util.List.of(a, b), oldFarm.getWorkerColonistIds());
        assertEquals("farm", old.findColonist(b).orElseThrow().getWorkBuildingId());

        // Re-selecting an existing assignment keeps it.
        assertTrue(BuildingManager.hireWorker(old, "farm", b).success());
        assertFalse(BuildingManager.hireWorker(old, "farm", c).success());

        BuildingManager.fireWorker(old, a);
        assertFalse(BuildingManager.hireWorker(old, "farm", c).success(), "one worker still remains");
        BuildingManager.fireWorker(old, b);
        assertTrue(BuildingManager.hireWorker(old, "farm", c).success());
    }
}
