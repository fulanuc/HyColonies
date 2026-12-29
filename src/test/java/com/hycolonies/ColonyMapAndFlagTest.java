package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.flag.ColonyColor;
import com.hycolonies.core.flag.ColonyFlag;
import com.hycolonies.core.flag.EmblemPattern;
import com.hycolonies.core.flag.FlagService;
import com.hycolonies.core.map.AsciiColonyMap;
import com.hycolonies.core.map.ColonyMapMarkers;
import com.hycolonies.core.map.ColonyMapSnapshot;
import com.hycolonies.core.permission.ColonyRank;
import com.hycolonies.core.permission.PermissionService;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ColonyMapAndFlagTest {

    private static ColonySite colonyWithBuildings(ColonyWorldRegistry reg) {
        ColonySite site = reg.registerPlayerColony("p1", "Testville", 0, 64, 0, ColonySpecialization.FARMING);
        site.addBuilding(new ColonyBuilding("p1-th", BuildingType.TOWN_HALL, "classic", 2, 3, 0, 64, 0, 0, false,
                11, 11, 12, ColonyBuilding.State.ACTIVE));
        site.addBuilding(new ColonyBuilding("p1-house", BuildingType.HOUSE, "cottage", 1, 1, 24, 64, 0, 0, false,
                9, 9, 8, ColonyBuilding.State.ACTIVE));
        site.addBuilding(new ColonyBuilding("p1-farm", BuildingType.FARM, "homestead", 0, 1, -24, 64, 10, 0, false,
                13, 13, 6, ColonyBuilding.State.PLANNED));
        return site;
    }

    @Tag("fast")
    @Test
    void flagPersistsThroughJsonRoundTrip() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        PermissionService.Actor server = PermissionService.Actor.server();
        assertTrue(FlagService.setColor(site, "azul", server, 3).success());
        assertTrue(FlagService.setEmblem(site, "cross", "amarelo", "branco", server, 3).success());

        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(reg));
        ColonyFlag f = loaded.findSite("p1").orElseThrow().getFlag();
        assertNotNull(f);
        assertEquals(ColonyColor.BLUE, f.getColor());
        assertEquals(EmblemPattern.CROSS, f.getPattern());
        assertEquals(ColonyColor.YELLOW, f.getPrimary());
        assertEquals(ColonyColor.WHITE, f.getSecondary());
        assertTrue(f.isCustomized());
    }

    @Tag("fast")
    @Test
    void npcVillagesGetDeterministicDefaultFlags() {
        ColonyWorldRegistry a = new ColonyWorldRegistry(1L);
        ColonyWorldRegistry b = new ColonyWorldRegistry(2L);
        ColonySite va = a.registerNativeVillage("oakvale", "Oakvale", 10, 64, 10, ColonySpecialization.FARMING);
        ColonySite vb = b.registerNativeVillage("oakvale", "Oakvale", 99, 64, 5, ColonySpecialization.FARMING);
        ColonySite other = a.registerNativeVillage("ironcrag", "Ironcrag", -50, 64, 5, ColonySpecialization.MINING);
        assertNull(va.getFlag());
        ColonyFlag fa = FlagService.flagOf(va);
        ColonyFlag fb = FlagService.flagOf(vb);
        assertEquals(fa, fb, "same id gives the same default flag");
        assertFalse(fa.isCustomized());
        assertNotNull(FlagService.flagOf(other));
        assertEquals(ColonyColor.GRAY, FlagService.defaultFlag(
                a.registerAbandonedRuin("r1", "Ruin", 300, 64, 300, 1.0, ColonySpecialization.FARMING)).getColor());
    }

    @Tag("fast")
    @Test
    void flagValidationRejectsUnknownValuesAndKeepsPrevious() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        PermissionService.Actor server = PermissionService.Actor.server();
        FlagService.setColor(site, "green", server, 1);
        FlagService.Result bad = FlagService.setColor(site, "chartreuse", server, 1);
        assertFalse(bad.success());
        assertEquals(ColonyColor.GREEN, site.getFlag().getColor());
        assertFalse(FlagService.setColor(site, null, server, 1).success());
        assertFalse(FlagService.setEmblem(site, "spiral", "red", "white", server, 1).success());
        assertFalse(FlagService.setEmblem(site, "star", "nope", "white", server, 1).success());
        assertFalse(FlagService.setEmblem(site, "star", "red", "nope", server, 1).success());
        assertTrue(FlagService.setEmblem(site, "Estrela", null, null, server, 1).success());
        assertEquals(EmblemPattern.STAR, site.getFlag().getPattern());
        assertEquals(16, ColonyColor.values().length);
        assertEquals(ColonyColor.LIGHT_BLUE, ColonyColor.parse("Azul Claro").orElseThrow());
        assertEquals(ColonyColor.LIGHT_BLUE, ColonyColor.parse("azul-claro").orElseThrow());
    }

    @Tag("fast")
    @Test
    void onlyOwnerOrOfficerMayChangeFlagWhenPermissionsEnforced() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        UUID owner = UUID.randomUUID();
        UUID officer = UUID.randomUUID();
        UUID friend = UUID.randomUUID();
        site.getPermissions().setOwner(owner, "Owner");
        site.getPermissions().setPlayerRank(officer, "Officer", ColonyRank.OFFICER);
        site.getPermissions().setPlayerRank(friend, "Friend", ColonyRank.FRIEND);
        assertTrue(FlagService.denyManage(site, PermissionService.Actor.player(owner, "Owner")).isEmpty());
        assertTrue(FlagService.denyManage(site, PermissionService.Actor.player(officer, "Officer")).isEmpty());
        assertTrue(FlagService.denyManage(site, PermissionService.Actor.player(friend, "Friend")).isPresent());
        assertTrue(FlagService.denyManage(site, PermissionService.Actor.server()).isEmpty());
        // map visibility follows ACCESS_UI: friend yes, hostile no
        assertTrue(ColonyMapMarkers.canView(site, friend));
        UUID hostile = UUID.randomUUID();
        site.getPermissions().setPlayerRank(hostile, "Enemy", ColonyRank.HOSTILE);
        assertFalse(ColonyMapMarkers.canView(site, hostile));
    }

    @Tag("fast")
    @Test
    void flagChangesAreWrittenToTheEventLog() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        int before = site.getEventLog().size();
        FlagService.setColor(site, "red", PermissionService.Actor.server(), 5);
        FlagService.setEmblem(site, "sun", "yellow", "blue", PermissionService.Actor.server(), 5);
        assertEquals(before + 2, site.getEventLog().size());
        assertTrue(site.getEventLog().getEntries().get(before).getMessage().contains("Bandeira"));
    }

    @Tag("fast")
    @Test
    void asciiMapShowsBuildingsLevelsAndLegend() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        ColonyMapSnapshot snap = ColonyMapSnapshot.of(site, null);
        assertEquals(3, snap.getBuildings().size());
        String text = AsciiColonyMap.render(snap, (x, z) -> z == 20 && Math.abs(x) < 30);
        assertTrue(text.contains("Planta de Testville"), text);
        assertTrue(text.contains("Legenda"), text);
        assertTrue(text.contains("Prefeitura"), text);
        // town hall level 2 digit, house level 1 digit
        String[] lines = text.split("\n");
        StringBuilder grid = new StringBuilder();
        for (String l : lines) {
            if (l.matches("^ *-?[0-9]+ .*")) {
                grid.append(l.substring(4)).append('\n');
            }
        }
        String g = grid.toString();
        assertTrue(g.contains("P"), g);
        assertTrue(g.contains("C"), g);
        assertTrue(g.contains("f"), "planned farm should be lower-case: " + g);
        assertTrue(g.contains("2"), g);
        assertTrue(g.contains("="), "roads should be drawn: " + g);
        assertTrue(text.contains("p1-farm"), text);
    }

    @Tag("fast")
    @Test
    void markerDataContainsCenterBuildingsAndColonists() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(1L);
        ColonySite site = colonyWithBuildings(reg);
        ColonistRecord guard = new ColonistRecord();
        guard.setId("p1-c1");
        guard.setName("Bruno");
        guard.setRole(WorkerRole.GUARD);
        site.getColonists().add(guard);
        ColonyMapSnapshot snap = ColonyMapSnapshot.of(site, c -> new double[]{5.0, 64.0, 30.0});
        List<ColonyMapMarkers.MarkerSpec> specs = ColonyMapMarkers.generate(site, snap, true);
        long colonists = specs.stream().filter(m -> m.kind() == ColonyMapMarkers.Kind.COLONIST).count();
        assertTrue(colonists >= 1);
        assertEquals(1 + snap.getBuildings().size() + colonists, specs.size());
        assertEquals(ColonyMapMarkers.Kind.COLONY_CENTER, specs.get(0).kind());
        assertTrue(specs.get(0).label().startsWith("Testville"));
        assertTrue(specs.get(0).major());
        assertTrue(specs.stream().anyMatch(m -> m.kind() == ColonyMapMarkers.Kind.BUILDING
                && m.label().equals("Prefeitura Nv 2")));
        assertTrue(specs.stream().anyMatch(m -> m.label().equals("Fazenda Nv 0 (planejado)")));
        ColonyMapMarkers.MarkerSpec cm = specs.stream()
                .filter(m -> m.kind() == ColonyMapMarkers.Kind.COLONIST).findFirst().orElseThrow();
        assertEquals(5.0, cm.x());
        assertEquals(30.0, cm.z());
        assertTrue(specs.stream().anyMatch(m -> m.kind() == ColonyMapMarkers.Kind.COLONIST
                && m.id().contains("c-p1-c1-") && m.icon().equals(ColonyMapMarkers.ICON_GUARD)
                && m.x() == 5.0 && m.z() == 30.0));
        assertEquals(1 + snap.getBuildings().size(), ColonyMapMarkers.generate(site, snap, false).size());
        assertEquals(specs.size(), specs.stream().map(ColonyMapMarkers.MarkerSpec::id).distinct().count());
    }
}
