package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.colonist.ColonistDailyTick;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.farming.FarmPlotState;
import com.hycolonies.core.farming.FarmerEngine;
import com.hycolonies.core.request.WarehouseChestAccessor;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FarmerProductionTest {

    static final class FakeWorld implements FarmerEngine.FarmWorldAdapter {
        final Map<String, String> blocks = new HashMap<>();
        final Map<String, String> states = new HashMap<>();
        boolean arrived = true;

        static String k(int x, int y, int z) { return x + "," + y + "," + z; }

        @Override public String getBlockId(int x, int y, int z) { return blocks.getOrDefault(k(x, y, z), "Empty"); }
        @Override public boolean setBlock(int x, int y, int z, String id) { blocks.put(k(x, y, z), id); return true; }
        @Override public boolean setBlockState(int x, int y, int z, String s) { states.put(k(x, y, z), s); return true; }
        @Override public boolean isFarmerNpcLoaded(ColonySite site, ColonistRecord farmer) { return true; }
        @Override public boolean moveFarmerTo(ColonySite site, ColonistRecord f, double x, double y, double z, double r) { return arrived; }
        @Override public void faceAndSwing(ColonySite site, ColonistRecord f, int x, int y, int z) { }
    }

    static ColonyWorldRegistry lastReg;

    private static ColonySite colonyWithFarm(int farmLevel) {
        ColonyWorldRegistry reg = new ColonyWorldRegistry(77L);
        lastReg = reg;
        ColonySite site = reg.registerPlayerColony("fazenda", "Fazenda", 0, 64, 0, ColonySpecialization.FARMING);
        ColonyBuilding farm = BuildingManager.placeBuilding(site, BuildingType.FARM, null, 0, 64, 0, 0, false, 0L).building();
        farm.setLevel(farmLevel);
        site.getColonists().get(0).setRole(WorkerRole.FARMER);
        BuildingManager.placeBuilding(site, BuildingType.WAREHOUSE, null, 40, 64, 40, 0, false, 0L).building().setLevel(1);
        return site;
    }

    private static Set<String> load(String res) throws Exception {
        Set<String> ids = new HashSet<>();
        try (InputStream in = FarmerProductionTest.class.getResourceAsStream(res)) {
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String l;
            while ((l = r.readLine()) != null) ids.add(l.trim());
        }
        return ids;
    }

    @Tag("content")
    @Test
    void cropSoilAndFoodIdsExistInVanillaCatalogs() throws Exception {
        Set<String> blocks = load("/vanilla_block_ids_0.8.3.txt");
        Set<String> items = load("/vanilla_item_ids_0.8.3.txt");
        assertTrue(blocks.contains(FarmerEngine.SOIL_BLOCK_ID));
        assertTrue(blocks.contains(FarmerEngine.CROP_BLOCK_ID));
        assertTrue(items.contains(FarmerEngine.WHEAT_ITEM_ID));
        assertTrue(items.contains(FarmerEngine.BREAD_ITEM_ID));
    }

    @Tag("fast")
    @Test
    void plotsComeFromFarmlandCellsOfFarmBlueprint() {
        ColonySite site = colonyWithFarm(1);
        FarmerEngine.syncPlots(site);
        assertFalse(site.getFarmPlots().isEmpty(), "farm level 1 blueprint has FARMLAND cells");
        int lvl1 = site.getFarmPlots().size();
        site.getBuildings().stream().filter(b -> b.getType() == BuildingType.FARM).forEach(b -> b.setLevel(3));
        FarmerEngine.syncPlots(site);
        assertTrue(site.getFarmPlots().size() > lvl1, "higher farm level has more plots");
    }

    @Tag("fast")
    @Test
    void farmerPlantsGrowsHarvestsAndDepositsRealFood() {
        ColonySite site = colonyWithFarm(1);
        FakeWorld world = new FakeWorld();
        ColonistRecord farmer = site.getColonists().get(0);

        FarmerEngine.tickPhysical(site, 1L, 5.0, world, WarehouseChestAccessor.SIMULATION);
        assertTrue(site.getFarmPlots().stream().anyMatch(p -> p.getStage() == FarmPlotState.Stage.GROWING), "planted");
        FarmPlotState p0 = site.getFarmPlots().get(0);
        assertEquals(FarmerEngine.CROP_BLOCK_ID, world.getBlockId(p0.getX(), p0.getY() + 1, p0.getZ()));
        assertEquals(FarmerEngine.SOIL_BLOCK_ID, world.getBlockId(p0.getX(), p0.getY(), p0.getZ()));

        for (int i = 0; i < 80; i++) {
            FarmerEngine.tickPhysical(site, 1L, 5.0, world, WarehouseChestAccessor.SIMULATION);
        }
        int bread = WarehouseStorageService.countStoredItem(site, FarmerEngine.BREAD_ITEM_ID);
        int wheat = WarehouseStorageService.countStoredItem(site, FarmerEngine.WHEAT_ITEM_ID);
        int carried = farmer.getInventory().countItem(FarmerEngine.BREAD_ITEM_ID) + farmer.getInventory().countItem(FarmerEngine.WHEAT_ITEM_ID);
        assertTrue(bread + wheat + carried > 0, "harvest produced real items");
        assertTrue(site.getFarmPlots().stream().mapToLong(FarmPlotState::getHarvests).sum() > 0);
    }

    @Tag("fast")
    @Test
    void yieldAndGrowthScaleWithLevelAndSkill() {
        ColonySite a = colonyWithFarm(1);
        ColonySite b = colonyWithFarm(4);
        ColonyBuilding fa = a.getBuildings().get(0);
        ColonyBuilding fb = b.getBuildings().get(0);
        ColonistRecord ca = a.getColonists().get(0);
        ColonistRecord cb = b.getColonists().get(0);
        assertTrue(FarmerEngine.wheatYield(fb, cb) > FarmerEngine.wheatYield(fa, ca));
        assertTrue(FarmerEngine.breadYield(fb, cb) >= FarmerEngine.breadYield(fa, ca));
        assertTrue(FarmerEngine.growthMultiplier(fb, cb) > FarmerEngine.growthMultiplier(fa, ca));
    }

    @Tag("fast")
    @Test
    void hungryColonistEatsRealBreadFromWarehouseBeforeAbstractStock() {
        ColonySite site = colonyWithFarm(1);
        WarehouseStorageService.storeItems(site, java.util.List.of(new StoredItemEntry(FarmerEngine.BREAD_ITEM_ID, 3)), null);
        int before = WarehouseStorageService.countStoredItem(site, FarmerEngine.BREAD_ITEM_ID);
        assertTrue(before > 0);
        assertTrue(ColonistDailyTick.eatFromWarehouse(site));
        assertEquals(before - 1, WarehouseStorageService.countStoredItem(site, FarmerEngine.BREAD_ITEM_ID));
        assertEquals(1, site.getPendingFoodWithdrawals().get(FarmerEngine.BREAD_ITEM_ID));
    }

    @Tag("fast")
    @Test
    void emptyWarehouseFallsBackToAbstractFoodStock() {
        ColonySite site = colonyWithFarm(1);
        assertFalse(ColonistDailyTick.eatFromWarehouse(site));
    }

    @Tag("fast")
    @Test
    void dailyFallbackProducesRealFoodWhenNotTendedPhysically() {
        ColonySite site = colonyWithFarm(2);
        int produced = FarmerEngine.tickDailyFallback(site, 3L, WarehouseChestAccessor.SIMULATION);
        assertTrue(produced > 0);
        assertTrue(WarehouseStorageService.countStoredItem(site, FarmerEngine.BREAD_ITEM_ID) > 0);
    }

    @Tag("fast")
    @Test
    void farmPlotsAndPendingFoodSurviveSaveRoundTripAndOldSavesLoad() {
        ColonySite site = colonyWithFarm(1);
        FarmerEngine.syncPlots(site);
        site.getFarmPlots().get(0).setStage(FarmPlotState.Stage.GROWING);
        site.getFarmPlots().get(0).setGrowthSeconds(42);
        site.getPendingFoodWithdrawals().put(FarmerEngine.BREAD_ITEM_ID, 2);
        String json = com.hycolonies.core.ColonyPersistenceCodec.toJson(lastReg);
        ColonyWorldRegistry loaded = com.hycolonies.core.ColonyPersistenceCodec.fromJson(json);
        ColonySite ls = loaded.getSites().iterator().next();
        assertEquals(site.getFarmPlots().size(), ls.getFarmPlots().size());
        assertEquals(2, ls.getPendingFoodWithdrawals().get(FarmerEngine.BREAD_ITEM_ID));

        com.google.gson.JsonObject root = com.google.gson.JsonParser.parseString(json).getAsJsonObject();
        strip(root);
        ColonyWorldRegistry old = com.hycolonies.core.ColonyPersistenceCodec.fromJson(root.toString());
        ColonySite os = old.getSites().iterator().next();
        assertTrue(os.getFarmPlots().isEmpty());
        assertTrue(os.getPendingFoodWithdrawals().isEmpty());
        FarmerEngine.syncPlots(os);
        assertFalse(os.getFarmPlots().isEmpty(), "old save gets plots on next sync");
    }

    private static void strip(com.google.gson.JsonElement e) {
        if (e.isJsonObject()) {
            e.getAsJsonObject().remove("farmPlots");
            e.getAsJsonObject().remove("pendingFoodWithdrawals");
            for (var en : e.getAsJsonObject().entrySet()) strip(en.getValue());
        } else if (e.isJsonArray()) {
            for (var c : e.getAsJsonArray()) strip(c);
        }
    }
}
