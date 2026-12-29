package com.hycolonies.core.building;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.request.BuilderMaterialRequestService;
import com.hycolonies.core.request.WarehouseChestAccessor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure-core MineColonies-style physical Builder state machine.
 *
 * <p>Executes active {@link BuildOrder}s block-by-block and layer-by-layer
 * ({@code CLEAR -> FRAME -> SOLID -> DECORATE -> COMPLETE}) when a Builder NPC is loaded near
 * players, while isolating Hytale world and NPC movement/animation APIs behind
 * {@link BuilderWorldAdapter} and {@link BuilderNpcMotor}.</p>
 *
 * <p>Night rule: no mandatory sleep. At night, the Builder keeps working as long as the work site
 * has at least {@link BuilderLightConfig#minLightLevel()} block light (torches, lanterns, campfires,
 * or player-placed lights). If it is too dark, the Builder pauses safely at its hut / Town Hall
 * and resumes automatically once light returns or dawn arrives.</p>
 */
public final class PhysicalBuilderEngine {

    public static final double WORK_REACH_BLOCKS = 3.5;
    public static final double DEFAULT_STEP_DISTANCE = 2.5;

    public record BuilderLightConfig(boolean worksAtNightWithLight, int minLightLevel, boolean nightRequiresLight) {
        public BuilderLightConfig(boolean worksAtNightWithLight, int minLightLevel) {
            // Legacy two-arg form keeps the old "needs light at night" behaviour (existing callers/tests).
            this(worksAtNightWithLight, minLightLevel, true);
        }

        public static BuilderLightConfig defaults() {
            return new BuilderLightConfig(true, BuilderPace.getMinLightLevel(), BuilderPace.isNightRequiresLight());
        }
    }

    private static final Map<String, Double> paceCredit = new java.util.concurrent.ConcurrentHashMap<>();

    private static TickResult charged(ColonySite site, ColonistRecord builder, boolean paced, TickResult r) {
        if (paced && site != null && (r.blocksCleared() > 0 || r.blocksPlaced() > 0)) {
            double cost = r.blocksCleared() * BuilderPace.secondsPerClear(builder)
                    + r.blocksPlaced() * BuilderPace.secondsPerPlacement(builder);
            double c = paceCredit.getOrDefault(site.getId(), 0.0) - cost;
            paceCredit.put(site.getId(), Math.max(0.0, c));
        }
        return r;
    }

    public static void resetPace(ColonySite site) {
        if (site != null) {
            paceCredit.remove(site.getId());
        }
    }

    public record PlannedBlock(int wx, int wy, int wz, int dy, BlueprintMaterial material, BuildStage stage,
                               BlockFacing facing) {
        public PlannedBlock(int wx, int wy, int wz, int dy, BlueprintMaterial material, BuildStage stage) {
            this(wx, wy, wz, dy, material, stage, null);
        }
    }

    public enum TickStatus {
        NO_ACTIVE_ORDER,
        BUILDER_NOT_LOADED,
        PAUSED_DARKNESS,
        MISSING_MATERIALS,
        MOVING_TO_SITE,
        WAITING_PACE,
        CLEARED_BLOCK,
        PLACED_BLOCKS,
        COMPLETED_ORDER
    }

    public record TickResult(
            TickStatus status,
            String activeBuilderId,
            int blocksCleared,
            int blocksPlaced,
            String playerNotice
    ) {
        public boolean isBuilderActivelyWorking() {
            return status == TickStatus.MOVING_TO_SITE
                    || status == TickStatus.CLEARED_BLOCK
                    || status == TickStatus.PLACED_BLOCKS
                    || status == TickStatus.COMPLETED_ORDER;
        }
    }

    /**
     * World abstraction for block light checks, container extraction, block breaking, and placement.
     */
    public interface BuilderWorldAdapter {
        boolean isNightTime();
        int getBlockLightLevel(int x, int y, int z);
        String getBlockId(int x, int y, int z);
        List<StoredItemEntry> extractAndClearContainer(int x, int y, int z);
        String resolveBlockItemId(String blockId);
        boolean breakBlock(int x, int y, int z);
        boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material);

