package com.hycolonies.core;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Snapshot of accumulated offline/abstract deltas to apply when a player visits a colony.
 */
public record ReconciliationDelta(
        String colonyId,
        long reconciledDay,
        Map<Commodity, Double> commodityDeliveries,
        double treasuryDeltaHyCoins,
        ColonyStage stageAtVisit
) {
    public ReconciliationDelta {
        EnumMap<Commodity, Double> copy = new EnumMap<>(Commodity.class);
        if (commodityDeliveries != null) {
            copy.putAll(commodityDeliveries);
        }
        commodityDeliveries = Collections.unmodifiableMap(copy);
    }

    public boolean hadPendingChanges() {
        if (Math.abs(treasuryDeltaHyCoins) > 0.0001) {
            return true;
        }
        for (double amount : commodityDeliveries.values()) {
            if (Math.abs(amount) > 0.0001) {
                return true;
            }
        }
        return false;
    }
}
