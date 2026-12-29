package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.eventlog.ColonyEventCategory;
import com.hycolonies.core.eventlog.ColonyEventEntry;
import com.hycolonies.core.eventlog.ColonyEventLog;
import com.hycolonies.core.eventlog.ColonyEventObserver;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.ColonyPermissions;
import com.hycolonies.core.permission.ColonyRank;
import com.hycolonies.core.permission.PermissionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TownHallPermissionsAndEventLogTest {

    private final UUID owner = UUID.randomUUID();
    private final UUID officer = UUID.randomUUID();
    private final UUID friend = UUID.randomUUID();
    private final UUID stranger = UUID.randomUUID();
    private final UUID enemy = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        PermissionService.setEnabled(true);
        ColonyEventLog.setMaxEntries(ColonyEventLog.DEFAULT_MAX_ENTRIES);
        ColonyEventObserver.get().reset();
    }

    @AfterEach
    void tearDown() {
        PermissionService.setEnabled(true);
        ColonyEventLog.setMaxEntries(ColonyEventLog.DEFAULT_MAX_ENTRIES);
    }

    private ColonyWorldRegistry registryWithOwnedColony() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(7L);
        ColonySite site = reg.registerPlayerColony("vila", "Vila", 0, 64, 0, ColonySpecialization.MIXED);
        site.getPermissions().setOwner(owner, "Romulo");
        site.getPermissions().setPlayerRank(officer, "Oficial1", ColonyRank.OFFICER);
        site.getPermissions().setPlayerRank(friend, "Amigo1", ColonyRank.FRIEND);
        site.getPermissions().setPlayerRank(enemy, "Inimigo", ColonyRank.HOSTILE);
        return reg;
    }

    @Tag("fast")
    @Test
    void defaultRanksFollowTownHallHierarchy() {
        ColonySite site = registryWithOwnedColony().findSite("vila").orElseThrow();
        ColonyPermissions p = site.getPermissions();
        assertEquals(ColonyRank.OWNER, p.rankIdOf(owner));
        assertEquals(ColonyRank.NEUTRAL, p.rankIdOf(stranger));
        for (ColonyAction a : ColonyAction.values()) {
            assertTrue(p.isAllowed(owner, a), "owner " + a);
        }
        assertTrue(p.isAllowed(officer, ColonyAction.PLACE_BUILDING));
        assertTrue(p.isAllowed(officer, ColonyAction.DECONSTRUCT_BUILDING));
        assertFalse(p.isAllowed(officer, ColonyAction.MANAGE_PERMISSIONS));
        assertTrue(p.isAllowed(friend, ColonyAction.PLACE_BLOCKS));
        assertTrue(p.isAllowed(friend, ColonyAction.OPEN_CONTAINERS));
        assertFalse(p.isAllowed(friend, ColonyAction.PLACE_BUILDING));
        assertFalse(p.isAllowed(stranger, ColonyAction.PLACE_BLOCKS));
        assertFalse(p.isAllowed(stranger, ColonyAction.BREAK_BLOCKS));
        assertTrue(p.isAllowed(stranger, ColonyAction.ACCESS_UI));
        assertTrue(p.isHostile(enemy));
        assertFalse(p.isHostile(friend));
    }

    @Tag("fast")
    @Test
    void enforcementHelpersRespectOwnerConsoleNpcAndConfig() {
        ColonyWorldRegistry reg = registryWithOwnedColony();
        ColonySite site = reg.findSite("vila").orElseThrow();
        assertTrue(PermissionService.isEnforced(site));
        assertFalse(PermissionService.allows(site, stranger, ColonyAction.BREAK_BLOCKS));
        assertTrue(PermissionService.allows(site, owner, ColonyAction.BREAK_BLOCKS));
        assertTrue(PermissionService.check(site, PermissionService.Actor.server(), ColonyAction.MANAGE_PERMISSIONS).allowed());
        assertTrue(PermissionService.isHostileTo(site, enemy));

        assertFalse(PermissionService.check(site, PermissionService.Actor.player(stranger, "Z"),
                ColonyAction.OPEN_CONTAINERS).allowed());
        assertTrue(PermissionService.check(site, PermissionService.Actor.player(stranger, "Z"),
                ColonyAction.OPEN_CONTAINERS).reason().contains("permissão"));

        // Unowned player colony stays open
        ColonySite open = reg.registerPlayerColony("livre", "Livre", 500, 64, 500, ColonySpecialization.MIXED);
        assertFalse(PermissionService.isEnforced(open));
        assertTrue(PermissionService.allows(open, stranger, ColonyAction.BREAK_BLOCKS));

        // NPC village never enforced
        ColonySite npc = reg.registerNativeVillage("npc", "Npc", 900, 64, 900, ColonySpecialization.FARMING);
        npc.getPermissions().setOwner(owner, "Romulo");
        assertFalse(PermissionService.isEnforced(npc));

        // Global switch
        PermissionService.setEnabled(false);
        assertTrue(PermissionService.allows(site, stranger, ColonyAction.BREAK_BLOCKS));
        assertFalse(PermissionService.isHostileTo(site, enemy));
    }

    @Tag("fast")
    @Test
    void colonyAreaCoversCentreAndBuildings() {
        ColonySite site = registryWithOwnedColony().findSite("vila").orElseThrow();
        assertTrue(PermissionService.isInsideColonyArea(site, 0, 0));
        assertTrue(PermissionService.isInsideColonyArea(site, 40, -40));
        assertFalse(PermissionService.isInsideColonyArea(site, 400, 400));
    }

    @Tag("fast")
    @Test
    void rankMutationsProtectOwnerAndSupportCustomRanks() {
        ColonySite site = registryWithOwnedColony().findSite("vila").orElseThrow();
        ColonyPermissions p = site.getPermissions();
        assertFalse(p.setPlayerRank(owner, "Romulo", ColonyRank.FRIEND).success());
        assertFalse(p.removePlayer("Romulo").success());
        assertFalse(p.setPlayerRank(stranger, "X", ColonyRank.OWNER).success());

        assertTrue(p.addCustomRank("Construtor Chefe".replace(' ', '_')).success());
        assertTrue(p.setRankAction("CONSTRUTOR_CHEFE", ColonyAction.PLACE_BUILDING, true).success());
        assertTrue(p.setPlayerRank(stranger, "X", "construtor_chefe").success());
        assertTrue(p.isAllowed(stranger, ColonyAction.PLACE_BUILDING));
        assertFalse(p.isAllowed(stranger, ColonyAction.BREAK_BLOCKS));

        assertTrue(p.setRankAction(ColonyRank.NEUTRAL, ColonyAction.PLACE_BLOCKS, true).success());
        UUID other = UUID.randomUUID();
        assertTrue(p.isAllowed(other, ColonyAction.PLACE_BLOCKS));
        assertFalse(p.setRankAction(ColonyRank.OWNER, ColonyAction.MANAGE_PERMISSIONS, false).success());

        assertTrue(p.removeCustomRank("CONSTRUTOR_CHEFE").success());
        assertEquals(ColonyRank.NEUTRAL, p.rankIdOf(stranger));
        assertFalse(p.removeCustomRank(ColonyRank.FRIEND).success());

        assertTrue(p.removePlayer("Amigo1").success());
        assertEquals(ColonyRank.NEUTRAL, p.rankIdOf(friend));
        p.rememberName(officer, "OficialRenomeado");
        assertEquals("OficialRenomeado", p.findPlayer(officer.toString()).orElseThrow().getName());
    }

    @Tag("fast")
    @Test
    void permissionsAndLogSurvivePersistenceRoundTrip() {
        ColonyWorldRegistry reg = registryWithOwnedColony();
        ColonySite site = reg.findSite("vila").orElseThrow();
        site.getPermissions().addCustomRank("ALIADO");
        site.getEventLog().add(3, ColonyEventCategory.BUILDING, "Prefeitura foi concluida (nivel 1).", null, null);
        site.getEventLog().add(4, ColonyEventCategory.PERMISSION, "Permissoes: teste.", owner.toString(), "Romulo");

        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(reg));
        ColonySite l = loaded.findSite("vila").orElseThrow();
        assertEquals(owner.toString(), l.getPermissions().getOwnerUuid());
        assertEquals("Romulo", l.getPermissions().getOwnerName());
        assertEquals(ColonyRank.OFFICER, l.getPermissions().rankIdOf(officer));
        assertEquals("Amigo1", l.getPermissions().findPlayer(friend.toString()).orElseThrow().getName());
        assertTrue(l.getPermissions().isHostile(enemy));
        assertNotNull(l.getPermissions().getRank("ALIADO"));
        assertEquals(2, l.getEventLog().size());
        assertEquals(ColonyEventCategory.PERMISSION, l.getEventLog().filter(null).get(0).getCategory());
        assertEquals("Romulo", l.getEventLog().filter(null).get(0).getActorName());
    }

    @Tag("fast")
    @Test
    void oldSavesWithoutPermissionsLoadWithDefaults() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        reg.registerPlayerColony("a", "A", 0, 64, 0, ColonySpecialization.MIXED);
        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(ColonyPersistenceCodec.toJson(reg)).getAsJsonObject();
        for (var e : root.getAsJsonObject("sites").entrySet()) {
            e.getValue().getAsJsonObject().remove("permissions");
            e.getValue().getAsJsonObject().remove("eventLog");
        }
        String json = root.toString();
        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(json);
        ColonySite s = loaded.findSite("a").orElseThrow();
        assertNotNull(s.getPermissions().getRank(ColonyRank.HOSTILE));
        assertFalse(s.getPermissions().hasOwner());
        assertEquals(0, s.getEventLog().size());
    }

    @Tag("fast")
    @Test
    void eventLogIsCappedAndFiltersNewestFirst() {
        ColonyEventLog log = new ColonyEventLog();
        ColonyEventLog.setMaxEntries(10);
        for (int i = 1; i <= 25; i++) {
            log.add(i, i % 2 == 0 ? ColonyEventCategory.BUILDING : ColonyEventCategory.COLONIST,
                    "evento " + i, null, null);
        }
        assertEquals(10, log.size());
        assertEquals("evento 16", log.getEntries().get(0).getMessage());
        List<ColonyEventEntry> newest = log.filter(null);
        assertEquals("evento 25", newest.get(0).getMessage());
        List<ColonyEventEntry> building = log.filter(ColonyEventCategory.BUILDING);
        assertEquals(5, building.size());
        assertEquals("evento 24", building.get(0).getMessage());
        assertEquals(2, ColonyEventLog.pageCount(building.size(), 3));
        assertEquals(2, log.page(ColonyEventCategory.BUILDING, 2, 3).size());
        assertEquals("evento 18", log.page(ColonyEventCategory.BUILDING, 2, 3).get(0).getMessage());
        assertEquals(ColonyEventCategory.BUILDING, ColonyEventCategory.parse("construcao").orElseThrow());
        assertEquals(ColonyEventCategory.WAREHOUSE, ColonyEventCategory.parse("Armazém").orElseThrow());
    }

    @Tag("fast")
    @Test
    void observerLogsBuildingPlacementWithoutReloggingBaseline() {
        ColonyWorldRegistry reg = registryWithOwnedColony();
        ColonySite site = reg.findSite("vila").orElseThrow();
        ColonyEventObserver obs = ColonyEventObserver.get();
        obs.observe(reg);
        assertEquals(0, site.getEventLog().size(), "baseline must not log existing state");

        BuildingManager.ActionResult res = BuildingManager.placeBuilding(
                site, BuildingType.TOWN_HALL, null, 10, 64, 10, 0, false, reg.getCurrentDay());
        assertTrue(res.success(), res.message());
        obs.setCurrentActor(PermissionService.Actor.player(owner, "Romulo"));
        obs.observe(reg);
        obs.clearCurrentActor();
        List<ColonyEventEntry> entries = site.getEventLog().filter(ColonyEventCategory.BUILDING);
        assertEquals(1, entries.size());
        assertTrue(entries.get(0).getMessage().contains("posicionada"), entries.get(0).getMessage());
        assertEquals("Romulo", entries.get(0).getActorName());

        obs.observe(reg);
        assertEquals(1, site.getEventLog().filter(ColonyEventCategory.BUILDING).size(), "no duplicate on re-observe");
    }

    @Tag("fast")
    @Test
    void observerLogsNightGatheringAndNeverMentionsHiddenCap() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(3L);
        ColonySite npc = reg.registerNativeVillage("npc", "Npc", 0, 64, 0, ColonySpecialization.FARMING);
        ColonyEventObserver obs = ColonyEventObserver.get();
        obs.observe(reg);
        npc.setNightGatheringActive(true);
        obs.observe(reg);
        assertEquals(1, npc.getEventLog().filter(ColonyEventCategory.GATHERING).size());
        for (ColonyEventEntry e : npc.getEventLog().getEntries()) {
            String m = e.getMessage().toLowerCase();
            assertFalse(m.contains("teto") || m.contains("limite") || m.contains("cap"), m);
        }
    }
}
