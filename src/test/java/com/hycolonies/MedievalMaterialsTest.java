package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.NativeBlockPalette;
import org.junit.jupiter.api.Tag;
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

    @Tag("fast")
    @Test
    void plasterAndDoorAreBuiltWithTheWalls() {
        assertEquals(BuildStage.SOLID, BlueprintMaterial.PLASTER.defaultBuildStage(1));
        assertEquals(BuildStage.SOLID, BlueprintMaterial.DOOR.defaultBuildStage(1));
        assertFalse(BlueprintMaterial.PLASTER.isSoftDecor());
        assertFalse(BlueprintMaterial.DOOR.isSoftDecor());
    }

    @Tag("content")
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
