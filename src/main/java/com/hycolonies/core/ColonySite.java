package com.hycolonies.core;

import java.util.ArrayList;
import java.util.List;
import com.hycolonies.core.building.BuildOrderQueue;
import com.hycolonies.core.building.BuildingType;
import com.hycolonies.core.building.BlueprintBlock;
import com.hycolonies.core.building.BlueprintRegistry;
import com.hycolonies.core.building.BuildingBlueprint;
import com.hycolonies.core.building.ColonyBuilding;
import com.hycolonies.core.building.RemovalLogEntry;
import com.hycolonies.core.building.StoredItemEntry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.request.ColonyRequest;
import com.hycolonies.core.request.CourierTaskState;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import java.util.Objects;
import java.util.Optional;

/**
 * Persistent state for a single ruin, native village, or living colony in the regional network.
 */
public class ColonySite {

    private String id;
    private String name;
    private SiteOriginType originType;
    private ColonyStage stage;
    private ColonyStage lastBuiltStage;
    private ColonySpecialization specialization;
    private int x;
    private int y;
    private boolean yAnchored;
    private int z;
    private long discoveredDay;
    private int stageProgressDays;
    private int revivalAttempts;
    private int failureCooldownDays;
    private long lastVisitedDay;
    private ColonyEconomyState economy;
    private int totalCaravansSent;
    private int totalCaravansReceived;
    private int totalRaidsSurvived;
    private int totalRaidsLost;
    private List<String> spawnedNpcUuids = new ArrayList<>();
    private List<ColonistRecord> colonists = new ArrayList<>();
    private com.hycolonies.core.tavern.TavernVisitors.State tavernVisitors;

    public com.hycolonies.core.tavern.TavernVisitors.State getTavernState(boolean create) {
        if (tavernVisitors == null && create) {
            tavernVisitors = new com.hycolonies.core.tavern.TavernVisitors.State();
        }
        return tavernVisitors;
    }
    private int nextColonistSequence = 1;
    private double tradeProsperity;
    private int npcHousingLevelCap = -1;
    private int npcWorkBuildingLevelCap = -1;
    private List<ColonyBuilding> buildings = new ArrayList<>();
    private BuildOrderQueue buildOrderQueue = new BuildOrderQueue();
    private Map<String, Integer> recoveredDecorItems = new LinkedHashMap<>();
    private List<StoredItemEntry> warehouseStoredItems = new ArrayList<>();
    private List<StoredItemEntry> pendingWarehouseStorage = new ArrayList<>();
    private List<RemovalLogEntry> removalLog = new ArrayList<>();
    private boolean nightGatheringActive = false;
    private int recordedLightSources = 0;
    private int nextBuildingSequence = 1;
    private int nextBuildOrderSequence = 1;
    private List<ColonyRequest> requests = new ArrayList<>();
    private int nextRequestSequence = 1;
    private List<CourierTaskState> courierTasks = new ArrayList<>();
    /** Farm plots tended by Farmers (physical food production, 0.1.3+). */
    private List<com.hycolonies.core.farming.FarmPlotState> farmPlots = new ArrayList<>();
    /** Food eaten from the Warehouse ledger while away; removed from real chests on the next visit. */
    private java.util.Map<String, Integer> pendingFoodWithdrawals = new java.util.LinkedHashMap<>();
    private boolean requestDrivenBuilding = false;
    private com.hycolonies.core.permission.ColonyPermissions permissions;
    private com.hycolonies.core.eventlog.ColonyEventLog eventLog;
    private com.hycolonies.core.flag.ColonyFlag flag;

    public ColonySite() {
        this.economy = new ColonyEconomyState();
    }

