package com.hycolonies;

import com.hycolonies.core.*;
import com.hycolonies.core.building.*;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.housing.HousingRegistry;
import com.hycolonies.core.housing.PopulationCap;
import com.hycolonies.core.tavern.TavernVisitors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TavernAndUnlocksTest {

    @AfterEach
    void reset() {
        PopulationCap.configure(PopulationCap.DEFAULT_CONFIG_CAP);
    }

    private static ColonyBuilding add(ColonySite s, String id, BuildingType type, String variant, int level) {
        ColonyBuilding b = new ColonyBuilding(id, type, variant, level, Math.max(1, level),
                s.getBuildings().size() * 30, 64, 0, 1, true, 13, 13, 12,
                level > 0 ? ColonyBuilding.State.ACTIVE : ColonyBuilding.State.CONSTRUCTING);
        s.addBuilding(b);
        return b;
    }

    private static final class Food implements TavernVisitors.FoodSource {
        int bread;
        Food(int bread) { this.bread = bread; }
        public int count(String id) { return "Food_Bread".equals(id) ? bread : 0; }
        public int withdraw(String id, int n) {
            if (!"Food_Bread".equals(id)) return 0;
            int got = Math.min(n, bread);
            bread -= got;
            return got;
        }
        public void refund(String id, int n) { bread += n; }
    }

    private static void residents(ColonySite s, int n) {
        s.getEconomy().setNativeResidents(0);
        s.getEconomy().setColonists(n);
        s.getColonists().clear();
        ColonistFactory.syncRosterToPopulation(1L, s, 0);
    }

    private static TavernVisitors.Visitor firstVisitor(ColonySite s) {
        for (long day = 1; day <= 3; day++) {
            TavernVisitors.tickDay(s, day);
            if (!TavernVisitors.visitors(s).isEmpty()) return TavernVisitors.visitors(s).get(0);
        }
        fail("a completed tavern should receive a visitor");
        return null;
    }

    @Tag("fast")
    @Test
    void tavernBedsProvideHousingAndCountTowardCap() {
        for (String variant : List.of("inn", "hall")) {
            for (int level = 1; level <= 4; level++) {
                ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
                ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
                residents(s, 0);
                add(s, "th", BuildingType.TOWN_HALL, null, 4);
                ColonyBuilding t = add(s, "t", BuildingType.TAVERN, variant, 0);
                assertEquals(0, PopulationCap.of(s));
                assertEquals(0, HousingRegistry.capacity(t));

                t.setLevel(level);
                t.setState(ColonyBuilding.State.ACTIVE);
                add(s, "h", BuildingType.HOUSE, null, 2);
                assertEquals(4, PopulationCap.bedsOf(t));
                assertEquals(6, PopulationCap.of(s));
                assertEquals(4, HousingRegistry.capacity(t));
                assertEquals(4, t.getHousingCapacity());

                residents(s, 4);
                for (var c : s.getColonists()) HousingRegistry.unassign(s, c.getId(), null);
                for (var c : s.getColonists()) HousingRegistry.assign(s, "t", c.getId(), true);
                assertEquals(4, HousingRegistry.residentsOf(s, t).size());
                for (var c : s.getColonists()) {
                    assertEquals("t", BedSleepPlanner.bedFor(s, c.getId()).orElseThrow().buildingId());
                }
            }
        }
    }

    @Tag("fast")
    @Test
    void visitorsFollowTavernLevelPersistLeaveAndAreNotPopulation() {
        for (int level = 0; level <= 4; level++) {
            ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
            ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
            residents(s, 0);
            add(s, "th", BuildingType.TOWN_HALL, null, 4);
            ColonyBuilding t = add(s, "t", BuildingType.TAVERN, "inn", level);
            Set<Long> arrivals = new HashSet<>();
            for (long day = 1; day <= 30; day++) {
                TavernVisitors.tickDay(s, day);
                var vs = TavernVisitors.visitors(s);
                assertTrue(vs.size() <= level);
                Set<Integer> seats = new HashSet<>();
                for (var v : vs) {
                    assertTrue(seats.add(v.getSeat()), "visitors use distinct seats");
                    assertNotNull(TavernVisitors.seatOf(s, v));
                    assertEquals(65, TavernVisitors.seatOf(s, v).y(), "seat is in the ground-floor hall");
                    assertTrue(day < v.getLeaveDay());
                    arrivals.add(v.getArrivedDay());
                }
            }
            List<Long> sorted = new ArrayList<>(arrivals);
            Collections.sort(sorted);
            if (level == 0) {
                assertTrue(TavernVisitors.visitors(s).isEmpty());
                continue;
            }
            assertTrue(sorted.size() > level, "departed visitors are replaced");
            assertFalse(TavernVisitors.visitors(s).isEmpty());
            assertEquals(0, PopulationCap.population(s));
            assertTrue(s.getColonists().isEmpty());

            List<String> ids = TavernVisitors.visitors(s).stream().map(TavernVisitors.Visitor::getId).toList();
            ColonySite loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(r)).findSite("p").orElseThrow();
            assertEquals(ids, TavernVisitors.visitors(loaded).stream().map(TavernVisitors.Visitor::getId).toList());
            assertEquals(0, PopulationCap.population(loaded));

            loaded.findBuilding(t.getId()).orElseThrow().setState(ColonyBuilding.State.DECONSTRUCTING);
            TavernVisitors.tickDay(loaded, 31);
            assertTrue(TavernVisitors.visitors(loaded).isEmpty());
        }
    }

    @Tag("fast")
    @Test
    void visitorsArriveEveryOneOrTwoDaysUpToLimitAndLeave() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        residents(s, 0);
        add(s, "th", BuildingType.TOWN_HALL, null, 4);
        add(s, "t", BuildingType.TAVERN, "hall", 4);
        var first = firstVisitor(s);
        long last = first.getArrivedDay();
        for (long day = last + 1; TavernVisitors.visitors(s).size() < 4 && day < last + 10; day++) {
            int before = TavernVisitors.visitors(s).size();
            TavernVisitors.tickDay(s, day);
            if (TavernVisitors.visitors(s).size() > before) {
                assertTrue(day - last >= 1 && day - last <= 2);
                last = day;
            }
        }
        assertEquals(4, TavernVisitors.visitors(s).size());
        String firstId = first.getId();
        long leave = first.getLeaveDay();
        assertTrue(leave - first.getArrivedDay() >= 3);
        TavernVisitors.tickDay(s, leave);
        assertTrue(TavernVisitors.visitors(s).stream().noneMatch(v -> v.getId().equals(firstId)));
    }

    @Tag("fast")
    @Test
    void recruitingNeedsBedRoomUnderCapAndFood() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        residents(s, 0);
        add(s, "th", BuildingType.TOWN_HALL, null, 2);
        add(s, "t", BuildingType.TAVERN, "inn", 1);
        var v = firstVisitor(s);
        long day = v.getArrivedDay();

        Food warehouse = new Food(1);
        Food player = new Food(20);
        residents(s, 4);
        var noBed = TavernVisitors.recruit(s, v.getId(), day, 1L, List.of(warehouse, player));
        assertFalse(noBed.success());
        assertTrue(noBed.message().contains("cama"));
        assertEquals(21, warehouse.bread + player.bread);

        residents(s, 1);
        PopulationCap.configure(1);
        var atCap = TavernVisitors.recruit(s, v.getId(), day, 1L, List.of(warehouse, player));
        assertFalse(atCap.success());
        assertTrue(atCap.message().contains("limite"));
        assertEquals(21, warehouse.bread + player.bread);

        PopulationCap.configure(PopulationCap.DEFAULT_CONFIG_CAP);
        var poor = TavernVisitors.recruit(s, v.getId(), day, 1L, List.of(warehouse, new Food(0)));
        assertFalse(poor.success());
        assertEquals(1, warehouse.bread);
        assertEquals(1, PopulationCap.population(s));

        int cost = v.cost();
        var ok = TavernVisitors.recruit(s, v.getId(), day, 1L, List.of(warehouse, player));
        assertTrue(ok.success(), ok.message());
        assertEquals(21 - cost, warehouse.bread + player.bread);
        assertEquals(0, warehouse.bread);
        assertEquals(2, PopulationCap.population(s));
        assertEquals(v.getName(), ok.colonist().getName());
        assertEquals("t", ok.colonist().getHomeBuildingId());
        assertTrue(TavernVisitors.visitors(s).isEmpty());

        var again = TavernVisitors.recruit(s, v.getId(), day, 1L, List.of(player));
        assertFalse(again.success());
        assertEquals(2, PopulationCap.population(s));
        assertTrue(TavernVisitors.foodCost(4) > TavernVisitors.foodCost(1));
    }

    @Tag("fast")
    @Test
    void unlockTableControlsOnlyStartingNewBuildings() {
        Map<BuildingType, Integer> expected = Map.of(
                BuildingType.TOWN_HALL, 1,
                BuildingType.HOUSE, 1,
                BuildingType.BUILDER_HUT, 1,
                BuildingType.FARM, 1,
                BuildingType.WAREHOUSE, 1,
                BuildingType.LUMBER_CAMP, 1,
                BuildingType.COURIER_HUT, 2,
                BuildingType.TAVERN, 2);
        assertEquals(expected.keySet(), EnumSet.allOf(BuildingType.class));
        assertEquals(2, BuildingUnlocks.requiredTownHallLevel("MINE"));
        assertEquals(3, BuildingUnlocks.requiredTownHallLevel("BLACKSMITH"));
        assertEquals(3, BuildingUnlocks.requiredTownHallLevel("GUARD_POST"));
        assertEquals(4, BuildingUnlocks.requiredTownHallLevel("UNIVERSITY"));

        for (int th = 1; th <= 4; th++) {
            for (BuildingType type : BuildingType.values()) {
                if (type == BuildingType.TOWN_HALL) {
                    assertTrue(BuildingUnlocks.unlocked(th, type));
                    continue;
                }
                ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
                ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
                add(s, "th", BuildingType.TOWN_HALL, null, th);
                var res = BuildingManager.placeBuilding(s, type, null, 100, 64, 100, 0, false, 1);
                if (expected.get(type) <= th) {
                    assertTrue(res.success(), type + " at town hall " + th + ": " + res.message());
                } else {
                    assertFalse(res.success(), type + " at town hall " + th);
                    assertTrue(res.message().contains("Requer Prefeitura Nv " + expected.get(type)));
                    assertEquals(1, s.getBuildings().size());
                    assertTrue(s.getBuildOrderQueue().getActiveOrders().isEmpty());
                }
            }
        }
    }

    @Tag("fast")
    @Test
    void existingLockedBuildingsRemainAndCanStillUpgradeWithinOldLimit() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
        ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
        ColonyBuilding th = add(s, "th", BuildingType.TOWN_HALL, null, 1);
        ColonyBuilding built = add(s, "courier", BuildingType.COURIER_HUT, "post", 1);
        ColonyBuilding pending = add(s, "pending", BuildingType.TAVERN, "inn", 0);

        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(r));
        ColonySite ls = loaded.findSite("p").orElseThrow();
        assertEquals(1, ls.findBuilding(built.getId()).orElseThrow().getLevel());
        assertTrue(ls.findBuilding(pending.getId()).isPresent());
        assertFalse(BuildingUnlocks.unlocked(ls, BuildingType.COURIER_HUT));

        var tooHigh = BuildingManager.requestUpgrade(loaded, null, ls, built.getId(), 4,
                BuildingManager.EMPTY_WORLD_READER, 1);
        assertFalse(tooHigh.success(), "existing building-level limit still applies");

        ls.findBuilding(th.getId()).orElseThrow().setLevel(3);
        var upgrade = BuildingManager.requestUpgrade(loaded, null, ls, built.getId(), 4,
                BuildingManager.EMPTY_WORLD_READER, 1);
        assertTrue(upgrade.success(), upgrade.message());

        // Repair and upgrade depend only on the old rules, not on the unlock table.
        ls.findBuilding(th.getId()).orElseThrow().setLevel(1);
        ls.findBuilding(pending.getId()).orElseThrow().setLevel(1);
        ls.findBuilding(pending.getId()).orElseThrow().setState(ColonyBuilding.State.ACTIVE);
        var repair = BuildingManager.requestRepair(ls, pending.getId(), 1);
        assertTrue(repair.success(), repair.message());
    }
}
