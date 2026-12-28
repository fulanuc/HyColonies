package com.hycolonies.hytale;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Thread-safe registry of active bird's-eye placement sessions keyed by player UUID.
 */
public final class BirdEyeSessionRegistry {

    private final ConcurrentMap<UUID, BirdEyePlacementSession> active = new ConcurrentHashMap<>();

    public BirdEyePlacementSession begin(BirdEyePlacementSession session) {
        if (session == null) {
            throw new IllegalArgumentException("session cannot be null");
        }
        active.put(session.getPlayerId(), session);
        return session;
    }

    public Optional<BirdEyePlacementSession> get(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(active.get(playerId));
    }

    public boolean isPlacing(UUID playerId) {
        return playerId != null && active.containsKey(playerId);
    }

    public int activeCount() {
        return active.size();
    }

    public Optional<BirdEyePlacementSession> cancel(UUID playerId) {
        if (playerId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(active.remove(playerId));
    }

    public List<BirdEyePlacementSession> cancelAll() {
        List<BirdEyePlacementSession> removed = new ArrayList<>();
        for (UUID id : new ArrayList<>(active.keySet())) {
            BirdEyePlacementSession s = active.remove(id);
            if (s != null) {
                removed.add(s);
            }
        }
        return removed;
    }
}
