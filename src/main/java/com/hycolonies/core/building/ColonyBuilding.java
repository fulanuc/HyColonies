package com.hycolonies.core.building;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Persistent state for an individual building inside a {@link com.hycolonies.core.ColonySite}.
 */
public class ColonyBuilding {

    public enum State {
        PLANNED,
        CONSTRUCTING,
        ACTIVE,
        UPGRADING,
        BLOCKED,
        DECONSTRUCTING
    }

    private String id;
    private BuildingType type;
    private String variantId;
    private int level;
    private int targetLevel;
    private int anchorX;
    private int anchorY;
    private boolean anchorYResolved;
    private int anchorZ;
    private int rotationSteps;
    private boolean mirrored;
    private int footprintWidth;
    private int footprintDepth;
    private int maxHeight;
    private State state;
    private String blockedReason;
    private List<String> residentColonistIds = new ArrayList<>();
    private List<String> workerColonistIds = new ArrayList<>();
    private boolean legacyMigrated;
    private Map<String, Integer> minimumStockRules = new LinkedHashMap<>();
    private Map<String, Integer> buildingStock = new LinkedHashMap<>();

    public ColonyBuilding() {
    }

    public ColonyBuilding(
            String id,
            BuildingType type,
            String variantId,
            int level,
            int targetLevel,
            int anchorX,
            int anchorY,
            int anchorZ,
            int rotationSteps,
            boolean mirrored,
            int footprintWidth,
            int footprintDepth,
            int maxHeight,
            State state
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.type = Objects.requireNonNull(type, "type");
        this.variantId = variantId;
        this.level = Math.max(0, Math.min(BuildingType.MAX_LEVEL, level));
        this.targetLevel = Math.max(1, Math.min(BuildingType.MAX_LEVEL, targetLevel));
        this.anchorX = anchorX;
        this.anchorY = anchorY;
        this.anchorZ = anchorZ;
        this.rotationSteps = Math.floorMod(rotationSteps, 4);
        this.mirrored = mirrored;
        this.footprintWidth = footprintWidth;
        this.footprintDepth = footprintDepth;
        this.maxHeight = maxHeight;
        this.state = state != null ? state : State.PLANNED;
        this.residentColonistIds = new ArrayList<>();
        this.workerColonistIds = new ArrayList<>();
    }

    public void ensureInitialized() {
        if (residentColonistIds == null) {
            residentColonistIds = new ArrayList<>();
        }
        if (minimumStockRules == null) {
            minimumStockRules = new LinkedHashMap<>();
        }
        if (buildingStock == null) {
            buildingStock = new LinkedHashMap<>();
        }
        if (workerColonistIds == null) {
            workerColonistIds = new ArrayList<>();
        }
        if (state == null) {
            state = level > 0 ? State.ACTIVE : State.PLANNED;
        }
        rotationSteps = Math.floorMod(rotationSteps, 4);
    }

    /**
     * Reserved height. Saves written before a blueprint grew (houses went from 9 to 10/11)
     * keep the old value, so the current blueprint height wins when it is taller.
     */
    public int effectiveMaxHeight() {
        int h = Math.max(1, maxHeight);
        try {
            if (type != null) {
                var bp = BlueprintRegistry.getInstance().getBlueprint(type, variantId)
                        .orElse(BlueprintRegistry.getInstance().getDefault(type));
                if (bp != null) {
                    h = Math.max(h, bp.getMaxHeight());
                }
            }
        } catch (RuntimeException ignored) {
            // Registry not loaded (tests without assets): keep the stored height.
        }
        return h;
    }

    public FootprintBox getFootprint() {
        int w = (rotationSteps % 2 == 0) ? footprintWidth : footprintDepth;
        int d = (rotationSteps % 2 == 0) ? footprintDepth : footprintWidth;
        int halfW = w / 2;
        int halfD = d / 2;
        return new FootprintBox(
                anchorX - halfW,
                anchorX - halfW + w - 1,
                anchorY,
                anchorY + effectiveMaxHeight() - 1,
                anchorZ - halfD,
                anchorZ - halfD + d - 1
        );
    }

    public int getHousingCapacity() {
        if (type != null && type.isTavern()) {
            return com.hycolonies.core.housing.PopulationCap.bedsOf(this);
        }
        return type != null && type.isResidential() ? Math.max(0, level) : 0;
    }

    public int getWorkerCapacity() {
        return JobDefinition.forBuilding(type).map(j -> j.slotsForLevel(level)).orElse(0);
    }

    public int getRemainingHousingSlots() {
        ensureInitialized();
        return Math.max(0, getHousingCapacity() - residentColonistIds.size());
    }

    public int getRemainingWorkerSlots() {
        ensureInitialized();
        return Math.max(0, getWorkerCapacity() - workerColonistIds.size());
    }

