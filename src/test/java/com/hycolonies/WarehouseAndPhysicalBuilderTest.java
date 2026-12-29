package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildStage;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.building.SoftDecorWhitelist;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.colonist.NightGatheringPlanner;
import com.hycolonies.core.growth.ColonyDevelopmentIndex;
import com.hycolonies.hytale.preview.DisplayDebugBuildingPreviewRenderer;
import com.hypixel.hytale.protocol.packets.player.DisplayDebug;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WarehouseAndPhysicalBuilderTest {

    private static ColonySite createColony(ColonyWorldRegistry reg, String id, int pop) {
        ColonySite site = reg.registerPlayerColony(id, "Colonia " + id, 0, 64, 0, ColonySpecialization.MIXED);
        site.setStage(ColonyStage.THRIVING_COLONY);
        site.getEconomy().setColonists(pop);
        for (Commodity c : Commodity.values()) {
            site.getEconomy().setStock(c, 1000.0);
        }
        ColonistFactory.syncRosterToPopulation(reg.getWorldSeed(), site, 0L);
        return site;
    }

    @Tag("content")
    @Test
    void warehouseBlueprintsScaleChestCountAndCapacityAcrossLevelsAndRenderPreview() {
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        List<BuildingBlueprint> variants = bpReg.getVariants(BuildingType.WAREHOUSE);
        assertEquals(2, variants.size(), "WAREHOUSE must have 2 hand-designed variants");

        ColonyWorldRegistry reg = new ColonyWorldRegistry(101L);
        ColonySite site = createColony(reg, "wh-cap", 4);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 0, 64, 0, 0, false, 0L).building();

        int prevChests = 0;
        for (int lv = 1; lv <= 4; lv++) {
            wh.setLevel(lv);
            int chests = WarehouseStorageService.countWarehouseChests(site);
            assertTrue(chests > prevChests, "Warehouse chest count must strictly grow at level " + lv);
            assertEquals(chests * WarehouseStorageService.SLOTS_PER_CHEST,
                    WarehouseStorageService.totalSlotCapacity(site));
            assertEquals(chests, WarehouseStorageService.getWarehouseChestWorldCoords(site).size());
            prevChests = chests;
        }

        // Verify Warehouse renders cleanly in DisplayDebugBuildingPreviewRenderer
        List<DisplayDebug> packets = DisplayDebugBuildingPreviewRenderer.buildPlacementPackets(
                variants.get(0), 0, 64, 0, 0, false, true, List.of());
        assertFalse(packets.isEmpty(), "Warehouse hologram preview must generate DisplayDebug packets");

        // Verify Warehouse level contributes to ColonyDevelopmentIndex (hidden NPC growth cap)
        wh.setLevel(1);
        double scoreLv1 = ColonyDevelopmentIndex.score(site);
        wh.setLevel(4);
        double scoreLv4 = ColonyDevelopmentIndex.score(site);
        assertTrue(scoreLv4 > scoreLv1, "Warehouse upgrade must contribute to ColonyDevelopmentIndex");
    }

    @Tag("fast")
    @Test
    void playerBlocksAndChestContentsNeverBlockUpgradeAndGoToPendingThenFlushToWarehouse() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(102L);
        ColonySite site = createColony(reg, "pending-flush", 4);

        ColonyBuilding th = BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        th.setLevel(2);
        site.getBuildOrderQueue().getActiveOrderForBuilding(th.getId()).ifPresent(o -> o.setCompleted(true));

        ColonyBuilding house = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 20, 64, 0, 0, false, 0L).building();
        house.setLevel(1);
        site.getBuildOrderQueue().getActiveOrderForBuilding(house.getId()).ifPresent(o -> o.setCompleted(true));

        // Player placed a chest with valuable items + a stone pillar inside the house footprint, NO Warehouse yet!
        Map<String, String> worldBlocks = new HashMap<>();
        worldBlocks.put("16,65,0", "Furniture_Crude_Chest");
        worldBlocks.put("16,65,1", "Rock_Marble_Brick");
        BuildingManager.BlockReader reader = (x, y, z) -> worldBlocks.getOrDefault(x + "," + y + "," + z, "Empty");
        BuildingManager.ContainerReader containerReader = (x, y, z) -> {
            if (x == 16 && y == 65 && z == 0) {
                return List.of(
                        new StoredItemEntry("Weapon_Iron_Sword", 1, "{\"ench\":\"sharp\"}"),
                        new StoredItemEntry("Ore_Gold_Ingot", 48)
                );
            }
            return List.of();
        };

        // Upgrade MUST succeed (never blocked)
        BuildingManager.ActionResult res = BuildingManager.requestUpgrade(
                reg, null, site, house.getId(), 0, reader, containerReader, 1L);
        assertTrue(res.success(), "Upgrade must not be blocked by player chest or blocks");
        assertTrue(res.message().contains("estoque pendente"), "Player must be told items go to pending storage");

        // Advance simulation through CLEAR -> all 51 items (2 blocks + 1 sword + 48 gold) go to pending ledger!
        BuildingManager.tickDailyBuildOrders(site);
        BuildingManager.tickDailyBuildOrders(site);

        assertEquals(0, WarehouseStorageService.totalStoredQuantity(site));
        assertEquals(51, WarehouseStorageService.totalPendingQuantity(site),
                "Every removed block and chest item must be preserved in pending storage");
        assertEquals(2, site.getRemovalLog().size());

        // Now build a Warehouse and complete its order -> pending items must flush automatically!
        BuildingManager.ActionResult whPlaced = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "vault", -20, 64, 0, 0, false, 3L);
        assertTrue(whPlaced.success());
        BuildingManager.completeOrder(site, whPlaced.building(), whPlaced.order());

        assertEquals(0, WarehouseStorageService.totalPendingQuantity(site), "Pending storage must flush into new Warehouse");
        assertEquals(51, WarehouseStorageService.totalStoredQuantity(site), "All 51 items must reach Warehouse");
        boolean swordFound = site.getWarehouseStoredItems().stream()
                .anyMatch(e -> "Weapon_Iron_Sword".equals(e.getItemId()) && "{\"ench\":\"sharp\"}".equals(e.getMetadataJson()));
        assertTrue(swordFound, "Chest item metadata must be preserved intact");

        // Soft decor and player blocks inside a house go to an existing warehouse and do not block the upgrade.
        ColonySite decor = createColony(reg, "decor-scan", 4);
        ColonyBuilding decorHall = BuildingManager.placeBuilding(decor, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        decorHall.setLevel(2);
        decor.getBuildOrderQueue().getActiveOrderForBuilding(decorHall.getId()).ifPresent(o -> o.setCompleted(true));
        ColonyBuilding decorWh = BuildingManager.placeBuilding(decor, BuildingType.WAREHOUSE, "depot", -20, 64, 0, 0, false, 0L).building();
        decorWh.setLevel(1);
        decorWh.setState(ColonyBuilding.State.ACTIVE);
        decor.getBuildOrderQueue().getActiveOrderForBuilding(decorWh.getId()).ifPresent(o -> o.setCompleted(true));
        ColonyBuilding decorHouse = BuildingManager.placeBuilding(decor, BuildingType.HOUSE, "cottage", 20, 64, 0, 0, false, 0L).building();
        decorHouse.setLevel(1);
        decor.getBuildOrderQueue().getActiveOrderForBuilding(decorHouse.getId()).ifPresent(o -> o.setCompleted(true));
        Map<String, String> decorBlocks = new HashMap<>();
        decorBlocks.put("16,65,0", "Rock_Marble_Brick");
        decorBlocks.put("16,64,0", "Soil_Farmland");
        decorBlocks.put("16,65,1", "Wood_Oak_Fence");
        decorBlocks.put("16,65,2", "Furniture_Crude_Lantern");
        decorBlocks.put("16,65,3", "Furniture_Wooden_Bench");
        BuildingManager.BlockReader decorReader = (x, y, z) -> decorBlocks.getOrDefault(x + "," + y + "," + z, "Empty");
        double timberBefore = decor.getEconomy().getStock(Commodity.TIMBER);
        BuildingManager.ActionResult decorRes = BuildingManager.requestUpgrade(reg, null, decor, decorHouse.getId(), 0, decorReader, 1L);
        assertTrue(decorRes.success(), "Player blocks must NOT block upgrade");
        assertEquals(ColonyBuilding.State.UPGRADING, decorHouse.getState());
        assertEquals(5, decorRes.order().getPendingRemovals().size());
        BuildingManager.tickDailyBuildOrders(decor);
        BuildingManager.tickDailyBuildOrders(decor);
        assertEquals(5, WarehouseStorageService.totalStoredQuantity(decor));
        assertEquals(0, WarehouseStorageService.totalPendingQuantity(decor));
        assertEquals(5, decor.getRemovalLog().size());
        assertTrue(decor.getEconomy().getStock(Commodity.TIMBER) <= timberBefore,
                "Soft decor must go to Warehouse, not abstract economy stock");
        assertTrue(SoftDecorWhitelist.isSoftDecor("Furniture_Wooden_Bench"));
        assertFalse(SoftDecorWhitelist.isAllowedInReservedArea("Rock_Marble_Brick"));
    }

    @Tag("fast")
    @Test
    void physicalBuilderBuildsLayerByLayerAndRespectsNightLightRule() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(103L);
        ColonySite site = createColony(reg, "phys-builder", 4);

        ColonyBuilding hut = BuildingManager.placeBuilding(site, BuildingType.BUILDER_HUT, "workshop", 0, 64, 0, 0, false, 0L).building();
        hut.setLevel(1);
        hut.setState(ColonyBuilding.State.ACTIVE);
        site.getBuildOrderQueue().getActiveOrderForBuilding(hut.getId()).ifPresent(o -> o.setCompleted(true));

        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", -20, 64, 0, 0, false, 0L).building();
        wh.setLevel(1);
        wh.setState(ColonyBuilding.State.ACTIVE);
        site.getBuildOrderQueue().getActiveOrderForBuilding(wh.getId()).ifPresent(o -> o.setCompleted(true));

        ColonistRecord builder = site.getColonists().get(0);
        builder.getSkill(ColonistSkill.ADAPTABILITY).setLevel(40);
        builder.getSkill(ColonistSkill.ATHLETICS).setLevel(35);
        assertTrue(BuildingManager.hireWorker(site, hut.getId(), builder.getId()).success());

        // Place a House to build physically
        BuildingManager.ActionResult placed = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", 15, 64, 0, 0, false, 1L);
        assertTrue(placed.success());
        ColonyBuilding house = placed.building();
        BuildOrder order = placed.order();

        // Put a player chest inside the new house footprint
        Map<String, String> blocks = new HashMap<>();
        blocks.put("15,65,0", "Furniture_Crude_Chest");
        Map<String, List<StoredItemEntry>> containers = new HashMap<>();
        containers.put("15,65,0", new ArrayList<>(List.of(new StoredItemEntry("Food_Bread", 12))));

        // Verify layer order of orderedBuildPlan: FRAME -> SOLID -> DECORATE, bottom-up dy
        BuildingBlueprint bp = BlueprintRegistry.getInstance().getBlueprint(BuildingType.HOUSE, "cottage").orElseThrow();
        List<PhysicalBuilderEngine.PlannedBlock> plan = PhysicalBuilderEngine.orderedBuildPlan(house, bp, 1);
        for (int i = 1; i < plan.size(); i++) {
            PhysicalBuilderEngine.PlannedBlock prev = plan.get(i - 1);
            PhysicalBuilderEngine.PlannedBlock cur = plan.get(i);
            assertTrue(prev.stage().getOrder() <= cur.stage().getOrder(), "Build stages must be ordered CLEAR->FRAME->SOLID->DECORATE");
            if (prev.stage() == cur.stage()) {
                assertTrue(prev.dy() <= cur.dy(), "Blocks within a stage must be placed bottom-up (dy ascending)");
            }
        }

        // Mock world & motor
        final boolean[] isNight = {true};
        final int[] lightLevel = {2}; // Too dark at first!
        final boolean[] safeSpotVisited = {false};
        List<BuildStage> observedStages = new ArrayList<>();

        PhysicalBuilderEngine.BuilderWorldAdapter world = new PhysicalBuilderEngine.BuilderWorldAdapter() {
            @Override public boolean isNightTime() { return isNight[0]; }
            @Override public int getBlockLightLevel(int x, int y, int z) { return lightLevel[0]; }
            @Override public String getBlockId(int x, int y, int z) { return blocks.getOrDefault(x + "," + y + "," + z, "Empty"); }
            @Override public List<StoredItemEntry> extractAndClearContainer(int x, int y, int z) {
                List<StoredItemEntry> list = containers.remove(x + "," + y + "," + z);
                return list != null ? list : List.of();
            }
            @Override public String resolveBlockItemId(String blockId) { return blockId; }
            @Override public boolean breakBlock(int x, int y, int z) { blocks.remove(x + "," + y + "," + z); return true; }
            @Override public boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material) {
                blocks.put(x + "," + y + "," + z, material.name());
                return true;
            }
        };

        PhysicalBuilderEngine.BuilderNpcMotor motor = new PhysicalBuilderEngine.BuilderNpcMotor() {
            @Override public boolean isBuilderNpcLoaded(ColonySite s, ColonistRecord b) { return true; }
            @Override public boolean moveStepToward(ColonySite s, ColonistRecord b, double tx, double ty, double tz, double step) { return true; }
            @Override public void faceAndSwing(ColonySite s, ColonistRecord b, int bx, int by, int bz, boolean breaking) {}
            @Override public void idleAtSafeSpot(ColonySite s, ColonistRecord b, double sx, double sy, double sz) { safeSpotVisited[0] = true; }
        };

        PhysicalBuilderEngine.BuilderLightConfig lightCfg = new PhysicalBuilderEngine.BuilderLightConfig(true, 6);

        // 1. Night & dark (light=2 < 6) -> Builder pauses safely!
        PhysicalBuilderEngine.TickResult darkTick = PhysicalBuilderEngine.tickSite(site, 1L, lightCfg, world, motor, null);
        assertEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, darkTick.status());
        assertTrue(order.isPausedForDarkness());
        assertTrue(safeSpotVisited[0], "Builder must move to safe spot when too dark");

        // 2. Player places torches/lanterns (light=10 >= 6) -> Builder resumes working at night!
        lightLevel[0] = 10;
        int guard = 0;
        while (!order.isCompleted() && guard++ < 500) {
            PhysicalBuilderEngine.TickResult tr = PhysicalBuilderEngine.tickSite(site, 1L, lightCfg, world, motor, null);
            assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, tr.status());
            if (observedStages.isEmpty() || observedStages.get(observedStages.size() - 1) != order.getStage()) {
                observedStages.add(order.getStage());
            }
        }

        assertTrue(order.isCompleted(), "Physical Builder must complete the order while lit at night");
        assertEquals(1, house.getLevel());
        assertEquals(13, WarehouseStorageService.totalStoredQuantity(site),
                "Cleared chest block (1) + its bread contents (12) must all be in Warehouse");
        assertTrue(observedStages.contains(BuildStage.FRAME));
        assertTrue(observedStages.contains(BuildStage.SOLID));
        assertTrue(observedStages.contains(BuildStage.DECORATE));
        assertTrue(observedStages.contains(BuildStage.COMPLETE));

        // Optional night-light rule: Town Hall never pauses; default config lets houses work at night.
        ColonySite hallSite = createColony(reg, "night-hall", 4);
        BuildingManager.placeBuilding(hallSite, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L);
        PhysicalBuilderEngine.BuilderLightConfig requiresLight = new PhysicalBuilderEngine.BuilderLightConfig(true, 6, true);
        lightLevel[0] = 2;
        PhysicalBuilderEngine.TickResult th = PhysicalBuilderEngine.tickSite(hallSite, 1L, requiresLight, world, motor, null);
        assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, th.status(), "Town Hall always continues at night");

        ColonySite houseSite = createColony(reg, "night-house", 4);
        BuildingManager.placeBuilding(houseSite, BuildingType.HOUSE, "cottage", 0, 64, 0, 0, false, 0L);
        PhysicalBuilderEngine.TickResult darkHouse = PhysicalBuilderEngine.tickSite(houseSite, 1L, requiresLight, world, motor, null);
        assertEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, darkHouse.status());
        PhysicalBuilderEngine.TickResult defaultHouse = PhysicalBuilderEngine.tickSite(houseSite, 1L,
                PhysicalBuilderEngine.BuilderLightConfig.defaults(), world, motor, null);
        assertNotEquals(PhysicalBuilderEngine.TickStatus.PAUSED_DARKNESS, defaultHouse.status());
    }

    @Tag("fast")
    @Test
    void simulationFallbackRunsWhenBuilderNotLoadedAndScalesForRecordedLights() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(104L);
        ColonySite unlitSite = createColony(reg, "sim-unlit", 2);
        ColonySite litSite = createColony(reg, "sim-lit", 2);
        litSite.setRecordedLightSources(3);

        BuildingManager.ActionResult pUnlit = BuildingManager.placeBuilding(unlitSite, BuildingType.HOUSE, "cottage", 0, 64, 0, 0, false, 0L);
        BuildingManager.ActionResult pLit = BuildingManager.placeBuilding(litSite, BuildingType.HOUSE, "cottage", 0, 64, 0, 0, false, 0L);

        // When NPC is not loaded, physical tick returns BUILDER_NOT_LOADED
        PhysicalBuilderEngine.BuilderNpcMotor unloadedMotor = new PhysicalBuilderEngine.BuilderNpcMotor() {
            @Override public boolean isBuilderNpcLoaded(ColonySite s, ColonistRecord b) { return false; }
            @Override public boolean moveStepToward(ColonySite s, ColonistRecord b, double tx, double ty, double tz, double step) { return false; }
            @Override public void faceAndSwing(ColonySite s, ColonistRecord b, int bx, int by, int bz, boolean breaking) {}
            @Override public void idleAtSafeSpot(ColonySite s, ColonistRecord b, double sx, double sy, double sz) {}
        };
        PhysicalBuilderEngine.BuilderWorldAdapter dummyWorld = new PhysicalBuilderEngine.BuilderWorldAdapter() {
            @Override public boolean isNightTime() { return false; }
            @Override public int getBlockLightLevel(int x, int y, int z) { return 0; }
            @Override public String getBlockId(int x, int y, int z) { return "Empty"; }
            @Override public List<StoredItemEntry> extractAndClearContainer(int x, int y, int z) { return List.of(); }
            @Override public String resolveBlockItemId(String blockId) { return blockId; }
            @Override public boolean breakBlock(int x, int y, int z) { return true; }
            @Override public boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material) { return true; }
        };
        assertEquals(PhysicalBuilderEngine.TickStatus.BUILDER_NOT_LOADED,
                PhysicalBuilderEngine.tickSite(unlitSite, 1L, null, dummyWorld, unloadedMotor, null).status());

        // Daily simulation fallback progresses faster on lit site than unlit site
        BuildingManager.tickDailyBuildOrders(unlitSite);
        BuildingManager.tickDailyBuildOrders(litSite);
        assertTrue(pLit.order().getOverallProgress() > pUnlit.order().getOverallProgress(),
                "Lit site must progress faster in simulation than unlit site");
    }

    @Tag("fast")
    @Test
    void nightGatheringPrefersChairsThenStumpsThenConcentricRingsAndExcludesGuardsAndActiveBuilder() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(105L);
        ColonySite site = createColony(reg, "campfire-gather", 16);

        // Normalize all colonists to FARMER first, then assign 1 guard and 1 active builder
        for (ColonistRecord c : site.getColonists()) {
            c.setRole(WorkerRole.FARMER);
        }
        ColonistRecord guard = site.getColonists().get(0);
        guard.setRole(WorkerRole.GUARD);
        ColonistRecord activeBuilder = site.getColonists().get(1);
        activeBuilder.setRole(WorkerRole.BUILDER);

        List<NightGatheringPlanner.SeatCandidate> seats = List.of(
                new NightGatheringPlanner.SeatCandidate(12, 65, 10, NightGatheringPlanner.SeatKind.STUMP_OR_LOG, "Wood_Oak_Trunk"),
                new NightGatheringPlanner.SeatCandidate(8, 65, 10, NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, "Furniture_Wooden_Bench"),
                new NightGatheringPlanner.SeatCandidate(10, 65, 12, NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, "Furniture_Oak_Chair")
        );

        List<NightGatheringPlanner.GatheringSlot> slots = NightGatheringPlanner.planGathering(
                site, 10, 65, 10, seats, Set.of(activeBuilder.getId()), 1.8, 4);

        int expectedGathering = site.getColonists().size() - 2;
        assertTrue(expectedGathering >= 14);
        assertEquals(expectedGathering, slots.size());
        assertTrue(slots.stream().noneMatch(s -> s.colonistId().equals(guard.getId())), "Guards must stay at posts");
        assertTrue(slots.stream().noneMatch(s -> s.colonistId().equals(activeBuilder.getId())), "Working Builder must stay on lit site");

        // First 2 slots MUST be CHAIR_OR_BENCH, 3rd MUST be STUMP_OR_LOG, rest GROUND_RING across concentric rings
        assertEquals(NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, slots.get(0).seatKind());
        assertEquals(NightGatheringPlanner.SeatKind.CHAIR_OR_BENCH, slots.get(1).seatKind());
        assertEquals(NightGatheringPlanner.SeatKind.STUMP_OR_LOG, slots.get(2).seatKind());
        assertEquals(NightGatheringPlanner.SeatKind.GROUND_RING, slots.get(3).seatKind());

        // Verify concentric rings: ring 1 has > 4 slots and ring 2 is used for overflow
        long ring1Count = slots.stream().filter(s -> s.ringIndex() == 1).count();
        long ring2Count = slots.stream().filter(s -> s.ringIndex() == 2).count();
        assertTrue(ring1Count >= 6, "Ring 1 must use circular spacing (>4 cardinal sides)");
        assertTrue(ring2Count > 0, "Overflow colonists must sit in concentric ring 2");

        // Verify every slot faces the campfire
        for (NightGatheringPlanner.GatheringSlot s : slots) {
            float expectedYaw = NightGatheringPlanner.yawFacing(s.x(), s.z(), 10.5, 10.5);
            assertEquals(expectedYaw, s.yawRadians(), 1e-4f);
        }
    }

    @Tag("fast")
    @Test
    void persistenceRoundTripPreservesWarehousePendingStorageAndRemovalLog() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(106L);
        ColonySite site = createColony(reg, "persist-wh", 2);
        WarehouseStorageService.recordRemovedBlockAndStore(
                site, 5L, null, 1, 65, 2, "Furniture_Crude_Chest", "Furniture_Crude_Chest",
                List.of(new StoredItemEntry("Ore_Iron_Ingot", 16)), null);
        site.setNightGatheringActive(true);

        String json = ColonyPersistenceCodec.toJson(reg);
        ColonyWorldRegistry reloaded = ColonyPersistenceCodec.fromJson(json);
        ColonySite rSite = reloaded.findSite("persist-wh").orElseThrow();

        assertEquals(17, WarehouseStorageService.totalPendingQuantity(rSite));
        assertEquals(1, rSite.getRemovalLog().size());
        assertTrue(rSite.isNightGatheringActive());
    }
}
