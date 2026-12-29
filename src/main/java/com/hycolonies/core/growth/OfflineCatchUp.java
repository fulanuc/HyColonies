package com.hycolonies.core.growth;

import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.WorldTimeCoordinator;

/**
 * Computes and applies the in-game days missed while the server was offline, capped by config.
 * The capped days run through the normal daily tick, so all NPC growth ceilings apply.
 */
public final class OfflineCatchUp {

    private OfflineCatchUp() {
    }

    /**
     * Missed in-game days between the last save and now, capped at {@code maxDays}.
     * Returns 0 when there is no saved timestamp (legacy save) or the clock moved backwards.
     */
    public static long missedDays(long lastSavedEpochMillis, long nowEpochMillis, long realSecondsPerGameDay, int maxDays) {
        if (lastSavedEpochMillis <= 0L || nowEpochMillis <= lastSavedEpochMillis || maxDays <= 0) {
            return 0L;
        }
        long dayMillis = Math.max(10L, realSecondsPerGameDay) * 1000L;
        long days = (nowEpochMillis - lastSavedEpochMillis) / dayMillis;
        return Math.max(0L, Math.min(days, (long) maxDays));
    }

    /** Applies the capped catch-up to the coordinator. Returns the number of days simulated. */
    public static long apply(WorldTimeCoordinator coordinator, long nowEpochMillis, long realSecondsPerGameDay,
                             int maxDays, boolean enabled) {
        ColonyWorldRegistry registry = coordinator.getRegistry();
        if (!enabled) {
            return 0L;
        }
        long days = missedDays(registry.getLastSavedEpochMillis(), nowEpochMillis, realSecondsPerGameDay, maxDays);
        if (days <= 0L) {
            return 0L;
        }
        return coordinator.advanceToDay(registry.getCurrentDay() + days);
    }
}
