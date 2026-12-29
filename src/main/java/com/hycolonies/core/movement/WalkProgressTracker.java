package com.hycolonies.core.movement;

import java.util.HashMap;
import java.util.Map;

/**
 * Pure stuck detection and fallback bookkeeping for colonist walking.
 *
 * <p>Each NPC has one trip toward a destination. Progress means getting closer to the current
 * steering point (road waypoint or destination) by at least {@link #PROGRESS_EPSILON_BLOCKS}.
 * If no progress happens for {@code stuckMillis}, the trip is declared stuck and the caller
 * falls back to the legacy step movement. After {@code retryNativeAfterMillis} in fallback the
 * trip tries native walking again (the obstacle may have been removed).</p>
 */
public final class WalkProgressTracker {

    public static final double PROGRESS_EPSILON_BLOCKS = 0.35;

    public enum Decision {
        /** Keep using native pathfinding. */
        NATIVE,
        /** Native path failed: use the legacy step movement this tick. */
        FALLBACK,
        /** Trip finished (arrived). */
        ARRIVED
    }

    private static final class Trip {
        String destinationKey;
        double bestDistance = Double.MAX_VALUE;
        long lastProgressAtMs;
        long fallbackSinceMs = -1L;
        boolean stuckLogged;
        int fallbackCount;
    }

    private final Map<String, Trip> trips = new HashMap<>();
    private final long stuckMillis;
    private final long retryNativeAfterMillis;

    public WalkProgressTracker(double stuckSeconds, double retryNativeAfterSeconds) {
        this.stuckMillis = (long) (Math.max(1.0, stuckSeconds) * 1000.0);
        this.retryNativeAfterMillis = (long) (Math.max(1.0, retryNativeAfterSeconds) * 1000.0);
    }

    /**
     * Updates the trip of {@code npcKey} toward {@code destinationKey}.
     *
     * @param distanceToSteeringPoint horizontal distance from the NPC to the point it is currently steered to
     * @param arrived                 whether the NPC is within reach of the final destination
     */
    public Decision update(String npcKey, String destinationKey, double distanceToSteeringPoint, boolean arrived, long nowMs) {
        if (npcKey == null) {
            return Decision.NATIVE;
        }
        if (arrived) {
            trips.remove(npcKey);
            return Decision.ARRIVED;
        }
        Trip trip = trips.get(npcKey);
        if (trip == null || destinationKey == null || !destinationKey.equals(trip.destinationKey)) {
            trip = new Trip();
            trip.destinationKey = destinationKey;
            trip.bestDistance = distanceToSteeringPoint;
            trip.lastProgressAtMs = nowMs;
            trips.put(npcKey, trip);
            return Decision.NATIVE;
        }
        if (distanceToSteeringPoint <= trip.bestDistance - PROGRESS_EPSILON_BLOCKS) {
            trip.bestDistance = distanceToSteeringPoint;
            trip.lastProgressAtMs = nowMs;
        }
        if (trip.fallbackSinceMs >= 0L) {
            if (nowMs - trip.fallbackSinceMs >= retryNativeAfterMillis) {
                trip.fallbackSinceMs = -1L;
                trip.lastProgressAtMs = nowMs;
                trip.bestDistance = distanceToSteeringPoint;
                return Decision.NATIVE;
            }
            return Decision.FALLBACK;
        }
        if (nowMs - trip.lastProgressAtMs >= stuckMillis) {
            trip.fallbackSinceMs = nowMs;
            trip.fallbackCount++;
            return Decision.FALLBACK;
        }
        return Decision.NATIVE;
    }

    /** Called when the steering point changes (next road waypoint) so progress is measured against it. */
    public void steeringPointChanged(String npcKey, double distanceToSteeringPoint, long nowMs) {
        Trip trip = trips.get(npcKey);
        if (trip != null) {
            trip.bestDistance = distanceToSteeringPoint;
            trip.lastProgressAtMs = nowMs;
        }
    }

    /** Returns true once per fallback episode, so the fallback is logged only once. */
    public boolean shouldLogFallback(String npcKey) {
        Trip trip = trips.get(npcKey);
        if (trip == null || trip.fallbackSinceMs < 0L || trip.stuckLogged) {
            return false;
        }
        trip.stuckLogged = true;
        return true;
    }

    public boolean isInFallback(String npcKey) {
        Trip trip = trips.get(npcKey);
        return trip != null && trip.fallbackSinceMs >= 0L;
    }

    public int fallbackCount(String npcKey) {
        Trip trip = trips.get(npcKey);
        return trip == null ? 0 : trip.fallbackCount;
    }

    public void clear(String npcKey) {
        trips.remove(npcKey);
    }

    public void clearAll() {
        trips.clear();
    }

    public int activeTrips() {
        return trips.size();
    }
}
