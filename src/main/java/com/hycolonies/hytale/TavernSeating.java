package com.hycolonies.hytale;

import com.hycolonies.core.tavern.TavernVisitors;
import com.hypixel.hytale.builtin.mounts.MountedComponent;
import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.math.vector.Rotation3f;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.modules.physics.component.Velocity;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import org.joml.Vector3d;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Keeps tavern visitors in the same seated pose as the colonists around the campfire. */
public final class TavernSeating {
    private static final NightGatheringController POSE = new NightGatheringController();
    private static final Map<EntityStore, Map<String, TavernVisitors.Seat>> SEATED =
            java.util.Collections.synchronizedMap(new WeakHashMap<>());

    private TavernSeating() {
    }

    static void sit(Store<EntityStore> store, Ref<EntityStore> ref, EntityStore es, String uuid,
                    TavernVisitors.Seat seat) {
        if (store.getComponent(ref, MountedComponent.getComponentType()) != null) {
            // Visitors saved by 0.1.17 may still carry the native block mount.
            BedMount.dismount(store, ref);
        }
        pin(store, ref, seat);
        NightGatheringController.applySittingState(store, ref, POSE.resolveSitEmoteId());
        synchronized (SEATED) {
            SEATED.computeIfAbsent(es, k -> new ConcurrentHashMap<>()).put(uuid, seat);
        }
    }

    static void remove(EntityStore es, String uuid) {
        if (es == null || uuid == null) return;
        synchronized (SEATED) {
            var m = SEATED.get(es);
            if (m != null) m.remove(uuid);
        }
    }

    static void tick(Store<EntityStore> store) {
        EntityStore es = store.getExternalData();
        if (es == null) return;
        Map<String, TavernVisitors.Seat> m;
        synchronized (SEATED) {
            m = SEATED.get(es);
        }
        if (m == null || m.isEmpty()) return;
        for (var e : m.entrySet()) {
            Ref<EntityStore> ref = es.getRefFromUUID(UUID.fromString(e.getKey()));
            if (ref == null || !ref.isValid()) {
                m.remove(e.getKey());
                continue;
            }
            pin(store, ref, e.getValue());
        }
    }

    private static void pin(Store<EntityStore> store, Ref<EntityStore> ref, TavernVisitors.Seat seat) {
        try {
            TransformComponent tc = store.getComponent(ref, TransformComponent.getComponentType());
            if (tc != null) {
                Vector3d p = tc.getPosition();
                double dx = p.x - seat.sitX(), dy = p.y - seat.sitY(), dz = p.z - seat.sitZ();
                if (dx * dx + dy * dy + dz * dz > 0.0004) {
                    tc.setPosition(new Vector3d(seat.sitX(), seat.sitY(), seat.sitZ()));
                }
                Rotation3f current = tc.getRotation();
                if (current == null || Math.abs(current.yaw() - seat.yaw()) > 0.01f) {
                    tc.setRotation(new Rotation3f(0.0f, seat.yaw(), 0.0f));
                }
            }
            Velocity v = store.getComponent(ref, Velocity.getComponentType());
            if (v != null) v.setZero();
        } catch (RuntimeException ignored) {
            // The next reconciliation retries if the entity is still present.
        }
    }
}
