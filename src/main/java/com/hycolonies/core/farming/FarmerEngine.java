package com.hycolonies.core.farming;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintMaterial;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.request.WarehouseChestAccessor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Physical food production by Farmers (simplified MineColonies farmer, adapted to Hytale 0.8.3).
 *
 * <p>Plots are the {@code FARMLAND} cells ({@code Soil_Dirt_Tilled}) already present in the Farm
 * blueprints, so no blueprint change is needed. Cycle per plot, driven by the mod clock:
 * till/plant wheat ({@code Plant_Crop_Wheat_Block}) -&gt; grow through the vanilla crop states
 * Stage1..Stage3 -&gt; mature (StageFinal) -&gt; harvest -&gt; replant.</p>
 *
 * <p>Growth is controlled by the mod so the cycle is reliable and testable; the world bridge mirrors
 * the logical stage onto the real crop block. Harvest yields real {@code Plant_Crop_Wheat_Item} plus
 * {@code Food_Bread}, scaled by farm level and the farmer's Stamina skill, carried in the farmer
 * inventory and deposited in the Warehouse.</p>
 */
public final class FarmerEngine {

    public static final String SOIL_BLOCK_ID = "Soil_Dirt_Tilled";
    public static final String CROP_BLOCK_ID = "Plant_Crop_Wheat_Block";
    public static final String WHEAT_ITEM_ID = "Plant_Crop_Wheat_Item";
    public static final String BREAD_ITEM_ID = "Food_Bread";

    /** Base seconds of growth from planting to mature crop (before level/skill bonuses). */
    public static final double BASE_GROWTH_SECONDS = 240.0;
    public static final double INTERACT_REACH_BLOCKS = 3.2;
    /** Items carried before the farmer walks to the Warehouse. */
    public static final int CARRY_BEFORE_DEPOSIT = 6;
    /** Daily fallback: share of the physical daily output credited per in-game day. */
    public static final double DAILY_FALLBACK_FACTOR = 0.5;
    public static final double DAY_SECONDS = 600.0;

    /** Day on which the physical farmer tick ran for a site id (daily fallback skips those). */
    public static final Map<String, Long> PHYSICALLY_TENDED_DAY = new java.util.concurrent.ConcurrentHashMap<>();

    private FarmerEngine() {
    }

    public interface FarmWorldAdapter {
        /** Block id at position, "Empty" for air, or null when the chunk is not loaded. */
        String getBlockId(int x, int y, int z);

        boolean setBlock(int x, int y, int z, String blockId);

        /** Sets a block state such as Stage1..Stage3/StageFinal on the crop block. */
        boolean setBlockState(int x, int y, int z, String state);

        boolean isFarmerNpcLoaded(ColonySite site, ColonistRecord farmer);

        /** @return true when the farmer NPC is within reach of the destination. */
        boolean moveFarmerTo(ColonySite site, ColonistRecord farmer, double x, double y, double z, double reach);

        void faceAndSwing(ColonySite site, ColonistRecord farmer, int x, int y, int z);
    }

    public record TickResult(int farmers, int planted, int harvested, int deposited, Set<String> busyFarmerIds, int loadedFarmers) {
        static TickResult empty() {
            return new TickResult(0, 0, 0, 0, Set.of(), 0);
        }
    }

