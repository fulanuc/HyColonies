package com.hycolonies.core.request;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.building.WarehouseStorageService;

import java.util.List;

/**
 * Unified Warehouse inventory access used by the Request System and Couriers.
 * When a player is near, backed by live Hytale {@code ItemContainerBlock} chests;
 * otherwise backed directly by {@link ColonySite#getWarehouseStoredItems()}.
 */
public interface WarehouseChestAccessor {

    int countAvailable(ColonySite site, String itemId);

    int withdraw(ColonySite site, String itemId, int quantity);

    List<StoredItemEntry> deposit(ColonySite site, List<StoredItemEntry> items);

    void syncToSite(ColonySite site);

    /**
     * Pure simulation accessor backed by {@link ColonySite#getWarehouseStoredItems()}.
     */
    WarehouseChestAccessor SIMULATION = new WarehouseChestAccessor() {
        @Override
        public int countAvailable(ColonySite site, String itemId) {
            return WarehouseStorageService.countStoredItem(site, itemId);
        }

        @Override
        public int withdraw(ColonySite site, String itemId, int quantity) {
            return WarehouseStorageService.withdrawStoredItem(site, itemId, quantity);
        }

        @Override
        public List<StoredItemEntry> deposit(ColonySite site, List<StoredItemEntry> items) {
            WarehouseStorageService.DepositResult r = WarehouseStorageService.storeItems(site, items, null);
            return r.queuedInPending() > 0 ? site.getPendingWarehouseStorage() : List.of();
        }

        @Override
        public void syncToSite(ColonySite site) {
            // No-op in simulation mode
        }
    };
}
