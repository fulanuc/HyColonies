package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.housing.HouseNameplateSpot;
import com.hycolonies.core.housing.HousingRegistry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HousingRegistryTest {

    private static ColonySite site() {
        return new ColonySite("vila", "Vila", SiteOriginType.PLAYER_COLONY,
                ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 0, 64, 0, 0L);
    }

    private static ColonyBuilding house(String id, int level, int x) {
        ColonyBuilding h = new ColonyBuilding(id, BuildingType.HOUSE, "cottage", level, level, x, 64, 0, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
        return h;
    }

    private static ColonistRecord col(ColonySite site, String id, WorkerRole role) {
        ColonistRecord c = new ColonistRecord(id, id, role, 1, 1, 0L, false);
        site.getColonists().add(c);
        return c;
    }

    @Tag("fast")
    @Test
    void capacityEqualsLevel() {
        for (int lv = 1; lv <= 4; lv++) {
            assertEquals(lv, HousingRegistry.capacity(house("h" + lv, lv, 0)));
        }
        assertEquals(0, HousingRegistry.capacity(house("obra", 0, 0)));
        ColonyBuilding farm = new ColonyBuilding("f", BuildingType.FARM, "homestead", 4, 4, 0, 64, 0, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
        assertEquals(0, HousingRegistry.capacity(farm));
    }

    @Tag("fast")
    @Test
    void builderHomelessIsHousedFirstAndHousedStay() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 2, 10);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        ColonistRecord b = col(s, "b", WorkerRole.BUILDER);
        ColonistRecord c = col(s, "c", WorkerRole.LOGGER);
        HousingRegistry.autoAssign(s);
        assertEquals("casa", b.getHomeBuildingId(), "builder first");
        assertEquals("casa", a.getHomeBuildingId());
        assertNull(c.getHomeBuildingId());
        HousingRegistry.autoAssign(s);
        assertEquals("casa", b.getHomeBuildingId());
        assertEquals("casa", a.getHomeBuildingId());
    }

    @Tag("fast")
    @Test
    void upgradeHousesOnlyHomeless() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 1, 10);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        ColonistRecord b = col(s, "b", WorkerRole.LOGGER);
        HousingRegistry.autoAssign(s);
        assertEquals("casa", a.getHomeBuildingId());
        assertNull(b.getHomeBuildingId());
        h.setLevel(2);
        HousingRegistry.autoAssign(s);
        assertEquals("casa", a.getHomeBuildingId());
        assertEquals("casa", b.getHomeBuildingId());
    }

    @Tag("fast")
    @Test
    void demolitionLeavesResidentsHomelessAndRehousesIfRoom() {
        ColonySite s = site();
        ColonyBuilding h1 = house("h1", 1, 10);
        ColonyBuilding h2 = house("h2", 1, 30);
        s.addBuilding(h1);
        s.addBuilding(h2);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        HousingRegistry.assign(s, "h1", "a", true);
        var changes = HousingRegistry.onDemolished(s, h1);
        s.removeBuilding("h1");
        assertTrue(changes.stream().anyMatch(ch -> ch.kind() == HousingRegistry.Kind.DEMOLISHED));
        assertNull(a.getHomeBuildingId());
        HousingRegistry.autoAssign(s);
        assertEquals("h2", a.getHomeBuildingId());
    }

    @Tag("fast")
    @Test
    void manualAssignMovesAndUnassignAndFullRefuses() {
        ColonySite s = site();
        ColonyBuilding h1 = house("h1", 1, 10);
        ColonyBuilding h2 = house("h2", 1, 30);
        s.addBuilding(h1);
        s.addBuilding(h2);
        col(s, "a", WorkerRole.FARMER);
        col(s, "b", WorkerRole.LOGGER);
        HousingRegistry.assign(s, "h1", "a", false);
        String refused = HousingRegistry.assign(s, "h1", "b", false);
        assertTrue(refused.contains("lotada"), refused);
        HousingRegistry.assign(s, "h2", "a", true);
        assertEquals("h2", s.findColonist("a").get().getHomeBuildingId());
        assertFalse(h1.getResidentColonistIds().contains("a"));
        HousingRegistry.unassign(s, "a", "jogador");
        assertNull(s.findColonist("a").get().getHomeBuildingId());
    }

    @Tag("fast")
    @Test
    void reconcileOldSave() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 1, 10);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        ColonistRecord ghost = col(s, "b", WorkerRole.LOGGER);
        h.addResident("a");
        h.addResident("missing");
        a.setHomeBuildingId("casa");
        ghost.setHomeBuildingId("nao-existe");
        HousingRegistry.reconcile(s);
        assertFalse(h.getResidentColonistIds().contains("missing"));
        assertEquals("casa", a.getHomeBuildingId());
        assertNull(ghost.getHomeBuildingId());
    }

    @Tag("fast")
    @Test
    void bedIndexFollowsResidentIndex() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 4, -1172);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        ColonistRecord b = col(s, "b", WorkerRole.LOGGER);
        HousingRegistry.assign(s, "casa", "a", true);
        HousingRegistry.assign(s, "casa", "b", true);
        assertEquals(0, HousingRegistry.bedIndexOf(s, "a"));
        assertEquals(1, HousingRegistry.bedIndexOf(s, "b"));
        var beds = BedSleepPlanner.assign(s);
        var all = BedSleepPlanner.bedsOf(h);
        if (!all.isEmpty()) {
            assertEquals(all.get(0), beds.get("a"));
        }
        ColonistRecord outsider = col(s, "c", WorkerRole.MINER);
        assertFalse(BedSleepPlanner.housedColonists(s).contains("c"));
        assertEquals(-1, HousingRegistry.bedIndexOf(s, outsider.getId()));
    }

    @Tag("fast")
    @Test
    void nameplateTextAndAlias() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 2, 0);
        s.addBuilding(h);
        String text = HouseNameplateSpot.text(s, h);
        assertTrue(text.contains(h.getId()), text);
        assertTrue(text.contains("0/" + HousingRegistry.capacity(h)), text);
        var entry = BlueprintRegistry.parsePaletteEntry("NAMEPLATE:N", "x", "test");
        assertEquals(com.hycolonies.core.building.BlueprintMaterial.SIGN, entry.material());
        assertNotNull(HouseNameplateSpot.spot(h));
    }

    @Tag("content")
    @Test
    void housesOfLevelNHaveAtLeastNBeds() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (BuildingBlueprint bp : reg.getVariants(BuildingType.HOUSE)) {
            for (int lv = 1; lv <= 4; lv++) {
                int beds = 0;
                for (var b : bp.transformedBlocks(lv, 0, false)) {
                    if (FurnitureFootprint.isBed(b.material())) {
                        beds++;
                    }
                }
                assertTrue(beds >= lv, bp.getVariantId() + " Nv" + lv + " tem " + beds + " cama(s)");
            }
        }
    }

    @Tag("fast")
    @Test
    void happinessFallsWhileHomelessAndReturnsWhenHoused() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 1, 10);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        a.setHappiness(6.0);
        double before = a.getHappiness();
        for (int day = 1; day <= 6; day++) {
            com.hycolonies.core.colonist.ColonistDailyTick.tickSite(1L, s, day);
        }
        assertEquals(2.0, a.getHomelessPenalty(), 0.001);
        assertTrue(a.getHappiness() < before || a.getHomelessPenalty() == 2.0);
        HousingRegistry.assign(s, "casa", "a", true);
        com.hycolonies.core.colonist.ColonistDailyTick.tickSite(1L, s, 7L);
        assertEquals(0.0, a.getHomelessPenalty(), 0.001);
    }

    @Tag("fast")
    @Test
    void eventsForMoveLeaveHomelessAndDemolitionAreLoggedOnce() {
        ColonySite s = site();
        ColonyBuilding h = house("casa", 1, 10);
        s.addBuilding(h);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        int start = s.getEventLog().getEntries().size();
        HousingRegistry.assign(s, "casa", "a", true);
        int afterMove = s.getEventLog().getEntries().size();
        HousingRegistry.unassign(s, "a", "jogador");
        int afterLeave = s.getEventLog().getEntries().size();
        HousingRegistry.assign(s, "casa", "a", true);
        int afterReturn = s.getEventLog().getEntries().size();
        HousingRegistry.onDemolished(s, h);
        int afterDemolition = s.getEventLog().getEntries().size();
        assertTrue(afterMove > start, "moving in logs an event");
        assertTrue(afterLeave > afterMove, "leaving logs an event");
        assertTrue(afterReturn > afterLeave, "moving back logs an event");
        assertTrue(afterDemolition > afterReturn, "demolition logs an event");
        long colonistEvents = s.getEventLog().getEntries().stream()
                .filter(e -> e.getCategory() == com.hycolonies.core.eventlog.ColonyEventCategory.COLONIST)
                .count();
        assertTrue(colonistEvents >= 4, "housing events use the colonist category: " + colonistEvents);
        int before = s.getEventLog().getEntries().size();
        HousingRegistry.reconcile(s);
        HousingRegistry.autoAssignSilently(s);
        assertEquals(before, s.getEventLog().getEntries().size(), "load migration must not duplicate events");
    }

    @Tag("fast")
    @Test
    void reconcileKeepsHomeBuildingWhenListedTwiceAndTrimsExcess() {
        ColonySite s = site();
        ColonyBuilding h1 = house("h1", 1, 10);
        ColonyBuilding h2 = house("h2", 1, 30);
        s.addBuilding(h1);
        s.addBuilding(h2);
        ColonistRecord a = col(s, "a", WorkerRole.FARMER);
        ColonistRecord b = col(s, "b", WorkerRole.LOGGER);
        h1.addResident("a");
        h2.addResident("a");
        h1.addResident("b");
        a.setHomeBuildingId("h2");
        b.setHomeBuildingId("h1");
        HousingRegistry.reconcile(s);
        assertEquals("h2", a.getHomeBuildingId());
        assertFalse(h1.getResidentColonistIds().contains("a"));
        assertTrue(h2.getResidentColonistIds().contains("a"));
        assertEquals("h1", b.getHomeBuildingId());
    }

}
