package com.hycolonies.hytale;

/**
 * Pure distance-hysteresis decision for colony NPC presence.
 * Activate/spawn at or inside the spawn radius, retain while inside the despawn radius,
 * and despawn only once the nearest player is beyond the despawn radius (or nobody is online).
 */
public final class NpcProximityHysteresis {

    public enum Action {
        SPAWN,
        RETAIN,
        DESPAWN,
        IDLE
    }

    private NpcProximityHysteresis() {
    }

    public static Action decide(
            boolean currentlyActive,
            double nearestDistance,
            boolean anyPlayers,
            double spawnRadius,
            double despawnRadius
    ) {
        double spawn = Math.max(1.0, spawnRadius);
        double despawn = Math.max(spawn, despawnRadius);
        if (!anyPlayers || Double.isInfinite(nearestDistance)) {
            return currentlyActive ? Action.DESPAWN : Action.IDLE;
        }
        if (!currentlyActive) {
            return nearestDistance <= spawn ? Action.SPAWN : Action.IDLE;
        }
        if (nearestDistance <= despawn) {
            return Action.RETAIN;
        }
        return Action.DESPAWN;
    }
}
