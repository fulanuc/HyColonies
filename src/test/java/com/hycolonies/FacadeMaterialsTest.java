package com.hycolonies;

import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.NativeBlockPalette;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FacadeMaterialsTest {

    @Test
    @Tag("content")
    void facadeMaterialIdsExistInVanillaCatalog() throws Exception {
        Set<String> ids = Set.copyOf(Files.readAllLines(Path.of("src/test/resources/vanilla_block_ids_0.8.3.txt")));
        String[] materials = {
                "PLASTER_TIMBER", "WOOD_BEAM", "WOOD_BRANCH", "WOOD_HALF", "ROOF_HOLLOW",
                "STONE_WALL_THIN", "STONE_BRICK_MOSSY", "STONE_COBBLE_MOSSY",
                "VINE_WALL", "VINE_HANG", "MOSS_RUG", "BUSH", "FERN", "GRASS_TALL", "PLASTER"
        };
        for (String material : materials) {
            NativeBlockPalette.Entry entry = NativeBlockPalette.entry(material);
            assertTrue(entry != null, material);
            assertTrue(ids.contains(entry.primary()), material + " -> " + entry.primary());
        }
        assertEquals("Soil_Clay_Smooth_White", NativeBlockPalette.entry("PLASTER").primary());
        assertEquals("Wood_Village_Wall_Full", NativeBlockPalette.entry("PLASTER_TIMBER").primary());
    }

    @Test
    @Tag("fast")
    void facadeRotationsMatchNativeIndexes() {
        assertEquals(5, new BlueprintBlock(0, 0, 0, BlueprintMaterial.WOOD_LOG, BuildStage.FRAME, BlockFacing.AXIS_X).nativeRotationIndex());
        assertEquals(4, new BlueprintBlock(0, 0, 0, BlueprintMaterial.WOOD_LOG, BuildStage.FRAME, BlockFacing.AXIS_Z).nativeRotationIndex());
        assertEquals(0, new BlueprintBlock(0, 0, 0, BlueprintMaterial.WOOD_BEAM, BuildStage.FRAME, null).nativeRotationIndex());
        assertEquals(5, new BlueprintBlock(0, 0, 0, BlueprintMaterial.WOOD_BEAM, BuildStage.FRAME, BlockFacing.AXIS_X).nativeRotationIndex());
        assertEquals(8, new BlueprintBlock(0, 0, 0, BlueprintMaterial.WOOD_HALF, BuildStage.SOLID, BlockFacing.TOP).nativeRotationIndex());
        assertEquals(8, BlockFacing.NORTH_INV.nativeStairRotationIndex());
        assertEquals(9, BlockFacing.WEST_INV.nativeStairRotationIndex());
        assertEquals(10, BlockFacing.SOUTH_INV.nativeStairRotationIndex());
        assertEquals(11, BlockFacing.EAST_INV.nativeStairRotationIndex());
        assertEquals(BlockFacing.AXIS_Z, BlockFacing.AXIS_X.rotateClockwise());
        assertEquals(BlockFacing.EAST_INV, BlockFacing.NORTH_INV.rotateClockwise());
    }

    @Test
    @Tag("fast")
    void blueprintFoliageIsDecorAndSoftAndKeptByClearingContract() {
        for (BlueprintMaterial material : new BlueprintMaterial[]{
                BlueprintMaterial.VINE_WALL, BlueprintMaterial.VINE_HANG, BlueprintMaterial.MOSS_RUG,
                BlueprintMaterial.BUSH, BlueprintMaterial.FERN, BlueprintMaterial.GRASS_TALL
        }) {
            assertTrue(material.isBlueprintFoliage(), material.name());
            assertTrue(material.isSoftDecor(), material.name());
            assertEquals(BuildStage.DECORATE, material.defaultBuildStage(2), material.name());
        }
        assertTrue(!BlueprintMaterial.PLASTER.isBlueprintFoliage());
    }
}
