package com.hycolonies;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

class BlueprintFloatingBlocksTest {

    @Test
    @Tag("content")
    void solidBlocksTouchANeighbourUnlessOnTheGroundLayer() throws Exception {
        Path dir = Path.of("src/main/resources/Server/HyColonies/Blueprints");
        StringBuilder failures = new StringBuilder();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json") && !p.getFileName().toString().equals("index.json")).toList()) {
                JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                Map<String, String> palette = new HashMap<>();
                for (var e : root.getAsJsonObject("palette").entrySet()) {
                    palette.put(e.getKey(), e.getValue().getAsString());
                }
                for (JsonElement levelEl : root.getAsJsonArray("levels")) {
                    JsonObject level = levelEl.getAsJsonObject();
                    Set<Long> solid = new HashSet<>();
                    Map<Long, String> mats = new HashMap<>();
                    for (JsonElement layerEl : level.getAsJsonArray("layers")) {
                        JsonObject layer = layerEl.getAsJsonObject();
                        int y = layer.get("y").getAsInt();
                        JsonArray rows = layer.getAsJsonArray("rows");
                        for (int z = 0; z < rows.size(); z++) {
                            String row = rows.get(z).getAsString();
                            for (int x = 0; x < row.length(); x++) {
                                String ch = String.valueOf(row.charAt(x));
                                String mat = palette.getOrDefault(ch, "AIR");
                                if (".".equals(ch) || "AIR".equals(mat)) {
                                    continue;
                                }
                                long key = pack(x, y, z);
                                solid.add(key);
                                mats.put(key, mat);
                            }
                        }
                    }
                    for (long key : solid) {
                        int x = unpackX(key);
                        int y = unpackY(key);
                        int z = unpackZ(key);
                        if (y <= 0) {
                            continue;
                        }
                        boolean touch = false;
                        for (int dx = -1; dx <= 1 && !touch; dx++) {
                            for (int dy = -1; dy <= 1 && !touch; dy++) {
                                for (int dz = -1; dz <= 1 && !touch; dz++) {
                                    if (dx == 0 && dy == 0 && dz == 0) {
                                        continue;
                                    }
                                    if (solid.contains(pack(x + dx, y + dy, z + dz))) {
                                        touch = true;
                                    }
                                }
                            }
                        }
                        if (!touch) {
                            failures.append(file.getFileName()).append(" lv").append(level.get("level").getAsInt())
                                    .append(' ').append(x).append(',').append(y).append(',').append(z)
                                    .append(' ').append(mats.get(key)).append('\n');
                        }
                    }
                }
            }
        }
        assertTrue(failures.isEmpty(), failures.toString());
    }

    private static long pack(int x, int y, int z) {
        return (((long) (x + 512)) << 42) | (((long) (y + 512)) << 21) | (z + 512);
    }

    private static int unpackX(long key) {
        return (int) ((key >> 42) & 0x1FFFFF) - 512;
    }

    private static int unpackY(long key) {
        return (int) ((key >> 21) & 0x1FFFFF) - 512;
    }

    private static int unpackZ(long key) {
        return (int) (key & 0x1FFFFF) - 512;
    }
}
