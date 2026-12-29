package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.NativeBlockPalette;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Medieval style pack materials: PLASTER (half-timbered infill) and DOOR.
 */
class MedievalMaterialsTest {

    private static Set<String> load(String resource) throws Exception {
        Set<String> ids = new HashSet<>();
        try (InputStream in = MedievalMaterialsTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource);
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isBlank()) {
                    ids.add(line.trim());
                }
            }
        }
        return ids;
    }

    @Test
    void plasterAndDoorMapToConfirmedVanillaBlocks() throws Exception {
        Set<String> blocks = load("/vanilla_block_ids_0.8.3.txt");
        assertEquals("Soil_Clay_Smooth_White", BlueprintMaterial.PLASTER.defaultItemId());
        assertEquals("Furniture_Tavern_Door", BlueprintMaterial.DOOR.defaultItemId());
        assertTrue(blocks.contains("Soil_Clay_Smooth_White"));
        assertTrue(blocks.contains("Furniture_Tavern_Door"));
        assertEquals("Soil_Clay_Smooth_Yellow", NativeBlockPalette.entry(BlueprintMaterial.PLASTER).fallbacks().get(0));
        for (String id : NativeBlockPalette.entry(BlueprintMaterial.PLASTER).resolutionOrder()) {
            assertTrue(blocks.contains(id), id);
        }
        for (String id : NativeBlockPalette.entry(BlueprintMaterial.DOOR).resolutionOrder()) {
            assertTrue(blocks.contains(id), id);
        }
        assertEquals(BlueprintMaterial.PLASTER, BlueprintMaterial.fromItemId("Soil_Clay_Smooth_White").orElseThrow());
        assertEquals(BlueprintMaterial.DOOR, BlueprintMaterial.fromItemId("furniture_tavern_door").orElseThrow());
    }

    @Test
    void paletteParserAcceptsPlasterAndDoor() {
        assertEquals(BlueprintMaterial.PLASTER, BlueprintRegistry.parsePaletteEntry("PLASTER", "u", "test").material());
        assertEquals(BlueprintMaterial.DOOR, BlueprintRegistry.parsePaletteEntry("DOOR", "d", "test").material());
        BlueprintRegistry.PaletteEntry door = BlueprintRegistry.parsePaletteEntry("DOOR:N", "d", "test");
        assertEquals(BlueprintMaterial.DOOR, door.material());
        assertEquals(BlockFacing.NORTH, door.facing());
    }

    @Test
    void plasterAndDoorAreBuiltWithTheWalls() {
        assertEquals(BuildStage.SOLID, BlueprintMaterial.PLASTER.defaultBuildStage(1));
        assertEquals(BuildStage.SOLID, BlueprintMaterial.DOOR.defaultBuildStage(1));
        assertFalse(BlueprintMaterial.PLASTER.isSoftDecor());
        assertFalse(BlueprintMaterial.DOOR.isSoftDecor());
    }

    @Test
    void officialBlueprintsStillLoadWithMedievalStyle() {
        BlueprintRegistry registry = BlueprintRegistry.loadFromClasspath();
        int variants = 0;
        for (com.hycolonies.core.building.BuildingType t : com.hycolonies.core.building.BuildingType.values()) {
            variants += registry.getVariants(t).size();
        }
        assertEquals(16, variants);
    }

    @Test
    void doorFaceLettersAreAccepted() {
        // Palette FACE uses letters (N/E/S/W); 0..3 is only the native rotation index.
        assertEquals(BlockFacing.SOUTH, BlueprintRegistry.parsePaletteEntry("DOOR:S", "d", "test").facing());
        assertEquals(BlockFacing.EAST, BlueprintRegistry.parsePaletteEntry("DOOR:E", "d", "test").facing());
        assertEquals(BlockFacing.NORTH, BlueprintRegistry.parsePaletteEntry("DOOR:N", "d", "test").facing());
        assertEquals(BlockFacing.WEST, BlueprintRegistry.parsePaletteEntry("DOOR:w", "d", "test").facing());
        assertEquals(0, BlockFacing.SOUTH.nativeRoofRotationIndex());
        assertEquals(1, BlockFacing.EAST.nativeRoofRotationIndex());
        assertEquals(2, BlockFacing.NORTH.nativeRoofRotationIndex());
        assertEquals(3, BlockFacing.WEST.nativeRoofRotationIndex());
        assertNull(BlueprintRegistry.parsePaletteEntry("DOOR", "d", "test").facing(), "plain DOOR keeps default (south)");
    }

    @Test
    void shippedBlueprintsUsePlasterAndDoors() {
        BlueprintRegistry registry = BlueprintRegistry.loadFromClasspath();
        int plaster = 0;
        int doors = 0;
        for (com.hycolonies.core.building.BuildingType t : com.hycolonies.core.building.BuildingType.values()) {
            for (com.hycolonies.core.building.BuildingBlueprint bp : registry.getVariants(t)) {
                for (int lv = 1; lv <= 4; lv++) {
                    for (com.hycolonies.core.building.BlueprintBlock b : bp.transformedBlocks(lv, 0, false)) {
                        if (b.material() == BlueprintMaterial.PLASTER) plaster++;
                        if (b.material() == BlueprintMaterial.DOOR) doors++;
                    }
                }
            }
        }
        assertTrue(plaster > 0, "medieval blueprints use PLASTER");
        assertTrue(doors > 0, "medieval blueprints use DOOR");
    }
}
