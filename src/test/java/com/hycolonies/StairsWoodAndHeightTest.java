package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.BlockFacing;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.FurnitureFootprint;
import com.hycolonies.core.building.NativeBlockPalette;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StairsWoodAndHeightTest {

    @Tag("content")
    @Test
    void stairsWoodIsPlankStairWithStoneClimbRotation() throws Exception {
        Set<String> ids = new HashSet<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                StairsWoodAndHeightTest.class.getResourceAsStream("/vanilla_block_ids_0.8.3.txt"), StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) {
                ids.add(l.trim());
            }
        }
        for (String id : NativeBlockPalette.entry(BlueprintMaterial.STAIRS_WOOD).resolutionOrder()) {
            assertTrue(ids.contains(id), "STAIRS_WOOD -> " + id);
        }
        assertTrue(NativeBlockPalette.primaryId(BlueprintMaterial.STAIRS_WOOD).contains("Stairs"),
                NativeBlockPalette.primaryId(BlueprintMaterial.STAIRS_WOOD));
        assertEquals(BlueprintMaterial.STAIRS_WOOD, BlueprintRegistry.parsePaletteEntry("STAIRS_WOOD:W", "w", "test").material());
        assertEquals(BlockFacing.WEST, BlueprintRegistry.parsePaletteEntry("STAIRS_WOOD:W", "w", "test").facing());
        assertTrue(BlueprintMaterial.STAIRS_WOOD.isSoftDecor());
        assertEquals(0, new BlueprintBlock(0, 1, 0, BlueprintMaterial.STAIRS_WOOD, BuildStage.DECORATE, null).nativeRotationIndex());
        assertEquals(0, new BlueprintBlock(0, 1, 0, BlueprintMaterial.STAIRS_WOOD, BuildStage.DECORATE, BlockFacing.NORTH).nativeRotationIndex());
        assertEquals(1, new BlueprintBlock(0, 1, 0, BlueprintMaterial.STAIRS_WOOD, BuildStage.DECORATE, BlockFacing.WEST).nativeRotationIndex());
        assertEquals(2, new BlueprintBlock(0, 1, 0, BlueprintMaterial.STAIRS_WOOD, BuildStage.DECORATE, BlockFacing.SOUTH).nativeRotationIndex());
        assertEquals(3, new BlueprintBlock(0, 1, 0, BlueprintMaterial.STAIRS_WOOD, BuildStage.DECORATE, BlockFacing.EAST).nativeRotationIndex());
        assertEquals(SettlementBuilder.nativeRotationIndex(BlueprintMaterial.STAIRS_STONE, BlockFacing.EAST),
                SettlementBuilder.nativeRotationIndex(BlueprintMaterial.STAIRS_WOOD, BlockFacing.EAST));
    }

    @Tag("content")
    @Test
    void housesAcceptHeightTenAndElevenAndBedsAboveGround() {
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint cottage = reg.getBlueprint(BuildingType.HOUSE, "cottage").orElseThrow();
        BuildingBlueprint manor = reg.getBlueprint(BuildingType.HOUSE, "manor").orElseThrow();
        BuildingBlueprint ell = reg.getBlueprint(BuildingType.HOUSE, "l_shape").orElseThrow();
        assertEquals(11, cottage.getMaxHeight());
        assertEquals(11, manor.getMaxHeight());
        assertEquals(10, ell.getMaxHeight());
        for (BuildingBlueprint bp : List.of(cottage, manor, ell)) {
            var box = bp.footprintBounds(0, 64, 0, 0);
            assertEquals(64 + bp.getMaxHeight() - 1, box.maxY());
            int upstairs = 0;
            for (int lv = 3; lv <= 4; lv++) {
                for (BlueprintBlock b : bp.transformedBlocks(lv, 0, false)) {
                    assertTrue(b.dy() >= 0 && b.dy() < bp.getMaxHeight(), bp.getVariantId() + " dy " + b.dy() + " max " + bp.getMaxHeight());
                    if (FurnitureFootprint.isBed(b.material()) && b.dy() >= 5) {
                        upstairs++;
                    }
                }
            }
            assertTrue(upstairs > 0, bp.getVariantId() + " has beds on the second floor");
        }
        ColonyBuilding oldSave = new ColonyBuilding("h", BuildingType.HOUSE, "cottage", 4, 4, 0, 64, 0, 0, false, 9, 9, 9, ColonyBuilding.State.ACTIVE);
        assertEquals(11, oldSave.effectiveMaxHeight(), "old save height 9 follows the taller blueprint");
        assertEquals(64 + 11 - 1, oldSave.getFootprint().maxY());
    }

    @Tag("fast")
    @Test
    void upstairsBedKeepsItsHeight() {
        ColonySite site = new ColonySite("ribeira", "Ribeira", SiteOriginType.PLAYER_COLONY,
                ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 0, 64, 0, 0L);
        ColonyBuilding h = new ColonyBuilding("casa", BuildingType.HOUSE, "cottage", 4, 4, 0, 64, 0, 0, false, 9, 9, 11, ColonyBuilding.State.ACTIVE);
        site.addBuilding(h);
        ColonistRecord c = new ColonistRecord("a", "Helena", WorkerRole.BUILDER, 1, 1, 0L, false);
        c.setHomeBuildingId("casa");
        site.getColonists().add(c);
        h.addResident("a");
        var beds = BedSleepPlanner.bedsOf(h);
        assertTrue(beds.stream().anyMatch(b -> b.y() >= 64 + 5), "cottage Nv4 has a bed on the upper floor: " + beds);
    }

    @Tag("fast")
    @Test
    void homelessGatheringSkipsFurnitureInsideBuildings() {
        ColonySite site = new ColonySite("ribeira", "Ribeira", SiteOriginType.PLAYER_COLONY,
                ColonyStage.PIONEERS_ARRIVED, ColonySpecialization.FARMING, 0, 64, 0, 0L);
        ColonyBuilding hall = new ColonyBuilding("hall", BuildingType.TOWN_HALL, "classic", 1, 1, 0, 64, 0, 0, false, 9, 9, 11, ColonyBuilding.State.ACTIVE);
        site.addBuilding(hall);
        ColonistRecord a = new ColonistRecord("a", "A", WorkerRole.FARMER, 1, 1, 0L, false);
        ColonistRecord b = new ColonistRecord("b", "B", WorkerRole.LOGGER, 1, 1, 0L, false);
        site.getColonists().add(a);
        site.getColonists().add(b);
        var seats = List.of(new NightGatheringPlanner.SeatCandidate(0, 65, 0, NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, "Furniture_Village_Chair"));
        var plan = NightGatheringPlanner.planGathering(site, 0, 64, 0, seats, Set.of(), 1.8, 4);
        assertEquals(2, plan.size());
        for (var slot : plan) {
            assertNotEquals(NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, slot.seatKind());
            assertFalse(NightGatheringPlanner.insideOtherBuilding(site, (int) Math.floor(slot.x()), (int) Math.floor(slot.z())), slot.toString());
        }
        double dx = plan.get(0).x() - plan.get(1).x();
        double dz = plan.get(0).z() - plan.get(1).z();
        assertTrue(Math.sqrt(dx * dx + dz * dz) >= 1.0, "homeless slots are spaced");
    }

    @Tag("content")
    @Test
    void caneMenuDoesNotAppendInlineTextureButtons() throws Exception {
        Path cell = Path.of("src/main/resources/Common/UI/Custom/Pages/HyColoniesCaneShortcutCell.ui");
        assertTrue(Files.exists(cell));
        String ui = Files.readString(cell);
        String quoted = "Background: " + '"';
        assertTrue(ui.contains(quoted), "shortcut textures must be quoted");
        for (String line : ui.lines().toList()) {
            String trimmed = line.trim();
            if (trimmed.startsWith("Background:") && !trimmed.startsWith(quoted)) {
                fail("unquoted texture path: " + trimmed);
            }
        }
        int button = ui.indexOf("Button");
        int brace = ui.indexOf('{', button);
        int style = ui.indexOf("Style:", brace);
        int bg = ui.indexOf("Background:", brace);
        assertTrue(bg < 0 || (style >= 0 && bg > style), "top-level Background on the shortcut Button");
    }
}
