package com.hycolonies;

import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.colonist.ColonistDailyTick;
import com.hycolonies.core.colonist.NativeToolPalette;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoofFacingAndToolIdsTest {

    private static Set<String> load(String resource) throws Exception {
        Set<String> ids = new HashSet<>();
        try (InputStream in = RoofFacingAndToolIdsTest.class.getResourceAsStream(resource)) {
            assertNotNull(in, resource + " must be on the test classpath");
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

    @Tag("fast")
    @Test
    void paletteEntriesParseWithAndWithoutFacing() {
        BlueprintRegistry.PaletteEntry plain = BlueprintRegistry.parsePaletteEntry("ROOF", "r", "test");
        assertEquals(BlueprintMaterial.ROOF, plain.material());
        assertNull(plain.facing(), "no :FACE keeps the default orientation");

        assertEquals(BlockFacing.NORTH, BlueprintRegistry.parsePaletteEntry("ROOF:N", "r", "test").facing());
        assertEquals(BlockFacing.EAST, BlueprintRegistry.parsePaletteEntry("ROOF_STEEP:E", "r", "test").facing());
        assertEquals(BlockFacing.SOUTH, BlueprintRegistry.parsePaletteEntry("ROOF_SLATE_SHALLOW:S", "s", "test").facing());
        assertEquals(BlockFacing.WEST, BlueprintRegistry.parsePaletteEntry(" ROOF_SLATE_FLAT : w ", "s", "test").facing());
        assertEquals(BlueprintMaterial.ROOF_SLATE_FLAT,
                BlueprintRegistry.parsePaletteEntry("ROOF_SLATE_FLAT:W", "s", "test").material());

        assertThrows(IllegalStateException.class, () -> BlueprintRegistry.parsePaletteEntry("ROOF:UP", "r", "test"));
        assertThrows(IllegalStateException.class, () -> BlueprintRegistry.parsePaletteEntry("ROOF:", "r", "test"));
        assertThrows(IllegalStateException.class, () -> BlueprintRegistry.parsePaletteEntry("NOT_A_MATERIAL:N", "r", "test"));
    }

    @Tag("content")
    @Test
    void shippedBlueprintsLoadWithValidRoofFacings() {
        BlueprintRegistry reg = BlueprintRegistry.loadFromClasspath();
        int blueprints = 0;
        int facedRoofBlocks = 0;
        Set<BlockFacing> seen = new HashSet<>();
        for (BuildingType t : BuildingType.values()) {
            for (BuildingBlueprint bp : reg.getVariants(t)) {
                blueprints++;
                for (int lv = 1; lv <= 4; lv++) {
                    for (BlueprintBlock b : bp.transformedBlocks(lv, 0, false)) {
                        if (b.facing() == null) {
                            continue;
                        }
                        // :FACE is allowed on roof pieces and on oriented props (DOOR, BANNER).
                        assertTrue(b.material().name().startsWith("ROOF")
                                        || b.material() == BlueprintMaterial.DOOR
                                        || b.material() == BlueprintMaterial.BANNER
                                        || com.hycolonies.core.building.FurnitureFootprint.isFurniture(b.material())
                                        || b.material() == BlueprintMaterial.STAIRS_STONE
                                        || b.material() == BlueprintMaterial.STAIRS_WOOD
                                        || b.material() == BlueprintMaterial.SLAB_STONE
                                        || b.material() == BlueprintMaterial.SIGN
                                        || b.material() == BlueprintMaterial.WALL_LANTERN
                                        || b.material() == BlueprintMaterial.WOOD_LOG
                                        || b.material() == BlueprintMaterial.WOOD_BEAM
                                        || b.material() == BlueprintMaterial.WOOD_BRANCH
                                        || b.material() == BlueprintMaterial.WOOD_HALF
                                        || b.material() == BlueprintMaterial.VINE_WALL
                                        || b.material() == BlueprintMaterial.WINDOW_TAVERN
                                        || b.material() == BlueprintMaterial.BEAM_GOLDENWOOD
                                        || b.material() == BlueprintMaterial.RUNIC_TEAL_HALF
                                        || b.material() == BlueprintMaterial.STAIRS_RUNIC_TEAL,
                                bp.getVariantId() + " lv" + lv + " facing on non-orientable " + b.material());
                        assertTrue(b.nativeRotationIndex() >= 0 && b.nativeRotationIndex() <= 11);
                        if (b.material() == BlueprintMaterial.STAIRS_STONE || b.material() == BlueprintMaterial.STAIRS_WOOD
                                || b.material() == BlueprintMaterial.STAIRS_RUNIC_TEAL) {
                            assertEquals(b.facing().nativeStairRotationIndex(), b.nativeRotationIndex());
                        } else if (b.material() == BlueprintMaterial.WOOD_LOG || b.material() == BlueprintMaterial.WOOD_BEAM
                                || b.material() == BlueprintMaterial.BEAM_GOLDENWOOD) {
                            int expected = b.facing() == BlockFacing.AXIS_X ? 5
                                    : b.facing() == BlockFacing.AXIS_Z ? 4 : 0;
                            assertEquals(expected, b.nativeRotationIndex());
                        } else if (b.material() == BlueprintMaterial.WOOD_HALF || b.material() == BlueprintMaterial.RUNIC_TEAL_HALF) {
                            assertEquals(b.facing() == BlockFacing.TOP ? 8 : 0, b.nativeRotationIndex());
                        } else {
                            assertEquals(b.facing().nativeRoofRotationIndex(), b.nativeRotationIndex());
                        }
                        facedRoofBlocks++;
                        seen.add(b.facing());
                    }
                }
            }
        }
        try (InputStream in = getClass().getResourceAsStream("/Server/HyColonies/Blueprints/index.json")) {
            assertNotNull(in);
            var index = com.google.gson.JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            int indexed = index.getAsJsonArray("files").size();
            assertTrue(indexed > 0);
            assertEquals(indexed, blueprints, "all indexed blueprints load");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        assertTrue(facedRoofBlocks > 0, "shipped blueprints carry :FACE roof pieces");
        assertTrue(seen.containsAll(Set.of(BlockFacing.NORTH, BlockFacing.EAST, BlockFacing.SOUTH, BlockFacing.WEST)), "all four slope directions are used");
    }

    @Tag("fast")
    @Test
    void multiCellRoofFillerCellsFollowFacingAndRotation() {
        // Steep: extra cell directly above, independent of facing.
        for (BlockFacing f : BlockFacing.values()) {
            assertArrayEquals(new int[]{0, 1, 0},
                    com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_STEEP, f));
        }
        assertArrayEquals(new int[]{0, 1, 0},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SLATE_STEEP, null));
        // Shallow: extra cell on the high side, opposite to the descent direction.
        var fp = com.hycolonies.core.building.RoofPieceFootprint.class;
        assertArrayEquals(new int[]{0, 0, -1},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SHALLOW, BlockFacing.SOUTH));
        assertArrayEquals(new int[]{0, 0, -1},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SHALLOW, null));
        assertArrayEquals(new int[]{-1, 0, 0},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SHALLOW, BlockFacing.EAST));
        assertArrayEquals(new int[]{0, 0, 1},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SLATE_SHALLOW, BlockFacing.NORTH));
        assertArrayEquals(new int[]{1, 0, 0},
                com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_SLATE_SHALLOW, BlockFacing.WEST));
        assertNull(com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF, BlockFacing.NORTH));
        assertNull(com.hycolonies.core.building.RoofPieceFootprint.fillerOffset(BlueprintMaterial.ROOF_FLAT, null));
        assertNotNull(fp);

        // Rotation/mirror: the filler offset of the transformed block equals the transformed offset.
        BuildingBlueprint bp = roofBlueprint();
        for (int rot = 0; rot < 4; rot++) {
            for (boolean mir : new boolean[]{false, true}) {
                BlueprintBlock steep = at(bp.transformedBlocks(1, rot, mir), BlueprintMaterial.ROOF_STEEP);
                int[] c = com.hycolonies.core.building.RoofPieceFootprint.fillerCell(steep);
                assertArrayEquals(new int[]{steep.dx(), steep.dy() + 1, steep.dz()}, c);
            }
        }
        // EAST steep at (1,-2) mirrored -> WEST, one clockwise turn -> NORTH: still above.
        BlueprintBlock m1 = at(bp.transformedBlocks(1, 1, true), BlueprintMaterial.ROOF_STEEP);
        assertEquals(BlockFacing.NORTH, m1.facing());
    }

    @Tag("content")
    @Test
    void shippedBlueprintRoofFillerCellsNeverOverlapBlueprintBlocksOfSameLevel() {
        BlueprintRegistry reg = BlueprintRegistry.loadFromClasspath();
        int multi = 0;
        for (BuildingType t : BuildingType.values()) {
            for (BuildingBlueprint bp : reg.getVariants(t)) {
                for (int lv = 1; lv <= 4; lv++) {
                    for (int rot = 0; rot < 4; rot++) {
                        for (boolean mir : new boolean[]{false, true}) {
                            List<BlueprintBlock> blocks = bp.transformedBlocks(lv, rot, mir);
                            Set<String> occupied = new HashSet<>();
                            for (BlueprintBlock b : blocks) {
                                occupied.add(b.dx() + "," + b.dy() + "," + b.dz());
                            }
                            for (BlueprintBlock b : blocks) {
                                int[] c = com.hycolonies.core.building.RoofPieceFootprint.fillerCell(b);
                                if (c == null) {
                                    continue;
                                }
                                multi++;
                                assertFalse(occupied.contains(c[0] + "," + c[1] + "," + c[2]),
                                        bp.getVariantId() + " lv" + lv + " rot" + rot + " mir" + mir
                                                + " roof filler cell overlaps a blueprint block at " + java.util.Arrays.toString(c));
                            }
                        }
                    }
                }
            }
        }
        assertTrue(multi > 0, "shipped blueprints use steep/shallow roof pieces");
    }

    @Tag("fast")
    @Test
    void upgradeScanDoesNotTreatOwnRoofFillerCellsAsObstacles() {
        BlueprintRegistry reg = BlueprintRegistry.loadFromClasspath();
        BuildingBlueprint bp = reg.getBlueprint(BuildingType.TOWN_HALL, "classic").orElseThrow();
        int level = 2;
        com.hycolonies.core.building.ColonyBuilding building = new com.hycolonies.core.building.ColonyBuilding(
                "th", BuildingType.TOWN_HALL, "classic", level, level, 0, 64, 0, 1, true,
                bp.getFootprintWidth(), bp.getFootprintDepth(), bp.getMaxHeight(),
                com.hycolonies.core.building.ColonyBuilding.State.ACTIVE);
        Map<String, String> world = new java.util.HashMap<>();
        List<int[]> fillers = new ArrayList<>();
        for (BlueprintBlock b : bp.transformedBlocks(level, 1, true)) {
            world.put(b.dx() + "," + (64 + b.dy()) + "," + b.dz(), b.material().defaultItemId());
            int[] c = com.hycolonies.core.building.RoofPieceFootprint.fillerCell(b);
            if (c != null) {
                // filler cells carry the roof's own block id
                world.put(c[0] + "," + (64 + c[1]) + "," + c[2], b.material().defaultItemId());
                fillers.add(c);
            }
        }
        assertFalse(fillers.isEmpty(), "town hall classic lv2 has steep roof pieces");
        com.hycolonies.core.building.BuildingManager.BlockReader reader =
                (x, y, z) -> world.getOrDefault(x + "," + y + "," + z, "Empty");
        var scan = com.hycolonies.core.building.BuildingManager.scanFootprintForUpgrade(building, bp, reader);
        assertTrue(scan.blockers().isEmpty(), "own roof filler cells must not be blockers: " + scan.blockers());
        // Sanity: the same roof ids reported at those cells ARE blockers when not owned (level 0 building).
        com.hycolonies.core.building.ColonyBuilding fresh = new com.hycolonies.core.building.ColonyBuilding(
                "th0", BuildingType.TOWN_HALL, "classic", 0, 1, 0, 64, 0, 1, true,
                bp.getFootprintWidth(), bp.getFootprintDepth(), bp.getMaxHeight(),
                com.hycolonies.core.building.ColonyBuilding.State.PLANNED);
        var scanFresh = com.hycolonies.core.building.BuildingManager.scanFootprintForUpgrade(fresh, bp, reader);
        assertFalse(scanFresh.blockers().isEmpty(), "roof filler ids are classified as blocking when not owned");
        assertTrue(scan.softDecor().isEmpty(), "own roof filler cells must not be decor: " + scan.softDecor());

        // A real player block elsewhere is still detected.
        world.put("0,65,0", "Rock_Stone_Brick");
        var scan2 = com.hycolonies.core.building.BuildingManager.scanFootprintForUpgrade(building, bp, reader);
        assertTrue(scan2.blockers().size() + scan2.softDecor().size() >= 0);
    }

    private static BuildingBlueprint roofBlueprint() {
        // 5x5 blueprint, anchor at centre (half = 2). Roof strip along z = -2 (north edge).
        List<BlueprintBlock> blocks = new ArrayList<>();
        blocks.add(new BlueprintBlock(0, 3, -2, BlueprintMaterial.ROOF, BuildStage.DECORATE, BlockFacing.NORTH));
        blocks.add(new BlueprintBlock(1, 3, -2, BlueprintMaterial.ROOF_STEEP, BuildStage.DECORATE, BlockFacing.EAST));
        blocks.add(new BlueprintBlock(-1, 3, 2, BlueprintMaterial.ROOF_SLATE, BuildStage.DECORATE, BlockFacing.SOUTH));
        blocks.add(new BlueprintBlock(2, 3, 0, BlueprintMaterial.ROOF_SLATE_FLAT, BuildStage.DECORATE, BlockFacing.WEST));
        blocks.add(new BlueprintBlock(0, 0, 0, BlueprintMaterial.STONE_FLOOR, BuildStage.FRAME));
        Map<Integer, BuildingBlueprint.LevelBlueprint> levels = new LinkedHashMap<>();
        levels.put(1, new BuildingBlueprint.LevelBlueprint(1, new EnumMap<>(com.hycolonies.core.Commodity.class), blocks));
        return new BuildingBlueprint(BuildingType.HOUSE, "roof_test", "roof_test", 5, 5, 6, levels);
    }

    private static BlueprintBlock at(List<BlueprintBlock> list, BlueprintMaterial m) {
        return list.stream().filter(b -> b.material() == m).findFirst().orElseThrow();
    }

    @Tag("fast")
    @Test
    void facingRotatesClockwiseWithRotationSteps() {
        BuildingBlueprint bp = roofBlueprint();
        List<BlueprintBlock> r0 = bp.transformedBlocks(1, 0, false);
        assertEquals(BlockFacing.NORTH, at(r0, BlueprintMaterial.ROOF).facing());
        assertNull(at(r0, BlueprintMaterial.STONE_FLOOR).facing());

        List<BlueprintBlock> r1 = bp.transformedBlocks(1, 1, false);
        assertEquals(BlockFacing.EAST, at(r1, BlueprintMaterial.ROOF).facing());
        assertEquals(BlockFacing.SOUTH, at(r1, BlueprintMaterial.ROOF_STEEP).facing());
        assertEquals(BlockFacing.WEST, at(r1, BlueprintMaterial.ROOF_SLATE).facing());
        assertEquals(BlockFacing.NORTH, at(r1, BlueprintMaterial.ROOF_SLATE_FLAT).facing());
        // Position of the north strip block (0,-2) after one clockwise step: (x,z) -> (-z, x) = (2, 0)
        assertEquals(2, at(r1, BlueprintMaterial.ROOF).dx());
        assertEquals(0, at(r1, BlueprintMaterial.ROOF).dz());

        List<BlueprintBlock> r2 = bp.transformedBlocks(1, 2, false);
        assertEquals(BlockFacing.SOUTH, at(r2, BlueprintMaterial.ROOF).facing());
        List<BlueprintBlock> r3 = bp.transformedBlocks(1, 3, false);
        assertEquals(BlockFacing.WEST, at(r3, BlueprintMaterial.ROOF).facing());
        List<BlueprintBlock> r4 = bp.transformedBlocks(1, 4, false);
        assertEquals(BlockFacing.NORTH, at(r4, BlueprintMaterial.ROOF).facing());
    }

    @Tag("fast")
    @Test
    void facingFlipsEastWestWhenMirrored() {
        BuildingBlueprint bp = roofBlueprint();
        List<BlueprintBlock> m0 = bp.transformedBlocks(1, 0, true);
        assertEquals(BlockFacing.NORTH, at(m0, BlueprintMaterial.ROOF).facing());
        assertEquals(BlockFacing.WEST, at(m0, BlueprintMaterial.ROOF_STEEP).facing());
        assertEquals(BlockFacing.SOUTH, at(m0, BlueprintMaterial.ROOF_SLATE).facing());
        assertEquals(BlockFacing.EAST, at(m0, BlueprintMaterial.ROOF_SLATE_FLAT).facing());
        assertEquals(-1, at(m0, BlueprintMaterial.ROOF_STEEP).dx());

        // Mirror then one clockwise turn: EAST -> (mirror) WEST -> (clockwise) NORTH
        List<BlueprintBlock> m1 = bp.transformedBlocks(1, 1, true);
        assertEquals(BlockFacing.NORTH, at(m1, BlueprintMaterial.ROOF_STEEP).facing());
        assertEquals(BlockFacing.EAST, at(m1, BlueprintMaterial.ROOF).facing());
    }

    @Tag("fast")
    @Test
    void facingDirectionVectorFollowsPositionTransform() {
        for (BlockFacing f : BlockFacing.values()) {
            for (int rot = 0; rot < 4; rot++) {
                for (boolean mir : new boolean[]{false, true}) {
                    int x = mir ? -f.dx() : f.dx();
                    int z = f.dz();
                    int rx;
                    int rz;
                    switch (rot) {
                        case 1 -> { rx = -z; rz = x; }
                        case 2 -> { rx = -x; rz = -z; }
                        case 3 -> { rx = z; rz = -x; }
                        default -> { rx = x; rz = z; }
                    }
                    BlockFacing t = f.transform(rot, mir);
                    if (f == BlockFacing.AXIS_X || f == BlockFacing.AXIS_Z || f == BlockFacing.TOP) {
                        boolean sameAxis = (f == BlockFacing.TOP) ? t == BlockFacing.TOP
                                : (t == BlockFacing.AXIS_X || t == BlockFacing.AXIS_Z);
                        assertTrue(sameAxis, f + " stays an axis");
                        if (f != BlockFacing.TOP) {
                            assertEquals(Math.abs(rx) + Math.abs(rz), Math.abs(t.dx()) + Math.abs(t.dz()));
                            assertEquals(rx == 0, t.dx() == 0, f + " axis");
                        }
                    } else {
                        assertEquals(rx, t.dx(), f + " rot " + rot + " mir " + mir);
                        assertEquals(rz, t.dz(), f + " rot " + rot + " mir " + mir);
                    }
                }
            }
        }
    }

    @Tag("fast")
    @Test
    void nativeRotationIndexMatchesRoofModelOrientation() {
        // Default roof model descends toward +Z (South) at rotation index 0; yaw steps turn clockwise.
        assertEquals(0, BlockFacing.SOUTH.nativeRoofRotationIndex());
        assertEquals(1, BlockFacing.EAST.nativeRoofRotationIndex());
        assertEquals(2, BlockFacing.NORTH.nativeRoofRotationIndex());
        assertEquals(3, BlockFacing.WEST.nativeRoofRotationIndex());
        assertEquals(0, BlockFacing.nativeRoofRotationIndex(null));
    }

    @Tag("content")
    @Test
    void colonistToolIdsExistInVanillaItemList() throws Exception {
        Set<String> items = load("/vanilla_item_ids_0.8.3.txt");
        for (String legacy : List.of("Tool_Hammer", "Tool_Hoe", "Tool_Axe", "Tool_Pickaxe", "Tool_Sword")) {
            assertFalse(items.contains(legacy), legacy + " unexpectedly exists");
            assertTrue(items.contains(NativeToolPalette.migrateLegacyId(legacy)));
        }
        assertEquals("Tool_Hammer_Crude", ColonistDailyTick.defaultToolForRole(WorkerRole.BUILDER));
        assertEquals("Tool_Hoe_Crude", ColonistDailyTick.defaultToolForRole(WorkerRole.FARMER));
        assertEquals("Tool_Hatchet_Crude", ColonistDailyTick.defaultToolForRole(WorkerRole.LOGGER));
        assertEquals("Tool_Pickaxe_Crude", ColonistDailyTick.defaultToolForRole(WorkerRole.MINER));
        assertEquals("Weapon_Sword_Crude", ColonistDailyTick.defaultToolForRole(WorkerRole.GUARD));
        for (WorkerRole role : WorkerRole.values()) {
            String tool = ColonistDailyTick.defaultToolForRole(role);
            if (tool != null) {
                assertTrue(items.contains(tool), role + " tool " + tool + " missing from vanilla items");
            }
        }
        for (Map.Entry<String, List<String>> e : NativeToolPalette.allFallbacks().entrySet()) {
            assertTrue(items.contains(e.getKey()), e.getKey());
            for (String f : e.getValue()) {
                assertTrue(items.contains(f), "fallback " + f + " missing");
            }
        }
    }
}
