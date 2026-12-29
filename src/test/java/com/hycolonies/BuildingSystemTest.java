package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintGreedyMesher;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.SoftDecorWhitelist;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.growth.ColonyDevelopmentIndex;
import com.hycolonies.core.growth.NpcGrowthGovernor;
import com.hycolonies.hytale.preview.DisplayDebugBuildingPreviewRenderer;
import com.hypixel.hytale.protocol.DebugShape;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BuildingSystemTest {

    private static ColonySite createRichPlayerColony(ColonyWorldRegistry registry, String id) {
        ColonySite site = registry.registerPlayerColony(id, "TestVille", 0, 64, 0, ColonySpecialization.FARMING);
        site.setStage(ColonyStage.THRIVING_COLONY);
        site.getEconomy().setColonists(6);
        for (Commodity c : Commodity.values()) {
            site.getEconomy().setStock(c, 500.0);
        }
        ColonistFactory.syncRosterToPopulation(registry.getWorldSeed(), site, 0L);
        return site;
    }

    @Test
    void blueprintsLoadValidateAndGrowVisuallyAcrossLevels() {
        BlueprintRegistry reg = BlueprintRegistry.loadFromClasspath();
        assertDoesNotThrow(reg::validateAll);

        for (BuildingType type : BuildingType.values()) {
            List<BuildingBlueprint> variants = reg.getVariants(type);
            assertTrue(variants.size() >= 2, type + " should have >= 2 hand-designed variants");
            int expectedW = variants.get(0).getFootprintWidth();
            int expectedD = variants.get(0).getFootprintDepth();

            for (BuildingBlueprint bp : variants) {
                assertEquals(expectedW, bp.getFootprintWidth(), "Variants must share footprint width");
                assertEquals(expectedD, bp.getFootprintDepth(), "Variants must share footprint depth");

                int prevBlocks = 0;
                for (int lv = 1; lv <= 4; lv++) {
                    List<BlueprintBlock> blocks = bp.transformedBlocks(lv, 0, false);
                    assertFalse(blocks.isEmpty(), type + "/" + bp.getVariantId() + " lv" + lv);
                    assertTrue(blocks.size() > prevBlocks,
                            type + "/" + bp.getVariantId() + " level " + lv + " should be more elaborate than level " + (lv - 1));
                    prevBlocks = blocks.size();
                }

                // Verify rotation & mirror preserve block count
                int baseCount = bp.transformedBlocks(4, 0, false).size();
                assertEquals(baseCount, bp.transformedBlocks(4, 1, false).size());
                assertEquals(baseCount, bp.transformedBlocks(4, 2, true).size());
                assertEquals(baseCount, bp.transformedBlocks(4, 3, true).size());
            }
        }
    }

    @Test
    void townHallUpgradeRequiresMatchingCityCaneTier() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(42L);
        ColonySite site = createRichPlayerColony(reg, "th-cane");

        BuildingManager.ActionResult placed = BuildingManager.placeBuilding(
                site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L);
        assertTrue(placed.success());
        ColonyBuilding th = placed.building();
        th.setLevel(1);
        site.getBuildOrderQueue().getActiveOrderForBuilding(th.getId()).ifPresent(o -> o.setCompleted(true));

        // Tier 1 cane cannot upgrade Town Hall to Level 2
        BuildingManager.ActionResult failLv2 = BuildingManager.requestUpgrade(
                reg, null, site, th.getId(), 1, BuildingManager.EMPTY_WORLD_READER, 1L);
        assertFalse(failLv2.success());
        assertTrue(failLv2.message().contains("City Cane Tier 2"));

        // Tier 2 cane succeeds for Level 2
        BuildingManager.ActionResult okLv2 = BuildingManager.requestUpgrade(
                reg, null, site, th.getId(), 2, BuildingManager.EMPTY_WORLD_READER, 1L);
        assertTrue(okLv2.success());
        th.setLevel(2);
        okLv2.order().setCompleted(true);

        // Tier 2 cane fails for Level 3; Tier 3 succeeds
        assertFalse(BuildingManager.requestUpgrade(reg, null, site, th.getId(), 2, BuildingManager.EMPTY_WORLD_READER, 2L).success());
        BuildingManager.ActionResult okLv3 = BuildingManager.requestUpgrade(reg, null, site, th.getId(), 3, BuildingManager.EMPTY_WORLD_READER, 2L);
        assertTrue(okLv3.success());
        th.setLevel(3);
        okLv3.order().setCompleted(true);

        // Tier 3 cane fails for Level 4; Tier 4 succeeds
        assertFalse(BuildingManager.requestUpgrade(reg, null, site, th.getId(), 3, BuildingManager.EMPTY_WORLD_READER, 3L).success());
        assertTrue(BuildingManager.requestUpgrade(reg, null, site, th.getId(), 4, BuildingManager.EMPTY_WORLD_READER, 3L).success());
    }

    @Test
    void otherBuildingsCannotExceedTownHallLevel() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(7L);
        ColonySite site = createRichPlayerColony(reg, "th-cap");

        ColonyBuilding th = BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        th.setLevel(1);
        site.getBuildOrderQueue().getActiveOrderForBuilding(th.getId()).ifPresent(o -> o.setCompleted(true));

        ColonyBuilding house = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 20, 64, 0, 0, false, 0L).building();
        house.setLevel(1);
        site.getBuildOrderQueue().getActiveOrderForBuilding(house.getId()).ifPresent(o -> o.setCompleted(true));

        // House cannot upgrade to Lv2 while Town Hall is Lv1
        BuildingManager.ActionResult blocked = BuildingManager.requestUpgrade(
                reg, null, site, house.getId(), 4, BuildingManager.EMPTY_WORLD_READER, 1L);
        assertFalse(blocked.success());
        assertTrue(blocked.message().contains("Prefeitura"));

        // Raise Town Hall to Lv2 -> House Lv2 now succeeds
        th.setLevel(2);
        BuildingManager.ActionResult allowed = BuildingManager.requestUpgrade(
                reg, null, site, house.getId(), 0, BuildingManager.EMPTY_WORLD_READER, 1L);
        assertTrue(allowed.success());
    }

    @Test
    void reservedAreaRejectsOverlappingBuildingPlacement() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(9L);
        ColonySite site = createRichPlayerColony(reg, "overlap");

        // Town Hall at (0, 64, 0) reserves 13x13 (-6..+6)
        assertTrue(BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).success());

        // House at (8, 64, 0) has 9x9 footprint (4..12) which overlaps Town Hall's +4..+6
        BuildingManager.ActionResult overlap = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 8, 64, 0, 0, false, 0L);
        assertFalse(overlap.success());
        assertTrue(overlap.message().contains("Area reservada ocupada"));

        // House at (12, 64, 0) has footprint (8..16) -> clean, no overlap!
        BuildingManager.ActionResult clean = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 12, 64, 0, 0, false, 0L);
        assertTrue(clean.success());
    }

    @Test
    void softDecorAndPlayerBlocksAreRemovedToWarehouseWithoutBlockingUpgrade() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(11L);
        ColonySite site = createRichPlayerColony(reg, "decor-scan");

        ColonyBuilding th = BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        th.setLevel(2);
        site.getBuildOrderQueue().getActiveOrderForBuilding(th.getId()).ifPresent(o -> o.setCompleted(true));

        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", -20, 64, 0, 0, false, 0L).building();
        wh.setLevel(1);
        wh.setState(ColonyBuilding.State.ACTIVE);
        site.getBuildOrderQueue().getActiveOrderForBuilding(wh.getId()).ifPresent(o -> o.setCompleted(true));

        ColonyBuilding house = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 20, 64, 0, 0, false, 0L).building();
        house.setLevel(1);
        site.getBuildOrderQueue().getActiveOrderForBuilding(house.getId()).ifPresent(o -> o.setCompleted(true));

        // Place both a solid player block AND soft decor inside house's reserved outer edge
        Map<String, String> worldBlocks = new HashMap<>();
        worldBlocks.put("16,65,0", "Rock_Marble_Brick");
        worldBlocks.put("16,64,0", "Soil_Farmland");
        worldBlocks.put("16,65,1", "Wood_Oak_Fence");
        worldBlocks.put("16,65,2", "Furniture_Crude_Lantern");
        worldBlocks.put("16,65,3", "Furniture_Wooden_Bench");
        BuildingManager.BlockReader reader = (x, y, z) -> worldBlocks.getOrDefault(x + "," + y + "," + z, "Empty");

        double timberBefore = site.getEconomy().getStock(Commodity.TIMBER);

        // Upgrade must NOT be blocked by player blocks
        BuildingManager.ActionResult res = BuildingManager.requestUpgrade(reg, null, site, house.getId(), 0, reader, 1L);
        assertTrue(res.success(), "Player blocks must NOT block upgrade");
        assertEquals(ColonyBuilding.State.UPGRADING, house.getState());
        assertEquals(5, res.order().getPendingRemovals().size());

        // Advance simulation past CLEAR -> all 5 blocks routed into Warehouse (not abstract stock)
        BuildingManager.tickDailyBuildOrders(site);
        BuildingManager.tickDailyBuildOrders(site);
        assertEquals(5, com.hycolonies.core.building.WarehouseStorageService.totalStoredQuantity(site));
        assertEquals(0, com.hycolonies.core.building.WarehouseStorageService.totalPendingQuantity(site));
        assertEquals(5, site.getRemovalLog().size());
        assertTrue(site.getEconomy().getStock(Commodity.TIMBER) <= timberBefore,
                "Soft decor must go to Warehouse, not abstract economy stock");
        assertTrue(SoftDecorWhitelist.isSoftDecor("Furniture_Wooden_Bench"));
        assertFalse(SoftDecorWhitelist.isAllowedInReservedArea("Rock_Marble_Brick"));
    }

    @Test
    void builderOrderProgressionConsumesMaterialsAndScalesWithBuilderSkills() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(19L);
        ColonySite site = createRichPlayerColony(reg, "builder-prog");

        // Place Builder's Hut and immediately activate it to hire a Builder
        ColonyBuilding hut = BuildingManager.placeBuilding(site, BuildingType.BUILDER_HUT, "workshop", 0, 64, 0, 0, false, 0L).building();
        hut.setLevel(1);
        hut.setState(ColonyBuilding.State.ACTIVE);
        site.getBuildOrderQueue().getActiveOrderForBuilding(hut.getId()).ifPresent(o -> o.setCompleted(true));

        ColonistRecord builder = site.getColonists().get(0);
        builder.getSkill(ColonistSkill.ADAPTABILITY).setLevel(30);
        builder.getSkill(ColonistSkill.ATHLETICS).setLevel(20);
        assertTrue(BuildingManager.hireWorker(site, hut.getId(), builder.getId()).success());
        assertEquals(WorkerRole.BUILDER, builder.getRole());

        // Place a House -> creates BUILD order
        BuildingManager.ActionResult placed = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 15, 64, 0, 0, false, 0L);
        assertTrue(placed.success());
        ColonyBuilding house = placed.building();
        BuildOrder order = placed.order();
        assertEquals(BuildStage.CLEAR, order.getStage());

        double timberBefore = site.getEconomy().getStock(Commodity.TIMBER);
        double xpBefore = builder.getSkill(ColonistSkill.ADAPTABILITY).getXp();

        // Tick days until completed
        for (int d = 0; d < 4; d++) {
            BuildingManager.tickDailyBuildOrders(site);
        }

        assertTrue(order.isCompleted());
        assertEquals(BuildStage.COMPLETE, order.getStage());
        assertEquals(1, house.getLevel());
        assertEquals(ColonyBuilding.State.ACTIVE, house.getState());
        assertTrue(site.getEconomy().getStock(Commodity.TIMBER) < timberBefore, "Materials should be consumed from colony stock");
        assertTrue(builder.getSkill(ColonistSkill.ADAPTABILITY).getXp() > xpBefore
                || builder.getSkill(ColonistSkill.ADAPTABILITY).getLevel() > 30, "Builder should gain work XP");
    }

    @Test
    void housingCapacityAndHireFireWorkCorrectly() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(23L);
        ColonySite site = createRichPlayerColony(reg, "housing-hire");

        ColonyBuilding house = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "manor", 0, 64, 0, 0, false, 0L).building();
        house.setLevel(1);
        house.setState(ColonyBuilding.State.ACTIVE);

        ColonistRecord c0 = site.getColonists().get(0);
        ColonistRecord c1 = site.getColonists().get(1);

        assertTrue(BuildingManager.assignResident(site, house.getId(), c0.getId()).success());
        // Capacity = 1 at level 1 -> second resident rejected
        assertFalse(BuildingManager.assignResident(site, house.getId(), c1.getId()).success());

        // Upgrade house to level 2 -> now holds 2
        house.setLevel(2);
        assertTrue(BuildingManager.assignResident(site, house.getId(), c1.getId()).success());
        assertEquals(2, house.getResidentColonistIds().size());
        assertEquals(2, c1.getHousingLevel());

        // Hire/fire into a Level 1 Farm
        ColonyBuilding farm = BuildingManager.placeBuilding(site, BuildingType.FARM, "homestead", 18, 64, 0, 0, false, 0L).building();
        farm.setLevel(1);
        farm.setState(ColonyBuilding.State.ACTIVE);

        c1.getSkill(ColonistSkill.STAMINA).setLevel(40);
        List<ColonistRecord> candidates = BuildingManager.listCandidatesForBuilding(site, farm.getId());
        assertEquals(c1.getId(), candidates.get(0).getId(), "Candidates should be sorted descending by primary skill");

        assertTrue(BuildingManager.hireWorker(site, farm.getId(), c1.getId()).success());
        assertFalse(BuildingManager.hireWorker(site, farm.getId(), c0.getId()).success(), "Farm Lv1 has only 1 slot");
        assertTrue(BuildingManager.fireWorker(site, c1.getId()).success());
        assertEquals(1, farm.getRemainingWorkerSlots());
    }

    @Test
    void hiddenNpcGrowthCapStillHoldsWithRealBuildingLevels() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(101L);
        NpcGrowthGovernor gov = new NpcGrowthGovernor();

        // Casual player colony at Level 1
        ColonySite player = reg.registerPlayerColony("p1", "PlayerTown", 0, 64, 0, ColonySpecialization.MIXED);
        ColonyBuilding pTh = BuildingManager.placeBuilding(player, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        pTh.setLevel(1);

        // NPC city with real buildings already at Level 3 -> exceeds ceiling and becomes stagnant
        ColonySite npc = reg.registerNativeVillage("npc1", "Oakvale", 200, 64, 200, ColonySpecialization.FARMING);
        ColonyBuilding nTh = BuildingManager.placeBuilding(npc, BuildingType.TOWN_HALL, "classic", 200, 64, 200, 0, false, 0L).building();
        nTh.setLevel(3);
        ColonyBuilding nHouse = BuildingManager.placeBuilding(npc, BuildingType.HOUSE, "cottage", 220, 64, 200, 0, false, 0L).building();
        nHouse.setLevel(3);
        npc.getBuildOrderQueue().getActiveOrderForBuilding(nTh.getId()).ifPresent(o -> o.setCompleted(true));
        npc.getBuildOrderQueue().getActiveOrderForBuilding(nHouse.getId()).ifPresent(o -> o.setCompleted(true));

        double scoreWithLv3 = ColonyDevelopmentIndex.score(npc);
        nHouse.setLevel(1);
        double scoreWithLv1 = ColonyDevelopmentIndex.score(npc);
        assertTrue(scoreWithLv3 > scoreWithLv1, "Development index must read real ColonyBuilding levels");
        nHouse.setLevel(3);

        gov.beginDay(reg);
        assertTrue(gov.isStagnant(reg, npc), "NPC city well above casual player should be stagnant");
        assertFalse(gov.canUpgradeNpcBuilding(reg, npc, BuildingType.HOUSE, 4),
                "Hidden NPC growth governor must block building upgrade while stagnant");

        BuildingManager.ActionResult refused = BuildingManager.requestUpgrade(
                reg, gov, npc, nHouse.getId(), 4, BuildingManager.EMPTY_WORLD_READER, 1L);
        assertFalse(refused.success());
    }

    @Test
    void legacySaveMigratesCleanlyIntoNonOverlappingBuildings() {
        // Minimal legacy JSON without "buildings" field
        String legacyJson = """
                {
                  "worldSeed": 55,
                  "currentDay": 12,
                  "sites": {
                    "old-town": {
                      "id": "old-town",
                      "name": "Old Town",
                      "originType": "PLAYER_FOUNDED",
                      "stage": "THRIVING_COLONY",
                      "specialization": "FARMING",
                      "x": 100,
                      "y": 64,
                      "z": -50,
                      "discoveredDay": 0,
                      "economy": {
                        "colonists": 4,
                        "nativeResidents": 0,
                        "treasuryHyCoins": 250.0
                      }
                    }
                  }
                }
                """;
        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(legacyJson);
        ColonySite site = loaded.findSite("old-town").orElseThrow();
        assertTrue(site.getBuildings().size() >= 3, "Legacy active colony should migrate to Town Hall + House + Work building");
        assertTrue(site.findTownHall().isPresent());
        assertTrue(site.getTownHallLevel() >= 1);

        // Verify no migrated buildings overlap each other's reserved footprints
        List<ColonyBuilding> bs = site.getBuildings();
        for (int i = 0; i < bs.size(); i++) {
            for (int j = i + 1; j < bs.size(); j++) {
                assertFalse(bs.get(i).getFootprint().intersectsXZ(bs.get(j).getFootprint()),
                        "Migrated buildings must not overlap footprints");
            }
        }
    }

    @Test
    void fullHologramPreviewGreedyMeshesAndThrottlesPackets() {
        BuildingBlueprint thBp = BlueprintRegistry.getInstance().getBlueprint(BuildingType.TOWN_HALL, "classic").orElseThrow();
        List<BlueprintBlock> lv4Blocks = thBp.transformedBlocks(4, 0, false);
        List<BlueprintGreedyMesher.MergedBox> boxes = BlueprintGreedyMesher.merge(lv4Blocks);

        assertFalse(boxes.isEmpty());
        assertTrue(boxes.size() < lv4Blocks.size(),
                "3D greedy mesher should significantly compress block count (" + lv4Blocks.size() + " -> " + boxes.size() + ")");

        // Total voxel volume of merged boxes must exactly equal input block count
        int volume = boxes.stream().mapToInt(b -> b.sizeX() * b.sizeY() * b.sizeZ()).sum();
        assertEquals(lv4Blocks.size(), volume);

        ColonyBuilding neighbour = new ColonyBuilding(
                "b1", BuildingType.HOUSE, "cottage", 1, 1, 20, 64, 0, 0, false, 9, 9, 8, ColonyBuilding.State.ACTIVE);
        List<DisplayDebug> placementPackets = DisplayDebugBuildingPreviewRenderer.buildPlacementPackets(
                thBp, 0, 64, 0, 0, false, true, List.of(neighbour));
        assertFalse(placementPackets.isEmpty());
        assertTrue(placementPackets.size() <= DisplayDebugBuildingPreviewRenderer.MAX_PACKETS_PER_PLAYER);
        assertTrue(placementPackets.stream().anyMatch(p -> p.shape == DebugShape.Cube), "Must include translucent 3D cubes");
        assertTrue(placementPackets.stream().anyMatch(p -> p.shape == DebugShape.Text), "Must include floating building label");

        List<DisplayDebug> flashPackets = DisplayDebugBuildingPreviewRenderer.buildFlashPackets(neighbour, 5.0f);
        assertFalse(flashPackets.isEmpty());
        assertTrue(flashPackets.stream().allMatch(p -> p.time == 5.0f));
        assertTrue(flashPackets.stream().anyMatch(p -> p.shape == DebugShape.Cube && (p.flags & DebugUtils.FLAG_FADE) != 0));
    }
}
