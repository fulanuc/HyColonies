package com.hycolonies.core;

import java.util.ArrayList;
import java.util.List;
import com.hycolonies.core.colonist.ColonistRecord;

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
    private int nextColonistSequence = 1;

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
                stageProgressDays, revivalAttempts, failureCooldownDays, lastVisitedDay, getEconomy(),
                totalCaravansSent, totalCaravansReceived, totalRaidsSurvived, totalRaidsLost, getSpawnedNpcUuids(),
                getColonists(), nextColonistSequence);
    }
}
