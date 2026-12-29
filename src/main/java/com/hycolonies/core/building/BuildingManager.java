package com.hycolonies.core.building;

import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.Commodity;
import com.hycolonies.core.WorkerRole;
import com.hycolonies.core.colonist.ColonistProgression;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.request.BuilderMaterialRequestService;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hycolonies.core.colonist.ColonistSkill;
import com.hycolonies.core.growth.NpcGrowthGovernor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Pure domain service managing Phase 2 building lifecycle:
 * <ul>
 *   <li>Placement with reserved level-4 footprint overlap prevention</li>
 *   <li>Town Hall City Cane tier gate (level N requires cane tier >= N)</li>
 *   <li>Other buildings capped at Town Hall level (MineColonies-style)</li>
 *   <li>Soft-decor collection on upgrade vs non-destructive obstruction blocking</li>
 *   <li>Builder work orders (BUILD/UPGRADE/REPAIR) with skill-scaled progression & material consumption</li>
 *   <li>Housing assignment by capacity and hire/fire to work buildings</li>
 *   <li>Legacy procedural-city save migration</li>
 * </ul>
 */
public final class BuildingManager {

    @FunctionalInterface
    public interface BlockReader {
        /** Returns the Hytale block ID at world coordinates (x, y, z), or null/"Empty" for air. */
        String getBlockId(int x, int y, int z);
    }

    @FunctionalInterface
    public interface ContainerReader {
        /** Returns all item stacks inside a container block at (x, y, z), or empty list if not a container. */
        List<StoredItemEntry> readContainerContents(int x, int y, int z);
    }

    public static final BlockReader EMPTY_WORLD_READER = (x, y, z) -> "Empty";
    public static final ContainerReader EMPTY_CONTAINER_READER = (x, y, z) -> List.of();
    /** Simulation progress multiplier when no light sources are recorded at the site (night paused, day active). */
    public static final double UNLIT_SIMULATION_NIGHT_RATE = 0.65;

    public record BlockingBlock(int x, int y, int z, String blockId) {
        public String describe() {
            return blockId + " em (" + x + ", " + y + ", " + z + ")";
        }
    }

    public record CollectedDecor(int x, int y, int z, String blockId, Commodity creditCommodity) {
    }

    public record FootprintScanResult(
            List<BlockingBlock> blockers,
            List<CollectedDecor> softDecor
    ) {
        public boolean isBlocked() {
            return !blockers.isEmpty();
        }
    }

    public record ActionResult(
            boolean success,
            String message,
            ColonyBuilding building,
            BuildOrder order,
            List<BlockingBlock> blockers,
            List<CollectedDecor> collectedDecor
    ) {
        public static ActionResult ok(String message, ColonyBuilding building, BuildOrder order) {
            return new ActionResult(true, message, building, order, List.of(), List.of());
        }

        public static ActionResult ok(String message, ColonyBuilding building, BuildOrder order, List<CollectedDecor> decor) {
            return new ActionResult(true, message, building, order, List.of(), decor != null ? decor : List.of());
        }

        public static ActionResult fail(String message) {
            return new ActionResult(false, message, null, null, List.of(), List.of());
        }

        public static ActionResult blocked(String message, ColonyBuilding building, List<BlockingBlock> blockers) {
            return new ActionResult(false, message, building, null, blockers != null ? blockers : List.of(), List.of());
        }
    }

    private BuildingManager() {
    }

    // ------------------------------------------------------------------ placement

    /**
     * Checks whether a candidate footprint at (anchorX, anchorY, anchorZ) overlaps any existing
     * building's reserved max-level footprint in the colony.
     */
    public static Optional<ColonyBuilding> findOverlappingBuilding(
            ColonySite site,
            FootprintBox candidate,
            String ignoreBuildingId
    ) {
        if (site == null || candidate == null) {
            return Optional.empty();
        }
        for (ColonyBuilding existing : site.getBuildings()) {
            if (existing == null || existing.getId().equals(ignoreBuildingId)) {
                continue;
            }
            if (existing.getFootprint().intersectsXZ(candidate)) {
                return Optional.of(existing);
            }
        }
        return Optional.empty();
    }

    /**
     * Finds the building whose reserved max-level footprint contains world block (x, z), if any.
     */
    public static Optional<ColonyBuilding> findBuildingReserving(ColonySite site, int x, int z) {
        if (site == null) {
            return Optional.empty();
        }
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null && b.getFootprint().containsXZ(x, z)) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    /**
     * Places a new building inside {@code site}, reserving its full level-4 footprint immediately
     * and enqueuing a level-1 BUILD {@link BuildOrder}.
     */
    public static ActionResult placeBuilding(
            ColonySite site,
            BuildingType type,
            String variantId,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            long currentDay
    ) {
        if (site == null || type == null) {
            return ActionResult.fail("Colonia ou tipo de predio invalido.");
        }
        if (type.isUniquePerColony() && site.findTownHall().isPresent()) {
            return ActionResult.fail("Esta colonia ja possui uma " + type.getDisplayName() + ".");
        }
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(type, variantId).orElse(bpReg.getDefault(type));
        FootprintBox candidateBox = bp.footprintBounds(anchorX, anchorY, anchorZ, rotationSteps);

        Optional<ColonyBuilding> overlap = findOverlappingBuilding(site, candidateBox, null);
        if (overlap.isPresent()) {
            ColonyBuilding other = overlap.get();
            return ActionResult.fail("Area reservada ocupada por " + other.getType().getDisplayName()
                    + " (" + other.getId() + ", espaco final " + other.getFootprintWidth() + "x" + other.getFootprintDepth() + ").");
        }

        String id = site.nextBuildingId(type);
        ColonyBuilding building = new ColonyBuilding(
                id,
                type,
                bp.getVariantId(),
                0,
                1,
                anchorX,
                anchorY,
                anchorZ,
                rotationSteps,
                mirrored,
                bp.getFootprintWidth(),
                bp.getFootprintDepth(),
                bp.getMaxHeight(),
                ColonyBuilding.State.CONSTRUCTING
        );
        site.addBuilding(building);

        int totalBlocks = bp.transformedBlocks(1, rotationSteps, mirrored).size();
        BuildOrder order = new BuildOrder(
                site.nextBuildOrderId(),
                BuildOrder.OrderType.BUILD,
                building.getId(),
                0,
                1,
                type == BuildingType.TOWN_HALL ? 100 : (type == BuildingType.BUILDER_HUT ? 90 : 50),
                totalBlocks,
                currentDay
        );
        site.getBuildOrderQueue().enqueue(order);
        return ActionResult.ok(
                type.getDisplayName() + " (" + bp.getDisplayName() + ") posicionada em ("
                        + anchorX + ", " + anchorY + ", " + anchorZ + "). Ordem de obra criada.",
                building,
                order
        );
    }

