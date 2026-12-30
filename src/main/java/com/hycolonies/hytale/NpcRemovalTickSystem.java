package com.hycolonies.hytale;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.component.RemoveReason;
import com.hypixel.hytale.component.Store;
import com.hypixel.hytale.component.system.tick.TickingSystem;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;

import java.util.List;
import java.util.UUID;

/**
 * Flushes {@link NpcRemovalQueue} on the EntityStore tick, resolving each UUID through
 * {@link EntityStore#getRefFromUUID(UUID)} so removals never touch a stale chunk-save ref.
 */
public final class NpcRemovalTickSystem extends TickingSystem<EntityStore> {

    private final NpcRemovalQueue queue;

    public NpcRemovalTickSystem(NpcRemovalQueue queue) {
        this.queue = queue;
    }

    @Override
    public void tick(float dt, int systemIndex, Store<EntityStore> store) {
        TavernSeating.tick(store);
        if (queue.isEmpty()) {
            return;
        }
        List<String> pending = queue.drain();
        EntityStore entityStore = store.getExternalData();
        if (entityStore == null) {
            return;
        }
        for (String raw : pending) {
            removeResolved(store, entityStore, raw);
        }
    }

    static void removeResolved(Store<EntityStore> store, EntityStore entityStore, String raw) {
        UUID uuid;
        try {
            uuid = UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return;
        }
        Ref<EntityStore> ref = entityStore.getRefFromUUID(uuid);
        if (ref == null || !ref.isValid()) {
            return;
        }
        try {
            store.removeEntity(ref, RemoveReason.REMOVE);
        } catch (RuntimeException ignored) {
            // Entity already gone or chunk no longer resident.
        }
    }
}
