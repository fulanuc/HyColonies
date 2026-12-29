package com.hycolonies;

import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.*;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BuilderPaceAndVillageDevelopmentTest {

    @BeforeEach
    void reset() {
        BuilderPace.resetDefaults();
    }

    @AfterEach
    void restore() {
        BuilderPace.resetDefaults();
    }

    @Test
    void mineColoniesDelayFormulaAndSkillScaling() {
        assertEquals(15, BuilderPace.mineColoniesDelayTicks(0));
        assertEquals(15, BuilderPace.mineColoniesDelayTicks(1));
        assertEquals(10, BuilderPace.mineColoniesDelayTicks(10));
        assertEquals(7, BuilderPace.mineColoniesDelayTicks(20));
        assertEquals(4, BuilderPace.mineColoniesDelayTicks(50));
        assertEquals(2, BuilderPace.mineColoniesDelayTicks(99));

        assertEquals(60.0, BuilderPace.secondsPerPlacement(null), 1e-9);
        assertEquals(10.0, BuilderPace.blocksPerGameDay(null), 1e-9);

        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = reg.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.MIXED);
        ColonistFactory.syncRosterToPopulation(1L, site, 0L);
        ColonistRecord b = site.getColonists().get(0);
        int adapt = b.getSkillLevel(ColonistSkill.ADAPTABILITY);
        double expected = 60.0 * 10.0 / (adapt / 2 + 10);
        assertEquals(expected, BuilderPace.secondsPerPlacement(b), 1e-9);
        assertTrue(BuilderPace.secondsPerPlacement(b) <= 60.0);
    }

    @Test
    void debugMultiplierSpeedsPhysicalAndSimulatedPace() {
        double normal = BuilderPace.blocksPerGameDay(null);
        BuilderPace.setDebugMultiplier(20.0);
        assertEquals(3.0, BuilderPace.secondsPerPlacement(null), 1e-9);
        assertEquals(normal * 20.0, BuilderPace.blocksPerGameDay(null), 1e-9);
        BuilderPace.setDebugMultiplier(-5.0);
        assertEquals(1.0, BuilderPace.getDebugMultiplier(), 1e-9);

        ColonyWorldRegistry reg = new ColonyWorldRegistry(2L);
        ColonySite slow = village(reg, "slow");
        NativeVillageDevelopment.seedTownHall(slow, 0L);
        reg.setCurrentDay(1L);
        NativeVillageDevelopment.tickDaily(reg, slow, null);
        int slowBlocks = slow.getBuildOrderQueue().getActiveOrders().get(0).getBlocksPlaced();

        ColonySite fast = village(reg, "fast");
        NativeVillageDevelopment.seedTownHall(fast, 0L);
        BuilderPace.setDebugMultiplier(5.0);
        NativeVillageDevelopment.tickDaily(reg, fast, null);
        int fastBlocks = fast.getBuildOrderQueue().getActiveOrders().get(0).getBlocksPlaced();
        assertTrue(slowBlocks > 0);
        assertTrue(fastBlocks >= slowBlocks * 4, "debug speed must speed simulation: " + slowBlocks + " vs " + fastBlocks);
    }

    private static ColonySite village(ColonyWorldRegistry reg, String id) {
        ColonySite v = reg.registerNativeVillage(id, id, 100, 64, 100, ColonySpecialization.FARMING);
        for (Commodity c : Commodity.values()) {
            v.getEconomy().setStock(c, 5000.0);
        }
        return v;
    }

    private static WorldTimeCoordinator coordinator(ColonyWorldRegistry reg) {
        return new WorldTimeCoordinator(reg, new RevitalizationEngine(2, 0.18, 10), new CaravanSystem(6, 3), new ThreatDirector(0.16));
    }

    @Test
    void nativeVillagesSeedTownHallAssignBuilderAndFinishTownHallAroundDayEight() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(3L);
        ColonySite oak = village(reg, "oakvale");
        ColonySite iron = reg.registerNativeVillage("ironcrag", "ironcrag", 500, 64, 100, ColonySpecialization.MINING);
        assertTrue(oak.getBuildings().isEmpty());
        assertEquals(2, NativeVillageDevelopment.seedAll(reg));
        assertEquals(0, NativeVillageDevelopment.seedAll(reg), "seeding is idempotent");
        assertTrue(oak.findTownHall().isPresent());
        assertEquals(0, oak.getTownHallLevel());
        assertEquals(ColonyBuilding.State.CONSTRUCTING, oak.findTownHall().get().getState());
        assertTrue(oak.getColonists().stream().anyMatch(c -> c.getRole() == WorkerRole.BUILDER));
        assertTrue(iron.getColonists().stream().anyMatch(c -> c.getRole() == WorkerRole.BUILDER));

        WorldTimeCoordinator co = coordinator(reg);
        int finishedDay = -1;
        int prev = 0;
        for (int d = 1; d <= 12; d++) {
            co.advanceDays(1);
            if (oak.getTownHallLevel() >= 1) {
                finishedDay = d;
                break;
            }
            int placed = oak.getBuildOrderQueue().getActiveOrders().stream()
                    .filter(o -> o.getBuildingId().equals(oak.findTownHall().get().getId()))
                    .mapToInt(BuildOrder::getBlocksPlaced).findFirst().orElse(prev);
            assertTrue(placed > prev, "Town Hall must progress every day (day " + d + ")");
            prev = placed;
        }
        assertTrue(finishedDay >= 6 && finishedDay <= 11, "Town Hall should finish around day 8, finished day " + finishedDay);

        // After the Town Hall, further buildings get queued and built over time.
        co.advanceDays(30);
        assertTrue(oak.getBuildings().size() >= 3, "village should queue further buildings, got " + oak.getBuildings().size());
        List<ColonyBuilding> bs = oak.getBuildings();
        for (int i = 0; i < bs.size(); i++) {
            for (int j = i + 1; j < bs.size(); j++) {
                assertFalse(bs.get(i).getFootprint().intersectsXZ(bs.get(j).getFootprint()), "footprints must not overlap");
            }
        }
    }

    @Test
    void otherOrdersWaitForTownHall() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(4L);
        ColonySite v = village(reg, "gate");
        NativeVillageDevelopment.seedTownHall(v, 0L);
        BuildingManager.placeBuilding(v, BuildingType.HOUSE, "cottage", 140, 64, 100, 0, false, 0L);
        BuildOrder house = v.getBuildOrderQueue().getActiveOrders().stream()
                .filter(o -> v.findBuilding(o.getBuildingId()).get().getType() == BuildingType.HOUSE).findFirst().orElseThrow();
        BuildOrder next = NativeVillageDevelopment.nextWorkableOrder(v).orElseThrow();
        assertEquals(v.findTownHall().get().getId(), next.getBuildingId());
        assertEquals(NativeVillageDevelopment.WAITING_FOR_TOWN_HALL, house.getBlockedReason());
        for (int d = 1; d <= 4; d++) {
            NativeVillageDevelopment.tickDaily(reg, v, null);
        }
        assertEquals(0, house.getBlocksPlaced(), "house must not progress before Town Hall");
    }

    private static final class FakeWorld implements PhysicalBuilderEngine.BuilderWorldAdapter {
        final Map<String, String> blocks = new HashMap<>();
        boolean night = true;
        @Override public boolean isNightTime() { return night; }
        @Override public int getBlockLightLevel(int x, int y, int z) { return 0; }
        @Override public String getBlockId(int x, int y, int z) { return blocks.getOrDefault(x + "," + y + "," + z, "Empty"); }
        @Override public List<StoredItemEntry> extractAndClearContainer(int x, int y, int z) { return List.of(); }
        @Override public String resolveBlockItemId(String blockId) { return blockId; }
        @Override public boolean breakBlock(int x, int y, int z) { blocks.remove(x + "," + y + "," + z); return true; }
        @Override public boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial m) { blocks.put(x + "," + y + "," + z, m.name()); return true; }
    }

    private static final class FakeMotor implements PhysicalBuilderEngine.BuilderNpcMotor {
        @Override public boolean isBuilderNpcLoaded(ColonySite s, ColonistRecord b) { return true; }
        @Override public boolean moveStepToward(ColonySite s, ColonistRecord b, double x, double y, double z, double step) { return true; }
        @Override public void faceAndSwing(ColonySite s, ColonistRecord b, int x, int y, int z, boolean breaking) { }
        @Override public void idleAtSafeSpot(ColonySite s, ColonistRecord b, double x, double y, double z) { }
    }

    @Test
    void physicalBuilderPlacesOneBlockPerDelayAndWorksAtNightByDefault() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(5L);
        ColonySite v = village(reg, "pace");
        NativeVillageDevelopment.seedTownHall(v, 0L);
        FakeWorld world = new FakeWorld();
        FakeMotor motor = new FakeMotor();
        PhysicalBuilderEngine.resetPace(v);
        int placed = 0;
        // 5 s polls: with 60 s/block (skill 0 builder may be faster), count placements over 600 s.
        List<Integer> perTick = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            PhysicalBuilderEngine.TickResult r = PhysicalBuilderEngine.tickSite(v, 1L,
                    PhysicalBuilderEngine.BuilderLightConfig.defaults(), world, motor, null, 5.0);
            assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, r.status(), "night work is allowed by default");
            perTick.add(r.blocksPlaced());
            placed += r.blocksPlaced();
        }
        assertTrue(perTick.stream().allMatch(n -> n <= 1), "one block at a time at normal pace");
        assertTrue(placed >= 7 && placed <= 16, "about 10 blocks per 600 s day, got " + placed);

        BuilderPace.setDebugMultiplier(50.0);
        int fast = 0;
        for (int i = 0; i < 12; i++) {
            fast += PhysicalBuilderEngine.tickSite(v, 1L,
                    PhysicalBuilderEngine.BuilderLightConfig.defaults(), world, motor, null, 5.0).blocksPlaced();
        }
        assertTrue(fast > placed, "debug multiplier speeds the physical builder: " + fast);
    }

    @Test
    void optionalNightLightRulePausesHousesButNeverTownHall() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(6L);
        ColonySite p = reg.registerPlayerColony("pl", "Pl", 0, 64, 0, ColonySpecialization.MIXED);
        ColonistFactory.syncRosterToPopulation(6L, p, 0L);
        for (Commodity c : Commodity.values()) {
            p.getEconomy().setStock(c, 5000.0);
        }
        BuildingManager.placeBuilding(p, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L);
        FakeWorld world = new FakeWorld();
        FakeMotor motor = new FakeMotor();
        PhysicalBuilderEngine.BuilderLightConfig requiresLight = new PhysicalBuilderEngine.BuilderLightConfig(true, 6, true);
        PhysicalBuilderEngine.TickResult th = PhysicalBuilderEngine.tickSite(p, 1L, requiresLight, world, motor, null);
        assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, th.status(), "Town Hall always continues at night");

        ColonySite q = reg.registerPlayerColony("q", "Q", 0, 64, 0, ColonySpecialization.MIXED);
        ColonistFactory.syncRosterToPopulation(6L, q, 0L);
        for (Commodity c : Commodity.values()) {
            q.getEconomy().setStock(c, 5000.0);
        }
        BuildingManager.placeBuilding(q, BuildingType.HOUSE, "cottage", 0, 64, 0, 0, false, 0L);
        PhysicalBuilderEngine.TickResult h = PhysicalBuilderEngine.tickSite(q, 1L, requiresLight, world, motor, null);
        assertEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, h.status());
        PhysicalBuilderEngine.TickResult h2 = PhysicalBuilderEngine.tickSite(q, 1L,
                PhysicalBuilderEngine.BuilderLightConfig.defaults(), world, motor, null);
        assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, h2.status());
    }
}
