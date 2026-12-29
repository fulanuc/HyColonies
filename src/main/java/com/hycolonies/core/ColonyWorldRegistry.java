package com.hycolonies.core;

import com.hycolonies.core.colonist.ColonistFactory;
import com.hycolonies.core.colonist.ColonistRecord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Central living-world registry holding all registered sites, caravans, threats,
 * pairwise diplomacy, and the current world day.
 */
public class ColonyWorldRegistry {

    private static final long RUIN_SELECTION_SALT = 0x51A9F3201C4D8E7BL;
    private static final long SPEC_SELECTION_SALT = 0x33C8E719A0B42F51L;
    private static final int MAX_THREAT_HISTORY = 200;

    private long worldSeed;
    private long currentDay;
    private Map<String, ColonySite> sites = new LinkedHashMap<>();
    private List<CaravanRecord> caravans = new ArrayList<>();
    private List<ThreatEventRecord> recentThreats = new ArrayList<>();
    private DiplomacyManager diplomacy = new DiplomacyManager();
    private int nextCaravanSequence = 1;
    private long lastSavedEpochMillis;

    public ColonyWorldRegistry() {
        this(0L);
    }

    public ColonyWorldRegistry(long worldSeed) {
        this.worldSeed = worldSeed;
        this.currentDay = 0L;
    }

    public synchronized void ensureInitialized() {
        if (sites == null) {
            sites = new LinkedHashMap<>();
        }
        if (caravans == null) {
            caravans = new ArrayList<>();
        }
        if (recentThreats == null) {
            recentThreats = new ArrayList<>();
        }
        if (diplomacy == null) {
            diplomacy = new DiplomacyManager();
        }
        for (ColonySite site : sites.values()) {
            site.getEconomy().ensureMapsInitialized();
            site.ensureColonistsInitialized();
            site.ensureBuildingsInitialized();
            site.getPermissions();
            site.getEventLog();
            if (site.getColonists().isEmpty() && site.getEconomy().getTotalPopulation() > 0) {
                ColonistFactory.syncRosterToPopulation(worldSeed, site, currentDay);
            }
        }
    }

    public synchronized long getWorldSeed() {
        return worldSeed;
    }

    public synchronized void setWorldSeed(long worldSeed) {
        this.worldSeed = worldSeed;
    }

    /** Real-world epoch millis of the last save (0 = unknown / legacy save). */
    public synchronized long getLastSavedEpochMillis() {
        return lastSavedEpochMillis;
    }

    public synchronized void setLastSavedEpochMillis(long lastSavedEpochMillis) {
        this.lastSavedEpochMillis = Math.max(0L, lastSavedEpochMillis);
    }

    public synchronized long getCurrentDay() {
        return currentDay;
    }

    public synchronized void setCurrentDay(long currentDay) {
        this.currentDay = Math.max(0L, currentDay);
    }

    /**
     * Deterministically decides whether an abandoned ruin at (x, z) is chosen for revitalization
     * using SplitMix64 seeded by worldSeed + coordinates.
     */
    public static boolean selectForRevivalDeterministically(long worldSeed, int x, int z, double chance) {
        double clampedChance = Math.max(0.0, Math.min(1.0, chance));
        long hash = DeterministicRandom.seedForCoords(worldSeed, x, z, RUIN_SELECTION_SALT);
        return DeterministicRandom.unitDouble(hash) < clampedChance;
    }

    public static ColonySpecialization pickSpecializationDeterministically(long worldSeed, int x, int z) {
        ColonySpecialization[] values = ColonySpecialization.values();
        long hash = DeterministicRandom.seedForCoords(worldSeed, x, z, SPEC_SELECTION_SALT);
        return values[DeterministicRandom.boundedInt(hash, values.length)];
    }

    public synchronized ColonySite registerAbandonedRuin(
            String id,
            String name,
            int x,
            int y,
            int z,
            double revitalizationChance
    ) {
        return registerAbandonedRuin(id, name, x, y, z, revitalizationChance,
                pickSpecializationDeterministically(worldSeed, x, z));
    }

    public synchronized ColonySite registerAbandonedRuin(
            String id,
            String name,
            int x,
            int y,
            int z,
            double revitalizationChance,
            ColonySpecialization specialization
    ) {
        ensureInitialized();
        boolean selected = selectForRevivalDeterministically(worldSeed, x, z, revitalizationChance);
        ColonyStage initialStage = selected ? ColonyStage.SELECTED_FOR_REVIVAL : ColonyStage.DORMANT_RUIN;
        ColonySite site = new ColonySite(
                id,
                name,
                SiteOriginType.ABANDONED_RUIN,
                initialStage,
                specialization,
                x, y, z,
                currentDay
        );
        sites.put(id, site);
        return site;
    }

