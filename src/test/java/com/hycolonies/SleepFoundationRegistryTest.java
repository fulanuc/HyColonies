package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FoundationPlan;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.WorkerRole;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SleepFoundationRegistryTest {

    private static ColonyBuilding house(String id, String variant, int x, int y, int z) {
        return new ColonyBuilding(id, BuildingType.HOUSE, variant, 4, 4, x, y, z, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
    }

    @Test
    void fourResidentsOneBedSleepInTheirOwnHouse() {
        ColonySite site = new ColonySite("prado", "Prado", SiteOriginType.PLAYER_COLONY,
                ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, -1151, 123, -325, 0L);
        ColonyBuilding h = house("prado-house-3", "cottage", -1172, 115, -325);
        for (int i = 1; i <= 4; i++) {
            ColonistRecord c = new ColonistRecord("prado-c" + i, "C" + i, WorkerRole.BUILDER, 1, 1, 0L, false);
            c.setHomeBuildingId("prado-house-3");
            site.getColonists().add(c);
            h.addResident(c.getId());
        }
        site.addBuilding(h);

        Map<String, BedSleepPlanner.BedSlot> beds = BedSleepPlanner.assign(site);
        assertEquals(1, beds.size(), "cottage has one bed");
        BedSleepPlanner.BedSlot bed = beds.values().iterator().next();
        assertEquals("prado-house-3", bed.buildingId());
        assertTrue(Math.abs(bed.x() - (-1172)) <= 6 && Math.abs(bed.z() - (-325)) <= 6,
                "bed is inside the house, not the town hall: " + bed);

        Map<String, BedSleepPlanner.BedSlot> inside = BedSleepPlanner.homelessInOwnHouse(site, beds);
        assertEquals(3, inside.size());
        for (BedSleepPlanner.BedSlot slot : inside.values()) {
            assertEquals("prado-house-3", slot.buildingId());
            assertTrue(Math.abs(slot.x() - (-1172)) <= 2 && Math.abs(slot.z() - (-325)) <= 2, slot.toString());
            assertEquals(116, slot.y());
            assertNotEquals(-1151, slot.x(), "must not be the town hall");
        }
        assertEquals(4, BedSleepPlanner.housedColonists(site).size());
    }

    @Test
    void foundationFillsDownToGroundUpToTwelve() {
        // Floor at 122, grass top at 115: fill 121..116.
        assertEquals(List.of(121, 120, 119, 118, 117, 116), FoundationPlan.fillYs(122, 115));
        // Ground already touches the floor.
        assertTrue(FoundationPlan.fillYs(122, 121).isEmpty());
        // Deep void: at most 12 blocks.
        assertEquals(12, FoundationPlan.fillYs(122, Integer.MIN_VALUE).size());
        assertEquals(122 - 12, FoundationPlan.fillYs(122, Integer.MIN_VALUE).get(11));
    }

    @Test
    void entranceStepsDescendFromDoorToGround() {
        int[] ground = new int[12];
        java.util.Arrays.fill(ground, 115);
        List<FoundationPlan.Step> steps = FoundationPlan.entranceSteps(122, ground);
        List<Integer> ys = new ArrayList<>();
        for (FoundationPlan.Step s : steps) {
            ys.add(s.y());
        }
        assertEquals(List.of(122, 121, 120, 119, 118, 117, 116), ys);
        assertEquals(1, steps.get(0).outward());

        int[] flat = new int[12];
        java.util.Arrays.fill(flat, 122);
        assertTrue(FoundationPlan.entranceSteps(122, flat).isEmpty(), "flat ground in front needs no steps");
    }

    @Test
    void siteSnapshotSurvivesConcurrentRegistration() throws Exception {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        reg.registerPlayerColony("a", "A", 0, 64, 0, ColonySpecialization.FARMING);
        var snapshot = reg.getSites();
        reg.registerPlayerColony("b", "B", 10, 64, 10, ColonySpecialization.FARMING);
        assertEquals(1, snapshot.size(), "snapshot is a copy");

        AtomicReference<Throwable> err = new AtomicReference<>();
        Thread writer = new Thread(() -> {
            try {
                for (int i = 0; i < 2000; i++) {
                    reg.registerPlayerColony("w" + i, "W", i, 64, i, ColonySpecialization.FARMING);
                }
            } catch (Throwable t) {
                err.set(t);
            }
        });
        Thread reader = new Thread(() -> {
            try {
                for (int i = 0; i < 2000; i++) {
                    for (ColonySite s : reg.getSites()) {
                        s.getId();
                    }
                    reg.ensureInitialized();
                    reg.getSiteMap().size();
                }
            } catch (Throwable t) {
                err.set(t);
            }
        });
        writer.start();
        reader.start();
        writer.join();
        reader.join();
        assertNull(err.get(), String.valueOf(err.get()));
    }
}
