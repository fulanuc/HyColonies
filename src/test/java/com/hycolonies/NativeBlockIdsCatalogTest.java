package com.hycolonies;

import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hycolonies.core.movement.RoadRoutePlanner;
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

    @Test
    void catalogListIsComplete() throws Exception {
        assertEquals(3194, vanillaBlocks().size());
    }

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

    @Test
    void chosenIdsMatchDesign() {
        assertEquals("Wood_Softwood_Planks", BlueprintMaterial.WOOD_PLANK.defaultItemId());
        assertEquals("Wood_Softwood_Fence", BlueprintMaterial.FENCE.defaultItemId());
        assertEquals("Wood_Softwood_Roof", BlueprintMaterial.ROOF.defaultItemId());
        assertEquals("Wood_Oak_Trunk", BlueprintMaterial.WOOD_LOG.defaultItemId());
        assertEquals("Rock_Stone_Cobble", BlueprintMaterial.STONE_FLOOR.defaultItemId());
        assertEquals("Rock_Stone_Brick", BlueprintMaterial.STONE_WALL.defaultItemId());
        assertEquals("Soil_Pathway", BlueprintMaterial.PATH.defaultItemId());
        assertEquals("Ore_Iron_Stone", BlueprintMaterial.ORE_BLOCK.defaultItemId());
        assertEquals("Furniture_Village_Chest_Small", BlueprintMaterial.CHEST.defaultItemId());
        assertEquals("Furniture_Village_Crate", BlueprintMaterial.CRATE.defaultItemId());
        assertEquals("Deco_Lantern", BlueprintMaterial.LANTERN.defaultItemId());
        assertEquals("Furniture_Crude_Brazier", BlueprintMaterial.CAMPFIRE.defaultItemId());
        assertEquals("Soil_Dirt_Tilled", BlueprintMaterial.FARMLAND.defaultItemId());
        assertEquals("Ingredient_Hay", BlueprintMaterial.HAY_BALE.defaultItemId());
        assertEquals("Furniture_Village_Window", BlueprintMaterial.GLASS.defaultItemId());
        assertEquals("Rock_Slate_Brick_Roof", BlueprintMaterial.ROOF_SLATE.defaultItemId());
        // Legacy ids from older builds still map to their material.
        assertEquals(BlueprintMaterial.WOOD_PLANK, BlueprintMaterial.fromItemId("Wood_Planks").orElseThrow());
        assertEquals(BlueprintMaterial.CAMPFIRE, BlueprintMaterial.fromItemId("Campfire").orElseThrow());
    }

    @Test
    void classifiersRecogniseRealVanillaIds() {
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Pathway", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Soil_Pebbles", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.CROP, RoadRoutePlanner.classify("Soil_Dirt_Tilled", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.GRASS, RoadRoutePlanner.classify("Soil_Grass_Sunny", List.of()));
        assertEquals(RoadRoutePlanner.Terrain.BLOCKED, RoadRoutePlanner.classify("Furniture_Crude_Brazier", List.of()));
        assertNotEquals(RoadRoutePlanner.Terrain.ROAD, RoadRoutePlanner.classify("Wood_Softwood_Roof", List.of()));
        assertTrue(NightGatheringPlanner.isCampfireBlock("Furniture_Crude_Brazier"));
        assertNull(NightGatheringPlanner.classifySeatBlock("Bench_Campfire"));
        assertNotNull(NightGatheringPlanner.classifySeatBlock("Furniture_Village_Bench"));
        assertNotNull(NightGatheringPlanner.classifySeatBlock("Furniture_Crude_Stool"));
    }
}
