package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.colonist.BedSleepPlanner;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.protocol.MovementStates;
import com.hypixel.hytale.server.core.entity.movement.MovementStatesComponent;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * At night, colonists with a bed in their finished house walk to the standing spot beside the bed
 * and sleep there (native {@link MovementStates#sleeping}) until dawn. Colonists without a bed keep
 * the night gathering behaviour.
 */
public final class BedSleepController {

    private final Map<String, Set<String>> sleepingByColony = new HashMap<>();
    private NativeColonistWalker walker;

    public void setNativeWalker(NativeColonistWalker walker) {
        this.walker = walker;
    }

    /** @return NPC uuids currently sleeping, to exclude them from the night gathering. */
    public Set<String> tickColonyOnWorldThread(World world, ColonySite site, Set<String> busyColonistIds) {
        Set<String> sleeping = new HashSet<>();
        if (world == null || site == null) {
            return sleeping;
        }
        boolean night = HytalePhysicalBuilderBridge.isWorldNightTime(world);
        boolean builderEarly = !night && isBuilderBedtime(world);
        if (!night && !builderEarly) {
            wakeColony(world, site);
            return sleeping;
        }
        Map<String, BedSleepPlanner.BedSlot> beds = new java.util.LinkedHashMap<>(BedSleepPlanner.assign(site));
        // Residents without a bed still sleep inside their own house.
        beds.putAll(BedSleepPlanner.homelessInOwnHouse(site, beds));
        EntityStore entityStore = world.getEntityStore();
        Store<EntityStore> store = entityStore.getStore();
        for (Map.Entry<String, BedSleepPlanner.BedSlot> e : beds.entrySet()) {
            if (busyColonistIds != null && busyColonistIds.contains(e.getKey())) {
                // Builder bedtime is a state, not an edge: once it is 19:45 or later, the builder
                // goes to bed even if the physical builder still reports the colonist as busy.
                if (!(builderEarly || night) || cRole(site, e.getKey()) != com.hycolonies.core.WorkerRole.BUILDER) {
                    continue;
                }
                if (!night && !builderEarly) {
                    continue;
                }
            }
            ColonistRecord c = site.findColonist(e.getKey()).orElse(null);
            if (c == null || c.getNpcUuid() == null || c.getNpcUuid().isBlank()) {
                continue;
            }
            if (builderEarly && !night && c.getRole() != com.hycolonies.core.WorkerRole.BUILDER) {
                continue;
            }
            Ref<EntityStore> ref = resolveRef(entityStore, c.getNpcUuid());
            if (ref == null) {
                continue;
            }
            BedSleepPlanner.BedSlot bed = e.getValue();
            boolean arrived = false;
            // Walk to the bed cell. Arrival is horizontal in the native walker, so a colonist standing
            // on the floor under an upstairs bed would count as arrived. Require the bed height too.
            double tx = bed.x() + 0.5;
            double tz = bed.z() + 0.5;
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            if (walker != null && walker.isEnabled()) {
                double[] stairTarget = nextStairWaypoint(site, c.getNpcUuid(), bed, tc);
                NativeColonistWalker.WalkStatus st;
                if (stairTarget == null) {
                    st = walker.walkTo(site, c.getNpcUuid(), tx, bed.y(), tz, 1.6);
                } else if (stairTarget[6] == 2) {
                    st = walker.walkTo(site, c.getNpcUuid(), stairTarget[0], stairTarget[1], stairTarget[2], 1.0);
                } else {
                    st = walker.walkStairs(c.getNpcUuid(),
                            stairTarget[0], stairTarget[1], stairTarget[2],
                            stairTarget[3], stairTarget[4], stairTarget[5]);
                }
                arrived = st == NativeColonistWalker.WalkStatus.ARRIVED;
                if (tc != null && arrived && Math.abs(tc.getPosition().y - bed.y()) > 1.25) {
                    arrived = false;
                }
                if (!arrived && st == NativeColonistWalker.WalkStatus.NEEDS_FALLBACK && tc != null && stairTarget != null) {
                    // Stuck on the internal stair: step onto the next stair waypoint instead of cutting through the floor.
                    tc.setPosition(new Vector3d(stairTarget[0], stairTarget[1], stairTarget[2]));
                } else if (!arrived && (st == NativeColonistWalker.WalkStatus.NEEDS_FALLBACK
                        || st == NativeColonistWalker.WalkStatus.ARRIVED) && tc != null) {
                    // Stuck near the house, or horizontally at the bed but on the wrong floor:
                    // after the walker gives up, put the colonist on the bed, including upstairs.
                    Vector3d pos = tc.getPosition();
                    double dx = tx - pos.x;
                    double dz = tz - pos.z;
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist <= 8.0 || st == NativeColonistWalker.WalkStatus.ARRIVED) {
                        tc.setPosition(new Vector3d(tx, bed.y(), tz));
                        arrived = true;
                    } else {
                        double step = Math.min(1.5, dist);
                        double nx = pos.x + dx / dist * step;
                        double nz = pos.z + dz / dist * step;
                        double ny = pos.y;
                        if (Math.abs(bed.y() - pos.y) <= 1.25) {
                            ny = bed.y();
                        }
                        tc.setPosition(new Vector3d(nx, ny, nz));
                    }
                }
            } else if (tc != null) {
                tc.setPosition(new Vector3d(tx, bed.y(), tz));
                arrived = true;
            }
            if (arrived) {
                lieInBed(world, store, ref, bed);
                sleeping.add(c.getNpcUuid());
            }
        }
        Set<String> prev = sleepingByColony.get(site.getId());
        if (prev != null) {
            for (String uuid : prev) {
                if (!sleeping.contains(uuid)) {
                    Ref<EntityStore> ref = resolveRef(entityStore, uuid);
                    if (ref != null) {
                        wakeUp(store, ref);
                    }
                }
            }
        }
        sleepingByColony.put(site.getId(), sleeping);
        return sleeping;
    }



    private final Map<String, Integer> stairProgress = new HashMap<>();

    /** Next stair waypoint toward an upstairs bed, or null when the colonist can walk to the bed. */
    private double[] nextStairWaypoint(ColonySite site, String uuid, BedSleepPlanner.BedSlot bed, TransformComponent tc) {
        if (tc == null || bed == null) {
            return null;
        }
        ColonyBuilding house = site.findBuilding(bed.buildingId()).orElse(null);
        var route = com.hycolonies.core.colonist.StairClimbRoute.routeToBed(house, tc.getPosition().y, bed);
        if (route.isEmpty()) {
            return null;
        }
        Vector3d pos = tc.getPosition();
        String key = uuid + ":" + bed.buildingId() + ":" + bed.x() + ":" + bed.y() + ":" + bed.z();
        int idx = stairProgress.getOrDefault(key, 0);
        // Dropped back to the ground floor: start again from the bottom.
        if (idx > 0 && pos.y < route.get(0).y() - 0.75) {
            idx = 0;
        }
        if (idx == 0 && pos.y < house.getAnchorY() + 1.75) {
            int[] outside = com.hycolonies.core.movement.BuildingEntrances.entranceOutside(house);
            int[] inside = com.hycolonies.core.movement.BuildingEntrances.entranceInside(house);
            if (outside != null && inside != null
                    && com.hycolonies.core.colonist.StairClimbRoute.outsideDoor(house, pos.x, pos.z)) {
                double nearDoor = Math.hypot(pos.x - (outside[0] + 0.5), pos.z - (outside[2] + 0.5));
                if (nearDoor <= 1.5) {
                    // Cross the doorway directly; 6th value marks a direct indoor steering point.
                    return new double[]{inside[0] + 0.5, inside[1], inside[2] + 0.5,
                            inside[0] + 0.5, inside[1], inside[2] + 0.5, 1};
                }
                return new double[]{outside[0] + 0.5, outside[1], outside[2] + 0.5,
                        outside[0] + 0.5, outside[1], outside[2] + 0.5, 2};
            }
            if (outside != null && inside != null) {
                double nearOutside = Math.hypot(pos.x - (outside[0] + 0.5), pos.z - (outside[2] + 0.5));
                double fromInside = Math.hypot(pos.x - (inside[0] + 0.5), pos.z - (inside[2] + 0.5));
                if (nearOutside < 1.6 && fromInside > 0.9) {
                    return new double[]{inside[0] + 0.5, inside[1], inside[2] + 0.5,
                            inside[0] + 0.5, inside[1], inside[2] + 0.5, 1};
                }
            }
        }
        while (idx < route.size() - 1) {
            var p = route.get(idx);
            boolean passed = com.hycolonies.core.colonist.StairClimbRoute.reached(p, pos.x, pos.y, pos.z);
            // A slow poll may observe the colonist already on a later step.
            if (!passed && idx + 1 < route.size() - 1) {
                for (int j = idx + 1; j < route.size() - 1; j++) {
                    if (com.hycolonies.core.colonist.StairClimbRoute.reached(route.get(j), pos.x, pos.y, pos.z)) {
                        passed = true;
                        break;
                    }
                }
            }
            if (!passed) break;
            idx++;
        }
        stairProgress.put(key, idx);
        if (idx >= route.size() - 1) {
            return null;
        }
        var p = route.get(idx);
        var steer = com.hycolonies.core.colonist.StairClimbRoute.steering(route, idx, pos.x, pos.y, pos.z);
        return new double[]{p.x(), p.y(), p.z(), steer.x(), steer.y(), steer.z(), 1};
    }

    /** Builder goes to bed about 15 game minutes before night (night starts at 20:00). */
    static boolean isBuilderBedtime(World world) {
        try {
            var time = world.getEntityStore().getStore().getResource(
                    com.hypixel.hytale.server.core.modules.time.WorldTimeResource.getResourceType());
            if (time == null) {
                return false;
            }
            var dt = time.getGameDateTime();
            int minutes = dt.getHour() * 60 + dt.getMinute();
            // State check: from 19:45 until dawn (06:00), including when /time jumps past the hour.
            return minutes >= 20 * 60 - 15 || minutes < 6 * 60;
        } catch (RuntimeException e) {
            return false;
        }
    }
    private void wakeColony(World world, ColonySite site) {
        Set<String> prev = sleepingByColony.remove(site.getId());
        for (ColonistRecord colonist : site.getColonists()) {
            String uuid = colonist.getNpcUuid();
            if (uuid != null) stairProgress.keySet().removeIf(k -> k.startsWith(uuid + ":"));
        }
        if (prev == null || prev.isEmpty()) {
            return;
        }
        EntityStore entityStore = world.getEntityStore();
        Store<EntityStore> store = entityStore.getStore();
        for (String uuid : prev) {
            Ref<EntityStore> ref = resolveRef(entityStore, uuid);
            if (ref != null) {
                wakeUp(store, ref);
            }
        }
    }

    /** Lie on the bed: mount point of the bed block, otherwise exact cell, aligned yaw, Sleep pose. */
    private static void lieInBed(World world, Store<EntityStore> store, Ref<EntityStore> ref,
                                 BedSleepPlanner.BedSlot bed) {
        boolean mounted = BedMount.mount(world, store, ref, bed.x(), bed.y(), bed.z());
        if (!mounted) {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            if (tc != null) {
                tc.setPosition(new Vector3d(bed.x() + 0.5, bed.y() + 0.4, bed.z() + 0.5));
                double dx = bed.x() - bed.standX();
                double dz = bed.z() - bed.standZ();
                float yaw = (float) Math.atan2(-dx, -dz);
                tc.setRotation(new com.hypixel.hytale.math.vector.Rotation3f(0.0f, yaw, 0.0f));
            }
        }
        setSleeping(store, ref, true);
        try {
            com.hypixel.hytale.server.core.entity.AnimationUtils.playAnimation(
                    ref, com.hypixel.hytale.protocol.AnimationSlot.Status, "Sleep", store);
        } catch (RuntimeException ignored) {
            // Model without a Sleep set still lies down through the bed mount.
        }
    }

    private static void wakeUp(Store<EntityStore> store, Ref<EntityStore> ref) {
        BedMount.dismount(store, ref);
        setSleeping(store, ref, false);
        try {
            com.hypixel.hytale.server.core.entity.AnimationUtils.stopAnimation(
                    ref, com.hypixel.hytale.protocol.AnimationSlot.Status, store);
        } catch (RuntimeException ignored) {
            // ignore
        }
        TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
        if (tc != null) {
            Vector3d pos = tc.getPosition();
            tc.setPosition(new Vector3d(pos.x, pos.y, pos.z));
        }
    }

    private static void setSleeping(Store<EntityStore> store, Ref<EntityStore> ref, boolean sleeping) {
        try {
            MovementStatesComponent msc = store.getComponent(ref, MovementStatesComponent.getComponentType());
            if (msc != null && msc.getMovementStates() != null) {
                MovementStates ms = new MovementStates(msc.getMovementStates());
                ms.sleeping = sleeping;
                if (sleeping) {
                    ms.sitting = false;
                }
                msc.setMovementStates(ms);
            }
        } catch (RuntimeException ignored) {
            // best effort: the colonist still stays beside the bed
        }
    }

    private static com.hycolonies.core.WorkerRole cRole(ColonySite site, String colonistId) {
        ColonistRecord c = site.findColonist(colonistId).orElse(null);
        return c == null ? null : c.getRole();
    }

    private static Ref<EntityStore> resolveRef(EntityStore entityStore, String uuidStr) {
        try {
            Ref<EntityStore> ref = entityStore.getRefFromUUID(UUID.fromString(uuidStr));
            return ref != null && ref.isValid() ? ref : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