    public ColonySite(
            String id,
            String name,
            SiteOriginType originType,
            ColonyStage stage,
            ColonySpecialization specialization,
            int x,
            int y,
            int z,
            long discoveredDay
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.originType = Objects.requireNonNull(originType, "originType");
        this.stage = Objects.requireNonNull(stage, "stage");
        this.lastBuiltStage = null;
        this.spawnedNpcUuids = new ArrayList<>();
        this.colonists = new ArrayList<>();
        this.nextColonistSequence = 1;
        this.specialization = Objects.requireNonNull(specialization, "specialization");
        this.x = x;
        this.y = y;
        this.z = z;
        this.discoveredDay = discoveredDay;
        this.lastVisitedDay = discoveredDay;
        this.economy = ColonyEconomyState.createDefault(originType, specialization);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public SiteOriginType getOriginType() {
        return originType;
    }

    public ColonyStage getStage() {
        return stage;
    }

    public void setStage(ColonyStage stage) {
        this.stage = stage;
    }

    public ColonyStage getLastBuiltStage() {
        return lastBuiltStage;
    }

    public void setLastBuiltStage(ColonyStage lastBuiltStage) {
        this.lastBuiltStage = lastBuiltStage;
    }

    public ColonySpecialization getSpecialization() {
        return specialization;
    }

    public void setSpecialization(ColonySpecialization specialization) {
        this.specialization = specialization;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public void setY(int y) {
        this.y = y;
    }

    public boolean isYAnchored() {
        return yAnchored;
    }

    public void setYAnchored(boolean yAnchored) {
        this.yAnchored = yAnchored;
    }

    public boolean hasAnchoredY() {
        return yAnchored || (lastBuiltStage != null && (lastBuiltStage == ColonyStage.PIONEERS_ARRIVED || lastBuiltStage == ColonyStage.REBUILDING_HALL || lastBuiltStage == ColonyStage.BUILDING_WORKSHOPS || lastBuiltStage == ColonyStage.ESTABLISHING_WAREHOUSE || lastBuiltStage == ColonyStage.THRIVING_COLONY));
    }

    public int getZ() {
        return z;
    }

    public long getDiscoveredDay() {
        return discoveredDay;
    }

    public int getStageProgressDays() {
        return stageProgressDays;
    }

    public void setStageProgressDays(int stageProgressDays) {
        this.stageProgressDays = Math.max(0, stageProgressDays);
    }

    public int getRevivalAttempts() {
        return revivalAttempts;
    }

    public void incrementRevivalAttempts() {
        this.revivalAttempts++;
    }

    public int getFailureCooldownDays() {
        return failureCooldownDays;
    }

    public void setFailureCooldownDays(int failureCooldownDays) {
        this.failureCooldownDays = Math.max(0, failureCooldownDays);
    }

    public long getLastVisitedDay() {
        return lastVisitedDay;
    }

    public void setLastVisitedDay(long lastVisitedDay) {
        this.lastVisitedDay = lastVisitedDay;
    }

    public ColonyEconomyState getEconomy() {
        if (economy == null) {
            economy = new ColonyEconomyState();
        }
        economy.ensureMapsInitialized();
        return economy;
    }

    public int getTotalCaravansSent() {
        return totalCaravansSent;
    }

    public void incrementCaravansSent() {
        this.totalCaravansSent++;
    }

    public int getTotalCaravansReceived() {
        return totalCaravansReceived;
    }

    public void incrementCaravansReceived() {
        this.totalCaravansReceived++;
    }

    public int getTotalRaidsSurvived() {
        return totalRaidsSurvived;
    }

    public void incrementRaidsSurvived() {
        this.totalRaidsSurvived++;
    }


    public List<String> getSpawnedNpcUuids() {
        if (spawnedNpcUuids == null) {
            spawnedNpcUuids = new ArrayList<>();
        }
        return spawnedNpcUuids;
    }

    public void setSpawnedNpcUuids(List<String> spawnedNpcUuids) {
        this.spawnedNpcUuids = spawnedNpcUuids != null ? new ArrayList<>(spawnedNpcUuids) : new ArrayList<>();
    }

    public boolean addSpawnedNpcUuid(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            return false;
        }
        List<String> list = getSpawnedNpcUuids();
        if (list.contains(uuid)) {
            return false;
        }
        list.add(uuid);
        return true;
    }

    public boolean removeSpawnedNpcUuid(String uuid) {
        return getSpawnedNpcUuids().remove(uuid);
    }

    public void clearSpawnedNpcUuids() {
        getSpawnedNpcUuids().clear();
    }

    public List<ColonistRecord> getColonists() {
        if (colonists == null) {
            colonists = new ArrayList<>();
        }
        return colonists;
    }

    public void setColonists(List<ColonistRecord> colonists) {
        this.colonists = colonists != null ? new ArrayList<>(colonists) : new ArrayList<>();
    }

    public void ensureColonistsInitialized() {
        if (colonists == null) {
            colonists = new ArrayList<>();
        }
        if (nextColonistSequence < 1) {
            nextColonistSequence = colonists.size() + 1;
        }
        for (ColonistRecord c : colonists) {
            if (c != null) {
                c.ensureSkillsInitialized();
            }
        }
    }

    public int nextColonistSequence() {
        if (nextColonistSequence < 1) {
            nextColonistSequence = getColonists().size() + 1;
        }
        return nextColonistSequence++;
    }

    public Optional<ColonistRecord> findColonist(String colonistIdOrName) {
        if (colonistIdOrName == null || colonistIdOrName.isBlank()) {
            return Optional.empty();
        }
        for (ColonistRecord c : getColonists()) {
            if (colonistIdOrName.equalsIgnoreCase(c.getId()) || colonistIdOrName.equalsIgnoreCase(c.getName())) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    public Optional<ColonistRecord> findColonistByNpcUuid(String npcUuid) {
        if (npcUuid == null || npcUuid.isBlank()) {
            return Optional.empty();
        }
        for (ColonistRecord c : getColonists()) {
            if (npcUuid.equals(c.getNpcUuid())) {
                return Optional.of(c);
            }
        }
        return Optional.empty();
    }

    public int getTotalRaidsLost() {
        return totalRaidsLost;
    }

    public void incrementRaidsLost() {
        this.totalRaidsLost++;
    }

    /** Hidden: accumulated prosperity from trades with player colonies (NPC cities only). */
    public double getTradeProsperity() {
        return tradeProsperity;
    }

    public void setTradeProsperity(double tradeProsperity) {
        this.tradeProsperity = Math.max(0.0, tradeProsperity);
    }

    public int getNpcHousingLevelCap() {
        return npcHousingLevelCap;
    }

    public void setNpcHousingLevelCap(int npcHousingLevelCap) {
        this.npcHousingLevelCap = npcHousingLevelCap;
    }

    public int getNpcWorkBuildingLevelCap() {
        return npcWorkBuildingLevelCap;
    }

    public void setNpcWorkBuildingLevelCap(int npcWorkBuildingLevelCap) {
        this.npcWorkBuildingLevelCap = npcWorkBuildingLevelCap;
    }

    public void ensureBuildingsInitialized() {
        if (buildings == null) {
            buildings = new ArrayList<>();
        }
        for (ColonyBuilding b : buildings) {
            if (b != null) {
                b.ensureInitialized();
            }
        }
        if (buildOrderQueue == null) {
            buildOrderQueue = new BuildOrderQueue();
        }
        buildOrderQueue.ensureInitialized();
        if (recoveredDecorItems == null) {
            recoveredDecorItems = new LinkedHashMap<>();
        }
        if (warehouseStoredItems == null) {
            warehouseStoredItems = new ArrayList<>();
        }
        if (pendingWarehouseStorage == null) {
            pendingWarehouseStorage = new ArrayList<>();
        }
        if (removalLog == null) {
            removalLog = new ArrayList<>();
        }
        if (nextBuildingSequence < 1) {
            nextBuildingSequence = buildings.size() + 1;
        }
        if (nextBuildOrderSequence < 1) {
            nextBuildOrderSequence = buildOrderQueue.getOrders().size() + 1;
        }
    }

    public List<ColonyBuilding> getBuildings() {
        ensureBuildingsInitialized();
        return Collections.unmodifiableList(buildings);
    }

    public boolean removeBuilding(String buildingId) {
        ensureBuildingsInitialized();
        if (buildingId == null || buildingId.isBlank()) {
            return false;
        }
        return buildings.removeIf(b -> b != null && buildingId.equals(b.getId()));
    }

    public void addBuilding(ColonyBuilding building) {
        ensureBuildingsInitialized();
        if (building != null) {
            buildings.add(building);
        }
    }

    public Optional<ColonyBuilding> findBuilding(String buildingId) {
        ensureBuildingsInitialized();
        if (buildingId == null || buildingId.isBlank()) {
            return Optional.empty();
        }
        for (ColonyBuilding b : buildings) {
            if (b != null && buildingId.equalsIgnoreCase(b.getId())) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    public Optional<ColonyBuilding> findTownHall() {
        ensureBuildingsInitialized();
        for (ColonyBuilding b : buildings) {
            if (b != null && b.getType() == BuildingType.TOWN_HALL) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    public int getTownHallLevel() {
        return findTownHall().map(ColonyBuilding::getLevel).orElse(0);
    }

    public String nextBuildingId(BuildingType type) {
        ensureBuildingsInitialized();
        String prefix = type != null ? type.name().toLowerCase(Locale.ROOT) : "bld";
        return id + "-" + prefix + "-" + (nextBuildingSequence++);
    }

    public String nextBuildOrderId() {
        ensureBuildingsInitialized();
        return id + "-ord-" + (nextBuildOrderSequence++);
    }

    public BuildOrderQueue getBuildOrderQueue() {
        ensureBuildingsInitialized();
        return buildOrderQueue;
    }

    public void recordRecoveredDecor(String blockId) {
        ensureBuildingsInitialized();
        if (blockId == null || blockId.isBlank()) {
            return;
        }
        recoveredDecorItems.merge(blockId, 1, Integer::sum);
    }

    public Map<String, Integer> getRecoveredDecorItems() {
        ensureBuildingsInitialized();
        return Collections.unmodifiableMap(recoveredDecorItems);
    }

    public List<StoredItemEntry> getWarehouseStoredItems() {
        ensureBuildingsInitialized();
        return warehouseStoredItems;
    }

    public List<StoredItemEntry> getPendingWarehouseStorage() {
        ensureBuildingsInitialized();
        return pendingWarehouseStorage;
    }

    public List<RemovalLogEntry> getRemovalLog() {
        ensureBuildingsInitialized();
        return Collections.unmodifiableList(removalLog);
    }

    public void appendRemovalLog(RemovalLogEntry entry, int maxEntries) {
        ensureBuildingsInitialized();
        if (entry == null) {
            return;
        }
        removalLog.add(entry);
        int limit = Math.max(10, maxEntries);
        while (removalLog.size() > limit) {
            removalLog.remove(0);
        }
    }

    public List<ColonyRequest> getRequests() {
        ensureBuildingsInitialized();
        return requests;
    }

    public void addRequest(ColonyRequest request) {
        ensureBuildingsInitialized();
        if (request != null) {
            requests.add(request);
        }
    }

    public Optional<ColonyRequest> findRequest(String requestId) {
        ensureBuildingsInitialized();
        if (requestId == null || requestId.isBlank()) {
            return Optional.empty();
        }
        for (ColonyRequest r : requests) {
            if (requestId.equals(r.getId())) {
                return Optional.of(r);
            }
        }
        return Optional.empty();
    }

    public String nextRequestId() {
        ensureBuildingsInitialized();
        return id + "-req-" + (nextRequestSequence++);
    }

    public java.util.Map<String, Integer> getPendingFoodWithdrawals() {
        if (pendingFoodWithdrawals == null) {
            pendingFoodWithdrawals = new java.util.LinkedHashMap<>();
        }
        return pendingFoodWithdrawals;
    }

    public void ensureFarmPlotsInitialized() {
        if (farmPlots == null) {
            farmPlots = new ArrayList<>();
        }
        for (com.hycolonies.core.farming.FarmPlotState p : farmPlots) {
            if (p != null) {
                p.ensureInitialized();
            }
        }
    }

    public List<com.hycolonies.core.farming.FarmPlotState> getFarmPlots() {
        ensureFarmPlotsInitialized();
        return farmPlots;
    }

    public List<CourierTaskState> getCourierTasks() {
        ensureBuildingsInitialized();
        return courierTasks;
    }

    public Optional<CourierTaskState> findCourierTask(String courierColonistId) {
        ensureBuildingsInitialized();
        if (courierColonistId == null || courierColonistId.isBlank()) {
            return Optional.empty();
        }
        for (CourierTaskState t : courierTasks) {
            if (courierColonistId.equals(t.getCourierColonistId())) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }

    public CourierTaskState getOrCreateCourierTask(String courierColonistId) {
        ensureBuildingsInitialized();
        return findCourierTask(courierColonistId).orElseGet(() -> {
            CourierTaskState created = new CourierTaskState(courierColonistId);
            courierTasks.add(created);
            return created;
        });
    }

    public boolean isRequestDrivenBuilding() {
        return requestDrivenBuilding;
    }

    public void setRequestDrivenBuilding(boolean requestDrivenBuilding) {
        this.requestDrivenBuilding = requestDrivenBuilding;
    }

    public com.hycolonies.core.permission.ColonyPermissions getPermissions() {
        if (permissions == null) {
            permissions = new com.hycolonies.core.permission.ColonyPermissions();
        }
        permissions.ensureInitialized();
        return permissions;
    }

    public com.hycolonies.core.eventlog.ColonyEventLog getEventLog() {
        if (eventLog == null) {
            eventLog = new com.hycolonies.core.eventlog.ColonyEventLog();
        }
        eventLog.ensureInitialized();
        return eventLog;
    }

    /** Stored colony flag, or null when the deterministic default still applies (see FlagService.flagOf). */
    public com.hycolonies.core.flag.ColonyFlag getFlag() {
        return flag;
    }

    public void setFlag(com.hycolonies.core.flag.ColonyFlag flag) {
        this.flag = flag;
    }

    public boolean isNightGatheringActive() {
        return nightGatheringActive;
    }

    public void setNightGatheringActive(boolean nightGatheringActive) {
        this.nightGatheringActive = nightGatheringActive;
    }

    public int getRecordedLightSources() {
        return recordedLightSources;
    }

    public void setRecordedLightSources(int recordedLightSources) {
        this.recordedLightSources = Math.max(0, recordedLightSources);
    }

    public boolean hasRecordedLightSources() {
        if (recordedLightSources > 0) {
            return true;
        }
        ensureBuildingsInitialized();
        BlueprintRegistry reg = BlueprintRegistry.getInstance();
        for (ColonyBuilding b : buildings) {
            if (b == null || b.getLevel() <= 0) {
                continue;
            }
            BuildingBlueprint bp = reg.getBlueprint(b.getType(), b.getVariantId())
                    .orElse(reg.getDefault(b.getType()));
            BuildingBlueprint.LevelBlueprint lv = bp.getLevel(b.getLevel());
            if (lv != null) {
                for (BlueprintBlock block : lv.localBlocks()) {
                    if (block.material().isLightSource()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public double distanceTo(ColonySite other) {
        return distanceTo(other.x, other.z);
    }

    public double distanceTo(double targetX, double targetZ) {
        double dx = this.x - targetX;
        double dz = this.z - targetZ;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColonySite that)) return false;
        return x == that.x
                && y == that.y
                && z == that.z
                && discoveredDay == that.discoveredDay
                && stageProgressDays == that.stageProgressDays
                && revivalAttempts == that.revivalAttempts
                && failureCooldownDays == that.failureCooldownDays
                && lastVisitedDay == that.lastVisitedDay
                && Double.compare(tradeProsperity, that.tradeProsperity) == 0
                && npcHousingLevelCap == that.npcHousingLevelCap
                && npcWorkBuildingLevelCap == that.npcWorkBuildingLevelCap
                && totalCaravansSent == that.totalCaravansSent
                && totalCaravansReceived == that.totalCaravansReceived
                && totalRaidsSurvived == that.totalRaidsSurvived
                && totalRaidsLost == that.totalRaidsLost
                && Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && originType == that.originType
                && stage == that.stage
                && lastBuiltStage == that.lastBuiltStage
                && specialization == that.specialization
                && Objects.equals(getEconomy(), that.getEconomy())
                && nextColonistSequence == that.nextColonistSequence
                && Objects.equals(getSpawnedNpcUuids(), that.getSpawnedNpcUuids())
                && Objects.equals(getColonists(), that.getColonists());
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, originType, stage, lastBuiltStage, specialization, x, y, z, discoveredDay,
                stageProgressDays, revivalAttempts, failureCooldownDays, lastVisitedDay, tradeProsperity, npcHousingLevelCap, npcWorkBuildingLevelCap, getEconomy(),
                totalCaravansSent, totalCaravansReceived, totalRaidsSurvived, totalRaidsLost, getSpawnedNpcUuids(),
                getColonists(), nextColonistSequence);
    }
}
