package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.flag.ColonyBannerSpot;
import com.hycolonies.core.movement.BuildingEntrances;
import com.hycolonies.core.movement.ColonistGroundResolver;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EntranceMaterialsTest {

    private static Set<String> vanilla() throws Exception {
        Set<String> ids = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                EntranceMaterialsTest.class.getResourceAsStream("/vanilla_block_ids_0.8.3.txt"), StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) {
                ids.add(l.trim());
            }
        }
        return ids;
    }

    @Test
    void stairsSlabAndSignIdsExistAndAcceptFace() throws Exception {
        Set<String> ids = vanilla();
        assertEquals("Rock_Stone_Cobble_Stairs", NativeBlockPalette.primaryId(BlueprintMaterial.STAIRS_STONE));
        assertEquals("Rock_Stone_Cobble_Half", NativeBlockPalette.primaryId(BlueprintMaterial.SLAB_STONE));
        assertEquals("Furniture_Village_Sign", NativeBlockPalette.primaryId(BlueprintMaterial.SIGN));
        for (BlueprintMaterial m : List.of(BlueprintMaterial.STAIRS_STONE, BlueprintMaterial.SLAB_STONE, BlueprintMaterial.SIGN)) {
            for (String id : NativeBlockPalette.entry(m).resolutionOrder()) {
                assertTrue(ids.contains(id), m + " -> " + id);
            }
        }
        assertEquals(BlockFacing.NORTH, BlueprintRegistry.parsePaletteEntry("STAIRS_STONE:N", "s", "test").facing());
        assertEquals(BlueprintMaterial.SIGN, BlueprintRegistry.parsePaletteEntry("SIGN:S", "g", "test").material());
        assertEquals(BlockFacing.WEST, BlueprintRegistry.parsePaletteEntry("SLAB_STONE:W", "h", "test").facing());
    }

    @Test
    void stairsAndSlabsAreWalkableAndNotWalls() {
        assertTrue(BlueprintMaterial.STAIRS_STONE.isSoftDecor());
        assertTrue(BlueprintMaterial.SLAB_STONE.isSoftDecor());
        // Standing on stairs/slabs is allowed: they are neither passable air nor overhead blocks.
        assertFalse(ColonistGroundResolver.isPassableBlock("Rock_Stone_Cobble_Stairs"));
        assertFalse(ColonistGroundResolver.isRoofOrOverheadBlock("Rock_Stone_Cobble_Stairs"));
        assertFalse(ColonistGroundResolver.isRoofOrOverheadBlock("Rock_Stone_Cobble_Half"));
    }

    /** 7x7 house, south wall at dz = 3, doors given by dx list. */
    private static BuildingBlueprint house(List<Integer> doorDx) {
        List<BlueprintBlock> blocks = new ArrayList<>();
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                blocks.add(new BlueprintBlock(x, 0, z, BlueprintMaterial.STONE_FLOOR, BuildStage.FRAME));
            }
        }
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
                if (!edge) {
                    continue;
                }
                if (z == 3 && doorDx.contains(x)) {
                    blocks.add(new BlueprintBlock(x, 1, z, BlueprintMaterial.DOOR, BuildStage.SOLID));
                } else {
                    blocks.add(new BlueprintBlock(x, 1, z, BlueprintMaterial.STONE_WALL, BuildStage.SOLID));
                }
                blocks.add(new BlueprintBlock(x, 2, z, BlueprintMaterial.STONE_WALL, BuildStage.SOLID));
            }
        }
        Map<Integer, BuildingBlueprint.LevelBlueprint> levels = new LinkedHashMap<>();
        levels.put(1, new BuildingBlueprint.LevelBlueprint(1, new java.util.EnumMap<>(com.hycolonies.core.Commodity.class) {{ put(com.hycolonies.core.Commodity.TIMBER, 1); }}, blocks));
        return new BuildingBlueprint(BuildingType.HOUSE, "test", "test", 7, 7, 4, levels);
    }

    @Test
    void singleDoorStillDetected() {
        int[] d = BuildingEntrances.localDoor(house(List.of(0)), 1);
        assertNotNull(d);
        assertEquals(0, d[0]);
        assertEquals(3, d[1]);
        assertEquals(1, d[3]);
    }

    @Test
    void doubleDoorIsOneEntrance() {
        int[] d = BuildingEntrances.localDoor(house(List.of(0, 1)), 1);
        assertNotNull(d, "double door detected");
        assertTrue(d[0] == 0 || d[0] == 1, "entry on one of the two doors: " + d[0]);
        assertEquals(3, d[1]);
        assertEquals(0, d[2]);
        assertEquals(1, d[3], "outside is south");
    }

    @Test
    void automaticBannerStandsBesideTheDoorAxis() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(9L);
        ColonySite site = reg.registerPlayerColony("entrada", "Entrada", 0, 64, 0, ColonySpecialization.FARMING);
        ColonyBuilding th = BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, null, 0, 64, 0, 0, false, 0L).building();
        th.setLevel(1);
        int[] spot = ColonyBannerSpot.spot(th);
        int[] door = BuildingEntrances.entranceOutside(th);
        assertNotEquals(door[0], spot[0], "banner is not on the door axis x");
        assertTrue(Math.abs(spot[0] - door[0]) >= 3, "at least 3 blocks to the side");
        assertTrue(spot[2] > th.getFootprint().maxZ(), "outside the front face");

        ColonyBuilding rot = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, null, 60, 64, 60, 1, false, 0L).building();
        rot.setLevel(1);
        int[] rotated = ColonyBannerSpot.spot(th);
        int[] doorR = BuildingEntrances.entranceOutside(rot);
        assertNotEquals(doorR[2], rotated[2], "after rotation the door axis is z, banner offset sideways");
    }

}
