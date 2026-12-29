package com.hycolonies.hytale;

import com.hycolonies.core.ColonySite;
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
                continue;
            }
            ColonistRecord c = site.findColonist(e.getKey()).orElse(null);
            if (c == null || c.getNpcUuid() == null || c.getNpcUuid().isBlank()) {
                continue;
            }
            if (builderEarly && c.getRole() != com.hycolonies.core.WorkerRole.BUILDER) {
                continue;
            }
            Ref<EntityStore> ref = resolveRef(entityStore, c.getNpcUuid());
            if (ref == null) {
                continue;
            }
            BedSleepPlanner.BedSlot bed = e.getValue();
            boolean arrived = false;
            // Go to the blueprint bed cell itself: the standing spot beside the bed can be occupied by
            // furniture (the Casa Nv4 stool sits on the foot side), and sleep must work even if the bed
            // block is missing.
            double tx = bed.x() + 0.5;
            double tz = bed.z() + 0.5;
            if (walker != null && walker.isEnabled()) {
                NativeColonistWalker.WalkStatus st = walker.walkTo(site, c.getNpcUuid(), tx, bed.y(), tz, 1.6);
                arrived = st == NativeColonistWalker.WalkStatus.ARRIVED;
                if (st == NativeColonistWalker.WalkStatus.NEEDS_FALLBACK) {
                    // Stuck (door step, furniture): step toward the bed cell instead of giving up.
                    TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
                    if (tc != null) {
                        Vector3d pos = tc.getPosition();
                        double dx = tx - pos.x;
                        double dz = tz - pos.z;
                        double dist = Math.sqrt(dx * dx + dz * dz);
                        if (dist <= 2.5) {
                            tc.setPosition(new Vector3d(tx, bed.y(), tz));
                        } else {
                            double step = Math.min(1.5, dist);
                            double nx = pos.x + dx / dist * step;
                            double nz = pos.z + dz / dist * step;
                            // Follow the slope: keep the current height unless the ground is within one step.
                            double ny = pos.y;
                            if (Math.abs(bed.y() - pos.y) <= 1.25) {
                                ny = bed.y();
                            }
                            tc.setPosition(new Vector3d(nx, ny, nz));
                        }
                        arrived = dist <= 2.5;
                    }
                }
            } else {
                TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
                if (tc != null) {
                    tc.setPosition(new Vector3d(tx, bed.y(), tz));
                    arrived = true;
                }
            }
            if (arrived) {
                setSleeping(store, ref, true);
                sleeping.add(c.getNpcUuid());
            }
        }
        Set<String> prev = sleepingByColony.get(site.getId());
        if (prev != null) {
            for (String uuid : prev) {
                if (!sleeping.contains(uuid)) {
                    Ref<EntityStore> ref = resolveRef(entityStore, uuid);
                    if (ref != null) {
                        setSleeping(store, ref, false);
                    }
                }
            }
        }
        sleepingByColony.put(site.getId(), sleeping);
        return sleeping;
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
            return minutes >= 20 * 60 - 15 && minutes < 20 * 60;
        } catch (RuntimeException e) {
            return false;
        }
    }
    private void wakeColony(World world, ColonySite site) {
        Set<String> prev = sleepingByColony.remove(site.getId());
        if (prev == null || prev.isEmpty()) {
            return;
        }
        EntityStore entityStore = world.getEntityStore();
        Store<EntityStore> store = entityStore.getStore();
        for (String uuid : prev) {
            Ref<EntityStore> ref = resolveRef(entityStore, uuid);
            if (ref != null) {
                setSleeping(store, ref, false);
            }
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

    private static Ref<EntityStore> resolveRef(EntityStore entityStore, String uuidStr) {
        try {
            Ref<EntityStore> ref = entityStore.getRefFromUUID(UUID.fromString(uuidStr));
            return ref != null && ref.isValid() ? ref : null;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
