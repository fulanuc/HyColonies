package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuilderPace;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.DebugBuildService;
import com.hycolonies.core.building.NativeVillageDevelopment;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.building.RoofPieceFootprint;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.movement.ColonistGroundResolver;
import com.hycolonies.hytale.SettlementBuilder;
import com.hycolonies.hytale.flag.ColonyBannerService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InGameBugFixesTest {

    @AfterEach
    void resetPace() {
        BuilderPace.resetDefaults();
    }

    // Bug 1: Anchor Y is locked once resolved and never re-derived on top of roofs
    @Test
    void siteAndBuildingAnchorYStayLockedAcrossRematerialization() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(101L);
        ColonySite site = reg.registerNativeVillage("aurelia", "Aurelia", 100, 70, 200, ColonySpecialization.FARMING);
        assertFalse(site.hasAnchoredY());

        site.setY(72);
        site.setYAnchored(true);
        assertTrue(site.hasAnchoredY());
        assertEquals(72, SettlementBuilder.resolveSiteAnchorYOnce(null, site));

        // Legacy save compatibility: lastBuiltStage active implies already anchored
        ColonySite legacy = reg.registerNativeVillage("rivervale", "Rivervale", 200, 68, 300, ColonySpecialization.LOGGING);
        legacy.setLastBuiltStage(ColonyStage.REBUILDING_HALL);
        assertTrue(legacy.hasAnchoredY());

        BuildingBlueprint thBp = BlueprintRegistry.getInstance().getDefault(BuildingType.TOWN_HALL);
        BuildingManager.ActionResult res = BuildingManager.placeBuilding(
                site, BuildingType.TOWN_HALL, thBp.getVariantId(), 100, 72, 200, 0, false, 1L);
        assertTrue(res.success());
        ColonyBuilding th = res.building();
        assertFalse(th.hasResolvedAnchorY());
        th.setAnchorYResolved(true);
        assertTrue(th.hasResolvedAnchorY());
        assertEquals(72, SettlementBuilder.resolveBuildingAnchorYOnce(null, th));

        // Persistence round-trip preserves yAnchored and anchorYResolved
        String json = ColonyPersistenceCodec.toJson(reg);
        ColonyWorldRegistry reloaded = ColonyPersistenceCodec.fromJson(json);
        ColonySite reloadedSite = reloaded.findSite("aurelia").orElseThrow();
        assertTrue(reloadedSite.isYAnchored());
        assertEquals(72, reloadedSite.getY());
        assertTrue(reloadedSite.findTownHall().orElseThrow().isAnchorYResolved());
    }

    // Bug 2: Colonists never spawn or stand on roofs, leaves, or banners
    @Test
    void groundResolverNeverPlacesColonistOnRoof() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(202L);
        ColonySite site = reg.registerPlayerColony("solaria", "Solaria", 50, 64, 50, ColonySpecialization.MIXED);
        BuildingBlueprint thBp = BlueprintRegistry.getInstance().getDefault(BuildingType.TOWN_HALL);
        BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, thBp.getVariantId(), 50, 64, 50, 0, false, 1L);

        // Simulate a world with ground at y=64 and a roof at y=70 directly above (50, 50) and (60, 50)
        Map<String, String> blocks = new HashMap<>();
        blocks.put("50,64,50", "Rock_Stone_Cobble");
        blocks.put("50,70,50", "Wood_Softwood_Roof");
        blocks.put("60,64,50", "Soil_Grass");
        blocks.put("60,65,50", "Plant_Flower_Bushy_Yellow");
        blocks.put("60,70,50", "Wood_Softwood_Roof");
        BuildingManager.BlockReader reader = (x, y, z) -> blocks.getOrDefault(x + "," + y + "," + z, "Empty");

        // Inside building footprint -> floor level (65), NOT roof (71)
        assertEquals(65, ColonistGroundResolver.resolveWalkableY(reader, site, 50, 50, 64));

        // Outside building footprint with flower on ground and roof overhead -> stands at 65, NOT 71
        assertEquals(65, ColonistGroundResolver.resolveWalkableY(reader, site, 60, 50, 64));

        // Spawn spots for 8 colonists must all be outside building footprints and at ground level
        for (int i = 0; i < 8; i++) {
            int[] spot = ColonistGroundResolver.pickSpawnSpot(site, i, 8);
            assertFalse(ColonistGroundResolver.isInsideAnyBuilding(site, spot[0], spot[2]),
                    "Spawn spot " + i + " overlapped building footprint");
            assertEquals(65, spot[1], "Spawn spot Y must be ground floor + 1");
        }
    }

    @Test
    void legacySiteSpawnSpotsAvoidLegacyPads() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(203L);
        ColonySite site = reg.registerNativeVillage("aurelia", "Aurelia", 0, 70, 0, ColonySpecialization.FARMING);
        for (int i = 0; i < 8; i++) {
            int[] spot = ColonistGroundResolver.pickSpawnSpot(site, i, 8);
            assertFalse(ColonistGroundResolver.isInsideLegacyStructure(site, spot[0], spot[2]),
                    "Legacy spawn spot " + i + " landed on a legacy building roof pad");
        }
    }

    // Bug 3: Town Hall banners appear for active colonies even at level 0 and overwrite grass/flowers
    @Test
    void bannerSpotsEmittedForActiveNpcAndPlayerColoniesAtLevelZero() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(303L);
        ColonySite npc = reg.registerNativeVillage("aurelia", "Aurelia", 10, 64, 10, ColonySpecialization.FARMING);
        // Active NPC village with no buildings yet still gets a Town Hall banner spot
        List<ColonyBannerService.BannerSpot> spotsNoBld = ColonyBannerService.spotsFor(npc);
        assertEquals(1, spotsNoBld.size());

        // After seeding Town Hall at level 0, banner spot uses Town Hall footprint south face
        NativeVillageDevelopment.seedTownHall(npc, 1L);
        assertEquals(0, npc.findTownHall().orElseThrow().getLevel());
        List<ColonyBannerService.BannerSpot> spotsLvl0 = ColonyBannerService.spotsFor(npc);
        assertEquals(1, spotsLvl0.size());
        assertEquals(npc.findTownHall().orElseThrow().getId(), spotsLvl0.get(0).buildingId());

        // Tall grass and flowers are passable so banners can be placed on plains
        assertTrue(ColonistGroundResolver.isPassableBlock("Plant_Grass_Tall"));
        assertTrue(ColonistGroundResolver.isPassableBlock("Plant_Flower_Bushy_Yellow"));
        assertFalse(ColonistGroundResolver.isPassableBlock("Rock_Stone_Cobble"));
    }

    // Bug 6: DebugBuildService instantly builds/upgrades with roof FACE blocks and clears active orders
    @Test
    void debugBuildInstantlyCompletesBuildingsAndSeedsIfEmpty() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(606L);
        ColonySite site = reg.registerPlayerColony("teste", "Teste", 0, 64, 0, ColonySpecialization.MIXED);

        // --all on empty colony seeds Town Hall and builds it to level 2
        DebugBuildService.Result r1 = DebugBuildService.execute(reg, "teste", null, true, 2, 1L);
        assertTrue(r1.success(), r1.message());
        assertEquals(1, r1.built().size());
        ColonyBuilding th = r1.built().get(0).building();
        assertEquals(BuildingType.TOWN_HALL, th.getType());
        assertEquals(2, th.getLevel());
        assertEquals(ColonyBuilding.State.ACTIVE, th.getState());
        assertTrue(site.getBuildOrderQueue().getActiveOrderForBuilding(th.getId()).isEmpty());

        // Blueprint blocks include sloped roofs with FACE rotation
        List<BlueprintBlock> blocks = r1.built().get(0).blueprint().transformedBlocks(2, th.getRotationSteps(), th.isMirrored());
        boolean hasFacedRoof = blocks.stream().anyMatch(b -> RoofPieceFootprint.isRoof(b.material()) && b.facing() != null);
        assertTrue(hasFacedRoof, "Town Hall level 2 blueprint must contain sloped roof blocks with FACE");

        // Single building upgrade without --level increments level 2 -> 3
        DebugBuildService.Result r2 = DebugBuildService.execute(reg, "Teste", "town_hall", false, null, 2L);
        assertTrue(r2.success(), r2.message());
        assertEquals(3, th.getLevel());
    }

    // Bug 6: debugspeed > 1 allows > 4 blocks per physical tick and does not block next-day simulated tick
    @Test
    void debugSpeedNotCappedAtFourBlocksPerPoll() {
        BuilderPace.setDebugMultiplier(5000.0);
        ColonyWorldRegistry reg = new ColonyWorldRegistry(607L);
        ColonySite site = reg.registerNativeVillage("fastville", "Fastville", 0, 64, 0, ColonySpecialization.FARMING);
        NativeVillageDevelopment.seedTownHall(site, 1L);
        ColonistRecord builder = site.getColonists().stream()
                .filter(c -> c.getRole() == WorkerRole.BUILDER)
                .findFirst().orElseThrow();
        builder.setNpcUuid("00000000-0000-0000-0000-000000000001");

        PhysicalBuilderEngine.BuilderWorldAdapter world = new PhysicalBuilderEngine.BuilderWorldAdapter() {
            @Override public boolean isNightTime() { return false; }
            @Override public int getBlockLightLevel(int x, int y, int z) { return 15; }
            @Override public String getBlockId(int x, int y, int z) { return "Empty"; }
            @Override public List<com.hycolonies.core.building.StoredItemEntry> extractAndClearContainer(int x, int y, int z) { return List.of(); }
            @Override public String resolveBlockItemId(String blockId) { return blockId; }
            @Override public boolean breakBlock(int x, int y, int z) { return true; }
            @Override public boolean placeBlueprintBlock(int x, int y, int z, com.hycolonies.core.building.BlueprintMaterial m) { return true; }
        };
        PhysicalBuilderEngine.BuilderNpcMotor motor = new PhysicalBuilderEngine.BuilderNpcMotor() {
            @Override public boolean isBuilderNpcLoaded(ColonySite s, ColonistRecord b) { return true; }
            @Override public boolean moveStepToward(ColonySite s, ColonistRecord b, double tx, double ty, double tz, double step) { return true; }
            @Override public void faceAndSwing(ColonySite s, ColonistRecord b, int bx, int by, int bz, boolean breaking) {}
            @Override public void idleAtSafeSpot(ColonySite s, ColonistRecord b, double sx, double sy, double sz) {}
        };

        PhysicalBuilderEngine.TickResult tr = PhysicalBuilderEngine.tickSite(
                site, 1L, PhysicalBuilderEngine.BuilderLightConfig.defaults(), world, motor, null, 2.0);
        assertTrue(tr.blocksPlaced() > 10, "Expected > 10 blocks placed with debugspeed 5000, got " + tr.blocksPlaced());

        // Marking physically built on day 1 must NOT block simulated tickDaily on day 2
        NativeVillageDevelopment.markPhysicallyBuilt(site, 1L);
        reg.setCurrentDay(2L);
        BuildOrder order = site.getBuildOrderQueue().getActiveOrders().stream().findFirst().orElse(null);
        if (order != null) {
            int before = order.getPlacedBlockIndex();
            NativeVillageDevelopment.tickDaily(reg, site, null);
            assertTrue(order.isCompleted() || order.getPlacedBlockIndex() > before,
                    "Day 2 simulated tick should advance build order even after day 1 physical build");
        }
    }
}
