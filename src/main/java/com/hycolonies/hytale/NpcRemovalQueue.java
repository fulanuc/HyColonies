package com.hycolonies.hytale;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Thread-safe, deduplicating queue of NPC UUIDs waiting to be removed on the next EntityStore tick.
 */
public final class NpcRemovalQueue {

    private final Set<String> pending = new LinkedHashSet<>();

    public synchronized boolean enqueue(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            return false;
        }
        return pending.add(uuid);
    }

    public synchronized boolean cancel(String uuid) {
        if (uuid == null) {
            return false;
        }
        return pending.remove(uuid);
    }

    public synchronized boolean contains(String uuid) {
        return uuid != null && pending.contains(uuid);
    }

    public synchronized int size() {
        return pending.size();
    }

    public synchronized boolean isEmpty() {
        return pending.isEmpty();
    }

    /**
     * Returns every queued UUID exactly once, in enqueue order, and clears the queue.
     */
    public synchronized List<String> drain() {
        if (pending.isEmpty()) {
            return List.of();
        }
        List<String> drained = new ArrayList<>(pending);
        pending.clear();
        return drained;
    }
}
