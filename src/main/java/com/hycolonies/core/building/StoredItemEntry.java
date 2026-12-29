package com.hycolonies.core.building;

import java.util.Objects;

/**
 * Persistent item entry stored in a colony Warehouse or pending storage ledger.
 * Pure core POJO (Gson-serializable, backward-compatible).
 */
public class StoredItemEntry {

    private String itemId;
    private int quantity;
    private String metadataJson;

    public StoredItemEntry() {
    }

    public StoredItemEntry(String itemId, int quantity) {
        this(itemId, quantity, null);
    }

    public StoredItemEntry(String itemId, int quantity, String metadataJson) {
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.quantity = Math.max(0, quantity);
        this.metadataJson = (metadataJson == null || metadataJson.isBlank()) ? null : metadataJson;
    }

    public String getItemId() {
        return itemId;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = Math.max(0, quantity);
    }

    public String getMetadataJson() {
        return metadataJson;
    }

    public boolean isEmpty() {
        return itemId == null || itemId.isBlank() || quantity <= 0;
    }

    public boolean canStackWith(StoredItemEntry other) {
        if (other == null) {
            return false;
        }
        return Objects.equals(this.itemId, other.itemId)
                && Objects.equals(this.metadataJson, other.metadataJson);
    }

    public StoredItemEntry copyWithQuantity(int newQty) {
        return new StoredItemEntry(itemId, newQty, metadataJson);
    }

    @Override
    public String toString() {
        return itemId + " x" + quantity;
    }
}
