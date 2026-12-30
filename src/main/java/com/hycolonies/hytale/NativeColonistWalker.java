package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.movement.BuildingEntrances;
import com.hycolonies.core.movement.RoadRoutePlanner;
import com.hycolonies.core.movement.WalkProgressTracker;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.npc.NPCPlugin;
import com.hypixel.hytale.server.npc.components.NPCComponent;
import com.hypixel.hytale.server.npc.role.support.StateSupport;
import com.hypixel.hytale.server.npc.systems.RoleChangeSystem;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Drives colonist NPCs with Hytale's native walking.
 *
 * <p>Native NPCs (Kweebecs etc.) are driven by Role JSON: a {@code Leash} sensor exposes the NPC's
 * leash point ({@code NPCComponent.getLeashPoint()}) and a {@code Seek} body motion with
 * {@code UsePathfinder} walks there using the native A* ({@code AStarWithTarget}) and
 * {@code PathFollower}. HyColonies ships the role {@value #COLONIST_ROLE}, switches colonist NPCs to
 * it, and moves their leash point to the next steering point: a road-route waypoint
 * ({@link RoadRoutePlanner}) or the destination itself.</p>
 */
public final class NativeColonistWalker {

    public static final String COLONIST_ROLE = "HyColonies_Colonist";
    private static final Logger LOG = Logger.getLogger("HyColonies");

    public enum WalkStatus {
        ARRIVED,
        WALKING,
        /** Native path failed or NPC is not on the colonist role: caller should use the legacy step. */
        NEEDS_FALLBACK,
        NOT_LOADED
    }

    private static final class Trip {
        String destinationKey;
        List<RoadRoutePlanner.Waypoint> route;
        int index;
        int steeringIndex = -1;
    }

    private final World world;
    private final HyColoniesConfig config;
    private final WalkProgressTracker progress;
    private final Map<String, Trip> trips = new HashMap<>();
    private final Map<String, double[]> lastCommandedTarget = new HashMap<>();
    private Boolean roleAvailable;
    private boolean roleMissingLogged;

    public NativeColonistWalker(World world, HyColoniesConfig config) {
        this.world = world;
        this.config = config;
        this.progress = new WalkProgressTracker(config.nativePathStuckSeconds, config.nativePathRetrySeconds);
    }

    public boolean isEnabled() {
        return config.useNativePathfinding && isRoleAvailable();
    }

    public boolean isRoleAvailable() {
        if (roleAvailable == null || !roleAvailable) {
            try {
                NPCPlugin plugin = NPCPlugin.get();
                roleAvailable = plugin != null && plugin.getIndex(COLONIST_ROLE) >= 0;
            } catch (RuntimeException e) {
                roleAvailable = false;
            }
            if (!roleAvailable && !roleMissingLogged) {
                roleMissingLogged = true;
                LOG.warning("[HyColonies] Role " + COLONIST_ROLE + " not loaded; colonists keep legacy step movement.");
            }
        }
        return roleAvailable;
    }

    public Ref<EntityStore> resolve(String uuidStr) {
        if (world == null || uuidStr == null || uuidStr.isBlank()) {
            return null;
        }
        try {
            Ref<EntityStore> ref = world.getEntityStore().getRefFromUUID(UUID.fromString(uuidStr));
            return (ref != null && ref.isValid()) ? ref : null;
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** Switches the NPC to the colonist role if it is not already on it. Returns true if it is (or will be) on it. */
    public boolean ensureColonistRole(Ref<EntityStore> ref) {
        if (ref == null || !isRoleAvailable()) {
            return false;
        }
        try {
            Store<EntityStore> store = world.getEntityStore().getStore();
            NPCComponent npc = store.getComponent(ref, NPCComponent.getComponentType());
            if (npc == null || npc.getRole() == null) {
                return false;
            }
            if (COLONIST_ROLE.equals(npc.getRoleName())) {
                return true;
            }
            int idx = NPCPlugin.get().getIndex(COLONIST_ROLE);
            RoleChangeSystem.requestRoleChange(ref, npc.getRole(), idx, false, store);
            return false; // applied on a later tick
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean isOnColonistRole(Ref<EntityStore> ref) {
        try {
            NPCComponent npc = world.getEntityStore().getStore().getComponent(ref, NPCComponent.getComponentType());
            return npc != null && COLONIST_ROLE.equals(npc.getRoleName());
        } catch (RuntimeException e) {
            return false;
        }
    }

    public Vector3d position(Ref<EntityStore> ref) {
        TransformComponent tc = world.getEntityStore().getStore().getComponent(ref, TransformComponent.getComponentType());
        return tc == null ? null : new Vector3d(tc.getPosition());
    }

    /**
     * Steers {@code npcUuid} toward the destination using native pathfinding.
     *
     * @param reach horizontal distance at which the destination counts as reached
     */
    public WalkStatus walkTo(ColonySite site, String npcUuid, double destX, double destY, double destZ, double reach) {
        Ref<EntityStore> ref = resolve(npcUuid);
        if (ref == null) {
            return WalkStatus.NOT_LOADED;
        }
        if (!isEnabled()) {
            return WalkStatus.NEEDS_FALLBACK;
        }
        if (!ensureColonistRole(ref) || !isOnColonistRole(ref)) {
            return WalkStatus.NEEDS_FALLBACK;
        }
        Vector3d pos = position(ref);
        if (pos == null) {
            return WalkStatus.NEEDS_FALLBACK;
        }
        long now = System.currentTimeMillis();
        double ddx = destX - pos.x;
        double ddz = destZ - pos.z;
        double destDist = Math.sqrt(ddx * ddx + ddz * ddz);
        String destKey = Math.round(destX * 2) + ":" + Math.round(destZ * 2);
        if (destDist <= reach) {
            setLeash(ref, pos.x, pos.y, pos.z);
            progress.update(npcUuid, destKey, 0.0, true, now);
            trips.remove(npcUuid);
            return WalkStatus.ARRIVED;
        }

        Trip trip = trips.get(npcUuid);
        if (trip == null || !destKey.equals(trip.destinationKey)) {
            trip = new Trip();
            trip.destinationKey = destKey;
            trip.route = planRoute(site, pos, destX, destY, destZ);
            trip.index = 0;
            trips.put(npcUuid, trip);
        }
        int steering = RoadRoutePlanner.selectSteeringIndex(trip.route, trip.index, pos.x, pos.z, 1.3,
                config.nativePathLookaheadBlocks);
        RoadRoutePlanner.Waypoint wp = trip.route.get(Math.max(0, steering));
        double sdx = wp.x() - pos.x;
        double sdz = wp.z() - pos.z;
        double steerDist = Math.sqrt(sdx * sdx + sdz * sdz);
        if (steering != trip.steeringIndex) {
            trip.steeringIndex = steering;
            trip.index = steering;
            progress.steeringPointChanged(npcUuid, steerDist, now);
        }

        WalkProgressTracker.Decision decision = progress.update(npcUuid, destKey, steerDist, false, now);
        if (decision == WalkProgressTracker.Decision.FALLBACK) {
            if (progress.shouldLogFallback(npcUuid)) {
                LOG.warning(String.format(
                        "[HyColonies] Colonist NPC %s stuck walking to (%.1f, %.1f, %.1f) for %.0fs; using step fallback.",
                        npcUuid, destX, destY, destZ, config.nativePathStuckSeconds));
            }
            // keep the leash pinned where the NPC is so the role does not fight the fallback
            setLeash(ref, pos.x, pos.y, pos.z);
            return WalkStatus.NEEDS_FALLBACK;
        }
        setLeash(ref, wp.x(), wp.y(), wp.z());
        return WalkStatus.WALKING;
    }

    /**
     * Walks inside a building toward its stairs without the ground-level road route, which would
     * flatten every intermediate point to the ground floor.
     */
    public WalkStatus walkStairs(String npcUuid, double x, double y, double z,
                                 double steerX, double steerY, double steerZ) {
        Ref<EntityStore> ref = resolve(npcUuid);
        if (ref == null) return WalkStatus.NOT_LOADED;
        if (!isEnabled() || !ensureColonistRole(ref) || !isOnColonistRole(ref)) return WalkStatus.NEEDS_FALLBACK;
        Vector3d pos = position(ref);
        if (pos == null) return WalkStatus.NEEDS_FALLBACK;
        long now = System.currentTimeMillis();
        String key = "stairs:" + Math.round(x * 2) + ":" + Math.round(y * 2) + ":" + Math.round(z * 2);
        trips.remove(npcUuid);
        // Horizontal distance alone would report arrival while standing under the next step.
        double distance = Math.sqrt((x - pos.x) * (x - pos.x) + (y - pos.y) * (y - pos.y)
                + (z - pos.z) * (z - pos.z));
        double steerDistance = Math.sqrt((steerX - pos.x) * (steerX - pos.x)
                + (steerY - pos.y) * (steerY - pos.y) + (steerZ - pos.z) * (steerZ - pos.z));
        WalkProgressTracker.Decision decision = progress.update(npcUuid, key, Math.min(distance, steerDistance), false, now);
        if (decision == WalkProgressTracker.Decision.FALLBACK) {
            if (progress.shouldLogFallback(npcUuid)) {
                LOG.warning(String.format(
                        "[HyColonies] Colonist NPC %s stuck on stairs walking to (%.1f, %.1f, %.1f) for %.0fs; using step fallback.",
                        npcUuid, x, y, z, config.nativePathStuckSeconds));
            }
            setLeash(ref, pos.x, pos.y, pos.z);
            return WalkStatus.NEEDS_FALLBACK;
        }
        setLeash(ref, steerX, steerY, steerZ);
        return WalkStatus.WALKING;
    }

    private List<RoadRoutePlanner.Waypoint> planRoute(ColonySite site, Vector3d pos, double destX, double destY, double destZ) {
        RoadRoutePlanner.Waypoint dest = new RoadRoutePlanner.Waypoint(destX, destY, destZ);
        if (!config.preferRoads || site == null) {
            return List.of(dest);
        }
        try {
            BuildingManager.BlockReader reader = SettlementBuilder.createWorldBlockReader(world);
            RoadRoutePlanner.SurfaceSampler sampler = new RoadRoutePlanner.SurfaceSampler() {
                @Override
                public String groundBlockId(int x, int z) {
                    int sy = com.hycolonies.core.movement.ColonistGroundResolver.resolveWalkableY(reader, site, x, z, site.getY());
                    return reader.getBlockId(x, sy - 1, z);
                }

                @Override
                public int standY(int x, int z) {
                    return com.hycolonies.core.movement.ColonistGroundResolver.resolveWalkableY(reader, site, x, z, site.getY());
                }
            };
            int gx = (int) Math.floor(destX);
            int gz = (int) Math.floor(destZ);
            int[] door = null;
            Optional<ColonyBuilding> near = BuildingEntrances.buildingNear(site.getBuildings(), destX, destZ, 6.0);
            if (near.isPresent()) {
                int[] e = BuildingEntrances.entranceOutside(near.get());
                if (e != null && (Math.abs(e[0] + 0.5 - destX) > 1.5 || Math.abs(e[2] + 0.5 - destZ) > 1.5)) {
                    door = e;
                }
            }
            RoadRoutePlanner.CostSettings costs = new RoadRoutePlanner.CostSettings(
                    config.roadCostMultiplier, config.grassCostMultiplier, config.cropCostMultiplier,
                    config.roadBlockIds, config.roadSearchRadius);
            RoadRoutePlanner.Route route = RoadRoutePlanner.plan(sampler,
                    (int) Math.floor(pos.x), (int) Math.floor(pos.z), gx, gz, door, costs);
            List<RoadRoutePlanner.Waypoint> planned = route.waypoints().isEmpty() ? List.of(dest) : route.waypoints();
            return densifySlope(sampler, pos, planned);
        } catch (RuntimeException e) {
            return List.of(dest);
        }
    }


    /**
     * On slopes the native leash is the far destination, and a 1-block rise (stairs, half blocks,
     * foundation steps) can stall the NPC until the 12 s stuck timer. Insert intermediate points
     * about every 2 blocks, with Y taken from the standing height of that column, so the leash
     * climbs the slope in short steps.
     */
    private static List<RoadRoutePlanner.Waypoint> densifySlope(
            RoadRoutePlanner.SurfaceSampler sampler,
            Vector3d pos,
            List<RoadRoutePlanner.Waypoint> route
    ) {
        List<RoadRoutePlanner.Waypoint> out = new ArrayList<>();
        double px = pos.x;
        double pz = pos.z;
        for (RoadRoutePlanner.Waypoint wp : route) {
            double dx = wp.x() - px;
            double dz = wp.z() - pz;
            double dist = Math.sqrt(dx * dx + dz * dz);
            int steps = (int) Math.floor(dist / 2.0);
            for (int i = 1; i <= steps; i++) {
                double t = (i * 2.0) / dist;
                if (t >= 0.98) {
                    break;
                }
                double x = px + dx * t;
                double z = pz + dz * t;
                double y = sampler.standY((int) Math.floor(x), (int) Math.floor(z));
                out.add(new RoadRoutePlanner.Waypoint(x, y, z));
            }
            out.add(wp);
            px = wp.x();
            pz = wp.z();
        }
        return out.isEmpty() ? route : out;
    }
    public void setLeash(Ref<EntityStore> ref, double x, double y, double z) {
        try {
            NPCComponent npc = world.getEntityStore().getStore().getComponent(ref, NPCComponent.getComponentType());
            if (npc != null) {
                npc.setLeashPoint(new Vector3d(x, y, z));
            }
        } catch (RuntimeException ignored) {
            // NPC without role component
        }
    }

    /** Pins the leash to the NPC's current position so it stops walking. */
    public void holdPosition(String npcUuid) {
        Ref<EntityStore> ref = resolve(npcUuid);
        if (ref == null || !isOnColonistRole(ref)) {
            return;
        }
        Vector3d pos = position(ref);
        if (pos != null) {
            setLeash(ref, pos.x, pos.y, pos.z);
        }
        trips.remove(npcUuid);
        progress.clear(npcUuid);
    }

    public void setRoleState(String npcUuid, String state) {
        Ref<EntityStore> ref = resolve(npcUuid);
        if (ref == null || !isOnColonistRole(ref)) {
            return;
        }
        try {
            Store<EntityStore> store = world.getEntityStore().getStore();
            StateSupport states = store.getComponent(ref, StateSupport.getComponentType());
            if (states != null && !state.equals(states.getStateName())) {
                states.setState(ref, state, null, store);
            }
        } catch (RuntimeException ignored) {
            // state support missing
        }
    }

    public void forget(String npcUuid) {
        trips.remove(npcUuid);
        progress.clear(npcUuid);
        lastCommandedTarget.remove(npcUuid);
    }
}
