package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A work order executed by a Builder colonist to construct, upgrade, or repair a {@link ColonyBuilding}.
 */
public class BuildOrder {

    public enum OrderType {
        BUILD,
        UPGRADE,
        REPAIR,
        DECONSTRUCT
    }

    /**
     * A player block, furniture, chest, or decor inside the footprint scheduled to be removed
     * by the Builder during {@link BuildStage#CLEAR} and stored in the Warehouse.
     */
    public static class PendingRemoval {
        private int x;
        private int y;
        private int z;
        private String blockId;
        private List<StoredItemEntry> containerContents = new ArrayList<>();
        private boolean cleared;

        public PendingRemoval() {
        }

        public PendingRemoval(int x, int y, int z, String blockId, List<StoredItemEntry> containerContents) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.containerContents = containerContents != null ? new ArrayList<>(containerContents) : new ArrayList<>();
            this.cleared = false;
        }

        public int getX() { return x; }
        public int getY() { return y; }
        public int getZ() { return z; }
        public String getBlockId() { return blockId; }
        public List<StoredItemEntry> getContainerContents() {
            if (containerContents == null) {
                containerContents = new ArrayList<>();
            }
            return containerContents;
        }
        public boolean isCleared() { return cleared; }
        public void setCleared(boolean cleared) { this.cleared = cleared; }
    }

    private String id;
    private OrderType orderType;
    private String buildingId;
    private int fromLevel;
    private int toLevel;
    private int priority;
    private String assignedBuilderId;
    private BuildStage stage;
    private double stageProgress;
    private int blocksPlaced;
    private int totalBlocks;
    private int placedBlockIndex;
    private boolean materialsConsumed;
    private boolean pausedForDarkness;
    private String blockedReason;
    private long createdDay;
    private boolean completed;
    private List<PendingRemoval> pendingRemovals = new ArrayList<>();
    private Map<String, Integer> requiredMaterials = new LinkedHashMap<>();
    private Map<String, Integer> deliveredMaterials = new LinkedHashMap<>();

    public BuildOrder() {
    }

    public BuildOrder(
            String id,
            OrderType orderType,
            String buildingId,
            int fromLevel,
            int toLevel,
            int priority,
            int totalBlocks,
            long createdDay
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.orderType = Objects.requireNonNull(orderType, "orderType");
        this.buildingId = Objects.requireNonNull(buildingId, "buildingId");
        this.fromLevel = Math.max(0, fromLevel);
        this.toLevel = Math.max(1, Math.min(BuildingType.MAX_LEVEL, toLevel));
        this.priority = priority;
        this.stage = BuildStage.CLEAR;
        this.stageProgress = 0.0;
        this.blocksPlaced = 0;
        this.placedBlockIndex = 0;
        this.totalBlocks = Math.max(1, totalBlocks);
        this.materialsConsumed = false;
        this.pausedForDarkness = false;
        this.createdDay = createdDay;
        this.completed = false;
        this.pendingRemovals = new ArrayList<>();
    }

    public void ensureInitialized() {
        if (stage == null) {
            stage = completed ? BuildStage.COMPLETE : BuildStage.CLEAR;
        }
        if (orderType == null) {
            orderType = fromLevel == 0 ? OrderType.BUILD : OrderType.UPGRADE;
        }
        if (pendingRemovals == null) {
            pendingRemovals = new ArrayList<>();
        }
        if (requiredMaterials == null) {
            requiredMaterials = new LinkedHashMap<>();
        }
        if (deliveredMaterials == null) {
            deliveredMaterials = new LinkedHashMap<>();
        }
    }

    public double getOverallProgress() {
        if (completed || stage == BuildStage.COMPLETE) {
            return 1.0;
        }
        double base = stage.getOrder() / 4.0;
        return Math.min(0.99, base + (Math.max(0.0, Math.min(1.0, stageProgress)) / 4.0));
    }

    public String getId() { return id; }
    public OrderType getOrderType() { return orderType; }
    public String getBuildingId() { return buildingId; }
    public int getFromLevel() { return fromLevel; }
    public int getToLevel() { return toLevel; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
    public String getAssignedBuilderId() { return assignedBuilderId; }
    public void setAssignedBuilderId(String assignedBuilderId) { this.assignedBuilderId = assignedBuilderId; }
    public BuildStage getStage() { return stage; }
    public void setStage(BuildStage stage) { this.stage = stage; }
    public double getStageProgress() { return stageProgress; }
    public void setStageProgress(double stageProgress) { this.stageProgress = Math.max(0.0, Math.min(1.0, stageProgress)); }
    public int getBlocksPlaced() { return blocksPlaced; }
    public void setBlocksPlaced(int blocksPlaced) { this.blocksPlaced = Math.max(0, blocksPlaced); }
    public int getTotalBlocks() { return totalBlocks; }
    public void setTotalBlocks(int totalBlocks) { this.totalBlocks = Math.max(1, totalBlocks); }
    public int getPlacedBlockIndex() { return placedBlockIndex; }
    public void setPlacedBlockIndex(int placedBlockIndex) { this.placedBlockIndex = Math.max(0, placedBlockIndex); }
    public boolean isMaterialsConsumed() { return materialsConsumed; }
    public void setMaterialsConsumed(boolean materialsConsumed) { this.materialsConsumed = materialsConsumed; }
    public boolean isPausedForDarkness() { return pausedForDarkness; }
    public void setPausedForDarkness(boolean pausedForDarkness) { this.pausedForDarkness = pausedForDarkness; }
    public String getBlockedReason() { return blockedReason; }
    public void setBlockedReason(String blockedReason) { this.blockedReason = blockedReason; }
    public long getCreatedDay() { return createdDay; }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }

    public List<PendingRemoval> getPendingRemovals() {
        ensureInitialized();
        return pendingRemovals;
    }

    public boolean hasUnclearRemovals() {
        ensureInitialized();
        for (PendingRemoval pr : pendingRemovals) {
            if (pr != null && !pr.isCleared()) {
                return true;
            }
        }
        return false;
    }
    public Map<String, Integer> getRequiredMaterials() {
        ensureInitialized();
        return Collections.unmodifiableMap(requiredMaterials);
    }

    public void setRequiredMaterial(String itemId, int quantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return;
        }
        requiredMaterials.put(itemId, quantity);
    }

    public Map<String, Integer> getDeliveredMaterials() {
        ensureInitialized();
        return Collections.unmodifiableMap(deliveredMaterials);
    }

    public int getDeliveredMaterial(String itemId) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank()) {
            return 0;
        }
        for (Map.Entry<String, Integer> e : deliveredMaterials.entrySet()) {
            if (itemId.equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                return e.getValue();
            }
        }
        return 0;
    }

    public void recordDeliveredMaterial(String itemId, int quantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return;
        }
        deliveredMaterials.merge(itemId, quantity, Integer::sum);
    }
}
