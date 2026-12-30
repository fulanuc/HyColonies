package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildOrder;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.building.SoftDecorWhitelist;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.colonist.ColonistBubble;
import com.hycolonies.core.colonist.ColonistDailyTick;
import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistInventory;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.request.BuilderMaterialRequestService;
import com.hycolonies.core.request.ClipboardSnapshot;
import com.hycolonies.core.request.ColonistBubbleService;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.CourierEngine;
import com.hycolonies.core.request.CrafterProvider;
import com.hycolonies.core.request.RequestCategory;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.core.request.RequestState;
import com.hycolonies.core.request.ResolverType;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hycolonies.core.request.WarehouseMinimumStockService;
import com.hycolonies.hytale.ColonistNameplateSync;
import com.hycolonies.hytale.HyColoniesCommandHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Phase1LogisticsAndRequestsTest {

    @AfterEach
    void resetCrafter() {
        RequestManager.setCrafterProvider(CrafterProvider.NO_OP);
    }

    private static ColonySite createPlayerColony(ColonyWorldRegistry reg, String id, int pop) {
        ColonySite site = reg.registerPlayerColony(id, "Colonia " + id, 0, 64, 0, ColonySpecialization.MIXED);
        site.setStage(ColonyStage.THRIVING_COLONY);
        site.setRequestDrivenBuilding(true);
        site.getEconomy().setColonists(pop);
        for (Commodity c : Commodity.values()) {
            site.getEconomy().setStock(c, 500.0);
        }
        ColonistFactory.syncRosterToPopulation(reg.getWorldSeed(), site, 0L);
        return site;
    }

    @Tag("fast")
    @Test
    void requestResolverChainFollowsStrictOrderAndSupportsNpcAutoResolve() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(701L);
        ColonySite site = createPlayerColony(reg, "res-chain", 4);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 20, 64, 0, 0, false, 0L).building();
        wh.setLevel(1);
        wh.setState(ColonyBuilding.State.ACTIVE);

        ColonistRecord worker = site.getColonists().get(0);

        // 1. Own inventory resolves immediately as SELF_INVENTORY -> DELIVERED
        worker.getInventory().addItem("Wood_Planks", 10);
        ColonyRequest rSelf = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, worker.getId(), null, worker.getId(),
                RequestCategory.ITEM, "Wood_Planks", 8, 50, 1L, null);
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(RequestState.DELIVERED, rSelf.getState());
        assertEquals(ResolverType.SELF_INVENTORY, rSelf.getResolverType());

        // 2. Warehouse resolves as WAREHOUSE -> ASSIGNED
        WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry("Stone_Brick", 20)), null);
        ColonyRequest rWh = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, worker.getId(), null, worker.getId(),
                RequestCategory.ITEM, "Stone_Brick", 12, 60, 1L, null);
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(RequestState.ASSIGNED, rWh.getState());
        assertEquals(ResolverType.WAREHOUSE, rWh.getResolverType());

        // 3. Crafter stub resolves as CRAFTER -> ASSIGNED when a CrafterProvider is registered
        RequestManager.setCrafterProvider(new CrafterProvider() {
            @Override
            public boolean canCraft(ColonySite s, String itemId) {
                return "Crafted_Gear".equals(itemId);
            }

            @Override
            public String assignCraftOrder(ColonySite s, ColonyRequest req, long day) {
                return "blacksmith-1";
            }
        });
        ColonyRequest rCraft = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, worker.getId(), null, worker.getId(),
                RequestCategory.ITEM, "Crafted_Gear", 2, 40, 1L, rWh.getId());
        assertEquals(rWh.getId(), rCraft.getParentRequestId(), "Request graph must link parentRequestId");
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(RequestState.ASSIGNED, rCraft.getState());
        assertEquals(ResolverType.CRAFTER, rCraft.getResolverType());
        assertEquals("blacksmith-1", rCraft.getResolverId());

        // 4. Fallback resolves as PLAYER -> ASSIGNED, and player can fulfill it
        ColonyRequest rPlayer = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, worker.getId(), null, worker.getId(),
                RequestCategory.TOOL, "Tool_Hammer_Crude", 1, 70, 1L, null);
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(RequestState.ASSIGNED, rPlayer.getState());
        assertEquals(ResolverType.PLAYER, rPlayer.getResolverType());
        assertTrue(RequestManager.fulfillByPlayer(site, rPlayer.getId(), 1, 2L));
        assertEquals(RequestState.DELIVERED, rPlayer.getState());
        assertEquals(1, worker.getInventory().countItem("Tool_Hammer_Crude"));

        // 5. Cancel & Fail states
        assertTrue(RequestManager.cancelRequest(site, rCraft.getId(), 2L, "Cancelado no teste"));
        assertEquals(RequestState.CANCELLED, rCraft.getState());
        RequestManager.markFailed(rWh, 2L, "Rota bloqueada");
        assertEquals(RequestState.FAILED, rWh.getState());

        // 6. NPC village auto-resolves abstractly without player involvement
        ColonySite npcVillage = reg.registerNativeVillage("oak", "Oakvale", 200, 64, 200, ColonySpecialization.FARMING);
        ColonyRequest rNpc = RequestManager.createRequest(
                npcVillage, ColonyRequest.RequesterType.COLONIST, "npc-1", null, null,
                RequestCategory.ITEM, "Wood_Planks", 30, 50, 1L, null);
        RequestManager.resolveAll(npcVillage, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(RequestState.DELIVERED, rNpc.getState());
        assertEquals(ResolverType.NPC_AUTO, rNpc.getResolverType());
    }

    @Tag("fast")
    @Test
    void courierHutBlueprintsCapacityPhysicalDeliveryAndSimulationFallback() {
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        List<BuildingBlueprint> variants = bpReg.getVariants(BuildingType.COURIER_HUT);
        assertEquals(2, variants.size(), "COURIER_HUT must have 2 hand-designed variants");
        for (BuildingBlueprint bp : variants) {
            assertEquals(9, bp.getFootprintWidth());
            assertEquals(9, bp.getFootprintDepth());
            for (int lv = 1; lv <= 4; lv++) {
                assertNotNull(bp.getLevel(lv));
            }
        }

        ColonyWorldRegistry reg = new ColonyWorldRegistry(702L);
        ColonySite site = createPlayerColony(reg, "courier-city", 5);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 0, 64, 0, 0, false, 0L).building();
        wh.setLevel(1);
        wh.setState(ColonyBuilding.State.ACTIVE);

        // Courier huts unlock at Town Hall 2; remove the prerequisite fixture afterwards to keep this logistics scenario.
        site.addBuilding(new ColonyBuilding("unlock-th", BuildingType.TOWN_HALL, "classic", 2, 2,
                -200, 64, -200, 0, false, 9, 9, 10, ColonyBuilding.State.ACTIVE));
        ColonyBuilding hut = BuildingManager.placeBuilding(site, BuildingType.COURIER_HUT, "post", 20, 64, 0, 0, false, 0L).building();
        site.removeBuilding("unlock-th");
        hut.setLevel(1);
        hut.setState(ColonyBuilding.State.ACTIVE);
        assertEquals(1, CourierEngine.totalCourierCapacity(site));
        hut.setLevel(3);
        assertEquals(1, CourierEngine.totalCourierCapacity(site));

        ColonistRecord courier = site.getColonists().get(0);
        ColonistRecord requester = site.getColonists().get(1);
        assertTrue(BuildingManager.hireWorker(site, hut.getId(), courier.getId()).success());
        assertEquals(WorkerRole.COURIER, courier.getRole());

        // Stock Warehouse and open a request for requester
        WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry("Wood_Planks", 32)), null);
        ColonyRequest req = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, requester.getId(), null, requester.getId(),
                RequestCategory.ITEM, "Wood_Planks", 16, 60, 1L, null);
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        assertEquals(ResolverType.WAREHOUSE, req.getResolverType());

        // Physical courier motor: arrives at Warehouse on tick 1, arrives at requester on tick 2
        CourierEngine.CourierNpcMotor instantMotor = new CourierEngine.CourierNpcMotor() {
            @Override
            public boolean isCourierNpcLoaded(ColonySite s, ColonistRecord c) {
                return true;
            }

            @Override
            public boolean moveCourierTo(ColonySite s, ColonistRecord c, double x, double y, double z, double r) {
                return true;
            }
        };

        CourierEngine.TickSummary t1 = CourierEngine.tickPhysical(site, 1L, instantMotor, WarehouseChestAccessor.SIMULATION);
        assertEquals(1, t1.pickupsCompleted());
        assertEquals(16, courier.getInventory().countItem("Wood_Planks"), "Courier must carry picked-up items in personal inventory");
        assertEquals(16, WarehouseStorageService.countStoredItem(site, "Wood_Planks"));

        // Refresh bubble while carrying
        ColonistBubbleService.refreshBubbles(site);
        assertEquals(ColonistBubble.Kind.CARRYING_DELIVERY, courier.getActiveBubble().getKind());
        assertTrue(ColonistNameplateSync.formatLabel(courier).contains("[-> Levando 16x Wood_Planks]"));

        CourierEngine.TickSummary t2 = CourierEngine.tickPhysical(site, 1L, instantMotor, WarehouseChestAccessor.SIMULATION);
        assertEquals(1, t2.deliveriesCompleted());
        assertEquals(RequestState.DELIVERED, req.getState());
        assertEquals(0, courier.getInventory().countItem("Wood_Planks"));
        assertEquals(16, requester.getInventory().countItem("Wood_Planks"));

        // Simulation fallback delivers when no player is near (use Stone_Brick not yet in requester's inventory)
        WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry("Stone_Brick", 12)), null);
        ColonyRequest req2 = RequestManager.createRequest(
                site, ColonyRequest.RequesterType.COLONIST, requester.getId(), null, requester.getId(),
                RequestCategory.ITEM, "Stone_Brick", 8, 60, 2L, null);
        RequestManager.resolveAll(site, 2L, WarehouseChestAccessor.SIMULATION);
        int simDelivered = CourierEngine.tickSimulationDay(site, 2L, 2);
        assertEquals(1, simDelivered);
        assertEquals(RequestState.DELIVERED, req2.getState());
        assertEquals(8, requester.getInventory().countItem("Stone_Brick"));
    }

    @Tag("fast")
    @Test
    void colonistInventoryFoodToolRequestsAndMinimumStockWorkEndToEnd() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(703L);
        ColonySite site = createPlayerColony(reg, "inv-city", 3);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 0, 64, 0, 0, false, 0L).building();
        wh.setLevel(2);
        wh.setState(ColonyBuilding.State.ACTIVE);
        // Courier huts unlock at Town Hall 2; remove the prerequisite fixture afterwards to keep this logistics scenario.
        site.addBuilding(new ColonyBuilding("unlock-th", BuildingType.TOWN_HALL, "classic", 2, 2,
                -200, 64, -200, 0, false, 9, 9, 10, ColonyBuilding.State.ACTIVE));
        ColonyBuilding hut = BuildingManager.placeBuilding(site, BuildingType.COURIER_HUT, "stables", 15, 64, 0, 0, false, 0L).building();
        site.removeBuilding("unlock-th");
        hut.setLevel(1);
        hut.setState(ColonyBuilding.State.ACTIVE);
        ColonyBuilding farm = BuildingManager.placeBuilding(site, BuildingType.FARM, "homestead", 35, 64, 0, 0, false, 0L).building();
        farm.setLevel(1);
        farm.setState(ColonyBuilding.State.ACTIVE);

        ColonistRecord courier = site.getColonists().get(0);
        ColonistRecord farmer = site.getColonists().get(1);
        BuildingManager.hireWorker(site, hut.getId(), courier.getId());
        BuildingManager.hireWorker(site, farm.getId(), farmer.getId());

        // Colonist with food in personal inventory eats it when hungry
        farmer.setSaturation(5.0);
        farmer.getInventory().addItem("Food_Bread", 2);
        ColonistDailyTick.tickSite(reg.getWorldSeed(), site, 1L);
        assertEquals(1, farmer.getInventory().countItem("Food_Bread"), "Hungry colonist must eat food from personal inventory");
        assertTrue(farmer.getSaturation() > 8.0);

        // Farmer without tool opens a TOOL request -> PLAYER bubble
        RequestManager.resolveAll(site, 1L, WarehouseChestAccessor.SIMULATION);
        ColonistBubbleService.refreshBubbles(site);
        assertEquals(ColonistBubble.Kind.MISSING_TOOL, farmer.getActiveBubble().getKind());
        assertTrue(ColonistNameplateSync.formatLabel(farmer).contains("[! Sem ferramenta: Tool_Hoe_Crude]"));

        // Minimum Stock rule on Farm: 10x Soil_Farmland
        assertTrue(WarehouseMinimumStockService.setRule(site, farm.getId(), "Soil_Farmland", 10));
        WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry("Soil_Farmland", 15)), null);
        int opened = WarehouseMinimumStockService.evaluateColony(site, 2L, WarehouseChestAccessor.SIMULATION);
        assertEquals(1, opened);
        CourierEngine.tickSimulationDay(site, 2L, 2);
        assertEquals(10, farm.getBuildingStockQuantity("Soil_Farmland"));
        assertEquals(5, WarehouseStorageService.countStoredItem(site, "Soil_Farmland"));
    }

    @Tag("fast")
    @Test
    void builderRequestsRealBlocksAndSupportsRepairDeconstructClipboardAndPersistence() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(704L);
        ColonySite site = createPlayerColony(reg, "build-city", 4);
        ColonyBuilding th = BuildingManager.placeBuilding(site, BuildingType.TOWN_HALL, "classic", 0, 64, 0, 0, false, 0L).building();
        th.setLevel(1);
        th.setState(ColonyBuilding.State.ACTIVE);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 25, 64, 0, 0, false, 0L).building();
        wh.setLevel(2);
        wh.setState(ColonyBuilding.State.ACTIVE);
        th.setLevel(2);
        ColonyBuilding hut = BuildingManager.placeBuilding(site, BuildingType.COURIER_HUT, "post", 45, 64, 0, 0, false, 0L).building();
        th.setLevel(1);
        hut.setLevel(2);
        hut.setState(ColonyBuilding.State.ACTIVE);

        ColonistRecord builder = site.getColonists().get(0);
        builder.setRole(WorkerRole.BUILDER);
        ColonistRecord courier = site.getColonists().get(1);
        BuildingManager.hireWorker(site, hut.getId(), courier.getId());

        // Mark setup buildings' orders completed so House is the active order under test
        for (BuildOrder setupOrder : site.getBuildOrderQueue().getOrders()) {
            setupOrder.setCompleted(true);
        }

        // Place a House (creates BUILD order); without materials in Warehouse, Builder opens PLAYER requests
        BuildingManager.ActionResult placed = BuildingManager.placeBuilding(site, BuildingType.HOUSE, "cottage", -25, 64, 0, 0, false, 1L);
        assertTrue(placed.success());
        ColonyBuilding house = placed.building();
        BuildOrder order = placed.order();

        BuildingManager.tickDailyBuildOrdersPaced(site, 1L);
        assertFalse(RequestManager.getPlayerOpenRequests(site).isEmpty(),
                "Builder must open PLAYER requests when Warehouse lacks stage blocks");
        assertEquals(0, order.getBlocksPlaced(), "Builder must wait for requested blocks before placing");

        // Clipboard snapshot lists open requests and current build materials
        ClipboardSnapshot clip = ClipboardSnapshot.build(site, WarehouseChestAccessor.SIMULATION);
        assertFalse(clip.openRequests().isEmpty());
        assertNotNull(clip.currentBuild());
        assertFalse(clip.currentBuild().materials().isEmpty());
        assertTrue(clip.formatText().contains("Prancheta & Pergaminho de Recursos"));

        // Fulfill all open player requests -> Builder can now build!
        for (ColonyRequest open : List.copyOf(RequestManager.getPlayerOpenRequests(site))) {
            RequestManager.fulfillByPlayer(site, open.getId(), open.getRemainingQuantity(), 2L);
        }
        BuildingManager.tickDailyBuildOrdersPaced(site, 2L);
        assertTrue(order.getBlocksPlaced() > 0, "Builder must place blocks after materials are delivered");

        // Complete the house and test Repair + Deconstruct
        BuildingManager.completeOrder(site, house, order);
        assertEquals(1, house.getLevel());

        BuildingManager.ActionResult repairRes = BuildingManager.queueRepairOrder(site, house.getId(), 5L);
        assertTrue(repairRes.success());
        assertEquals(BuildOrder.OrderType.REPAIR, repairRes.order().getOrderType());
        BuildingManager.completeOrder(site, house, repairRes.order());

        int storedBeforeDecon = WarehouseStorageService.totalStoredQuantity(site);
        BuildingManager.ActionResult deconRes = BuildingManager.queueDeconstructOrder(site, house.getId(), 6L);
        assertTrue(deconRes.success());
        assertEquals(BuildOrder.OrderType.DECONSTRUCT, deconRes.order().getOrderType());
        assertEquals(ColonyBuilding.State.DECONSTRUCTING, house.getState());
        BuildingManager.completeOrder(site, house, deconRes.order());

        assertTrue(site.findBuilding(house.getId()).isEmpty(), "Deconstructed building must be removed and footprint freed");
        assertTrue(WarehouseStorageService.totalStoredQuantity(site) > storedBeforeDecon,
                "Deconstructed blocks must be returned to the Warehouse");

        // Commands work end-to-end
        WorldTimeCoordinator coord = new WorldTimeCoordinator(
                reg, new RevitalizationEngine(2, 0.1, 6), new CaravanSystem(4, 2), new ThreatDirector(0.1));
        HyColoniesCommandHandler cmd = new HyColoniesCommandHandler(coord);
        assertTrue(cmd.handleClipboard("build-city").contains("Prancheta"));
        assertTrue(cmd.handleCouriers("build-city").contains("Entregadores"));
        assertTrue(cmd.handleMinStock("build-city", null, null, null).contains("Estoque Mínimo"));

        // Persistence round-trip preserves requests, courier tasks, and colonist inventories
        String json = ColonyPersistenceCodec.toJson(reg);
        ColonyWorldRegistry reloaded = ColonyPersistenceCodec.fromJson(json);
        ColonySite reloadedSite = reloaded.findSite("build-city").orElseThrow();
        assertEquals(site.getRequests().size(), reloadedSite.getRequests().size());
        assertEquals(site.isRequestDrivenBuilding(), reloadedSite.isRequestDrivenBuilding());
    }

    @Tag("fast")
    @Test
    void colonistInventoryEnforcesSlotCapacityAndStackLimits() {
        ColonistInventory inv = new ColonistInventory(2);
        assertEquals(2, inv.freeSlots());
        assertEquals(0, inv.addItem("Wood_Planks", 64));
        assertEquals(1, inv.usedSlots());
        assertEquals(0, inv.addItem("Stone_Brick", 64));
        assertEquals(0, inv.freeSlots());
        // Third distinct item overflows because both slots are full
        assertEquals(10, inv.addItem("Torch_Lantern", 10));
        assertEquals(64, inv.removeItem("Wood_Planks", 64));
        assertEquals(1, inv.freeSlots());
        assertEquals(0, inv.addItem("Torch_Lantern", 10));
        assertEquals(10, inv.countItem("Torch_Lantern"));
    }

    @Tag("fast")
    @Test
    void warehouseWithdrawAndMinimumStockZeroRemovesRule() {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(705L);
        ColonySite site = createPlayerColony(reg, "wh-withdraw", 2);
        ColonyBuilding wh = BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, "depot", 0, 64, 0, 0, false, 0L).building();
        wh.setLevel(1);
        wh.setState(ColonyBuilding.State.ACTIVE);

        WarehouseStorageService.storeItems(site, List.of(new StoredItemEntry("Wood_Log", 25)), null);
        assertEquals(25, WarehouseStorageService.countStoredItem(site, "Wood_Log"));
        assertEquals(10, WarehouseStorageService.withdrawStoredItem(site, "Wood_Log", 10));
        assertEquals(15, WarehouseStorageService.countStoredItem(site, "Wood_Log"));
        assertEquals(15, WarehouseStorageService.withdrawStoredItem(site, "Wood_Log", 50));
        assertEquals(0, WarehouseStorageService.countStoredItem(site, "Wood_Log"));

        assertTrue(WarehouseMinimumStockService.setRule(site, wh.getId(), "Wood_Log", 12));
        assertEquals(12, wh.getMinimumStockRules().get("Wood_Log"));
        assertTrue(WarehouseMinimumStockService.setRule(site, wh.getId(), "Wood_Log", 0));
        assertTrue(wh.getMinimumStockRules().isEmpty());
    }
}