    public String getId() { return id; }
    public BuildingType getType() { return type; }
    public String getVariantId() { return variantId; }
    public void setVariantId(String variantId) { this.variantId = variantId; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = Math.max(0, Math.min(BuildingType.MAX_LEVEL, level)); }
    public int getTargetLevel() { return targetLevel; }
    public void setTargetLevel(int targetLevel) { this.targetLevel = Math.max(1, Math.min(BuildingType.MAX_LEVEL, targetLevel)); }
    public int getAnchorX() { return anchorX; }
    public int getAnchorY() { return anchorY; }
    public void setAnchorY(int anchorY) { this.anchorY = anchorY; }
    public int getAnchorZ() { return anchorZ; }
    public int getRotationSteps() { return rotationSteps; }
    public boolean isMirrored() { return mirrored; }
    public int getFootprintWidth() { return footprintWidth; }
    public int getFootprintDepth() { return footprintDepth; }
    public int getMaxHeight() { return maxHeight; }

    /** Reload the current blueprint size into the saved footprint (old saves kept maxHeight 9). */
    public void syncSavedBoundsFromBlueprint() {
        try {
            if (type == null) {
                return;
            }
            var bp = BlueprintRegistry.getInstance().getBlueprint(type, variantId)
                    .orElse(BlueprintRegistry.getInstance().getDefault(type));
            if (bp == null) {
                return;
            }
            if (bp.getMaxHeight() > 0) {
                this.maxHeight = bp.getMaxHeight();
            }
            if (bp.getFootprintWidth() > 0) {
                this.footprintWidth = bp.getFootprintWidth();
            }
            if (bp.getFootprintDepth() > 0) {
                this.footprintDepth = bp.getFootprintDepth();
            }
        } catch (RuntimeException ignored) {
            // Registry unavailable: keep saved bounds.
        }
    }
    public State getState() { return state; }
    public void setState(State state) { this.state = state; }
    public String getBlockedReason() { return blockedReason; }
    public void setBlockedReason(String blockedReason) { this.blockedReason = blockedReason; }
    public boolean isLegacyMigrated() { return legacyMigrated; }
    public void setLegacyMigrated(boolean legacyMigrated) { this.legacyMigrated = legacyMigrated; }

    public List<String> getResidentColonistIds() {
        ensureInitialized();
        return Collections.unmodifiableList(residentColonistIds);
    }

    public boolean addResident(String colonistId) {
        ensureInitialized();
        if (colonistId == null || residentColonistIds.contains(colonistId) || getRemainingHousingSlots() <= 0) {
            return false;
        }
        return residentColonistIds.add(colonistId);
    }

    public boolean removeResident(String colonistId) {
        ensureInitialized();
        return residentColonistIds.remove(colonistId);
    }

    public List<String> getWorkerColonistIds() {
        ensureInitialized();
        return Collections.unmodifiableList(workerColonistIds);
    }

    public boolean addWorker(String colonistId) {
        ensureInitialized();
        if (colonistId == null || workerColonistIds.contains(colonistId) || getRemainingWorkerSlots() <= 0) {
            return false;
        }
        return workerColonistIds.add(colonistId);
    }

    /** Assigns a miner or a quarry worker to the same exclusive position. */
    public boolean addMineWorker(String colonistId, JobDefinition.MineSpecialty specialty) {
        ensureInitialized();
        if (colonistId == null || !mineAcceptsNewWorker(specialty)) {
            return false;
        }
        return workerColonistIds.add(colonistId);
    }

    private boolean mineAcceptsNewWorker(JobDefinition.MineSpecialty specialty) {
        return JobDefinition.mineAccepts(level, workerColonistIds, specialty);
    }

    public boolean removeWorker(String colonistId) {
        ensureInitialized();
        return workerColonistIds.remove(colonistId);
    }
    public Map<String, Integer> getMinimumStockRules() {
        ensureInitialized();
        return Collections.unmodifiableMap(minimumStockRules);
    }

    public void setMinimumStockRule(String itemId, int targetQuantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank()) {
            return;
        }
        if (targetQuantity <= 0) {
            minimumStockRules.remove(itemId);
        } else {
            minimumStockRules.put(itemId, targetQuantity);
        }
    }

    public Map<String, Integer> getBuildingStock() {
        ensureInitialized();
        return Collections.unmodifiableMap(buildingStock);
    }

    public int getBuildingStockQuantity(String itemId) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank()) {
            return 0;
        }
        for (Map.Entry<String, Integer> e : buildingStock.entrySet()) {
            if (itemId.equalsIgnoreCase(e.getKey()) && e.getValue() != null) {
                return e.getValue();
            }
        }
        return 0;
    }

    public void addBuildingStock(String itemId, int quantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return;
        }
        buildingStock.merge(itemId, quantity, Integer::sum);
    }

    public int removeBuildingStock(String itemId, int quantity) {
        ensureInitialized();
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            return 0;
        }
        int cur = buildingStock.getOrDefault(itemId, 0);
        int taken = Math.min(cur, quantity);
        if (cur - taken <= 0) {
            buildingStock.remove(itemId);
        } else {
            buildingStock.put(itemId, cur - taken);
        }
        return taken;
    }

    public boolean isAnchorYResolved() {
        return anchorYResolved;
    }

    public void setAnchorYResolved(boolean anchorYResolved) {
        this.anchorYResolved = anchorYResolved;
    }

    public boolean hasResolvedAnchorY() {
        return anchorYResolved || level > 0;
    }
}
