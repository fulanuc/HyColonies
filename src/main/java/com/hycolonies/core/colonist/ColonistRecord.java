package com.hycolonies.core.colonist;

import com.hycolonies.core.WorkerRole;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Persistent record for an individual colonist belonging to a {@link com.hycolonies.core.ColonySite}.
 * Decoupled from live Hytale NPC entities so colonists persist across proximity despawns and server restarts.
 */
public class ColonistRecord {

    public static final double MAX_SATURATION = 20.0;
    public static final double MAX_HAPPINESS = 10.0;

    private String id;
    private String name;
    private WorkerRole role;
    private String homeBuildingId;
    /** Accumulated homelessness happiness penalty, 0..2. */
    private double homelessPenalty;
    private String workBuildingId;
    private int housingLevel;
    private int workBuildingLevel;
    private double saturation;
    private double happiness;
    private Map<ColonistSkill, SkillProgress> skills = new EnumMap<>(ColonistSkill.class);
    private String npcUuid;
    /** Stable skin seed derived from the colonist id. Saved so the look survives reloads. */
    private Long skinSeed;
    /** Original visitor identity, so a recruited guest keeps the same human skin. */
    private String appearanceId;

    public String getAppearanceId() {
        return appearanceId == null || appearanceId.isBlank() ? id : appearanceId;
    }

    public void setAppearanceId(String appearanceId) {
        this.appearanceId = appearanceId;
    }
    private long bornDay;
    private boolean nativeResident;
    private ColonistInventory inventory = new ColonistInventory();
    private ColonistBubble activeBubble = ColonistBubble.none();

    public ColonistRecord() {
        this.saturation = 14.0;
        this.happiness = 6.5;
        this.housingLevel = 1;
        this.workBuildingLevel = 1;
        ensureSkillsInitialized();
    }

