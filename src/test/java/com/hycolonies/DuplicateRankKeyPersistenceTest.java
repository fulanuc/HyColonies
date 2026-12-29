package com.hycolonies;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.permission.ColonyAction;
import com.hycolonies.core.permission.ColonyPermissions;
import com.hycolonies.core.permission.ColonyRank;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateRankKeyPersistenceTest {

    private static ColonyWorldRegistry ownedRegistry(UUID owner) {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(7L);
        reg.registerPlayerColony("vila", "Vila", 0, 64, 0, ColonySpecialization.MIXED);
        ColonySite site = reg.findSite("vila").orElseThrow();
        site.getPermissions().setOwner(owner, "Romulo");
        return reg;
    }

    /** Inserts a second copy of the given rank key right after the ranks object opens, as the broken save had. */
    private static String duplicateRankKey(String json, String rank) {
        Pattern p = Pattern.compile("(\"ranks\"\\s*:\\s*\\{)");
        Matcher m = p.matcher(json);
        StringBuilder sb = new StringBuilder();
        int count = 0;
        while (m.find()) {
            count++;
            String dup = "\n        \"" + rank + "\": { \"id\": \"" + rank + "\", \"displayName\": \"Duplicado\", \"builtIn\": true, \"hostile\": false, \"allowedActions\": [\"ACCESS_UI\"] },";
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + dup));
        }
        m.appendTail(sb);
        assertTrue(count > 0, "ranks object not found");
        return sb.toString();
    }

    private static List<String> duplicateKeys(String json) {
        List<String> dups = new ArrayList<>();
        new com.google.gson.stream.JsonReader(new java.io.StringReader(json)) {
        };
        scan(new com.google.gson.stream.JsonReader(new java.io.StringReader(json)), dups);
        return dups;
    }

    private static void scan(com.google.gson.stream.JsonReader in, List<String> dups) {
        try {
            in.setLenient(true);
            scanValue(in, dups);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }

    private static void scanValue(com.google.gson.stream.JsonReader in, List<String> dups) throws java.io.IOException {
        switch (in.peek()) {
            case BEGIN_OBJECT -> {
                in.beginObject();
                Set<String> seen = new java.util.HashSet<>();
                while (in.hasNext()) {
                    String n = in.nextName();
                    if (!seen.add(n)) {
                        dups.add(n);
                    }
                    scanValue(in, dups);
                }
                in.endObject();
            }
            case BEGIN_ARRAY -> {
                in.beginArray();
                while (in.hasNext()) {
                    scanValue(in, dups);
                }
                in.endArray();
            }
            case STRING, NUMBER -> in.nextString();
            case BOOLEAN -> in.nextBoolean();
            case NULL -> in.nextNull();
            default -> in.skipValue();
        }
    }

    @Tag("fast")
    @Test
    void oldGsonPathRejectsDuplicateOwnerButCodecLoadsIt() {
        UUID owner = UUID.randomUUID();
        String good = ColonyPersistenceCodec.toJson(ownedRegistry(owner));
        String broken = duplicateRankKey(good, "OWNER");
        assertTrue(duplicateKeys(broken).contains("OWNER"), "fixture must contain duplicate OWNER");

        Gson plain = new GsonBuilder().setPrettyPrinting().serializeNulls().create();
        JsonSyntaxException ex = assertThrows(JsonSyntaxException.class,
                () -> plain.fromJson(broken, ColonyWorldRegistry.class));
        assertTrue(ex.getMessage().contains("duplicate key: OWNER"), ex.getMessage());

        ColonyWorldRegistry loaded = assertDoesNotThrow(() -> ColonyPersistenceCodec.fromJson(broken));
        ColonySite site = loaded.findSite("vila").orElseThrow();
        ColonyPermissions p = site.getPermissions();
        assertEquals(owner.toString(), p.getOwnerUuid());
        assertNotNull(p.getRank(ColonyRank.OWNER));
        assertNotNull(p.getRank(ColonyRank.OFFICER));
        assertNotNull(p.getRank(ColonyRank.HOSTILE));
        assertEquals(ColonyRank.OWNER, p.rankIdOf(owner));
        // The duplicated OWNER entry comes first; the original (later) one wins and keeps MANAGE_PERMISSIONS.
        assertTrue(p.getRank(ColonyRank.OWNER).isAllowed(ColonyAction.MANAGE_PERMISSIONS));
        assertEquals("Dono", p.getRank(ColonyRank.OWNER).getDisplayName());
    }

    @Tag("fast")
    @Test
    void duplicateOfficerAndDuplicatePlayerKeysLoad() {
        UUID owner = UUID.randomUUID();
        String good = ColonyPersistenceCodec.toJson(ownedRegistry(owner));
        String broken0 = duplicateRankKey(duplicateRankKey(good, "OFFICER"), "OWNER");
        String uuid = owner.toString();
        String broken = broken0.replaceFirst("\"players\"\\s*:\\s*\\{",
                "\"players\": { \"" + uuid + "\": { \"uuid\": \"" + uuid + "\", \"name\": \"Antigo\", \"rankId\": \"OWNER\" },");
        assertTrue(duplicateKeys(broken).contains("OFFICER"));
        assertTrue(duplicateKeys(broken).contains(uuid));

        ColonyWorldRegistry loaded = assertDoesNotThrow(() -> ColonyPersistenceCodec.fromJson(broken));
        ColonyPermissions p = loaded.findSite("vila").orElseThrow().getPermissions();
        assertEquals("Oficial", p.getRank(ColonyRank.OFFICER).getDisplayName());
        assertEquals("Romulo", p.findPlayer(uuid).orElseThrow().getName());
    }

    @Tag("fast")
    @Test
    void saveLoadSaveRoundTripNeverWritesDuplicateKeys() {
        UUID owner = UUID.randomUUID();
        ColonyWorldRegistry reg = ownedRegistry(owner);
        reg.findSite("vila").orElseThrow().getPermissions().addCustomRank("ALIADO");

        String s1 = ColonyPersistenceCodec.toJson(reg);
        ColonyWorldRegistry l1 = ColonyPersistenceCodec.fromJson(s1);
        String s2 = ColonyPersistenceCodec.toJson(l1);
        ColonyWorldRegistry l2 = ColonyPersistenceCodec.fromJson(s2);
        String s3 = ColonyPersistenceCodec.toJson(l2);

        assertEquals(List.of(), duplicateKeys(s1));
        assertEquals(List.of(), duplicateKeys(s2));
        assertEquals(List.of(), duplicateKeys(s3));
        assertEquals(s2, s3, "save after load is stable");
        ColonyPermissions p = l2.findSite("vila").orElseThrow().getPermissions();
        assertEquals(owner.toString(), p.getOwnerUuid());
        assertNotNull(p.getRank("ALIADO"));
        assertEquals(ColonyRank.OWNER, p.rankIdOf(owner));

        String broken = duplicateRankKey(ColonyPersistenceCodec.toJson(ownedRegistry(owner)), "OWNER");
        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(broken);
        String rewritten = ColonyPersistenceCodec.toJson(loaded);
        assertEquals(List.of(), duplicateKeys(rewritten));
        assertDoesNotThrow(() -> ColonyPersistenceCodec.fromJson(rewritten));
    }

    /** Map whose entrySet yields the same key twice, like a map holding two nodes with one key. */
    static final class TwiceMap<K, V> extends LinkedHashMap<K, V> {
        @Override
        public Set<Map.Entry<K, V>> entrySet() {
            List<Map.Entry<K, V>> all = new ArrayList<>(super.entrySet());
            if (!all.isEmpty()) {
                all.add(all.get(0));
            }
            return new java.util.AbstractSet<>() {
                @Override
                public java.util.Iterator<Map.Entry<K, V>> iterator() {
                    return all.iterator();
                }

                @Override
                public int size() {
                    return all.size();
                }
            };
        }
    }

    @Tag("fast")
    @Test
    void mapIteratingSameKeyTwiceIsWrittenOnce() {
        Gson g = new GsonBuilder().create();
        TwiceMap<String, Integer> m = new TwiceMap<>();
        m.put("OWNER", 1);
        m.put("OFFICER", 2);
        assertTrue(g.toJson(m).indexOf("OWNER") != g.toJson(m).lastIndexOf("OWNER"), "plain Gson writes the duplicate");
        String tree = g.toJson(g.toJsonTree(m));
        assertEquals(tree.indexOf("OWNER"), tree.lastIndexOf("OWNER"), tree);
    }

    @Tag("fast")
    @Test
    void rankKeysDifferingOnlyByCaseAreMergedOnSave() {
        UUID owner = UUID.randomUUID();
        ColonyWorldRegistry reg = ownedRegistry(owner);
        ColonyPermissions p = reg.findSite("vila").orElseThrow().getPermissions();
        p.getRanks().put("owner", p.getRanks().get(ColonyRank.OWNER).copy());
        String json = ColonyPersistenceCodec.toJson(reg);
        assertEquals(List.of(), duplicateKeys(json));
        assertFalse(json.contains("\"owner\":"), json.substring(json.indexOf("\"ranks\""), json.indexOf("\"ranks\"") + 200));
        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(json);
        assertEquals(5, loaded.findSite("vila").orElseThrow().getPermissions().getRanks().size());
    }
}
