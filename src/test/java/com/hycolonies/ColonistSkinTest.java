package com.hycolonies;

import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkin;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ColonistSkinTest {

    @Test
    @Tag("fast")
    void skinIsDeterministicForTheSameColonistId() {
        Map<String, String> a = ColonistSkin.choose("ribeira-c3", WorkerRole.FARMER);
        Map<String, String> b = ColonistSkin.choose("ribeira-c3", WorkerRole.FARMER);
        assertEquals(a, b);
        assertEquals(ColonistSkin.seedOf("ribeira-c3"), ColonistSkin.seedOf("ribeira-c3"));
        Map<String, String> other = ColonistSkin.choose("ribeira-c4", WorkerRole.FARMER);
        assertNotEquals(a.get("haircut") + a.get("face") + a.get("bodyCharacteristic"),
                other.get("haircut") + other.get("face") + other.get("bodyCharacteristic"));
    }

    @Test
    @Tag("fast")
    void professionChangesClothesButNotIdentity() {
        Map<String, String> farmer = ColonistSkin.choose("ribeira-c1", WorkerRole.FARMER);
        Map<String, String> builder = ColonistSkin.choose("ribeira-c1", WorkerRole.BUILDER);
        assertEquals(farmer.get("haircut"), builder.get("haircut"));
        assertEquals(farmer.get("face"), builder.get("face"));
        assertTrue(farmer.get("headAccessory").startsWith("StrawHat."));
        assertTrue(builder.get("headAccessory").startsWith("Hard_Hat."));
        assertTrue(ColonistSkin.choose("ribeira-c1", WorkerRole.MINER).get("headAccessory").startsWith("Battleworn_Helm."));
        assertTrue(ColonistSkin.choose("ribeira-c1", WorkerRole.COURIER).get("headAccessory").startsWith("Merchant_Beret."));
        assertTrue(ColonistSkin.choose("ribeira-c1", WorkerRole.MERCHANT).get("overtop").startsWith("Merchant_Tunic."));
    }

    @Test
    @Tag("fast")
    void savedSeedIsDerivedFromColonistIdAndMigrationKeepsTheRecord() {
        ColonistRecord record = new ColonistRecord("ribeira-c2", "Ana", WorkerRole.BUILDER, 1, 1, 0, false);
        long seed = record.ensureSkinSeed();
        assertEquals(ColonistSkin.seedOf("ribeira-c2"), seed);
        assertEquals(seed, record.ensureSkinSeed());
        record.setNpcUuid("npc-1");
        assertEquals("npc-1", record.getNpcUuid());
        assertEquals(seed, record.getSkinSeed());
    }

    @Test
    @Tag("content")
    void chosenCosmeticIdsExistInVanillaCatalog() throws Exception {
        Path dir = Path.of("src/test/resources/cosmetics");
        Map<String, Set<String>> catalog = new HashMap<>();
        catalog.put("bodyCharacteristic", ids(dir, "BodyCharacteristics.json"));
        catalog.put("underwear", ids(dir, "Underwear.json"));
        catalog.put("face", ids(dir, "Faces.json"));
        catalog.put("ears", ids(dir, "Ears.json"));
        catalog.put("mouth", ids(dir, "Mouths.json"));
        catalog.put("eyes", ids(dir, "Eyes.json"));
        catalog.put("haircut", ids(dir, "Haircuts.json"));
        catalog.put("eyebrows", ids(dir, "Eyebrows.json"));
        catalog.put("facialHair", ids(dir, "FacialHair.json"));
        catalog.put("headAccessory", ids(dir, "HeadAccessory.json"));
        catalog.put("overtop", ids(dir, "Overtops.json"));
        catalog.put("undertop", ids(dir, "Undertops.json"));
        catalog.put("pants", ids(dir, "Pants.json"));
        catalog.put("shoes", ids(dir, "Shoes.json"));
        catalog.put("gloves", ids(dir, "Gloves.json"));
        for (int i = 0; i < 12; i++) {
            for (WorkerRole role : WorkerRole.values()) {
                Map<String, String> skin = ColonistSkin.choose("colony-c" + i, role);
                for (var e : skin.entrySet()) {
                    String part = e.getValue().split("\\.")[0];
                    assertTrue(catalog.get(e.getKey()).contains(part), e.getKey() + " " + e.getValue());
                }
            }
        }
    }

    private static Set<String> ids(Path dir, String file) throws Exception {
        String json = Files.readString(dir.resolve(file));
        Set<String> out = new HashSet<>();
        int at = 0;
        while (true) {
            int k = json.indexOf("\"Id\"", at);
            if (k < 0) {
                break;
            }
            int q1 = json.indexOf('"', json.indexOf(':', k) + 1);
            int q2 = json.indexOf('"', q1 + 1);
            out.add(json.substring(q1 + 1, q2));
            at = q2 + 1;
        }
        return out;
    }
}