    public ColonistRecord(
            String id,
            String name,
            WorkerRole role,
            int housingLevel,
            int workBuildingLevel,
            long bornDay,
            boolean nativeResident
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.role = Objects.requireNonNull(role, "role");
        this.housingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, housingLevel));
        this.workBuildingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, workBuildingLevel));
        this.saturation = 14.0;
        this.happiness = 6.5;
        this.bornDay = Math.max(0L, bornDay);
        this.nativeResident = nativeResident;
        ensureSkillsInitialized();
    }

    public void ensureSkillsInitialized() {
        if (skills == null) {
            skills = new EnumMap<>(ColonistSkill.class);
        }
        for (ColonistSkill skill : ColonistSkill.values()) {
            SkillProgress progress = skills.get(skill);
            if (progress == null) {
                skills.put(skill, new SkillProgress(ColonistProgression.MIN_LEVEL, 0.0));
            } else {
                progress.normalize();
            }
        }
        if (role == null) {
            role = WorkerRole.FARMER;
        }
        housingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, housingLevel));
        workBuildingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, workBuildingLevel));
        saturation = clamp(saturation, 0.0, MAX_SATURATION);
        happiness = clamp(happiness, 0.0, MAX_HAPPINESS);
        if (inventory == null) {
            inventory = new ColonistInventory();
        }
        inventory.ensureInitialized();
        if (activeBubble == null) {
            activeBubble = ColonistBubble.none();
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public WorkerRole getRole() {
        return role;
    }

    public void setRole(WorkerRole role) {
        this.role = role != null ? role : WorkerRole.FARMER;
    }

    public double getHomelessPenalty() { return homelessPenalty; }
    public void setHomelessPenalty(double v) { this.homelessPenalty = Math.max(0.0, Math.min(2.0, v)); }

    public String getHomeBuildingId() {
        return homeBuildingId;
    }

    public void setHomeBuildingId(String homeBuildingId) {
        this.homeBuildingId = homeBuildingId;
    }

    public String getWorkBuildingId() {
        return workBuildingId;
    }

    public void setWorkBuildingId(String workBuildingId) {
        this.workBuildingId = workBuildingId;
    }

    public int getHousingLevel() {
        return housingLevel;
    }

    public void setHousingLevel(int housingLevel) {
        this.housingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, housingLevel));
    }

    public int getWorkBuildingLevel() {
        return workBuildingLevel;
    }

    public void setWorkBuildingLevel(int workBuildingLevel) {
        this.workBuildingLevel = Math.max(0, Math.min(ColonistProgression.MAX_HOUSING_LEVEL, workBuildingLevel));
    }

    public double getSaturation() {
        return saturation;
    }

    public void setSaturation(double saturation) {
        this.saturation = clamp(saturation, 0.0, MAX_SATURATION);
    }

    public double getHappiness() {
        return happiness;
    }

    public void setHappiness(double happiness) {
        this.happiness = clamp(happiness, 0.0, MAX_HAPPINESS);
    }

    public Map<ColonistSkill, SkillProgress> getSkills() {
        ensureSkillsInitialized();
        return skills;
    }

    public SkillProgress getSkill(ColonistSkill skill) {
        ensureSkillsInitialized();
        return skills.get(skill);
    }

    public int getSkillLevel(ColonistSkill skill) {
        return getSkill(skill).getLevel();
    }

    public double getSkillXp(ColonistSkill skill) {
        return getSkill(skill).getXp();
    }

    public long ensureSkinSeed() {
        if (skinSeed == null) {
            skinSeed = ColonistSkin.seedOf(id);
        }
        return skinSeed;
    }

    public Long getSkinSeed() {
        return skinSeed;
    }

    public String getNpcUuid() {
        return npcUuid;
    }

    public void setNpcUuid(String npcUuid) {
        this.npcUuid = (npcUuid == null || npcUuid.isBlank()) ? null : npcUuid;
    }

    public long getBornDay() {
        return bornDay;
    }

    public void setBornDay(long bornDay) {
        this.bornDay = Math.max(0L, bornDay);
    }

    public boolean isNativeResident() {
        return nativeResident;
    }

    public void setNativeResident(boolean nativeResident) {
        this.nativeResident = nativeResident;
    }

    /**
     * Weighted role level (60% primary skill, 40% secondary skill) shown on nameplates and headers.
     */
    public int getOverallLevel() {
        ensureSkillsInitialized();
        ColonistProgression.RoleSkillPair pair = ColonistProgression.jobSkills(role);
        int primary = getSkillLevel(pair.primary());
        int secondary = getSkillLevel(pair.secondary());
        return Math.max(1, (int) Math.round(primary * 0.6 + secondary * 0.4));
    }

    /**
     * Arithmetic mean across all 11 skills.
     */
    public double getAverageSkillLevel() {
        ensureSkillsInitialized();
        double sum = 0.0;
        ColonistSkill[] all = ColonistSkill.values();
        for (ColonistSkill s : all) {
            sum += getSkillLevel(s);
        }
        return sum / all.length;
    }

    public int getSkillCap() {
        return ColonistProgression.skillCapForHousingLevel(housingLevel);
    }

    public static String roleDisplayName(WorkerRole role) {
        if (role == null) {
            return "Colono";
        }
        return switch (role) {
            case FARMER -> "Fazendeiro";
            case MINER -> "Minerador";
            case LOGGER -> "Lenhador";
            case SMITH -> "Ferreiro";
            case GUARD -> "Guarda";
            case COURIER -> "Entregador";
            case MERCHANT -> "Mercador";
            case BUILDER -> "Construtor";
        };
    }

    public ColonistInventory getInventory() {
        ensureSkillsInitialized();
        return inventory;
    }

    public void setInventory(ColonistInventory inventory) {
        this.inventory = inventory != null ? inventory : new ColonistInventory();
        this.inventory.ensureInitialized();
    }

    public ColonistBubble getActiveBubble() {
        ensureSkillsInitialized();
        return activeBubble;
    }

    public void setActiveBubble(ColonistBubble activeBubble) {
        this.activeBubble = activeBubble != null ? activeBubble : ColonistBubble.none();
    }

    public String formatNameplate() {
        String base = name + " • " + roleDisplayName(role) + " • Nv " + getOverallLevel();
        if (activeBubble != null && activeBubble.isActive()) {
            return base + " • " + activeBubble.formatIndicator();
        }
        return base;
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColonistRecord that)) return false;
        ensureSkillsInitialized();
        that.ensureSkillsInitialized();
        return housingLevel == that.housingLevel
                && workBuildingLevel == that.workBuildingLevel
                && Double.compare(that.saturation, saturation) == 0
                && Double.compare(that.happiness, happiness) == 0
                && bornDay == that.bornDay
                && nativeResident == that.nativeResident
                && Objects.equals(id, that.id)
                && Objects.equals(name, that.name)
                && role == that.role
                && Objects.equals(homeBuildingId, that.homeBuildingId)
                && Objects.equals(workBuildingId, that.workBuildingId)
                && Objects.equals(skills, that.skills)
                && Objects.equals(npcUuid, that.npcUuid);
    }

    @Override
    public int hashCode() {
        ensureSkillsInitialized();
        return Objects.hash(id, name, role, homeBuildingId, workBuildingId, housingLevel, workBuildingLevel,
                saturation, happiness, skills, npcUuid, bornDay, nativeResident);
    }
}
