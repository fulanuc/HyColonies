package com.hycolonies;

import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hycolonies.core.movement.RoadRoutePlanner;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every native block id HyColonies places or requests must exist in the vanilla Hytale 0.8.3 block catalog.
 */
class NativeBlockIdsCatalogTest {

    private static Set<String> vanillaBlocks() throws Exception {
        Set<String> ids = new HashSet<>();
        try (InputStream in = NativeBlockIdsCatalogTest.class.getResourceAsStream("/vanilla_block_ids_0.8.3.txt")) {
            assertNotNull(in, "vanilla_block_ids_0.8.3.txt must be on the test classpath");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) {
                    ids.add(line);
                }
            }
        }
        return ids;
    }

    @Tag("content")
    @Test
    void everyBlueprintMaterialPrimaryIdExistsInVanilla() throws Exception {
        Set<String> vanilla = vanillaBlocks();
        List<String> missing = new ArrayList<>();
        for (BlueprintMaterial m : BlueprintMaterial.values()) {
            if (m == BlueprintMaterial.AIR) {
                continue;
            }
            if (!vanilla.contains(m.defaultItemId())) {
                missing.add(m + " -> " + m.defaultItemId());
            }
        }
        assertTrue(missing.isEmpty(), "BlueprintMaterial ids missing from vanilla 0.8.3: " + missing);
    }

    @Tag("content")
    @Test
    void everyFallbackAndSafeDefaultExistsAndPaletteCoversAllMaterials() throws Exception {
        Set<String> vanilla = vanillaBlocks();
        List<String> missing = new ArrayList<>();
        for (Map.Entry<String, NativeBlockPalette.Entry> e : NativeBlockPalette.entries().entrySet()) {
            for (String id : e.getValue().resolutionOrder()) {
                if (!vanilla.contains(id)) {
                    missing.add(e.getKey() + " -> " + id);
                }
            }
            assertFalse(e.getValue().resolutionOrder().isEmpty());
        }
        for (BlueprintMaterial m : BlueprintMaterial.values()) {
            if (m != BlueprintMaterial.AIR) {
                assertNotNull(NativeBlockPalette.entry(m), "No native palette entry for " + m);
            }
        }
        assertTrue(missing.isEmpty(), "Fallback/safe-default ids missing from vanilla 0.8.3: " + missing);
    }

}
