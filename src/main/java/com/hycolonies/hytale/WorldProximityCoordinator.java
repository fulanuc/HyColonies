package com.hycolonies.hytale;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.DeterministicRandom;
import com.hycolonies.core.ReconciliationDelta;
import com.hycolonies.core.ThreatEventRecord;
import com.hycolonies.core.WorldTimeCoordinator;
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

    private final Set<String> announcedCaravans = new HashSet<>();
    private int lastAnnouncedThreatCount = 0;
    private final Map<String, Boolean> npcActiveByColony = new HashMap<>();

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
            boolean mutated = false;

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

                    if (config.enablePhysicalBuilding) {
                        int builtBlocks = settlementBuilder.materializeIncremental(world, site, false);
                        if (builtBlocks > 0) {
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

                // 3. Physical caravan arrivals & raid warbands for nearby colonies
                if (playerNear && config.enableLiveNpcs) {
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