    public synchronized ColonySite registerNativeVillage(
            String id,
            String name,
            int x,
            int y,
            int z,
            ColonySpecialization specialization
    ) {
        ensureInitialized();
        ColonySite site = new ColonySite(
                id,
                name,
                SiteOriginType.NATIVE_VILLAGE,
                ColonyStage.THRIVING_COLONY,
                specialization,
                x, y, z,
                currentDay
        );
        ColonistFactory.syncRosterToPopulation(worldSeed, site, currentDay);
        sites.put(id, site);
        return site;
    }

    public synchronized ColonySite registerPlayerColony(
            String id,
            String name,
            int x,
            int y,
            int z,
            ColonySpecialization specialization
    ) {
        ensureInitialized();
        ColonySite site = new ColonySite(
                id,
                name,
                SiteOriginType.PLAYER_COLONY,
                ColonyStage.THRIVING_COLONY,
                specialization,
                x, y, z,
                currentDay
        );
        ColonistFactory.syncRosterToPopulation(worldSeed, site, currentDay);
        sites.put(id, site);
        return site;
    }

    public synchronized Optional<ColonistRecord> findColonistById(String colonistId) {
        ensureInitialized();
        if (colonistId == null || colonistId.isBlank()) {
            return Optional.empty();
        }
        for (ColonySite site : sites.values()) {
            Optional<ColonistRecord> found = site.findColonist(colonistId);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    public synchronized Optional<ColonySite> findSiteForColonist(String colonistId) {
        ensureInitialized();
        if (colonistId == null || colonistId.isBlank()) {
            return Optional.empty();
        }
        for (ColonySite site : sites.values()) {
            if (site.findColonist(colonistId).isPresent()) {
                return Optional.of(site);
            }
        }
        return Optional.empty();
    }

    public synchronized Optional<ColonySite> findSite(String id) {
        ensureInitialized();
        if (id == null) {
            return Optional.empty();
        }
        ColonySite exact = sites.get(id);
        if (exact != null) {
            return Optional.of(exact);
        }
        for (ColonySite site : sites.values()) {
            if (site.getId().equalsIgnoreCase(id) || site.getName().equalsIgnoreCase(id)) {
                return Optional.of(site);
            }
        }
        return Optional.empty();
    }

    public synchronized Collection<ColonySite> getSites() {
        ensureInitialized();
        // Snapshot: callers iterate outside the registry lock while other threads add sites.
        return new ArrayList<>(sites.values());
    }

    public synchronized Map<String, ColonySite> getSiteMap() {
        ensureInitialized();
        return Collections.unmodifiableMap(new LinkedHashMap<>(sites));
    }

    public synchronized List<CaravanRecord> getCaravans() {
        ensureInitialized();
        return caravans;
    }

    public synchronized String allocateCaravanId() {
        return "caravan-" + (nextCaravanSequence++);
    }

    public synchronized List<ThreatEventRecord> getRecentThreats() {
        ensureInitialized();
        return new ArrayList<>(recentThreats);
    }

    public synchronized void recordThreat(ThreatEventRecord event) {
        ensureInitialized();
        recentThreats.add(event);
        if (recentThreats.size() > MAX_THREAT_HISTORY) {
            recentThreats.remove(0);
        }
    }

    public synchronized DiplomacyManager getDiplomacy() {
        ensureInitialized();
        return diplomacy;
    }

    public synchronized long countByStage(ColonyStage stage) {
        ensureInitialized();
        return sites.values().stream().filter(s -> s.getStage() == stage).count();
    }

    public synchronized long countReviving() {
        ensureInitialized();
        return sites.values().stream().filter(s -> s.getStage().isReviving()).count();
    }

    public synchronized String generateSlugId(String name) {
        ensureInitialized();
        String baseSlug = name.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        if (baseSlug.isEmpty()) {
            baseSlug = "colony";
        }
        String candidate = baseSlug;
        int suffix = 2;
        while (sites.containsKey(candidate)) {
            candidate = baseSlug + "-" + suffix++;
        }
        return candidate;
    }

    @Override
    public synchronized boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColonyWorldRegistry that)) return false;
        ensureInitialized();
        that.ensureInitialized();
        return worldSeed == that.worldSeed
                && currentDay == that.currentDay
                && nextCaravanSequence == that.nextCaravanSequence
                && Objects.equals(sites, that.sites)
                && Objects.equals(caravans, that.caravans)
                && Objects.equals(recentThreats, that.recentThreats)
                && Objects.equals(diplomacy, that.diplomacy);
    }

    @Override
    public synchronized int hashCode() {
        ensureInitialized();
        return Objects.hash(worldSeed, currentDay, sites, caravans, recentThreats, diplomacy, nextCaravanSequence);
    }
}
