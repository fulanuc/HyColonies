package com.hycolonies.hytale;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.ReconciliationDelta;
import com.hycolonies.core.ThreatEventRecord;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.PhysicalBuilderEngine;
import com.hycolonies.core.building.WarehouseStorageService;
import com.hycolonies.core.request.ColonistBubbleService;
import com.hycolonies.core.request.CourierEngine;
import com.hycolonies.core.request.RequestManager;
import com.hycolonies.core.request.WarehouseChestAccessor;
import com.hycolonies.core.request.WarehouseMinimumStockService;
import com.hycolonies.hytale.preview.CityCanePlanningTracker;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.Message;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lightweight periodic coordinator monitoring online player positions to:
 * 1) Automatically discover new ruins and native villages during exploration (respecting min spacing),
 * 2) Trigger idempotent visit reconciliation, incremental physical building, and live NPC spawning,
 * 3) Spawn physical caravan arrivals and raid warbands when events occur near players.
 */
public class WorldProximityCoordinator {

    private static final long DISCOVERY_KIND_SALT = 0x6A09E667F3BCC908L;
    private static final String[] RUIN_PREFIXES = {"Ashen", "Sunken", "Elder", "Broken", "Mossy", "Dusk"};
    private static final String[] RUIN_SUFFIXES = {"Watch", "Keep", "Outpost", "Sanctum", "Hollow", "Spire"};
    private static final String[] VILLAGE_PREFIXES = {"Oak", "River", "Sun", "Pine", "Amber", "Green"};
    private static final String[] VILLAGE_SUFFIXES = {"vale", "haven", "brook", "stead", "crest", "ford"};

    private final WorldTimeCoordinator timeCoordinator;
    private final HyColoniesConfig config;
    private final SettlementBuilder settlementBuilder;
    private final ColonyEntityManager entityManager;
    private final Runnable onMutationSave;
    private CityCanePlanningTracker planningTracker;
    private BirdEyePlacementController birdEyePlacement;

    private final Set<String> announcedCaravans = new HashSet<>();
    private int lastAnnouncedThreatCount = 0;
    private final Map<String, Boolean> npcActiveByColony = new HashMap<>();
    private final NightGatheringController nightGatheringController = new NightGatheringController();
    private final BedSleepController bedSleepController = new BedSleepController();
    private final Set<String> foundationDone = new HashSet<>();
    private final Map<String, NativeColonistWalker> nativeWalkersByWorld = new HashMap<>();
    private final Map<String, Long> lastBuilderTickMs = new HashMap<>();
    private final Map<String, Integer> materializedBlockIndex = new HashMap<>();

    /**
     * Places into the world the blocks that the offline/daily simulation already built while no
     * player was near, so a visiting player sees the current construction progress.
     */
    private void materializeSimulatedProgress(World world, ColonySite site) {
        if (world == null || site == null) {
            return;
        }
        com.hycolonies.core.building.BlueprintRegistry reg = com.hycolonies.core.building.BlueprintRegistry.getInstance();
        for (com.hycolonies.core.building.ColonyBuilding b : site.getBuildings()) {
            if (b == null) {
                continue;
            }
            com.hycolonies.core.building.BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(reg.getDefault(b.getType()));
            java.util.Optional<com.hycolonies.core.building.BuildOrder> order =
                    site.getBuildOrderQueue().getActiveOrderForBuilding(b.getId());
            int target;
            java.util.List<com.hycolonies.core.building.PhysicalBuilderEngine.PlannedBlock> plan;
            if (order.isPresent()) {
                int lvl = order.get().getToLevel();
                plan = com.hycolonies.core.building.PhysicalBuilderEngine.orderedBuildPlan(b, bp, lvl);
                target = Math.min(plan.size(), order.get().getPlacedBlockIndex());
            } else if (b.getLevel() > 0) {
                plan = com.hycolonies.core.building.PhysicalBuilderEngine.orderedBuildPlan(b, bp, b.getLevel());
                target = plan.size();
            } else {
                continue;
            }
            String key = site.getId() + "/" + b.getId() + "/" + (order.isPresent() ? order.get().getId() : "L" + b.getLevel());
            int done = materializedBlockIndex.getOrDefault(key, order.isPresent() ? 0 : -1);
            if (!order.isPresent() && done >= target) {
                continue;
            }
            if (order.isPresent() && target <= done) {
                continue;
            }
            // Only backfill blocks the simulation placed; blocks placed physically are already in the world.
            int from = Math.max(0, done);
            if (!order.isPresent()) {
                from = 0;
            }
            for (int i = from; i < target; i++) {
                com.hycolonies.core.building.PhysicalBuilderEngine.PlannedBlock pb = plan.get(i);
                settlementBuilder.placeSingleBlueprintBlock(world, pb.wx(), pb.wy(), pb.wz(), pb.material(), pb.facing());
            }
            materializedBlockIndex.put(key, target);
        }
    }

