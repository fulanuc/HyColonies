package com.hycolonies;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hycolonies.core.*;
import com.hycolonies.core.building.*;
import com.hycolonies.core.colonist.*;
import com.hycolonies.core.movement.BuildingEntrances;
import com.hycolonies.core.tavern.TavernVisitors;
import com.hycolonies.core.ui.ColonySelector;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TavernFixes0118Test {

    private static ColonyBuilding add(ColonySite s, String id, BuildingType type, String variant, int level,
                                      int rotation, boolean mirrored) {
        ColonyBuilding b = new ColonyBuilding(id, type, variant, level, Math.max(1, level),
                s.getX() + s.getBuildings().size() * 40, 64, s.getZ(), rotation, mirrored, 13, 11, 12,
                ColonyBuilding.State.ACTIVE);
        s.addBuilding(b);
        return b;
    }

    private static JsonArray json(Path dir, String name) throws Exception {
        String text = Files.readString(dir.resolve(name + ".json"));
        if (!text.isEmpty() && text.charAt(0) == '\uFEFF') text = text.substring(1);
        return JsonParser.parseString(text).getAsJsonArray();
    }

    @Test
    @Tag("content")
    void everyProfessionHasValidCosmeticColorsIncludingTavernVisitors() throws Exception {
        Path dir = Path.of("src/test/resources/cosmetics");
        Map<String, String> files = Map.ofEntries(
                Map.entry("bodyCharacteristic", "BodyCharacteristics"), Map.entry("underwear", "Underwear"),
                Map.entry("eyes", "Eyes"), Map.entry("haircut", "Haircuts"),
                Map.entry("eyebrows", "Eyebrows"), Map.entry("facialHair", "FacialHair"),
                Map.entry("headAccessory", "HeadAccessory"), Map.entry("overtop", "Overtops"),
                Map.entry("undertop", "Undertops"), Map.entry("pants", "Pants"),
                Map.entry("shoes", "Shoes"), Map.entry("gloves", "Gloves"));
        Map<String, JsonObject> gradients = new HashMap<>();
        for (var e : json(dir, "GradientSets")) {
            JsonObject g = e.getAsJsonObject();
            gradients.put(g.get("Id").getAsString(), g.getAsJsonObject("Gradients"));
        }
        Map<String, Map<String, JsonObject>> catalog = new HashMap<>();
        for (var f : files.entrySet()) {
            Map<String, JsonObject> parts = new HashMap<>();
            for (var e : json(dir, f.getValue())) {
                JsonObject p = e.getAsJsonObject();
                parts.put(p.get("Id").getAsString(), p);
            }
            catalog.put(f.getKey(), parts);
        }
        List<WorkerRole> roles = new ArrayList<>(List.of(WorkerRole.values()));
        roles.add(null);
        for (int i = 1; i <= 100; i++) {
            for (WorkerRole role : roles) {
                String id = "teste17-v" + i;
                Map<String, String> skin = ColonistSkin.choose(id, role);
                for (var e : skin.entrySet()) {
                    if (!files.containsKey(e.getKey())) continue;
                    String[] bits = e.getValue().split("\\.");
                    String context = id + " " + role + " " + e.getKey() + "=" + e.getValue();
                    JsonObject part = catalog.get(e.getKey()).get(bits[0]);
                    assertNotNull(part, context);
                    assertTrue(bits.length >= 2, context);
                    if (part.has("Variants")) {
                        assertEquals(3, bits.length, context);
                        JsonObject variants = part.getAsJsonObject("Variants");
                        assertTrue(variants.has(bits[2]), context);
                        part = variants.getAsJsonObject(bits[2]).has("GradientSet")
                                || variants.getAsJsonObject(bits[2]).has("Textures")
                                ? variants.getAsJsonObject(bits[2]) : part;
                    }
                    boolean valid = part.has("GradientSet")
                            && gradients.containsKey(part.get("GradientSet").getAsString())
                            && gradients.get(part.get("GradientSet").getAsString()).has(bits[1]);
                    valid |= part.has("Textures") && part.getAsJsonObject("Textures").has(bits[1]);
                    assertTrue(valid, context);
                }
            }
        }
    }

    @Test
    @Tag("content")
    void tavernBenchesSeatTwoAndVisitorsSitBelowOneBlock() {
        int[] expected = {6, 7, 8, 8};
        for (String variant : List.of("inn", "hall")) {
            for (int level = 1; level <= 4; level++) {
                for (int rotation = 0; rotation < 4; rotation++) {
                    ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
                    ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
                    ColonyBuilding t = add(s, "t", BuildingType.TAVERN, variant, level, rotation, rotation % 2 == 1);
                    var seats = TavernVisitors.seats(t);
                    assertEquals(expected[level - 1], seats.size(), variant + " level " + level);
                    Set<String> distinct = new HashSet<>();
                    for (var seat : seats) {
                        boolean added = distinct.add(seat.x() + ":" + seat.y() + ":" + seat.z());
                        // Native furniture only rotates; a mirrored blueprint uses the final facing too.
                        if (!t.isMirrored()) assertTrue(added, variant + " " + level + " " + seats);
                        assertTrue(seat.sitY() > seat.y() && seat.sitY() < seat.y() + 1.0,
                                "a seated visitor is lower than the top of the furniture block");
                        assertEquals(seat.x() + 0.5, seat.sitX(), 1e-9);
                        assertNotNull(seat.facing());
                    }
                    BuildingBlueprint bp = BlueprintRegistry.getInstance().getBlueprint(BuildingType.TAVERN, variant).orElseThrow();
                    for (BlueprintBlock b : bp.transformedBlocks(level, rotation, rotation % 2 == 1)) {
                        if (b.material() == BlueprintMaterial.TAVERN_BENCH) {
                            assertEquals(b.facing(), seats.stream()
                                    .filter(x -> x.x() == t.getAnchorX() + b.dx() && x.z() == t.getAnchorZ() + b.dz())
                                    .findFirst().orElseThrow().facing());
                            for (int[] extra : FurnitureFootprint.reservedCells(b)) {
                                assertTrue(distinct.contains((t.getAnchorX() + extra[0]) + ":"
                                        + (t.getAnchorY() + extra[1]) + ":" + (t.getAnchorZ() + extra[2])));
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    @Tag("fast")
    void largeTavernsReachTheirVisitorLimitWithoutExceedingIt() {
        for (long seed = 1; seed <= 8; seed++) {
            for (int level = 1; level <= 4; level++) {
                ColonyWorldRegistry r = new ColonyWorldRegistry(seed);
                ColonySite s = r.registerPlayerColony("colony" + seed, "P", 0, 64, 0, ColonySpecialization.FARMING);
                add(s, "t", BuildingType.TAVERN, "inn", level, 0, false);
                int max = 0;
                for (long day = 1; day <= 60; day++) {
                    TavernVisitors.tickDay(s, day);
                    int n = TavernVisitors.visitors(s).size();
                    assertTrue(n <= level);
                    max = Math.max(max, n);
                }
                if (level >= 3) assertEquals(level, max, "seed " + seed);
                else assertTrue(max >= 1);
            }
        }
    }

    @Test
    @Tag("content")
    void tavernStairsTrackHeightAndUseBothSidesOfTheDoor() {
        for (String variant : List.of("inn", "hall")) {
            for (int level = 1; level <= 4; level++) {
                for (int rotation = 0; rotation < 4; rotation++) {
                    ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
                    ColonySite s = r.registerPlayerColony("p", "P", 0, 64, 0, ColonySpecialization.FARMING);
                    ColonyBuilding t = add(s, "t", BuildingType.TAVERN, variant, level, rotation, rotation % 2 == 0);
                    int[] outside = BuildingEntrances.entranceOutside(t);
                    int[] inside = BuildingEntrances.entranceInside(t);
                    assertNotNull(inside, variant + " " + level);
                    assertTrue(StairClimbRoute.outsideDoor(t, outside[0] + 0.5, outside[2] + 0.5));
                    assertFalse(StairClimbRoute.outsideDoor(t, inside[0] + 0.5, inside[2] + 0.5));

                    List<StairClimbRoute.Point> stairs = StairClimbRoute.stairsOf(t);
                    assertTrue(stairs.size() >= 2);
                    StairClimbRoute.Point top = stairs.get(stairs.size() - 1);
                    List<StairClimbRoute.Point> route = new ArrayList<>(stairs);
                    route.add(new StairClimbRoute.Point(top.x(), top.y() + 1, top.z()));
                    for (int i = 0; i < stairs.size(); i++) {
                        var p = stairs.get(i);
                        assertTrue(StairClimbRoute.reached(p, p.x(), p.y(), p.z()));
                        assertFalse(StairClimbRoute.reached(p, p.x(), p.y() - 1.0, p.z()),
                                "standing below a step does not count as climbing it");
                        var steer = StairClimbRoute.steering(route, i, p.x(), p.y(), p.z());
                        assertTrue(steer.y() > p.y(), variant + " " + level + " step " + i);
                        assertTrue(Math.hypot(steer.x() - p.x(), steer.z() - p.z()) > 0.9
                                || i == stairs.size() - 1);
                    }
                }
            }
        }
    }

    @Test
    @Tag("fast")
    void overviewSelectsCurrentColonyThenNearestOrOwnedAndPagesAll() {
        ColonyWorldRegistry r = new ColonyWorldRegistry(1L);
        ColonySite first = r.registerPlayerColony("a", "A", 0, 64, 0, ColonySpecialization.FARMING);
        ColonySite second = r.registerPlayerColony("b", "B", 40, 64, 0, ColonySpecialization.FARMING);
        List<ColonySite> all = new ArrayList<>(List.of(first, second));
        for (int i = 0; i < 5; i++) {
            all.add(r.registerPlayerColony("c" + i, "C" + i, 1000 + i * 1000, 64, 0, ColonySpecialization.FARMING));
        }
        UUID player = UUID.randomUUID();
        assertEquals("b", ColonySelector.select(all, 40.5, 0.5, player).orElseThrow().getId());
        assertEquals("a", ColonySelector.select(all, 0.5, 0.5, player).orElseThrow().getId());

        // A building of B nearer to A's center still belongs to B.
        second.addBuilding(new ColonyBuilding("far", BuildingType.HOUSE, "cottage", 1, 1,
                2, 64, 2, 0, false, 9, 9, 10, ColonyBuilding.State.ACTIVE));
        assertEquals("b", ColonySelector.select(all, 2.5, 2.5, player).orElseThrow().getId());

        assertEquals("c2", ColonySelector.select(all, 3000.0, 600.0, player).orElseThrow().getId());
        all.get(5).getPermissions().setOwner(player, "Player");
        assertEquals("c3", ColonySelector.select(all, null, null, player).orElseThrow().getId());
        assertTrue(ColonySelector.select(List.of(), 0.0, 0.0, player).isEmpty());

        assertEquals(1, ColonySelector.pageCount(0, 5));
        int pages = ColonySelector.pageCount(all.size(), 5);
        assertEquals(2, pages);
        Set<String> seen = new HashSet<>();
        for (int page = 0; page < pages; page++) {
            for (int i = page * 5; i < Math.min(all.size(), (page + 1) * 5); i++) seen.add(all.get(i).getId());
        }
        assertEquals(all.size(), seen.size());
        assertEquals(0, ColonySelector.pageOf(4, 5));
        assertEquals(1, ColonySelector.pageOf(5, 5));
    }
}
