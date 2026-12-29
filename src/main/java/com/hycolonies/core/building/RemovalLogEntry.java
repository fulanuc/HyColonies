package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Audit record of a player block, furniture, chest, or decor removed by a Builder
 * during construction/upgrade and routed to the Warehouse (or pending storage ledger).
 */
public class RemovalLogEntry {

    private long gameDay;
    private String buildingId;
    private String buildingName;
    private int x;
    private int y;
    private int z;
    private String blockId;
    private List<StoredItemEntry> extractedItems = new ArrayList<>();
    private int storedInWarehouseCount;
    private int queuedInPendingCount;

    public RemovalLogEntry() {
    }

    public RemovalLogEntry(
            long gameDay,
            String buildingId,
            String buildingName,
            int x,
            int y,
            int z,
            String blockId,
            List<StoredItemEntry> extractedItems,
            int storedInWarehouseCount,
            int queuedInPendingCount
    ) {
        this.gameDay = gameDay;
        this.buildingId = buildingId;
        this.buildingName = buildingName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.blockId = blockId;
        this.extractedItems = extractedItems != null ? new ArrayList<>(extractedItems) : new ArrayList<>();
        this.storedInWarehouseCount = storedInWarehouseCount;
        this.queuedInPendingCount = queuedInPendingCount;
    }

    public long getGameDay() {
        return gameDay;
    }

    public String getBuildingId() {
        return buildingId;
    }

    public String getBuildingName() {
        return buildingName;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public int getZ() {
        return z;
    }

    public String getBlockId() {
        return blockId;
    }

    public List<StoredItemEntry> getExtractedItems() {
        if (extractedItems == null) {
            extractedItems = new ArrayList<>();
        }
        return Collections.unmodifiableList(extractedItems);
    }

    public int getStoredInWarehouseCount() {
        return storedInWarehouseCount;
    }

    public int getQueuedInPendingCount() {
        return queuedInPendingCount;
    }

    public String formatSummary() {
        String dest = queuedInPendingCount > 0 && storedInWarehouseCount > 0
                ? storedInWarehouseCount + " no Armazém, " + queuedInPendingCount + " pendente(s)"
                : (queuedInPendingCount > 0
                ? queuedInPendingCount + " no estoque pendente"
                : storedInWarehouseCount + " no Armazém");
        String extra = extractedItems != null && !extractedItems.isEmpty()
                ? " (+" + extractedItems.size() + " pilha(s) internas)"
                : "";
        return "Dia " + gameDay + " [" + (buildingName != null ? buildingName : buildingId) + "] "
                + blockId + extra + " em (" + x + ", " + y + ", " + z + ") -> " + dest;
    }
}