    private NativeColonistWalker nativeWalkerFor(World world) {
        if (!config.useNativePathfinding) {
            return null;
        }
        return nativeWalkersByWorld.computeIfAbsent(world.getName(), k -> new NativeColonistWalker(world, config));
    }

    public WorldProximityCoordinator(
            WorldTimeCoordinator timeCoordinator,
            HyColoniesConfig config,
            SettlementBuilder settlementBuilder,
            ColonyEntityManager entityManager,
            Runnable onMutationSave
    ) {
        this.timeCoordinator = timeCoordinator;
        this.config = config;
        this.settlementBuilder = settlementBuilder;
        this.entityManager = entityManager;
        this.onMutationSave = onMutationSave != null ? onMutationSave : () -> {};
    }

    /**
     * Pure deterministic discovery check (testable without a live Hytale server).
     * Registers a new ABANDONED_RUIN (70%) or NATIVE_VILLAGE (30%) near (px, py, pz)
     * when the player is at least {@code minSpacing} blocks away from all existing sites.
     */
    public void setPlanningContext(CityCanePlanningTracker planningTracker, BirdEyePlacementController birdEyePlacement) {
        this.planningTracker = planningTracker;
        this.birdEyePlacement = birdEyePlacement;
    }

    public static Optional<ColonySite> tryDiscoverNear(
            ColonyWorldRegistry registry,
            double px,
            double py,
            double pz,
            double minSpacing,
            double ruinRevivalChance
    ) {
        double safeSpacing = Math.max(32.0, minSpacing);
        int sectorSize = (int) Math.max(64, Math.round(safeSpacing));
        int sectorX = Math.floorDiv((int) Math.floor(px), sectorSize);
        int sectorZ = Math.floorDiv((int) Math.floor(pz), sectorSize);

        // Deterministic site anchor inside this sector
        long anchorHash = DeterministicRandom.seedForCoords(registry.getWorldSeed(), sectorX, sectorZ, DISCOVERY_KIND_SALT);
        int offsetX = DeterministicRandom.boundedInt(anchorHash, Math.max(16, sectorSize / 2)) - (sectorSize / 4);
        int offsetZ = DeterministicRandom.boundedInt(DeterministicRandom.mix64(anchorHash), Math.max(16, sectorSize / 2)) - (sectorSize / 4);
        int siteX = sectorX * sectorSize + (sectorSize / 2) + offsetX;
        int siteZ = sectorZ * sectorSize + (sectorSize / 2) + offsetZ;
        int siteY = (int) Math.round(py);

        // Respect minimum spacing against every already-registered site
        for (ColonySite existing : registry.getSites()) {
            if (existing.distanceTo(siteX, siteZ) < safeSpacing) {
                return Optional.empty();
            }
        }

        double kindRoll = DeterministicRandom.unitDouble(DeterministicRandom.mix64(anchorHash ^ 0x12345L));
        ColonySpecialization spec = ColonyWorldRegistry.pickSpecializationDeterministically(
                registry.getWorldSeed(), siteX, siteZ
        );

        ColonySite created;
        if (kindRoll < 0.70) {
            String name = RUIN_PREFIXES[DeterministicRandom.boundedInt(anchorHash, RUIN_PREFIXES.length)]
                    + " " + RUIN_SUFFIXES[DeterministicRandom.boundedInt(anchorHash >>> 16, RUIN_SUFFIXES.length)];
            String id = registry.generateSlugId(name);
            created = registry.registerAbandonedRuin(id, name, siteX, siteY, siteZ, ruinRevivalChance, spec);
        } else {
            String name = VILLAGE_PREFIXES[DeterministicRandom.boundedInt(anchorHash, VILLAGE_PREFIXES.length)]
                    + VILLAGE_SUFFIXES[DeterministicRandom.boundedInt(anchorHash >>> 16, VILLAGE_SUFFIXES.length)];
            String id = registry.generateSlugId(name);
            created = registry.registerNativeVillage(id, name, siteX, siteY, siteZ, spec);
        }
        return Optional.of(created);
    }