        /**
         * Places a blueprint block with its slope facing (null = default orientation). Defaults to the
         * unoriented placement so existing implementations keep working.
         */
        default boolean placeBlueprintBlock(int x, int y, int z, BlueprintMaterial material, BlockFacing facing) {
            return placeBlueprintBlock(x, y, z, material);
        }
    }

    /**
     * NPC movement and animation abstraction (isolated so true pathing or step-approach can be swapped cleanly).
     */
    public interface BuilderNpcMotor {
        boolean isBuilderNpcLoaded(ColonySite site, ColonistRecord builder);
        /**
         * Moves the builder NPC one step toward (targetX, targetY, targetZ).
         * @return true if the NPC is now within working reach of the target.
         */
        boolean moveStepToward(ColonySite site, ColonistRecord builder, double targetX, double targetY, double targetZ, double stepDistance);
        void faceAndSwing(ColonySite site, ColonistRecord builder, int blockX, int blockY, int blockZ, boolean breaking);
        void idleAtSafeSpot(ColonySite site, ColonistRecord builder, double safeX, double safeY, double safeZ);
    }

    private PhysicalBuilderEngine() {
    }

    /** World-relative... reserved cells (relative dx,dy,dz keys) of all multi-cell furniture in the list. */
    public static java.util.Set<String> reservedFurnitureCells(List<BlueprintBlock> blocks) {
        java.util.Set<String> reserved = new java.util.HashSet<>();
        for (BlueprintBlock b : blocks) {
            for (int[] c : FurnitureFootprint.reservedCells(b)) {
                reserved.add(c[0] + "," + c[1] + "," + c[2]);
            }
        }
        return reserved;
    }

    /**
     * Produces the deterministic layer-by-layer build sequence for a blueprint level:
     * {@code FRAME -> SOLID -> DECORATE}, sorted bottom-up ({@code dy} ascending), then {@code dz}, {@code dx}.
     */
    public static List<PlannedBlock> orderedBuildPlan(ColonyBuilding building, BuildingBlueprint blueprint, int level) {
        List<PlannedBlock> out = new ArrayList<>();
        if (building == null || blueprint == null || level <= 0) {
            return out;
        }
        List<BlueprintBlock> blocks = PanelOrientation.orient(blueprint.transformedBlocks(level, building.getRotationSteps(), building.isMirrored()));
        java.util.Set<String> reserved = reservedFurnitureCells(blocks);
        for (BlueprintBlock b : blocks) {
            if (b.material() == BlueprintMaterial.AIR) {
                continue;
            }
            // Extra cells of multi-cell furniture stay free: never place another block inside the piece.
            if (!FurnitureFootprint.isFurniture(b.material())
                    && reserved.contains(b.dx() + "," + b.dy() + "," + b.dz())) {
                continue;
            }
            BuildStage stage = b.stage() == BuildStage.CLEAR ? BuildStage.FRAME : b.stage();
            out.add(new PlannedBlock(
                    building.getAnchorX() + b.dx(),
                    building.getAnchorY() + b.dy(),
                    building.getAnchorZ() + b.dz(),
                    b.dy(),
                    b.material(),
                    stage,
                    b.facing()
            ));
        }
        out.sort(Comparator
                .comparingInt((PlannedBlock p) -> FurnitureFootprint.isBed(p.material()) ? 1 : 0)
                .thenComparingInt((PlannedBlock p) -> p.stage().getOrder())
                .thenComparingInt(PlannedBlock::dy)
                .thenComparingInt(PlannedBlock::wz)
                .thenComparingInt(PlannedBlock::wx));
        return out;
    }

    /**
     * Computes how many blocks a Builder can clear/place per physical tick based on skills.
     */
    public static int blocksPerTick(ColonistRecord builder) {
        if (builder == null) {
            return 1;
        }
        int adapt = builder.getSkillLevel(ColonistSkill.ADAPTABILITY);
        int ath = builder.getSkillLevel(ColonistSkill.ATHLETICS);
        int bonus = (adapt + ath) / 25;
        return Math.max(1, Math.min(4, 1 + bonus));
    }

    /**
     * Samples the maximum block light intensity in a small neighborhood around (x, y, z)
     * so torches/lanterns on walls, floors, or adjacent posts properly illuminate the work spot.
     */
    public static int sampleWorkSiteLight(BuilderWorldAdapter world, int x, int y, int z) {
        if (world == null) {
            return 0;
        }
        int max = 0;
        int[][] offsets = {
                {0, 0, 0}, {0, 1, 0}, {0, 2, 0},
                {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
                {1, 1, 0}, {-1, 1, 0}, {0, 1, 1}, {0, 1, -1}
        };
        for (int[] off : offsets) {
            int lv = world.getBlockLightLevel(x + off[0], y + off[1], z + off[2]);
            if (lv > max) {
                max = lv;
            }
        }
        return max;
    }

    /**
     * Advances the highest-priority active {@link BuildOrder} for {@code site} by one physical tick.
     */
    public static TickResult tickSite(
            ColonySite site,
            long currentDay,
            BuilderLightConfig lightConfig,
            BuilderWorldAdapter world,
            BuilderNpcMotor motor,
            WarehouseStorageService.ChestDepositSink warehouseSink
    ) {
        return tickSite(site, currentDay, lightConfig, world, motor, warehouseSink, -1.0);
    }

    /**
     * Paced physical tick. {@code elapsedSeconds < 0} disables pacing (one block per call, used by
     * unit tests); otherwise the Builder accumulates real elapsed time and places at most the blocks
     * that fit into {@link BuilderPace} (MineColonies-style delay per block, one block at a time).
     */
    public static TickResult tickSite(
            ColonySite site,
            long currentDay,
            BuilderLightConfig lightConfig,
            BuilderWorldAdapter world,
            BuilderNpcMotor motor,
            WarehouseStorageService.ChestDepositSink warehouseSink,
            double elapsedSeconds
    ) {
        if (site == null || world == null || motor == null) {
            return new TickResult(TickStatus.NO_ACTIVE_ORDER, null, 0, 0, "");
        }
        Optional<BuildOrder> optOrder = NativeVillageDevelopment.nextWorkableOrder(site);
        if (optOrder.isEmpty()) {
            return new TickResult(TickStatus.NO_ACTIVE_ORDER, null, 0, 0, "");
        }
        BuildOrder order = optOrder.get();
        Optional<ColonyBuilding> optBuilding = site.findBuilding(order.getBuildingId());
        if (optBuilding.isEmpty()) {
            order.setCompleted(true);
            order.setStage(BuildStage.COMPLETE);
            return new TickResult(TickStatus.NO_ACTIVE_ORDER, null, 0, 0, "");
        }
        ColonyBuilding building = optBuilding.get();
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));

        ColonistRecord builder = resolveBuilder(site, order);
        if (builder == null || !motor.isBuilderNpcLoaded(site, builder)) {
            return new TickResult(TickStatus.BUILDER_NOT_LOADED, builder != null ? builder.getId() : null, 0, 0, "");
        }
        order.setAssignedBuilderId(builder.getId());

        boolean requestDriven = site.isRequestDrivenBuilding() && !NativeVillageDevelopment.isNpcSettlement(site);

        // Consume abstract materials only when NOT using request-driven real block logistics
        if (!requestDriven && !order.isMaterialsConsumed()
                && order.getOrderType() != BuildOrder.OrderType.REPAIR
                && order.getOrderType() != BuildOrder.OrderType.DECONSTRUCT) {
            Map<Commodity, Integer> cost = bp.getMaterialsForLevel(order.getToLevel());
            if (!BuildingManager.hasMaterials(site.getEconomy(), cost)) {
                order.setBlockedReason("Faltam materiais no estoque: "
                        + BuildingManager.formatMissingMaterials(site.getEconomy(), cost));
                return new TickResult(TickStatus.MISSING_MATERIALS, builder.getId(), 0, 0, "");
            }
            BuildingManager.consumeMaterials(site.getEconomy(), cost);
            order.setMaterialsConsumed(true);
            order.setBlockedReason(null);
        }

        List<PlannedBlock> plan = orderedBuildPlan(building, bp, order.getToLevel());
        order.setTotalBlocks(Math.max(1, plan.size()));

        // Determine the current target work coordinate for light & movement checks
        int targetX = building.getAnchorX();
        int targetY = building.getAnchorY() + 1;
        int targetZ = building.getAnchorZ();
        if (order.getStage() == BuildStage.CLEAR) {
            ensureClearQueueScanned(building, bp, order, world);
            BuildOrder.PendingRemoval nextRem = nextUnclearRemoval(order);
            if (nextRem != null) {
                targetX = nextRem.getX();
                targetY = nextRem.getY();
                targetZ = nextRem.getZ();
            }
        } else if (order.getPlacedBlockIndex() < plan.size()) {
            PlannedBlock nextPb = plan.get(order.getPlacedBlockIndex());
            targetX = nextPb.wx();
            targetY = nextPb.wy();
            targetZ = nextPb.wz();
        }

        // Night rule: the Builder keeps working at night on everything (calm colony game).
        // The Town Hall ALWAYS continues at night. The light requirement is optional
        // (builderNightRequiresLight=false by default); explicit legacy configs keep their behaviour.
        BuilderLightConfig cfg = lightConfig != null ? lightConfig : BuilderLightConfig.defaults();
        boolean townHallOrder = building.getType() == BuildingType.TOWN_HALL;
        if (world.isNightTime() && cfg.nightRequiresLight() && !townHallOrder) {
            int siteLight = sampleWorkSiteLight(world, targetX, targetY, targetZ);
            boolean canWorkAtNight = cfg.worksAtNightWithLight() && siteLight >= cfg.minLightLevel();
            if (!canWorkAtNight) {
                order.setPausedForDarkness(true);
                int[] safe = resolveSafeSpot(site, building);
                motor.idleAtSafeSpot(site, builder, safe[0] + 0.5, safe[1], safe[2] + 0.5);
                return new TickResult(TickStatus.PAUSED_DARKNESS, builder.getId(), 0, 0, "");
            }
            site.setRecordedLightSources(Math.max(1, site.getRecordedLightSources()));
        }
        order.setPausedForDarkness(false);

        // Pacing: accumulate elapsed real time; each block costs BuilderPace seconds.
        boolean paced = elapsedSeconds >= 0.0;
        double credit = 0.0;
        if (paced) {
            credit = paceCredit.getOrDefault(site.getId(), 0.0) + Math.max(0.0, elapsedSeconds);
            double baseMaxCredit = Math.max(BuilderPace.secondsPerPlacement(builder), BuilderPace.secondsPerClear(builder)) * 4.0;
            double maxCredit = BuilderPace.getDebugMultiplier() > 1.0
                    ? Math.max(baseMaxCredit, Math.min(Math.max(0.0, elapsedSeconds), 10.0))
                    : baseMaxCredit;
            credit = Math.min(credit, maxCredit);
            paceCredit.put(site.getId(), credit);
        }
        int budget = paced ? 0 : 1; // one block at a time
        if (paced) {
            double c = credit;
            while (budget < 512) {
                double cost = order.getStage() == BuildStage.CLEAR && nextUnclearRemoval(order) != null
                        ? BuilderPace.secondsPerClear(builder) : BuilderPace.secondsPerPlacement(builder);
                if (c + 1e-9 < cost) {
                    break;
                }
                c -= cost;
                budget++;
            }
            if (budget <= 0) {
                return new TickResult(TickStatus.WAITING_PACE, builder.getId(), 0, 0, "");
            }
        }
        int cleared = 0;
        int placed = 0;
        String notice = "";

        // Phase 1: CLEAR obstructing player blocks, furniture, chests, and decor -> Warehouse
        if (order.getStage() == BuildStage.CLEAR) {
            while (cleared < budget) {
                BuildOrder.PendingRemoval pr = nextUnclearRemoval(order);
                if (pr == null) {
                    order.setStage(BuildStage.FRAME);
                    order.setStageProgress(0.0);
                    break;
                }
                boolean inReach = motor.moveStepToward(
                        site, builder, pr.getX() + 0.5, pr.getY(), pr.getZ() + 0.5, DEFAULT_STEP_DISTANCE);
                if (!inReach) {
                    return charged(site, builder, paced, new TickResult(TickStatus.MOVING_TO_SITE, builder.getId(), cleared, 0, notice));
                }
                motor.faceAndSwing(site, builder, pr.getX(), pr.getY(), pr.getZ(), true);

                // Extract live container contents right before breaking (or fall back to pre-scanned contents)
                List<StoredItemEntry> liveContents = world.extractAndClearContainer(pr.getX(), pr.getY(), pr.getZ());
                List<StoredItemEntry> toStore = (liveContents != null && !liveContents.isEmpty())
                        ? liveContents
                        : pr.getContainerContents();
                String itemId = world.resolveBlockItemId(pr.getBlockId());

                world.breakBlock(pr.getX(), pr.getY(), pr.getZ());
                WarehouseStorageService.DepositResult dep = WarehouseStorageService.recordRemovedBlockAndStore(
                        site, currentDay, building, pr.getX(), pr.getY(), pr.getZ(),
                        pr.getBlockId(), itemId, toStore, warehouseSink);
                pr.setCleared(true);
                cleared++;
                if (dep.playerNotice() != null && !dep.playerNotice().isBlank()) {
                    notice = dep.playerNotice();
                }
            }
            if (cleared > 0) {
                ColonistProgression.awardWorkXp(builder, cleared * 1.5);
                if (order.getOrderType() == BuildOrder.OrderType.DECONSTRUCT) {
                    int done = 0;
                    for (BuildOrder.PendingRemoval prDone : order.getPendingRemovals()) {
                        if (prDone != null && prDone.isCleared()) {
                            done++;
                        }
                    }
                    order.setBlocksPlaced(done);
                    order.setPlacedBlockIndex(done);
                    if (nextUnclearRemoval(order) == null) {
                        BuildingManager.completeOrder(site, building, order);
                        return charged(site, builder, paced, new TickResult(TickStatus.COMPLETED_ORDER, builder.getId(), cleared, 0, notice));
                    }
                    return charged(site, builder, paced, new TickResult(TickStatus.CLEARED_BLOCK, builder.getId(), cleared, 0, notice));
                }
                if (nextUnclearRemoval(order) == null) {
                    order.setStage(BuildStage.FRAME);
                    order.setStageProgress(0.0);
                }
                return charged(site, builder, paced, new TickResult(TickStatus.CLEARED_BLOCK, builder.getId(), cleared, 0, notice));
            }
            if (order.getOrderType() == BuildOrder.OrderType.DECONSTRUCT && nextUnclearRemoval(order) == null) {
                BuildingManager.completeOrder(site, building, order);
                return charged(site, builder, paced, new TickResult(TickStatus.COMPLETED_ORDER, builder.getId(), cleared, 0, notice));
            }
        }

        // Phase 2: FRAME -> SOLID -> DECORATE layer-by-layer placement
        while (placed < budget && order.getPlacedBlockIndex() < plan.size()) {
            PlannedBlock pb = plan.get(order.getPlacedBlockIndex());
            if (requestDriven) {
                boolean ready = BuilderMaterialRequestService.ensureStageMaterialsReady(
                        site, building, bp, order, builder, plan, pb.stage(), currentDay, WarehouseChestAccessor.SIMULATION);
                if (!ready) {
                    return new TickResult(TickStatus.MISSING_MATERIALS, builder.getId(), cleared, placed, order.getBlockedReason());
                }
            }
            boolean inReach = motor.moveStepToward(
                    site, builder, pb.wx() + 0.5, pb.wy(), pb.wz() + 0.5, DEFAULT_STEP_DISTANCE);
            if (!inReach) {
                return charged(site, builder, paced, new TickResult(
                        placed > 0 ? TickStatus.PLACED_BLOCKS : TickStatus.MOVING_TO_SITE,
                        builder.getId(), cleared, placed, notice));
            }

            // Safety net: if a player placed a block at this exact cell after the order started,
            // extract & store it in the Warehouse before placing the blueprint block!
            String existing = world.getBlockId(pb.wx(), pb.wy(), pb.wz());
            if (existing != null && !existing.isBlank()
                    && !"Empty".equalsIgnoreCase(existing) && !"Air".equalsIgnoreCase(existing)) {
                List<StoredItemEntry> contents = world.extractAndClearContainer(pb.wx(), pb.wy(), pb.wz());
                if (contents != null && !contents.isEmpty()) {
                    WarehouseStorageService.DepositResult dep = WarehouseStorageService.recordRemovedBlockAndStore(
                            site, currentDay, building, pb.wx(), pb.wy(), pb.wz(),
                            existing, world.resolveBlockItemId(existing), contents, warehouseSink);
                    if (dep.playerNotice() != null && !dep.playerNotice().isBlank()) {
                        notice = dep.playerNotice();
                    }
                }
            }

            motor.faceAndSwing(site, builder, pb.wx(), pb.wy(), pb.wz(), false);
            world.placeBlueprintBlock(pb.wx(), pb.wy(), pb.wz(), pb.material(), pb.facing());
            if (requestDriven && pb.material() != null && pb.material() != BlueprintMaterial.AIR) {
                builder.getInventory().removeItem(pb.material().defaultItemId(), 1);
            }

            int nextIdx = order.getPlacedBlockIndex() + 1;
            order.setPlacedBlockIndex(nextIdx);
            order.setBlocksPlaced(nextIdx);
            order.setStage(pb.stage());
            order.setStageProgress(computeStageProgress(plan, nextIdx, pb.stage()));
            placed++;
        }

        if (placed > 0) {
            ColonistProgression.awardWorkXp(builder, placed * 1.2);
        }

        if (order.getPlacedBlockIndex() >= plan.size()) {
            BuildingManager.completeOrder(site, building, order);
            if (building.getType() == BuildingType.WAREHOUSE) {
                WarehouseStorageService.DepositResult flushed =
                        WarehouseStorageService.flushPendingStorage(site, warehouseSink);
                if (flushed.storedInWarehouse() > 0) {
                    notice = "Armazém concluido! " + flushed.storedInWarehouse()
                            + " item(ns) pendente(s) transferido(s) para os baus.";
                }
            }
            return charged(site, builder, paced, new TickResult(TickStatus.COMPLETED_ORDER, builder.getId(), cleared, placed, notice));
        }

        return charged(site, builder, paced, new TickResult(TickStatus.PLACED_BLOCKS, builder.getId(), cleared, placed, notice));
    }

    private static void ensureClearQueueScanned(
            ColonyBuilding building,
            BuildingBlueprint bp,
            BuildOrder order,
            BuilderWorldAdapter world
    ) {
        // The upgrade scan runs once. Vegetation is still added afterwards even when that scan
        // already queued blockers, which used to skip the vegetation pass entirely.
        if (order.getPendingRemovals().isEmpty()) {
            BuildingManager.FootprintScanResult scan =
                    BuildingManager.scanFootprintForUpgrade(building, bp, world::getBlockId);
            for (BuildingManager.BlockingBlock blk : scan.blockers()) {
                order.getPendingRemovals().add(
                        new BuildOrder.PendingRemoval(blk.x(), blk.y(), blk.z(), blk.blockId(), List.of()));
            }
            for (BuildingManager.CollectedDecor d : scan.softDecor()) {
                order.getPendingRemovals().add(
                        new BuildOrder.PendingRemoval(d.x(), d.y(), d.z(), d.blockId(), List.of()));
            }
        }
        // Terrain vegetation inside the footprint (grass, flowers, bushes...) is cleared too, including
        // cells the blueprint leaves as air. The upgrade scan treats it as natural and skips it.
        FootprintBox box = building.getFootprint();
        java.util.Set<String> queued = new java.util.HashSet<>();
        for (BuildOrder.PendingRemoval pr : order.getPendingRemovals()) {
            queued.add(pr.getX() + "," + pr.getY() + "," + pr.getZ());
        }
        for (int y = box.minY(); y <= box.maxY() + 1; y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    String id = world.getBlockId(x, y, z);
                    if (blueprintFoliageAt(building, bp, x, y, z)) {
                        continue;
                    }
                    if ((VegetationClearing.isVegetation(id) || VegetationClearing.isPlantOrLeaves(id)) && queued.add(x + "," + y + "," + z)) {
                        order.getPendingRemovals().add(new BuildOrder.PendingRemoval(x, y, z, id, List.of()));
                    }
                }
            }
        }
    }


    static boolean blueprintFoliageAt(ColonyBuilding building, BuildingBlueprint bp, int x, int y, int z) {
        if (building == null || bp == null) {
            return false;
        }
        int level = building.getTargetLevel() > building.getLevel() ? building.getTargetLevel() : building.getLevel();
        if (level <= 0) {
            return false;
        }
        for (BlueprintBlock b : bp.transformedBlocks(level, building.getRotationSteps(), building.isMirrored())) {
            if (b.material() != null && b.material().isBlueprintFoliage()
                    && building.getAnchorX() + b.dx() == x
                    && building.getAnchorY() + b.dy() == y
                    && building.getAnchorZ() + b.dz() == z) {
                return true;
            }
        }
        return false;
    }

    private static BuildOrder.PendingRemoval nextUnclearRemoval(BuildOrder order) {
        for (BuildOrder.PendingRemoval pr : order.getPendingRemovals()) {
            if (pr != null && !pr.isCleared()) {
                return pr;
            }
        }
        return null;
    }

    private static ColonistRecord resolveBuilder(ColonySite site, BuildOrder order) {
        if (order.getAssignedBuilderId() != null) {
            Optional<ColonistRecord> assigned = site.findColonist(order.getAssignedBuilderId());
            if (assigned.isPresent()) {
                return assigned.get();
            }
        }
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && c.getRole() == WorkerRole.BUILDER) {
                return c;
            }
        }
        return site.getColonists().isEmpty() ? null : site.getColonists().get(0);
    }

    private static int[] resolveSafeSpot(ColonySite site, ColonyBuilding fallback) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getType() == BuildingType.BUILDER_HUT && b.getLevel() > 0) {
                return new int[]{b.getAnchorX(), b.getAnchorY() + 1, b.getAnchorZ()};
            }
        }
        Optional<ColonyBuilding> th = site.findTownHall();
        if (th.isPresent()) {
            return new int[]{th.get().getAnchorX(), th.get().getAnchorY() + 1, th.get().getAnchorZ()};
        }
        if (fallback != null) {
            return new int[]{fallback.getAnchorX(), fallback.getAnchorY() + 1, fallback.getAnchorZ()};
        }
        return new int[]{site.getX(), site.getY() + 1, site.getZ()};
    }

    private static double computeStageProgress(List<PlannedBlock> plan, int nextIdx, BuildStage stage) {
        int totalInStage = 0;
        int doneInStage = 0;
        for (int i = 0; i < plan.size(); i++) {
            if (plan.get(i).stage() == stage) {
                totalInStage++;
                if (i < nextIdx) {
                    doneInStage++;
                }
            }
        }
        return totalInStage <= 0 ? 1.0 : Math.min(1.0, doneInStage / (double) totalInStage);
    }
}
