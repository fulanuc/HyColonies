package com.hycolonies.hytale;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Tracks per-player combat tags and bird's-eye activation cooldowns to prevent
 * PvP scouting or combat exploits. Pure, thread-safe, and deterministically testable.
 */
public final class CombatGuardTracker {

    private final LongSupplier clockMillis;
    private final Map<UUID, Long> lastCombatAtMillis = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lastActivationAtMillis = new ConcurrentHashMap<>();

    public CombatGuardTracker() {
        this(System::currentTimeMillis);
    }

    public CombatGuardTracker(LongSupplier clockMillis) {
        this.clockMillis = clockMillis != null ? clockMillis : System::currentTimeMillis;
    }

    /** Records that the player dealt or received damage at the current clock time. */
    public void recordCombat(UUID playerId) {
        if (playerId == null) {
            return;
        }
        lastCombatAtMillis.put(playerId, clockMillis.getAsLong());
    }

    /** Records that the player activated bird's-eye placement at the current clock time. */
    public void recordActivation(UUID playerId) {
        if (playerId == null) {
            return;
        }
        lastActivationAtMillis.put(playerId, clockMillis.getAsLong());
    }

    /**
     * Returns how many whole seconds (rounded up) remain before the player leaves combat,
     * or {@code 0} if they are clear to enter bird's-eye placement.
     */
    public long remainingCombatCooldownSeconds(UUID playerId, int cooldownSeconds) {
        return remainingSeconds(lastCombatAtMillis, playerId, cooldownSeconds);
    }

    /** Returns {@code true} if the player is currently combat-tagged. */
    public boolean isInCombat(UUID playerId, int cooldownSeconds) {
        return remainingCombatCooldownSeconds(playerId, cooldownSeconds) > 0L;
    }

    /**
     * Returns how many whole seconds (rounded up) remain on the player's bird's-eye
     * activation cooldown, or {@code 0} if ready.
     */
    public long remainingActivationCooldownSeconds(UUID playerId, int cooldownSeconds) {
        return remainingSeconds(lastActivationAtMillis, playerId, cooldownSeconds);
    }

    public void clearAll() {
        lastCombatAtMillis.clear();
        lastActivationAtMillis.clear();
    }

    private long remainingSeconds(Map<UUID, Long> timestamps, UUID playerId, int cooldownSeconds) {
        if (playerId == null || cooldownSeconds <= 0) {
            return 0L;
        }
        Long last = timestamps.get(playerId);
        if (last == null) {
            return 0L;
        }
        long elapsedMs = clockMillis.getAsLong() - last;
        long cooldownMs = cooldownSeconds * 1000L;
        if (elapsedMs >= cooldownMs) {
            return 0L;
        }
        long remainingMs = Math.max(1L, cooldownMs - Math.max(0L, elapsedMs));
        return (remainingMs + 999L) / 1000L;
    }
}
