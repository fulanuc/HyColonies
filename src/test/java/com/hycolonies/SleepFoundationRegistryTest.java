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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SleepFoundationRegistryTest {

    private static ColonyBuilding house(String id, String variant, int x, int y, int z) {
        return new ColonyBuilding(id, BuildingType.HOUSE, variant, 4, 4, x, y, z, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
    }

    @Tag("fast")
    @Test
    void fourResidentsSleepInTheirOwnBeds() {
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

        List<BedSleepPlanner.BedSlot> houseBeds = BedSleepPlanner.bedsOf(h);
        assertEquals(4, houseBeds.size(), "cottage Nv4 has 4 beds");

        Map<String, BedSleepPlanner.BedSlot> beds = BedSleepPlanner.assign(site);
        assertEquals(4, beds.size(), "each of the 4 residents gets a bed");
        java.util.Set<String> used = new java.util.HashSet<>();
        for (int i = 1; i <= 4; i++) {
            String id = "prado-c" + i;
            BedSleepPlanner.BedSlot bed = beds.get(id);
            assertNotNull(bed, id);
            assertEquals(houseBeds.get(i - 1), bed, "resident index " + (i - 1) + " uses bed " + (i - 1));
            assertEquals("prado-house-3", bed.buildingId());
            assertTrue(Math.abs(bed.x() - (-1172)) <= 6 && Math.abs(bed.z() - (-325)) <= 6,
                    "bed is inside the house, not the town hall: " + bed);
            assertTrue(used.add(bed.x() + "," + bed.y() + "," + bed.z()), "beds are not shared: " + bed);
        }

        Map<String, BedSleepPlanner.BedSlot> inside = BedSleepPlanner.homelessInOwnHouse(site, beds);
        assertTrue(inside.isEmpty(), "nobody sleeps on the floor when there is a bed for each resident");
        assertEquals(4, BedSleepPlanner.housedColonists(site).size());
    }

    @Tag("fast")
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

    @Tag("fast")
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

    // Spawns real threads: on a cold JVM/VM thread start-up alone can pass 500 ms (flaky on CI), so slow layer.
    @Tag("slow")
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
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
                for (int i = 0; i < 200; i++) {
                    reg.registerPlayerColony("w" + i, "W", i, 64, i, ColonySpecialization.FARMING);
                }
            } catch (Throwable t) {
                err.set(t);
            }
        });
        Thread reader = new Thread(() -> {
            try {
                for (int i = 0; i < 200; i++) {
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
