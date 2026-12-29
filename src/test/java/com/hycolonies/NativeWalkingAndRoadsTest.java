package com.hycolonies;

import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.movement.BuildingEntrances;
import com.hycolonies.core.movement.RoadRoutePlanner;
import com.hycolonies.core.movement.WalkProgressTracker;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class NativeWalkingAndRoadsTest {

    static final class Grid implements RoadRoutePlanner.SurfaceSampler {
        final Map<Long, String> blocks = new HashMap<>();
        String fill = "Soil_Grass";

        void set(int x, int z, String id) {
            blocks.put(((long) x << 32) ^ (z & 0xffffffffL), id);
        }

        @Override
        public String groundBlockId(int x, int z) {
            return blocks.getOrDefault(((long) x << 32) ^ (z & 0xffffffffL), fill);
        }

        @Override
        public int standY(int x, int z) {
            return 65;
        }
    }

    private static boolean routeTouches(RoadRoutePlanner.Route route, Grid g, String id) {
        // check the straight segments between waypoints
        List<RoadRoutePlanner.Waypoint> wps = route.waypoints();
        return false;
    }

    @Tag("fast")
    @Test
    void terrainClassification() {
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Rock_Stone_Cobble", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Dirt_Path", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Gravel", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Wood_Oak_Planks", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("My_Custom_Block", List.of("My_Custom_Block")));
        assertEquals(RoadRoutePlanner.Terrain.GRASS, RoadRoutePlanner.classify("Soil_Grass", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.CROP, RoadRoutePlanner.classify("Soil_Farmland", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.CROP, RoadRoutePlanner.classify("Plant_Crop_Wheat", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Pathway", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Pebbles", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.CROP, RoadRoutePlanner.classify("Soil_Dirt_Tilled", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.GRASS, RoadRoutePlanner.classify("Soil_Grass_Sunny", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.BLOCKED, RoadRoutePlanner.classify("Furniture_Crude_Brazier", List.of()));
        assertNotEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Wood_Softwood_Roof", List.of()));
        assertTrue(NightGatheringPlanner.isCampfireBlock("Furniture_Crude_Brazier"));
        assertNull(NightGatheringPlanner.classifySeatBlock("Bench_Campfire"));
        assertNotNull(NightGatheringPlanner.classifySeatBlock("Furniture_Village_Bench"));
        assertNotNull(NightGatheringPlanner.classifySeatBlock("Furniture_Crude_Stool"));
    }

    @Tag("fast")
    @Test
    void prefersRoadEvenIfLonger() {
        Grid g = new Grid();
        // road loop: north from (0,0) to (0,10), east to (20,10), south to (20,0)
        for (int z = 0; z <= 10; z++) {
            g.set(0, z, "Rock_Stone_Cobble");
            g.set(20, z, "Rock_Stone_Cobble");
        }
        for (int x = 0; x <= 20; x++) {
            g.set(x, 10, "Rock_Stone_Cobble");
        }
        RoadRoutePlanner.Route route = RoadRoutePlanner.plan(g, 0, 0, 20, 0, null, RoadRoutePlanner.CostSettings.defaults());
        assertTrue(route.usedRoad(), "route should use the road");
        boolean wentNorth = route.waypoints().stream().anyMatch(w -> w.z() >= 9.5);
        assertTrue(wentNorth, "route should follow the longer road loop instead of cutting across grass: " + route.waypoints());
        RoadRoutePlanner.Waypoint last = route.waypoints().get(route.waypoints().size() - 1);
        assertEquals(20.5, last.x(), 1e-6);
        assertEquals(0.5, last.z(), 1e-6);
    }

    @Tag("fast")
    @Test
    void avoidsCropsAndFarmland() {
        Grid g = new Grid();
        g.fill = "Soil_Dirt";
        // farmland strip blocking the straight line, with a gap at the north end
        for (int z = -5; z <= 6; z++) {
            for (int x = 9; x <= 11; x++) {
                g.set(x, z, "Soil_Farmland");
            }
        }
        // a road detour around the north side
        for (int z = 0; z <= 9; z++) {
            g.set(0, z, "Soil_Gravel");
            g.set(20, z, "Soil_Gravel");
        }
        for (int x = 0; x <= 20; x++) {
            g.set(x, 9, "Soil_Gravel");
        }
        RoadRoutePlanner.Route route = RoadRoutePlanner.plan(g, 0, 0, 20, 0, null, RoadRoutePlanner.CostSettings.defaults());
        assertTrue(route.usedRoad());
        for (RoadRoutePlanner.Waypoint w : route.waypoints()) {
            int x = (int) Math.floor(w.x());
            int z = (int) Math.floor(w.z());
            assertFalse(x >= 9 && x <= 11 && z >= -5 && z <= 6, "waypoint on farmland: " + w);
        }
    }

    @Tag("fast")
    @Test
    void fallsBackToDirectWhenNoRoad() {
        Grid g = new Grid();
        RoadRoutePlanner.Route route = RoadRoutePlanner.plan(g, 0, 0, 15, 3, null, RoadRoutePlanner.CostSettings.defaults());
        assertFalse(route.usedRoad());
        assertTrue(route.isDirect());
        assertEquals(15.5, route.waypoints().get(0).x(), 1e-6);
    }

    @Tag("fast")
    @Test
    void routeEndsAtBuildingDoor() {
        Grid g = new Grid();
        for (int x = 0; x <= 20; x++) {
            g.set(x, 0, "Rock_Stone_Cobble");
        }
        int[] door = {20, 65, 4};
        RoadRoutePlanner.Route route = RoadRoutePlanner.plan(g, 0, 0, 22, 6, door, RoadRoutePlanner.CostSettings.defaults());
        assertTrue(route.usedRoad());
        List<RoadRoutePlanner.Waypoint> wps = route.waypoints();
        assertEquals(20.5, wps.get(wps.size() - 2).x(), 1e-6);
        assertEquals(4.5, wps.get(wps.size() - 2).z(), 1e-6);
        assertEquals(22.5, wps.get(wps.size() - 1).x(), 1e-6);
    }

    @Tag("fast")
    @Test
    void steeringIndexAdvancesAndLooksAhead() {
        List<RoadRoutePlanner.Waypoint> wps = List.of(
                new RoadRoutePlanner.Waypoint(0.5, 65, 0.5),
                new RoadRoutePlanner.Waypoint(4.5, 65, 0.5),
                new RoadRoutePlanner.Waypoint(8.5, 65, 0.5),
                new RoadRoutePlanner.Waypoint(30.5, 65, 0.5));
        assertEquals(2, RoadRoutePlanner.selectSteeringIndex(wps, 0, 0.5, 0.5, 1.3, 10.0));
        assertEquals(3, RoadRoutePlanner.selectSteeringIndex(wps, 2, 8.0, 0.5, 1.3, 10.0));
    }

    @Tag("fast")
    @Test
    void stuckDetectionTriggersFallbackThenRetriesNative() {
        WalkProgressTracker t = new WalkProgressTracker(12.0, 30.0);
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "d", 20.0, false, 0));
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "d", 15.0, false, 5000));
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "d", 15.0, false, 16000));
        assertEquals(WalkProgressTracker.Decision.FALLBACK, t.update("npc", "d", 15.1, false, 17000));
        assertTrue(t.shouldLogFallback("npc"));
        assertFalse(t.shouldLogFallback("npc"));
        assertEquals(WalkProgressTracker.Decision.FALLBACK, t.update("npc", "d", 12.0, false, 30000));
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "d", 10.0, false, 47000));
        assertEquals(1, t.fallbackCount("npc"));
    }

    @Tag("fast")
    @Test
    void newDestinationResetsStuckTimerAndArrivalClears() {
        WalkProgressTracker t = new WalkProgressTracker(12.0, 30.0);
        t.update("npc", "a", 20.0, false, 0);
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "b", 20.0, false, 11000));
        assertEquals(WalkProgressTracker.Decision.NATIVE, t.update("npc", "b", 20.0, false, 20000));
        assertEquals(WalkProgressTracker.Decision.ARRIVED, t.update("npc", "b", 1.0, true, 21000));
        assertEquals(0, t.activeTrips());
    }

    @Tag("content")
    @Test
    void blueprintDoorsAreDetectedOutsideTheDoor() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (BuildingType type : BuildingType.values()) {
            BuildingBlueprint bp = reg.getDefault(type);
            if (bp == null) {
                continue;
            }
            int[] door = BuildingEntrances.localDoor(bp, 1);
            if (door != null) {
                assertTrue(Math.abs(door[2]) + Math.abs(door[3]) == 1, type + " outward step");
            }
        }
        BuildingBlueprint cottage = reg.getDefault(BuildingType.HOUSE);
        assertNotNull(cottage);
        int[] door = BuildingEntrances.localDoor(cottage, 1);
        assertNotNull(door, "house blueprint should have a detectable door");
    }
}
