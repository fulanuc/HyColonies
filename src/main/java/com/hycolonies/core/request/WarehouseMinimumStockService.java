package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.ColonyBuilding;

import java.util.Map;
import java.util.Optional;

/**
 * Manages "Estoque Minimo" (minimum stock) rules per building and opens
 * {@link RequestCategory#MINIMUM_STOCK} requests when a building falls below its target stock.
 */
public final class WarehouseMinimumStockService {

    public static final int DEFAULT_MINIMUM_STOCK_PRIORITY = 30;

    private WarehouseMinimumStockService() {
    }

    public static boolean setRule(ColonySite site, String buildingId, String itemId, int targetQuantity) {
        if (site == null || buildingId == null || itemId == null || itemId.isBlank()) {
            return false;
        }
        Optional<ColonyBuilding> opt = site.findBuilding(buildingId);
        if (opt.isEmpty()) {
            return false;
        }
        opt.get().setMinimumStockRule(itemId.trim(), Math.max(0, targetQuantity));
        return true;
    }

    public static int evaluateColony(ColonySite site, long currentDay, WarehouseChestAccessor chestAccessor) {
        if (site == null) {
            return 0;
        }
        int opened = 0;
        for (ColonyBuilding building : site.getBuildings()) {
            if (building == null || building.getLevel() <= 0 || building.getState() != ColonyBuilding.State.ACTIVE) {
                continue;
            }
            Map<String, Integer> rules = building.getMinimumStockRules();
            if (rules.isEmpty()) {
                continue;
            }
            for (Map.Entry<String, Integer> entry : rules.entrySet()) {
                String itemId = entry.getKey();
                int target = entry.getValue() != null ? entry.getValue() : 0;
                if (target <= 0) {
                    continue;
                }
                int current = building.getBuildingStockQuantity(itemId);
                int deficit = target - current;
                if (deficit <= 0) {
                    continue;
                }
                int beforeCount = site.getRequests().size();
                RequestManager.createRequest(
                        site,
                        ColonyRequest.RequesterType.BUILDING,
                        building.getId(),
                        building.getId(),
                        null,
                        RequestCategory.MINIMUM_STOCK,
                        itemId,
                        deficit,
                        DEFAULT_MINIMUM_STOCK_PRIORITY,
                        currentDay,
                        null
                );
                if (site.getRequests().size() > beforeCount) {
                    opened++;
                }
            }
        }
        if (opened > 0) {
            RequestManager.resolveAll(site, currentDay, chestAccessor);
        }
        return opened;
    }
}