    /**
     * Polls all online players in {@code world} safely on the World thread.
     */
    public void pollWorld(World world) {
        if (world == null || !world.isAlive()) {
            return;
        }
        world.execute(() -> {
            Collection<PlayerRef> players = world.getPlayerRefs();
            Store<EntityStore> store = world.getEntityStore().getStore();
            List<PlayerPosition> playerPositions = new ArrayList<>();

            if (players != null) {
            for (PlayerRef pRef : players) {
                Ref<EntityStore> entityRef = pRef.getReference();
                if (entityRef == null || !entityRef.isValid()) {
                    continue;
                }
                TransformComponent tc = store.getComponent(entityRef, TransformComponent.getComponentType());
                if (tc != null) {
                    playerPositions.add(new PlayerPosition(pRef, tc.getPosition()));
                }
            }
            }

            ColonyWorldRegistry registry = timeCoordinator.getRegistry();
            for (PlayerPosition pp : playerPositions) {
                com.hycolonies.hytale.housing.HouseNameplateService.nearby(registry, pp.player(), pp.pos());
            }
            boolean mutated = false;

            // 0. City Cane planning mode: full final-level building previews only while holding City Cane
            if (planningTracker != null) {
                for (PlayerPosition pp : playerPositions) {
                    Ref<EntityStore> entityRef = pp.player().getReference();
                    if (entityRef != null && entityRef.isValid()) {
                        planningTracker.pollPlayer(
                                pp.player(), entityRef, store,
                                pp.pos().x(), pp.pos().z(),
                                registry, birdEyePlacement
                        );
                    }
                }
            }

            // 1. Automatic exploration discovery
            if (config.enableAutoDiscovery) {
                for (PlayerPosition pp : playerPositions) {
                    Optional<ColonySite> discovered = tryDiscoverNear(
                            registry,
                            pp.pos().x(), pp.pos().y(), pp.pos().z(),
                            config.discoveryMinSpacing,
                            config.ruinRevitalizationChance
                    );
                    if (discovered.isPresent()) {
                        ColonySite site = discovered.get();
                        mutated = true;
                        pp.player().sendMessage(Message.raw(String.format(
                                Locale.US,
                                "[HyColonies] Novo local descoberto: %s (%s / %s) em (%d, %d)!",
                                site.getName(), site.getOriginType(), site.getStage(), site.getX(), site.getZ()
                        )));
                    }
                }
            }

            // 2. Proximity reconciliation, incremental building, and live NPCs
            double radius = Math.max(24.0, config.proximityRadius);
            double despawnRadius = Math.max(radius, config.npcDespawnRadius);
            boolean anyPlayers = !playerPositions.isEmpty();
            for (ColonySite site : registry.getSites()) {
                List<PlayerRef> nearby = new ArrayList<>();
                double nearest = Double.POSITIVE_INFINITY;
                for (PlayerPosition pp : playerPositions) {
                    double dist = site.distanceTo(pp.pos().x(), pp.pos().z());
                    if (dist < nearest) {
                        nearest = dist;
                    }
                    if (dist <= radius) {
                        nearby.add(pp.player());
                    }
                }

                boolean playerNear = !nearby.isEmpty();
                if (playerNear) {
                    ReconciliationDelta delta = timeCoordinator.reconcileOnVisit(site.getId());
                    if (delta.hadPendingChanges()) {
                        mutated = true;
                        String msg = String.format(
                                Locale.US,
                                "[HyColonies] Bem-vindo a %s (%s)! Sincronizado: %+.1f HyCoins.",
                                site.getName(), site.getStage(), delta.treasuryDeltaHyCoins()
                        );
                        for (PlayerRef p : nearby) {
                            p.sendMessage(Message.raw(msg));
                        }
                    }

                    // Blueprint path: a discovered NPC village gets its Town Hall as a level-0
                    // construction site right away (before the daily tick), so the Builder raises it
                    // from the blueprint. The old procedural builder is no longer used here: dormant
                    // ruins never produced blocks (build tier 0), and reviving ruins in early stages
                    // would get procedural blocks that the blueprint Town Hall later overlaps.
                    if (config.enablePhysicalBuilding) {
                        if (com.hycolonies.core.building.NativeVillageDevelopment.prepareOnDiscovery(site, registry.getCurrentDay())) {
                            mutated = true;
                        }
                    }
                }

                if (config.enableLiveNpcs) {
                    boolean wasActive = Boolean.TRUE.equals(npcActiveByColony.get(site.getId()));
                    NpcProximityHysteresis.Action action = NpcProximityHysteresis.decide(
                            wasActive, nearest, anyPlayers, radius, despawnRadius
                    );
                    if (action == NpcProximityHysteresis.Action.SPAWN || action == NpcProximityHysteresis.Action.RETAIN) {
                        npcActiveByColony.put(site.getId(), true);
                    } else if (action == NpcProximityHysteresis.Action.DESPAWN) {
                        npcActiveByColony.put(site.getId(), false);
                    }
                    if (entityManager.applyProximityAction(world, site, action, config.maxVisibleNpcsPerColony)) {
                        mutated = true;
                    }
                }

                // 3. Physical Builder (layer-by-layer with light check) + Warehouse pending flush + Night campfire gathering
                if (playerNear && config.enableLiveNpcs) {
                    Set<String> activeWorkers = new HashSet<>();
                    if (config.enablePhysicalBuilding) {
                        NativeColonistWalker walker = nativeWalkerFor(world);
                        HytalePhysicalBuilderBridge builderBridge = new HytalePhysicalBuilderBridge(world, settlementBuilder, walker);
                        // Physical builder: foundation under the footprint and entrance steps, once per building level.
                        for (ColonyBuilding fb : site.getBuildings()) {
                            if (fb == null || fb.getTargetLevel() <= fb.getLevel() && fb.getLevel() <= 0) {
                                continue;
                            }
                            int fl = Math.max(fb.getLevel(), fb.getTargetLevel());
                            if (fl <= 0) {
                                continue;
                            }
                            String fkey = site.getId() + "/" + fb.getId() + "/" + fl;
                            if (!foundationDone.add(fkey)) {
                                continue;
                            }
                            var fbp = com.hycolonies.core.building.BlueprintRegistry.getInstance()
                                    .getBlueprint(fb.getType(), fb.getVariantId())
                                    .orElse(com.hycolonies.core.building.BlueprintRegistry.getInstance().getDefault(fb.getType()));
                            if (fbp != null) {
                                int fy = SettlementBuilder.resolveBuildingAnchorYOnce(world, fb);
                                settlementBuilder.fillFoundationAndEntranceSteps(world, fb, fbp, fl, fy);
                                settlementBuilder.clearVegetationInFootprint(world, fb, fbp, fl, fy);
                                if (fb.getLevel() > 0 && fb.getType() != null && fb.getType().isResidential()) {
                                    var plate = com.hycolonies.core.housing.HouseNameplateSpot.spot(fb);
                                    if (plate != null && !plate.fromBlueprint()) {
                                        settlementBuilder.placeSingleBlueprintBlock(world, plate.x(), plate.y(), plate.z(),
                                                com.hycolonies.core.building.BlueprintMaterial.SIGN, plate.facing());
                                    }
                                }
                            }
                        }
                        WarehouseStorageService.ChestDepositSink chestSink = HytaleWarehouseChestBridge.createDepositSink(world);
                        PhysicalBuilderEngine.BuilderLightConfig lightCfg = new PhysicalBuilderEngine.BuilderLightConfig(
                                config.builderWorksAtNightWithLight,
                                config.builderMinLightLevel,
                                config.builderNightRequiresLight
                        );
                        long nowMs = System.currentTimeMillis();
                        Long prevMs = lastBuilderTickMs.put(site.getId(), nowMs);
                        double elapsed = prevMs == null
                                ? Math.max(2L, config.proximityPollIntervalSeconds)
                                : Math.max(0.0, Math.min(120.0, (nowMs - prevMs) / 1000.0));
                        materializeSimulatedProgress(world, site);
                        PhysicalBuilderEngine.TickResult buildTick = PhysicalBuilderEngine.tickSite(
                                site,
                                registry.getCurrentDay(),
                                lightCfg,
                                builderBridge,
                                builderBridge,
                                chestSink,
                                elapsed
                        );
                        if (buildTick.blocksCleared() > 0 || buildTick.blocksPlaced() > 0
                                || buildTick.status() == PhysicalBuilderEngine.TickStatus.COMPLETED_ORDER) {
                            com.hycolonies.core.building.NativeVillageDevelopment.markPhysicallyBuilt(site, registry.getCurrentDay());
                        }
                        if (buildTick.isBuilderActivelyWorking() && buildTick.activeBuilderId() != null) {
                            activeWorkers.add(buildTick.activeBuilderId());
                        }
                        if (buildTick.blocksCleared() > 0 || buildTick.blocksPlaced() > 0
                                || buildTick.status() == PhysicalBuilderEngine.TickStatus.COMPLETED_ORDER) {
                            mutated = true;
                        }
                        if (buildTick.playerNotice() != null && !buildTick.playerNotice().isBlank()) {
                            for (PlayerRef p : nearby) {
                                p.sendMessage(Message.raw("[HyColonies] " + buildTick.playerNotice()));
                            }
                        }

                        // Auto-flush any pending items into live Warehouse chests when space exists
                        if (!site.getPendingWarehouseStorage().isEmpty()
                                && WarehouseStorageService.countWarehouseChests(site) > 0) {
                            WarehouseStorageService.DepositResult flushed =
                                    WarehouseStorageService.flushPendingStorage(site, chestSink);
                            if (flushed.storedInWarehouse() > 0) {
                                mutated = true;
                                String fMsg = "[HyColonies] " + flushed.storedInWarehouse()
                                        + " item(ns) do estoque pendente foram guardados nos baus do Armazem de "
                                        + site.getName() + ".";
                                for (PlayerRef p : nearby) {
                                    p.sendMessage(Message.raw(fMsg));
                                }
                            }
                        }
                    }

                    // 3b. Phase 1 Logistics: sync live Warehouse chests, evaluate minimum stock, resolve requests, tick physical Couriers & bubbles
                    WarehouseChestAccessor liveChestAccessor = HytaleWarehouseChestBridge.createChestAccessor(world);
                    // Apply food eaten from the ledger while the colony was unattended to the real chests first.
                    if (!site.getPendingFoodWithdrawals().isEmpty()) {
                        for (java.util.Map.Entry<String, Integer> fw : new java.util.ArrayList<>(site.getPendingFoodWithdrawals().entrySet())) {
                            if (fw.getValue() != null && fw.getValue() > 0) {
                                liveChestAccessor.withdraw(site, fw.getKey(), fw.getValue());
                            }
                        }
                        site.getPendingFoodWithdrawals().clear();
                    }
                    liveChestAccessor.syncToSite(site);
                    WarehouseMinimumStockService.evaluateColony(site, registry.getCurrentDay(), liveChestAccessor);
                    if (RequestManager.resolveAll(site, registry.getCurrentDay(), liveChestAccessor) > 0) {
                        mutated = true;
                    }
                    HytaleCourierBridge courierBridge = new HytaleCourierBridge(world, nativeWalkerFor(world));
                    CourierEngine.TickSummary courierTick =
                            CourierEngine.tickPhysical(site, registry.getCurrentDay(), courierBridge, liveChestAccessor);
                    if (courierTick.pickupsCompleted() > 0 || courierTick.deliveriesCompleted() > 0) {
                        mutated = true;
                    }
                    activeWorkers.addAll(courierTick.busyCourierIds());
                    if (config.requestBubblesEnabled) {
                        ColonistBubbleService.refreshBubbles(site);
                        ColonistNameplateSync.syncColonyNameplates(world, site);
                    }

                    // 3c. Physical Farmer: tends real FARMLAND plots (plant, grow, harvest) and stores food.
                    if (config.enablePhysicalBuilding) {
                        com.hycolonies.core.farming.FarmerEngine.TickResult farmTick =
                                com.hycolonies.core.farming.FarmerEngine.tickPhysical(
                                        site,
                                        registry.getCurrentDay(),
                                        Math.max(2L, config.proximityPollIntervalSeconds),
                                        new HytaleFarmerBridge(world, settlementBuilder, nativeWalkerFor(world)),
                                        liveChestAccessor
                                );
                        if (farmTick.planted() > 0 || farmTick.harvested() > 0 || farmTick.deposited() > 0) {
                            mutated = true;
                        }
                        activeWorkers.addAll(farmTick.busyFarmerIds());
                        // Only a loaded farmer NPC tends the plots; otherwise the daily fallback still produces.
                        if (farmTick.loadedFarmers() > 0) {
                            com.hycolonies.core.farming.FarmerEngine.PHYSICALLY_TENDED_DAY.put(site.getId(), registry.getCurrentDay());
                        }
                    }

                    nightGatheringController.setNativeWalker(nativeWalkerFor(world));
                    // Housed colonists sleep in their own house; the rest gather at the Town Hall campfire.
                    bedSleepController.setNativeWalker(nativeWalkerFor(world));
                    bedSleepController.tickColonyOnWorldThread(world, site, activeWorkers);
                    Set<String> gatheringExcluded = new HashSet<>(activeWorkers);
                    gatheringExcluded.addAll(com.hycolonies.core.colonist.BedSleepPlanner.housedColonists(site));
                    nightGatheringController.tickColonyOnWorldThread(world, site, config, gatheringExcluded);
                    dispatchNearbyEvents(world, registry, site, nearby);
                }
            }

            if (mutated) {
                onMutationSave.run();
            }
        });
    }

    private void dispatchNearbyEvents(
            World world,
            ColonyWorldRegistry registry,
            ColonySite site,
            List<PlayerRef> nearbyPlayers
    ) {
        for (CaravanRecord caravan : registry.getCaravans()) {
            if (caravan.getStatus() == CaravanRecord.Status.DELIVERED
                    && caravan.getDestinationColonyId().equals(site.getId())
                    && announcedCaravans.add(caravan.getId())) {
                entityManager.spawnCaravanArrival(world, site, caravan, nearbyPlayers);
            }
        }

        List<ThreatEventRecord> threats = registry.getRecentThreats();
        if (threats.size() > lastAnnouncedThreatCount) {
            for (int i = lastAnnouncedThreatCount; i < threats.size(); i++) {
                ThreatEventRecord threat = threats.get(i);
                if (threat.getTargetColonyId().equals(site.getId())) {
                    entityManager.spawnRaidWarband(world, site, threat, nearbyPlayers);
                }
            }
            lastAnnouncedThreatCount = threats.size();
        }
    }

    private record PlayerPosition(PlayerRef player, Vector3d pos) {
    }
}