    // ------------------------------------------------------------------ upgrades

    /**
     * Scans a building's reserved footprint for non-whitelisted player blocks and collectible soft decor.
     * Existing blocks that belong to the building's own current-level blueprint are ignored so a
     * building never blocks its own upgrade.
     */
    public static FootprintScanResult scanFootprintForUpgrade(
            ColonyBuilding building,
            BuildingBlueprint blueprint,
            BlockReader reader
    ) {
        if (building == null || blueprint == null || reader == null) {
            return new FootprintScanResult(List.of(), List.of());
        }
        FootprintBox box = building.getFootprint();
        // Collect positions occupied by the building's own current level
        java.util.Set<String> ownBlocks = new java.util.HashSet<>();
        if (building.getLevel() > 0) {
            for (BlueprintBlock b : blueprint.transformedBlocks(
                    building.getLevel(), building.getRotationSteps(), building.isMirrored())) {
                int wx = building.getAnchorX() + b.dx();
                int wy = building.getAnchorY() + b.dy();
                int wz = building.getAnchorZ() + b.dz();
                ownBlocks.add(wx + "," + wy + "," + wz);
                // Multi-cell roof pieces (_Steep: cell above, _Shallow: cell on the high side) also own
                // their filler cell; the engine stores the roof id there, which is not an obstacle.
                int[] filler = RoofPieceFootprint.fillerCell(b);
                if (filler != null) {
                    ownBlocks.add((building.getAnchorX() + filler[0]) + "," + (building.getAnchorY() + filler[1])
                            + "," + (building.getAnchorZ() + filler[2]));
                }
            }
        }

        List<BlockingBlock> blockers = new ArrayList<>();
        List<CollectedDecor> softDecor = new ArrayList<>();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int z = box.minZ(); z <= box.maxZ(); z++) {
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    if (ownBlocks.contains(x + "," + y + "," + z)) {
                        continue;
                    }
                    String blockId = reader.getBlockId(x, y, z);
                    SoftDecorWhitelist.Classification cls = SoftDecorWhitelist.classify(blockId);
                    if (cls == SoftDecorWhitelist.Classification.BLOCKING_PLAYER_BLOCK) {
                        blockers.add(new BlockingBlock(x, y, z, blockId));
                    } else if (cls == SoftDecorWhitelist.Classification.SOFT_DECOR) {
                        softDecor.add(new CollectedDecor(
                                x, y, z, blockId, SoftDecorWhitelist.recoveryCommodityFor(blockId)));
                    }
                }
            }
        }
        return new FootprintScanResult(blockers, softDecor);
    }

    /**
     * Requests an upgrade of {@code buildingId} to {@code level + 1}, enforcing:
     * <ul>
     *   <li>Town Hall requires City Cane tier >= targetLevel</li>
     *   <li>Other buildings cannot exceed Town Hall level</li>
     *   <li>NPC growth governor ceiling (when {@code governor != null && registry != null})</li>
     *   <li>Non-destructive obstruction scan: player blocks block the upgrade; soft decor is collected</li>
     * </ul>
     */
    public static ActionResult requestUpgrade(
            ColonyWorldRegistry registry,
            NpcGrowthGovernor governor,
            ColonySite site,
            String buildingId,
            int heldCaneTier,
            BlockReader worldBlockReader,
            long currentDay
    ) {
        return requestUpgrade(
                registry,
                governor,
                site,
                buildingId,
                heldCaneTier,
                worldBlockReader,
                EMPTY_CONTAINER_READER,
                currentDay
        );
    }

    public static ActionResult requestUpgrade(
            ColonyWorldRegistry registry,
            NpcGrowthGovernor governor,
            ColonySite site,
            String buildingId,
            int heldCaneTier,
            BlockReader worldBlockReader,
            ContainerReader containerReader,
            long currentDay
    ) {
        if (site == null || buildingId == null) {
            return ActionResult.fail("Colonia ou predio invalido.");
        }
        Optional<ColonyBuilding> opt = site.findBuilding(buildingId);
        if (opt.isEmpty()) {
            return ActionResult.fail("Predio nao encontrado: " + buildingId);
        }
        ColonyBuilding building = opt.get();
        if (building.getLevel() >= BuildingType.MAX_LEVEL) {
            return ActionResult.fail(building.getType().getDisplayName() + " ja esta no nivel maximo (4).");
        }
        if (site.getBuildOrderQueue().getActiveOrderForBuilding(building.getId()).isPresent()) {
            return ActionResult.fail(building.getType().getDisplayName() + " ja possui uma ordem de obra em andamento.");
        }

        int nextLevel = building.getLevel() + 1;

        // Rule 1: Town Hall requires City Cane of matching tier (level N needs cane tier >= N)
        if (building.getType() == BuildingType.TOWN_HALL) {
            if (heldCaneTier < nextLevel) {
                return ActionResult.fail(
                        "Upgrade da Prefeitura para nivel " + nextLevel + " exige uma City Cane Tier " + nextLevel
                                + " (ou superior). Segure a City Cane Tier " + nextLevel + " na mao."
                );
            }
        } else {
            // Rule 2: Other buildings cannot exceed Town Hall level
            int thLevel = site.getTownHallLevel();
            if (nextLevel > thLevel) {
                return ActionResult.fail(
                        building.getType().getDisplayName() + " nao pode passar do nivel da Prefeitura (atual: Nv "
                                + thLevel + "). Evolua a Prefeitura primeiro."
                );
            }
        }

        // Rule 3: Hidden NPC growth ceiling
        if (governor != null && registry != null
                && !governor.canUpgradeNpcBuilding(registry, site, building.getType(), nextLevel)) {
            return ActionResult.fail("Colonia NPC estagnada pelo teto de crescimento.");
        }

        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));

        // Rule 4: Non-blocking footprint scan — ALL player blocks, furniture, chests, and soft decor
        // in the way are scheduled for removal by the Builder and safe storage in the Warehouse.
        BlockReader reader = worldBlockReader != null ? worldBlockReader : EMPTY_WORLD_READER;
        ContainerReader cReader = containerReader != null ? containerReader : EMPTY_CONTAINER_READER;
        FootprintScanResult scan = scanFootprintForUpgrade(building, bp, reader);

        building.setTargetLevel(nextLevel);
        building.setState(ColonyBuilding.State.UPGRADING);
        building.setBlockedReason(null);

        int totalBlocks = bp.transformedBlocks(nextLevel, building.getRotationSteps(), building.isMirrored()).size();
        BuildOrder order = new BuildOrder(
                site.nextBuildOrderId(),
                BuildOrder.OrderType.UPGRADE,
                building.getId(),
                building.getLevel(),
                nextLevel,
                building.getType() == BuildingType.TOWN_HALL ? 100 : 60,
                totalBlocks,
                currentDay
        );

        int totalRemovals = 0;
        for (BlockingBlock blk : scan.blockers()) {
            List<StoredItemEntry> contents = cReader.readContainerContents(blk.x(), blk.y(), blk.z());
            order.getPendingRemovals().add(new BuildOrder.PendingRemoval(blk.x(), blk.y(), blk.z(), blk.blockId(), contents));
            totalRemovals++;
        }
        for (CollectedDecor d : scan.softDecor()) {
            List<StoredItemEntry> contents = cReader.readContainerContents(d.x(), d.y(), d.z());
            order.getPendingRemovals().add(new BuildOrder.PendingRemoval(d.x(), d.y(), d.z(), d.blockId(), contents));
            site.recordRecoveredDecor(d.blockId());
            totalRemovals++;
        }

        site.getBuildOrderQueue().enqueue(order);

        String removalNote = "";
        if (totalRemovals > 0) {
            if (WarehouseStorageService.countWarehouseChests(site) > 0) {
                removalNote = " (" + totalRemovals + " bloco(s)/objeto(s) na area serao removidos pelo Construtor e guardados no Armazem)";
            } else {
                removalNote = " (" + totalRemovals + " bloco(s)/objeto(s) na area serao guardados no estoque pendente ate voce construir um Armazem)";
            }
        }
        return ActionResult.ok(
                "Ordem de upgrade criada: " + building.getType().getDisplayName() + " Nv " + building.getLevel()
                        + " -> Nv " + nextLevel + removalNote + ".",
                building,
                order,
                scan.softDecor()
        );
    }

    /**
     * Requests a REPAIR work order for an existing active building.
     */
    public static ActionResult requestRepair(ColonySite site, String buildingId, long currentDay) {
        if (site == null || buildingId == null) {
            return ActionResult.fail("Colonia ou predio invalido.");
        }
        Optional<ColonyBuilding> opt = site.findBuilding(buildingId);
        if (opt.isEmpty()) {
            return ActionResult.fail("Predio nao encontrado: " + buildingId);
        }
        ColonyBuilding building = opt.get();
        if (building.getLevel() <= 0) {
            return ActionResult.fail("Predio ainda nao foi construido.");
        }
        if (site.getBuildOrderQueue().getActiveOrderForBuilding(building.getId()).isPresent()) {
            return ActionResult.fail("Predio ja possui uma ordem ativa.");
        }
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));
        int totalBlocks = bp.transformedBlocks(building.getLevel(), building.getRotationSteps(), building.isMirrored()).size();
        BuildOrder order = new BuildOrder(
                site.nextBuildOrderId(),
                BuildOrder.OrderType.REPAIR,
                building.getId(),
                building.getLevel(),
                building.getLevel(),
                40,
                totalBlocks,
                currentDay
        );
        site.getBuildOrderQueue().enqueue(order);
        return ActionResult.ok("Ordem de reparo criada para " + building.getType().getDisplayName() + ".", building, order);
    }

    // ------------------------------------------------------------------ builder work order tick

    /**
     * Advances active {@link BuildOrder}s for one simulated day.
     * Consumes required materials from colony stock, assigns an available BUILDER colonist,
     * scales progress by the builder's Adaptability + Athletics skills, awards Builder XP,
     * and completes buildings when they finish the DECORATE stage.
     */
    public static void tickDailyBuildOrders(ColonySite site) {
        if (site == null) {
            return;
        }
        List<BuildOrder> active = site.getBuildOrderQueue().getActiveOrders();
        if (active.isEmpty()) {
            return;
        }
        List<ColonistRecord> builders = findBuilders(site);
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();

        int builderIndex = 0;
        for (BuildOrder order : active) {
            Optional<ColonyBuilding> optBuilding = site.findBuilding(order.getBuildingId());
            if (optBuilding.isEmpty()) {
                order.setCompleted(true);
                order.setStage(BuildStage.COMPLETE);
                continue;
            }
            ColonyBuilding building = optBuilding.get();
            BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                    .orElse(bpReg.getDefault(building.getType()));

            // Assign a builder if available
            ColonistRecord assignedBuilder = null;
            if (order.getAssignedBuilderId() != null) {
                assignedBuilder = site.findColonist(order.getAssignedBuilderId()).orElse(null);
            }
            if (assignedBuilder == null && !builders.isEmpty()) {
                assignedBuilder = builders.get(builderIndex % builders.size());
                order.setAssignedBuilderId(assignedBuilder.getId());
                builderIndex++;
            }

            // Consume materials once before leaving CLEAR
            if (!order.isMaterialsConsumed() && order.getOrderType() != BuildOrder.OrderType.REPAIR) {
                Map<Commodity, Integer> cost = bp.getMaterialsForLevel(order.getToLevel());
                if (!hasMaterials(site.getEconomy(), cost)) {
                    order.setBlockedReason("Faltam materiais no estoque: " + formatMissingMaterials(site.getEconomy(), cost));
                    continue;
                }
                consumeMaterials(site.getEconomy(), cost);
                order.setMaterialsConsumed(true);
                order.setBlockedReason(null);
            }

            // Speed: 0.65 stages/day base without dedicated builder, 1.1..2.4 stages/day with skilled BUILDER
            double stageStep;
            if (assignedBuilder != null) {
                int adapt = assignedBuilder.getSkillLevel(ColonistSkill.ADAPTABILITY);
                int ath = assignedBuilder.getSkillLevel(ColonistSkill.ATHLETICS);
                stageStep = 1.15 + (adapt * 0.012) + (ath * 0.008);
                ColonistProgression.awardWorkXp(assignedBuilder, 14.0);
            } else {
                stageStep = 0.65;
            }

            // Simulation night rule: lit sites work full speed; unlit sites work daytime only (reduced rate)
            double lightFactor = site.hasRecordedLightSources() ? 1.0 : UNLIT_SIMULATION_NIGHT_RATE;
            advanceOrderProgress(site, building, order, stageStep * lightFactor);
        }
    }

    /**
     * Daily simulation consistent with the physical Builder pace: advances only the workable order
     * (Town Hall first) by the blocks a Builder places in one in-game day ({@link BuilderPace}).
     * Works through the night like the physical Builder.
     */
    public static void tickDailyBuildOrdersPaced(ColonySite site, long currentDay) {
        if (site == null) {
            return;
        }
        Optional<BuildOrder> opt = NativeVillageDevelopment.nextWorkableOrder(site);
        if (opt.isEmpty()) {
            return;
        }
        BuildOrder order = opt.get();
        Optional<ColonyBuilding> optBuilding = site.findBuilding(order.getBuildingId());
        if (optBuilding.isEmpty()) {
            order.setCompleted(true);
            order.setStage(BuildStage.COMPLETE);
            return;
        }
        ColonyBuilding building = optBuilding.get();
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));

        List<ColonistRecord> builders = findBuilders(site);
        ColonistRecord assignedBuilder = null;
        if (order.getAssignedBuilderId() != null) {
            assignedBuilder = site.findColonist(order.getAssignedBuilderId()).orElse(null);
        }
        if (assignedBuilder == null && !builders.isEmpty()) {
            assignedBuilder = builders.get(0);
            order.setAssignedBuilderId(assignedBuilder.getId());
        }

        if (order.getOrderType() == BuildOrder.OrderType.DECONSTRUCT) {
            double budget = BuilderPace.blocksPerGameDay(assignedBuilder);
            double carry = dailyCarry.getOrDefault(order.getId(), 0.0) + budget;
            int whole = (int) Math.floor(carry + 1e-9);
            dailyCarry.put(order.getId(), carry - whole);
            int clearedNow = 0;
            for (BuildOrder.PendingRemoval pr : order.getPendingRemovals()) {
                if (clearedNow >= whole) {
                    break;
                }
                if (pr != null && !pr.isCleared()) {
                    WarehouseStorageService.recordRemovedBlockAndStore(
                            site, currentDay, building, pr.getX(), pr.getY(), pr.getZ(),
                            pr.getBlockId(), pr.getBlockId(), pr.getContainerContents(), null);
                    pr.setCleared(true);
                    clearedNow++;
                }
            }
            if (assignedBuilder != null && clearedNow > 0) {
                ColonistProgression.awardWorkXp(assignedBuilder, clearedNow * 1.2);
            }
            int done = 0;
            for (BuildOrder.PendingRemoval pr : order.getPendingRemovals()) {
                if (pr != null && pr.isCleared()) {
                    done++;
                }
            }
            order.setBlocksPlaced(done);
            order.setPlacedBlockIndex(done);
            if (!order.hasUnclearRemovals()) {
                dailyCarry.remove(order.getId());
                completeOrder(site, building, order);
            }
            return;
        }

        boolean requestDriven = site.isRequestDrivenBuilding() && !NativeVillageDevelopment.isNpcSettlement(site);
        if (!requestDriven && !order.isMaterialsConsumed() && order.getOrderType() != BuildOrder.OrderType.REPAIR) {
            Map<Commodity, Integer> cost = bp.getMaterialsForLevel(order.getToLevel());
            if (!hasMaterials(site.getEconomy(), cost)) {
                order.setBlockedReason("Faltam materiais no estoque: " + formatMissingMaterials(site.getEconomy(), cost));
                return;
            }
            consumeMaterials(site.getEconomy(), cost);
            order.setMaterialsConsumed(true);
            order.setBlockedReason(null);
        }

        if (order.getStage() == BuildStage.CLEAR && order.hasUnclearRemovals()) {
            clearPendingRemovalsToWarehouse(site, building, order, currentDay, null);
        }
        if (order.getStage() == BuildStage.CLEAR) {
            order.setStage(BuildStage.FRAME);
            order.setStageProgress(0.0);
        }

        List<PhysicalBuilderEngine.PlannedBlock> plan =
                PhysicalBuilderEngine.orderedBuildPlan(building, bp, order.getToLevel());
        int total = Math.max(1, plan.size());
        order.setTotalBlocks(total);

        if (requestDriven && !plan.isEmpty()) {
            int curIdx = Math.min(Math.max(order.getPlacedBlockIndex(), order.getBlocksPlaced()), plan.size() - 1);
            BuildStage curStage = plan.get(curIdx).stage();
            boolean ready = BuilderMaterialRequestService.ensureStageMaterialsReady(
                    site, building, bp, order, assignedBuilder, plan, curStage, currentDay, WarehouseChestAccessor.SIMULATION);
            if (!ready) {
                return;
            }
        }

        double budget = BuilderPace.blocksPerGameDay(assignedBuilder);
        // Optional night-light rule only if configured; Town Hall always works at night.
        if (BuilderPace.isNightRequiresLight() && building.getType() != BuildingType.TOWN_HALL
                && !site.hasRecordedLightSources()) {
            budget *= UNLIT_SIMULATION_NIGHT_RATE;
        }
        double carry = dailyCarry.getOrDefault(order.getId(), 0.0) + budget;
        int whole = (int) Math.floor(carry + 1e-9);
        dailyCarry.put(order.getId(), carry - whole);
        if (assignedBuilder != null && whole > 0) {
            ColonistProgression.awardWorkXp(assignedBuilder, whole * 1.2);
        }
        int idx = Math.max(order.getPlacedBlockIndex(), order.getBlocksPlaced());
        idx = Math.min(total, idx + whole);
        order.setPlacedBlockIndex(idx);
        order.setBlocksPlaced(idx);
        if (idx >= total) {
            dailyCarry.remove(order.getId());
            completeOrder(site, building, order);
            return;
        }
        if (!plan.isEmpty()) {
            BuildStage stage = plan.get(Math.min(idx, plan.size() - 1)).stage();
            order.setStage(stage);
            int inStage = 0;
            int doneInStage = 0;
            for (int i = 0; i < plan.size(); i++) {
                if (plan.get(i).stage() == stage) {
                    inStage++;
                    if (i < idx) {
                        doneInStage++;
                    }
                }
            }
            order.setStageProgress(inStage <= 0 ? 0.0 : Math.min(0.999, doneInStage / (double) inStage));
        }
    }

    private static final Map<String, Double> dailyCarry = new java.util.concurrent.ConcurrentHashMap<>();

    public static void advanceOrderProgress(
            ColonySite site,
            ColonyBuilding building,
            BuildOrder order,
            double stageDelta
    ) {
        double remaining = Math.max(0.0, stageDelta);
        while (remaining > 0.0 && !order.isCompleted()) {
            double needed = 1.0 - order.getStageProgress();
            if (remaining >= needed - 1e-6) {
                if (order.getStage() == BuildStage.CLEAR && order.hasUnclearRemovals()) {
                    clearPendingRemovalsToWarehouse(site, building, order, order.getCreatedDay(), null);
                }
                remaining -= needed;
                BuildStage next = order.getStage().next();
                order.setStage(next);
                order.setStageProgress(0.0);
                if (next == BuildStage.COMPLETE) {
                    completeOrder(site, building, order);
                    break;
                }
            } else {
                order.setStageProgress(order.getStageProgress() + remaining);
                remaining = 0.0;
            }
        }
        order.setBlocksPlaced((int) Math.round(order.getOverallProgress() * order.getTotalBlocks()));
    }

    /**
     * Clears any remaining {@link BuildOrder.PendingRemoval} entries on {@code order}, routing every
     * removed block and extracted container item into the colony Warehouse (or pending ledger).
     */
    public static WarehouseStorageService.DepositResult clearPendingRemovalsToWarehouse(
            ColonySite site,
            ColonyBuilding building,
            BuildOrder order,
            long gameDay,
            WarehouseStorageService.ChestDepositSink worldSink
    ) {
        if (site == null || order == null) {
            return new WarehouseStorageService.DepositResult(0, 0, 0, "");
        }
        int totalAttempted = 0;
        int totalStored = 0;
        int totalPending = 0;
        String lastNotice = "";
        for (BuildOrder.PendingRemoval pr : order.getPendingRemovals()) {
            if (pr == null || pr.isCleared()) {
                continue;
            }
            WarehouseStorageService.DepositResult r = WarehouseStorageService.recordRemovedBlockAndStore(
                    site,
                    gameDay,
                    building,
                    pr.getX(),
                    pr.getY(),
                    pr.getZ(),
                    pr.getBlockId(),
                    pr.getBlockId(),
                    pr.getContainerContents(),
                    worldSink
            );
            pr.setCleared(true);
            totalAttempted += r.totalItemsAttempted();
            totalStored += r.storedInWarehouse();
            totalPending += r.queuedInPending();
            if (r.playerNotice() != null && !r.playerNotice().isBlank()) {
                lastNotice = r.playerNotice();
            }
        }
        return new WarehouseStorageService.DepositResult(totalAttempted, totalStored, totalPending, lastNotice);
    }

    public static void completeOrder(ColonySite site, ColonyBuilding building, BuildOrder order) {
        order.setCompleted(true);
        order.setStage(BuildStage.COMPLETE);
        order.setStageProgress(1.0);
        order.setBlocksPlaced(order.getTotalBlocks());
        order.setBlockedReason(null);
        RequestManager.cancelRequestsForOrder(site, order.getId(), order.getCreatedDay());

        if (order.getOrderType() == BuildOrder.OrderType.DECONSTRUCT) {
            if (order.hasUnclearRemovals()) {
                clearPendingRemovalsToWarehouse(site, building, order, order.getCreatedDay(), null);
            }
            for (ColonistRecord c : site.getColonists()) {
                if (building.getId().equals(c.getHomeBuildingId())) {
                    c.setHomeBuildingId(null);
                    c.setHousingLevel(0);
                }
                if (building.getId().equals(c.getWorkBuildingId())) {
                    c.setWorkBuildingId(null);
                    c.setWorkBuildingLevel(0);
                }
            }
            site.removeBuilding(building.getId());
            return;
        }

        building.setLevel(order.getToLevel());
        building.setTargetLevel(order.getToLevel());
        building.setState(ColonyBuilding.State.ACTIVE);
        building.setBlockedReason(null);

        syncColonistBuildingLevels(site, building);
        if (building.getType().isResidential()) {
            autoAssignHousing(site);
        }
        if (building.getType() == BuildingType.WAREHOUSE) {
            WarehouseStorageService.flushPendingStorage(site, null);
        }
    }

    /**
     * Queues a Repair order for an existing active building at its current level.
     */
    public static ActionResult queueRepairOrder(ColonySite site, String buildingId, long currentDay) {
        if (site == null || buildingId == null || buildingId.isBlank()) {
            return ActionResult.fail("Colonia ou predio invalido.");
        }
        Optional<ColonyBuilding> opt = site.findBuilding(buildingId);
        if (opt.isEmpty()) {
            return ActionResult.fail("Predio nao encontrado: " + buildingId);
        }
        ColonyBuilding building = opt.get();
        if (building.getLevel() <= 0) {
            return ActionResult.fail("Predio ainda nao foi construido.");
        }
        for (BuildOrder existing : site.getBuildOrderQueue().getOrders()) {
            if (!existing.isCompleted() && building.getId().equals(existing.getBuildingId())) {
                return ActionResult.fail("Ja existe uma ordem ativa para este predio.");
            }
        }
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));
        List<PhysicalBuilderEngine.PlannedBlock> plan =
                PhysicalBuilderEngine.orderedBuildPlan(building, bp, building.getLevel());
        BuildOrder order = new BuildOrder(
                site.nextBuildOrderId(),
                BuildOrder.OrderType.REPAIR,
                building.getId(),
                building.getLevel(),
                building.getLevel(),
                15,
                Math.max(1, plan.size()),
                currentDay
        );
        order.setStage(BuildStage.FRAME);
        site.getBuildOrderQueue().enqueue(order);
        return ActionResult.ok("Ordem de reparo criada para " + building.getType().getDisplayName() + " (" + building.getId() + ").",
                building, order);
    }

    /**
     * Queues a Deconstruction order for an existing building.
     * Removes blocks top-to-bottom, returning every block and chest item to the Warehouse,
     * and frees the reserved footprint upon completion.
     */
    public static ActionResult queueDeconstructOrder(ColonySite site, String buildingId, long currentDay) {
        if (site == null || buildingId == null || buildingId.isBlank()) {
            return ActionResult.fail("Colonia ou predio invalido.");
        }
        Optional<ColonyBuilding> opt = site.findBuilding(buildingId);
        if (opt.isEmpty()) {
            return ActionResult.fail("Predio nao encontrado: " + buildingId);
        }
        ColonyBuilding building = opt.get();
        if (building.getLevel() <= 0) {
            site.removeBuilding(building.getId());
            return ActionResult.ok("Predio planejado removido.", building, null);
        }
        for (BuildOrder existing : site.getBuildOrderQueue().getOrders()) {
            if (!existing.isCompleted() && building.getId().equals(existing.getBuildingId())) {
                return ActionResult.fail("Ja existe uma ordem ativa para este predio.");
            }
        }
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));
        List<PhysicalBuilderEngine.PlannedBlock> plan =
                new ArrayList<>(PhysicalBuilderEngine.orderedBuildPlan(building, bp, building.getLevel()));
        // Deconstruct top-to-bottom (reverse height order)
        java.util.Collections.reverse(plan);

        BuildOrder order = new BuildOrder(
                site.nextBuildOrderId(),
                BuildOrder.OrderType.DECONSTRUCT,
                building.getId(),
                building.getLevel(),
                building.getLevel(),
                12,
                Math.max(1, plan.size()),
                currentDay
        );
        order.setMaterialsConsumed(true);
        order.setStage(BuildStage.CLEAR);
        for (PhysicalBuilderEngine.PlannedBlock pb : plan) {
            if (pb.material() != null && pb.material() != BlueprintMaterial.AIR) {
                order.getPendingRemovals().add(new BuildOrder.PendingRemoval(
                        pb.wx(), pb.wy(), pb.wz(), pb.material().defaultItemId(), List.of()));
            }
        }
        building.setState(ColonyBuilding.State.DECONSTRUCTING);
        site.getBuildOrderQueue().enqueue(order);
        return ActionResult.ok("Ordem de desconstrucao criada para " + building.getType().getDisplayName()
                + " (" + order.getPendingRemovals().size() + " blocos serao devolvidos ao Armazem).",
                building, order);
    }

    public static boolean hasMaterials(ColonyEconomyState eco, Map<Commodity, Integer> cost) {
        if (cost == null || cost.isEmpty()) {
            return true;
        }
        for (Map.Entry<Commodity, Integer> e : cost.entrySet()) {
            if (eco.getStock(e.getKey()) + 1e-6 < e.getValue()) {
                return false;
            }
        }
        return true;
    }

    public static void consumeMaterials(ColonyEconomyState eco, Map<Commodity, Integer> cost) {
        if (cost == null) {
            return;
        }
        for (Map.Entry<Commodity, Integer> e : cost.entrySet()) {
            eco.addStock(e.getKey(), -e.getValue(), false);
        }
    }

    public static String formatMissingMaterials(ColonyEconomyState eco, Map<Commodity, Integer> cost) {
        List<String> missing = new ArrayList<>();
        for (Map.Entry<Commodity, Integer> e : cost.entrySet()) {
            double have = eco.getStock(e.getKey());
            if (have + 1e-6 < e.getValue()) {
                missing.add(e.getKey().name() + " (" + (int) Math.floor(have) + "/" + e.getValue() + ")");
            }
        }
        return String.join(", ", missing);
    }

    private static List<ColonistRecord> findBuilders(ColonySite site) {
        List<ColonistRecord> out = new ArrayList<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && c.getRole() == WorkerRole.BUILDER) {
                out.add(c);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ housing & hire/fire

    public static ActionResult assignResident(ColonySite site, String houseId, String colonistId) {
        Optional<ColonyBuilding> optHouse = site.findBuilding(houseId);
        Optional<ColonistRecord> optCol = site.findColonist(colonistId);
        if (optHouse.isEmpty() || optCol.isEmpty()) {
            return ActionResult.fail("Casa ou colono nao encontrado.");
        }
        ColonyBuilding house = optHouse.get();
        ColonistRecord col = optCol.get();
        if (!house.getType().isResidential()) {
            return ActionResult.fail(house.getType().getDisplayName() + " nao e uma moradia.");
        }
        if (house.getLevel() <= 0) {
            return ActionResult.fail("A casa ainda nao terminou de ser construida.");
        }
        if (house.getResidentColonistIds().contains(col.getId())) {
            return ActionResult.ok(col.getName() + " ja mora em " + house.getId() + ".", house, null);
        }
        if (house.getRemainingHousingSlots() <= 0) {
            return ActionResult.fail("Casa lotada (capacidade: " + house.getHousingCapacity() + ").");
        }
        // Remove from previous house if any
        unassignResident(site, col.getId());
        house.addResident(col.getId());
        col.setHomeBuildingId(house.getId());
        col.setHousingLevel(house.getLevel());
        return ActionResult.ok(col.getName() + " atribuido a " + house.getId() + " (Nv " + house.getLevel() + ").", house, null);
    }

    public static void unassignResident(ColonySite site, String colonistId) {
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null) {
                b.removeResident(colonistId);
            }
        }
        site.findColonist(colonistId).ifPresent(c -> {
            c.setHomeBuildingId(null);
            c.setHousingLevel(0);
        });
    }

    public static int autoAssignHousing(ColonySite site) {
        int assigned = 0;
        for (ColonistRecord col : site.getColonists()) {
            if (col == null) {
                continue;
            }
            if (col.getHomeBuildingId() != null && site.findBuilding(col.getHomeBuildingId()).isPresent()) {
                continue;
            }
            for (ColonyBuilding b : site.getBuildings()) {
                if (b != null && b.getType().isResidential() && b.getRemainingHousingSlots() > 0) {
                    if (b.addResident(col.getId())) {
                        col.setHomeBuildingId(b.getId());
                        col.setHousingLevel(b.getLevel());
                        assigned++;
                        break;
                    }
                }
            }
        }
        return assigned;
    }

    public static ActionResult hireWorker(ColonySite site, String buildingId, String colonistId) {
        Optional<ColonyBuilding> optB = site.findBuilding(buildingId);
        Optional<ColonistRecord> optCol = site.findColonist(colonistId);
        if (optB.isEmpty() || optCol.isEmpty()) {
            return ActionResult.fail("Predio ou colono nao encontrado.");
        }
        ColonyBuilding building = optB.get();
        ColonistRecord col = optCol.get();
        if (!building.getType().isWorkBuilding()) {
            return ActionResult.fail(building.getType().getDisplayName() + " nao possui vagas de trabalho.");
        }
        if (building.getLevel() <= 0) {
            return ActionResult.fail("Predio ainda em construcao.");
        }
        if (building.getWorkerColonistIds().contains(col.getId())) {
            return ActionResult.ok(col.getName() + " ja trabalha em " + building.getId() + ".", building, null);
        }
        if (building.getRemainingWorkerSlots() <= 0) {
            return ActionResult.fail("Sem vagas em " + building.getType().getDisplayName()
                    + " (capacidade: " + building.getWorkerCapacity() + ").");
        }
        // Remove from previous workplace
        fireWorker(site, col.getId());
        building.addWorker(col.getId());
        col.setRole(building.getType().getWorkerRole());
        col.setWorkBuildingId(building.getId());
        col.setWorkBuildingLevel(building.getLevel());
        syncEconomyWorkerCounts(site);
        return ActionResult.ok(
                col.getName() + " contratado como " + ColonistRecord.roleDisplayName(col.getRole())
                        + " em " + building.getId() + ".",
                building,
                null
        );
    }

    public static ActionResult fireWorker(ColonySite site, String colonistId) {
        Optional<ColonistRecord> optCol = site.findColonist(colonistId);
        if (optCol.isEmpty()) {
            return ActionResult.fail("Colono nao encontrado: " + colonistId);
        }
        ColonistRecord col = optCol.get();
        for (ColonyBuilding b : site.getBuildings()) {
            if (b != null) {
                b.removeWorker(col.getId());
            }
        }
        col.setWorkBuildingId(null);
        col.setWorkBuildingLevel(1);
        syncEconomyWorkerCounts(site);
        return ActionResult.ok(col.getName() + " demitido do posto atual.", null, null);
    }

    /**
     * Returns colonists eligible for hiring into {@code buildingId}, sorted descending by the
     * building's primary job skill.
     */
    public static List<ColonistRecord> listCandidatesForBuilding(ColonySite site, String buildingId) {
        Optional<ColonyBuilding> optB = site.findBuilding(buildingId);
        if (optB.isEmpty() || !optB.get().getType().isWorkBuilding()) {
            return List.of();
        }
        ColonyBuilding building = optB.get();
        ColonistSkill primary = JobDefinition.forBuilding(building.getType())
                .map(JobDefinition::primarySkill)
                .orElse(ColonistSkill.ADAPTABILITY);

        List<ColonistRecord> candidates = new ArrayList<>();
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && !building.getWorkerColonistIds().contains(c.getId())) {
                candidates.add(c);
            }
        }
        candidates.sort(Comparator.comparingInt((ColonistRecord c) -> c.getSkillLevel(primary)).reversed()
                .thenComparing(ColonistRecord::getName));
        return candidates;
    }

    private static void syncColonistBuildingLevels(ColonySite site, ColonyBuilding building) {
        if (building.getType().isResidential()) {
            for (String cid : building.getResidentColonistIds()) {
                site.findColonist(cid).ifPresent(c -> c.setHousingLevel(building.getLevel()));
            }
        }
        if (building.getType().isWorkBuilding()) {
            for (String cid : building.getWorkerColonistIds()) {
                site.findColonist(cid).ifPresent(c -> c.setWorkBuildingLevel(building.getLevel()));
            }
        }
    }

    private static void syncEconomyWorkerCounts(ColonySite site) {
        int builders = 0;
        for (ColonistRecord c : site.getColonists()) {
            if (c != null && c.getRole() == WorkerRole.BUILDER) {
                builders++;
            }
        }
        site.getEconomy().setWorkerCount(WorkerRole.BUILDER, builders);
    }

    // ------------------------------------------------------------------ legacy save migration

    /**
     * Migrates a pre-Phase-2 procedural {@link ColonySite} into real {@link ColonyBuilding} records
     * (Town Hall + House + Builder's Hut / specialization work building) spaced cleanly with
     * non-overlapping level-4 footprints, and links existing colonists.
     */
    public static boolean migrateLegacySite(ColonySite site) {
        if (site == null || !site.getBuildings().isEmpty()) {
            return false;
        }
        ColonyStage stage = site.getStage();
        if (stage == null || stage == ColonyStage.DORMANT_RUIN || stage == ColonyStage.FAILED_RUIN
                || stage == ColonyStage.SELECTED_FOR_REVIVAL) {
            return false;
        }
        int baseLevel = Math.max(1, Math.min(BuildingType.MAX_LEVEL,
                com.hycolonies.core.colonist.ColonistFactory.stageHousingLevel(stage)));
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();

        // 1. Town Hall at colony anchor
        BuildingBlueprint thBp = bpReg.getDefault(BuildingType.TOWN_HALL);
        ColonyBuilding th = new ColonyBuilding(
                site.nextBuildingId(BuildingType.TOWN_HALL),
                BuildingType.TOWN_HALL,
                thBp.getVariantId(),
                baseLevel,
                baseLevel,
                site.getX(),
                site.getY(),
                site.getZ(),
                0,
                false,
                thBp.getFootprintWidth(),
                thBp.getFootprintDepth(),
                thBp.getMaxHeight(),
                ColonyBuilding.State.ACTIVE
        );
        th.setLegacyMigrated(true);
        site.addBuilding(th);

        // 2. House to the East (offset +14 blocks so 13x13 and 9x9 never overlap)
        BuildingBlueprint houseBp = bpReg.getDefault(BuildingType.HOUSE);
        ColonyBuilding house = new ColonyBuilding(
                site.nextBuildingId(BuildingType.HOUSE),
                BuildingType.HOUSE,
                houseBp.getVariantId(),
                baseLevel,
                baseLevel,
                site.getX() + 14,
                site.getY(),
                site.getZ(),
                0,
                false,
                houseBp.getFootprintWidth(),
                houseBp.getFootprintDepth(),
                houseBp.getMaxHeight(),
                ColonyBuilding.State.ACTIVE
        );
        house.setLegacyMigrated(true);
        site.addBuilding(house);

        // 3. Work building to the West (offset -15 blocks)
        BuildingType workType = switch (site.getSpecialization()) {
            case LOGGING -> BuildingType.LUMBER_CAMP;
            default -> BuildingType.FARM;
        };
        BuildingBlueprint workBp = bpReg.getDefault(workType);
        ColonyBuilding work = new ColonyBuilding(
                site.nextBuildingId(workType),
                workType,
                workBp.getVariantId(),
                baseLevel,
                baseLevel,
                site.getX() - 15,
                site.getY(),
                site.getZ(),
                0,
                false,
                workBp.getFootprintWidth(),
                workBp.getFootprintDepth(),
                workBp.getMaxHeight(),
                ColonyBuilding.State.ACTIVE
        );
        work.setLegacyMigrated(true);
        site.addBuilding(work);

        autoAssignHousing(site);
        return true;
    }

    public static String formatRequirementsSummary(ColonySite site, ColonyBuilding building) {
        if (building.getLevel() >= BuildingType.MAX_LEVEL) {
            return "Nivel maximo atingido (Nv 4/4).";
        }
        int next = building.getLevel() + 1;
        BlueprintRegistry bpReg = BlueprintRegistry.getInstance();
        BuildingBlueprint bp = bpReg.getBlueprint(building.getType(), building.getVariantId())
                .orElse(bpReg.getDefault(building.getType()));
        StringBuilder sb = new StringBuilder();
        sb.append("Proximo nivel (Nv ").append(next).append("): ");
        if (building.getType() == BuildingType.TOWN_HALL) {
            sb.append("City Cane Tier ").append(next).append(" | ");
        } else {
            sb.append("Prefeitura Nv >= ").append(next).append(" | ");
        }
        Map<Commodity, Integer> mats = bp.getMaterialsForLevel(next);
        List<String> parts = new ArrayList<>();
        for (Map.Entry<Commodity, Integer> e : mats.entrySet()) {
            int have = (int) Math.floor(site.getEconomy().getStock(e.getKey()));
            parts.add(String.format(Locale.US, "%s %d/%d", e.getKey().name(), have, e.getValue()));
        }
        sb.append(String.join(", ", parts));
        return sb.toString();
    }
}