    public static List<ColonyBuilding> workingFarms(ColonySite site) {
        List<ColonyBuilding> out = new ArrayList<>();
        if (site == null) {
            return out;
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == BuildingType.FARM && b.getLevel() > 0) {
                out.add(b);
            }
        }
        return out;
    }

    /** Assigned workers of a finished Farm; otherwise colonists with the FARMER role. */
    public static List<ColonistRecord> findFarmers(ColonySite site) {
        List<ColonistRecord> assigned = new ArrayList<>();
        List<ColonistRecord> byRole = new ArrayList<>();
        if (site == null || workingFarms(site).isEmpty()) {
            return assigned;
        }
        for (ColonistRecord c : site.getColonists()) {
            if (c == null) {
                continue;
            }
            if (c.getWorkBuildingId() != null) {
                Optional<ColonyBuilding> wb = site.findBuilding(c.getWorkBuildingId());
                if (wb.isPresent() && wb.get().getType() == BuildingType.FARM && wb.get().getLevel() > 0) {
                    assigned.add(c);
                    continue;
                }
            }
            if (c.getRole() == WorkerRole.FARMER) {
                byRole.add(c);
            }
        }
        if (!assigned.isEmpty()) {
            return assigned;
        }
        int capacity = 0;
        for (ColonyBuilding farm : workingFarms(site)) {
            capacity += farm.getWorkerCapacity();
        }
        return new ArrayList<>(byRole.subList(0, Math.min(capacity, byRole.size())));
    }

    /** Soil positions (world) of all FARMLAND cells of the farm's current level blueprint. */
    public static List<int[]> plotPositions(ColonyBuilding farm) {
        List<int[]> out = new ArrayList<>();
        if (farm == null || farm.getLevel() <= 0) {
            return out;
        }
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = reg.getBlueprint(farm.getType(), farm.getVariantId()).orElse(reg.getDefault(farm.getType()));
        if (bp == null) {
            return out;
        }
        for (BlueprintBlock b : bp.transformedBlocks(farm.getLevel(), farm.getRotationSteps(), farm.isMirrored())) {
            if (b.material() == BlueprintMaterial.FARMLAND) {
                out.add(new int[]{farm.getAnchorX() + b.dx(), farm.getAnchorY() + b.dy(), farm.getAnchorZ() + b.dz()});
            }
        }
        return out;
    }

    /** Adds plots for new farmland cells and drops plots whose farm no longer exists. */
    public static void syncPlots(ColonySite site) {
        List<ColonyBuilding> farms = workingFarms(site);
        Set<String> farmIds = new HashSet<>();
        for (ColonyBuilding f : farms) {
            farmIds.add(f.getId());
        }
        List<FarmPlotState> plots = site.getFarmPlots();
        plots.removeIf(p -> p == null || !farmIds.contains(p.getBuildingId()));
        Map<String, FarmPlotState> byKey = new LinkedHashMap<>();
        for (FarmPlotState p : plots) {
            p.ensureInitialized();
            byKey.put(p.key(), p);
        }
        for (ColonyBuilding f : farms) {
            for (int[] pos : plotPositions(f)) {
                String key = pos[0] + "," + pos[1] + "," + pos[2];
                if (!byKey.containsKey(key)) {
                    FarmPlotState p = new FarmPlotState(f.getId(), pos[0], pos[1], pos[2]);
                    plots.add(p);
                    byKey.put(key, p);
                }
            }
        }
    }

    public static double growthMultiplier(ColonyBuilding farm, ColonistRecord farmer) {
        int level = farm != null ? Math.max(1, farm.getLevel()) : 1;
        int skill = farmer != null ? farmer.getSkillLevel(ColonistSkill.STAMINA) : 0;
        return (1.0 + 0.25 * (level - 1)) * (1.0 + skill / 50.0);
    }

    public static int wheatYield(ColonyBuilding farm, ColonistRecord farmer) {
        int level = farm != null ? Math.max(1, farm.getLevel()) : 1;
        int skill = farmer != null ? farmer.getSkillLevel(ColonistSkill.STAMINA) : 0;
        return 1 + level + skill / 10;
    }

    public static int breadYield(ColonyBuilding farm, ColonistRecord farmer) {
        int level = farm != null ? Math.max(1, farm.getLevel()) : 1;
        int skill = farmer != null ? farmer.getSkillLevel(ColonistSkill.STAMINA) : 0;
        return Math.max(1, (level + 1) / 2 + skill / 20);
    }

    /** Visual crop state for a growing plot. */
    public static String cropStateFor(FarmPlotState plot) {
        if (plot.getStage() == FarmPlotState.Stage.MATURE) {
            return "StageFinal";
        }
        double f = plot.getGrowthSeconds() / BASE_GROWTH_SECONDS;
        if (f < 0.25) return "Stage1";
        if (f < 0.55) return "Stage2";
        return "Stage3";
    }

    private static ColonyBuilding farmOf(ColonySite site, FarmPlotState plot) {
        return site.findBuilding(plot.getBuildingId()).orElse(null);
    }

    /** Advances growth of planted plots by {@code seconds} (scaled per farm/farmer). */
    public static void advanceGrowth(ColonySite site, double seconds, ColonistRecord farmer) {
        if (seconds <= 0) {
            return;
        }
        for (FarmPlotState p : site.getFarmPlots()) {
            if (p.getStage() != FarmPlotState.Stage.GROWING) {
                continue;
            }
            p.setGrowthSeconds(p.getGrowthSeconds() + seconds * growthMultiplier(farmOf(site, p), farmer));
            if (p.getGrowthSeconds() >= BASE_GROWTH_SECONDS) {
                p.setStage(FarmPlotState.Stage.MATURE);
            }
        }
    }

    private static int carried(ColonistRecord farmer) {
        return farmer.getInventory().countItem(WHEAT_ITEM_ID) + farmer.getInventory().countItem(BREAD_ITEM_ID);
    }

    static int deposit(ColonySite site, ColonistRecord farmer, WarehouseChestAccessor accessor) {
        int moved = 0;
        List<StoredItemEntry> items = new ArrayList<>();
        for (String id : List.of(WHEAT_ITEM_ID, BREAD_ITEM_ID)) {
            int n = farmer.getInventory().countItem(id);
            if (n > 0) {
                farmer.getInventory().removeItem(id, n);
                items.add(new StoredItemEntry(id, n));
                moved += n;
            }
        }
        if (!items.isEmpty()) {
            (accessor != null ? accessor : WarehouseChestAccessor.SIMULATION).deposit(site, items);
        }
        return moved;
    }

    private static int[] warehousePoint(ColonySite site) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == BuildingType.WAREHOUSE && b.getLevel() > 0) {
                return com.hycolonies.core.movement.BuildingEntrances.entranceOutside(b);
            }
        }
        return null;
    }

    /**
     * Physical tick while a player is near: growth advances, loaded farmer NPCs walk to plots,
     * plant, harvest and carry the produce to the Warehouse.
     */
    public static TickResult tickPhysical(
            ColonySite site,
            long currentDay,
            double elapsedSeconds,
            FarmWorldAdapter world,
            WarehouseChestAccessor accessor
    ) {
        if (site == null || world == null) {
            return TickResult.empty();
        }
        site.ensureFarmPlotsInitialized();
        syncPlots(site);
        List<ColonistRecord> farmers = findFarmers(site);
        if (farmers.isEmpty()) {
            return TickResult.empty();
        }
        advanceGrowth(site, elapsedSeconds, farmers.get(0));

        int planted = 0;
        int harvested = 0;
        int deposited = 0;
        Set<String> busy = new HashSet<>();
        Set<String> claimed = new HashSet<>();
        int loaded = 0;

        for (ColonistRecord farmer : farmers) {
            if (!world.isFarmerNpcLoaded(site, farmer)) {
                continue;
            }
            loaded++;
            FarmPlotState target = pickPlot(site, claimed);
            if (carried(farmer) > 0 && (carried(farmer) >= CARRY_BEFORE_DEPOSIT || target == null)) {
                busy.add(farmer.getId());
                int[] wh = warehousePoint(site);
                boolean arrived = wh == null
                        || world.moveFarmerTo(site, farmer, wh[0] + 0.5, wh[1], wh[2] + 0.5, INTERACT_REACH_BLOCKS + 1.5);
                if (arrived) {
                    deposited += deposit(site, farmer, accessor);
                }
                continue;
            }
            if (target == null) {
                continue;
            }
            claimed.add(target.key());
            busy.add(farmer.getId());
            boolean arrived = world.moveFarmerTo(site, farmer,
                    target.getX() + 0.5, target.getY() + 1, target.getZ() + 0.5, INTERACT_REACH_BLOCKS);
            if (!arrived) {
                continue;
            }
            world.faceAndSwing(site, farmer, target.getX(), target.getY() + 1, target.getZ());
            if (target.getStage() == FarmPlotState.Stage.MATURE) {
                harvested += harvestPlot(site, farmer, target, world) ? 1 : 0;
            } else if (target.getStage() == FarmPlotState.Stage.EMPTY) {
                planted += plantPlot(target, world) ? 1 : 0;
            }
        }
        for (FarmPlotState p : site.getFarmPlots()) {
            if (p.getStage() != FarmPlotState.Stage.EMPTY) {
                syncCropBlock(p, world);
            }
        }
        return new TickResult(farmers.size(), planted, harvested, deposited, busy, loaded);
    }

    private static FarmPlotState pickPlot(ColonySite site, Set<String> claimed) {
        FarmPlotState empty = null;
        for (FarmPlotState p : site.getFarmPlots()) {
            if (claimed.contains(p.key())) {
                continue;
            }
            if (p.getStage() == FarmPlotState.Stage.MATURE) {
                return p;
            }
            if (empty == null && p.getStage() == FarmPlotState.Stage.EMPTY) {
                empty = p;
            }
        }
        return empty;
    }

    static boolean plantPlot(FarmPlotState plot, FarmWorldAdapter world) {
        String soil = world.getBlockId(plot.getX(), plot.getY(), plot.getZ());
        if (soil == null) {
            return false;
        }
        if (!SOIL_BLOCK_ID.equals(soil)) {
            if (!(soil.startsWith("Soil_Dirt") || soil.startsWith("Soil_Grass") || soil.startsWith("Soil_Mud")
                    || "Empty".equals(soil))) {
                return false;
            }
            if (!world.setBlock(plot.getX(), plot.getY(), plot.getZ(), SOIL_BLOCK_ID)) {
                return false;
            }
        }
        String above = world.getBlockId(plot.getX(), plot.getY() + 1, plot.getZ());
        if (above == null) {
            return false;
        }
        if (!above.startsWith(CROP_BLOCK_ID)) {
            if (!("Empty".equals(above) || above.startsWith("Plant_Grass") || above.startsWith("Plant_Flower"))) {
                return false;
            }
            if (!world.setBlock(plot.getX(), plot.getY() + 1, plot.getZ(), CROP_BLOCK_ID)) {
                return false;
            }
        }
        world.setBlockState(plot.getX(), plot.getY() + 1, plot.getZ(), "Stage1");
        plot.setStage(FarmPlotState.Stage.GROWING);
        plot.setGrowthSeconds(0);
        return true;
    }

    static boolean harvestPlot(ColonySite site, ColonistRecord farmer, FarmPlotState plot, FarmWorldAdapter world) {
        String above = world.getBlockId(plot.getX(), plot.getY() + 1, plot.getZ());
        if (above == null) {
            return false;
        }
        if (above.startsWith(CROP_BLOCK_ID)) {
            world.setBlock(plot.getX(), plot.getY() + 1, plot.getZ(), "Empty");
        }
        ColonyBuilding farm = farmOf(site, plot);
        farmer.getInventory().addItem(WHEAT_ITEM_ID, wheatYield(farm, farmer));
        farmer.getInventory().addItem(BREAD_ITEM_ID, breadYield(farm, farmer));
        plot.incrementHarvests();
        plot.setStage(FarmPlotState.Stage.EMPTY);
        plot.setGrowthSeconds(0);
        ColonistProgression.awardWorkXp(farmer, 3.0);
        return true;
    }

    private static void syncCropBlock(FarmPlotState p, FarmWorldAdapter world) {
        String above = world.getBlockId(p.getX(), p.getY() + 1, p.getZ());
        if (above != null && above.startsWith(CROP_BLOCK_ID)) {
            world.setBlockState(p.getX(), p.getY() + 1, p.getZ(), cropStateFor(p));
        }
    }

    /**
     * Daily fallback when nobody tends the farm physically (player away): the farmer still
     * produces a reduced share of real items, delivered straight to the Warehouse.
     */
    public static int tickDailyFallback(ColonySite site, long currentDay, WarehouseChestAccessor accessor) {
        if (site == null) {
            return 0;
        }
        site.ensureFarmPlotsInitialized();
        syncPlots(site);
        List<ColonistRecord> farmers = findFarmers(site);
        if (farmers.isEmpty() || site.getFarmPlots().isEmpty()) {
            return 0;
        }
        ColonistRecord farmer = farmers.get(0);
        for (ColonistRecord f : farmers) {
            deposit(site, f, accessor);
        }
        int plots = site.getFarmPlots().size();
        double cyclesPerDay = DAY_SECONDS / BASE_GROWTH_SECONDS;
        ColonyBuilding farm = farmOf(site, site.getFarmPlots().get(0));
        double harvests = plots * cyclesPerDay * DAILY_FALLBACK_FACTOR;
        int wheat = (int) Math.floor(harvests * wheatYield(farm, farmer));
        int bread = (int) Math.floor(harvests * breadYield(farm, farmer));
        List<StoredItemEntry> items = new ArrayList<>();
        if (wheat > 0) items.add(new StoredItemEntry(WHEAT_ITEM_ID, wheat));
        if (bread > 0) items.add(new StoredItemEntry(BREAD_ITEM_ID, bread));
        if (!items.isEmpty()) {
            (accessor != null ? accessor : WarehouseChestAccessor.SIMULATION).deposit(site, items);
        }
        for (FarmPlotState p : site.getFarmPlots()) {
            p.setStage(FarmPlotState.Stage.EMPTY);
            p.setGrowthSeconds(0);
        }
        return wheat + bread;
    }

    /** True when the colony has a finished Farm with at least one farmer. */
    public static boolean hasActiveFarm(ColonySite site) {
        return !findFarmers(site).isEmpty();
    }
}
