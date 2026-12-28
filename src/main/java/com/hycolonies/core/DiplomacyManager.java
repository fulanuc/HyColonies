package com.hycolonies.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Manages symmetric pairwise colony reputation (-100 to +100) and diplomatic tiers.
 */
public class DiplomacyManager {

    public static final int MIN_REPUTATION = -100;
    public static final int MAX_REPUTATION = 100;

    private Map<String, Integer> pairwiseReputation = new LinkedHashMap<>();

    public DiplomacyManager() {
    }

    public static String pairKey(String colonyA, String colonyB) {
        Objects.requireNonNull(colonyA, "colonyA");
        Objects.requireNonNull(colonyB, "colonyB");
        return colonyA.compareTo(colonyB) <= 0 ? colonyA + "::" + colonyB : colonyB + "::" + colonyA;
    }

    public int getReputation(String colonyA, String colonyB) {
        if (Objects.equals(colonyA, colonyB)) {
            return MAX_REPUTATION;
        }
        ensureMap();
        return pairwiseReputation.getOrDefault(pairKey(colonyA, colonyB), 0);
    }

    public int setReputation(String colonyA, String colonyB, int value) {
        if (Objects.equals(colonyA, colonyB)) {
            return MAX_REPUTATION;
        }
        ensureMap();
        int clamped = Math.max(MIN_REPUTATION, Math.min(MAX_REPUTATION, value));
        pairwiseReputation.put(pairKey(colonyA, colonyB), clamped);
        return clamped;
    }

    public int adjustReputation(String colonyA, String colonyB, int delta) {
        if (Objects.equals(colonyA, colonyB)) {
            return MAX_REPUTATION;
        }
        return setReputation(colonyA, colonyB, getReputation(colonyA, colonyB) + delta);
    }

    public RelationTier getRelationTier(String colonyA, String colonyB) {
        return RelationTier.fromReputation(getReputation(colonyA, colonyB));
    }

    public List<String> getAllies(String colonyId, Iterable<ColonySite> sites) {
        List<String> allies = new ArrayList<>();
        for (ColonySite site : sites) {
            if (!site.getId().equals(colonyId) && site.getStage().isActiveSettlement()) {
                if (getRelationTier(colonyId, site.getId()) == RelationTier.ALLIED) {
                    allies.add(site.getId());
                }
            }
        }
        return allies;
    }

    public List<String> getRivalsAndHostiles(String colonyId, Iterable<ColonySite> sites) {
        List<String> rivals = new ArrayList<>();
        for (ColonySite site : sites) {
            if (!site.getId().equals(colonyId) && site.getStage().isActiveSettlement()) {
                RelationTier tier = getRelationTier(colonyId, site.getId());
                if (tier == RelationTier.RIVAL || tier == RelationTier.HOSTILE) {
                    rivals.add(site.getId());
                }
            }
        }
        return rivals;
    }

    /**
     * Computes defense reinforcement bonus contributed by ALLIED colonies during a raid.
     */
    public double computeAlliedDefenseBonus(ColonySite target, Iterable<ColonySite> sites) {
        double bonus = 0.0;
        for (ColonySite other : sites) {
            if (!other.getId().equals(target.getId()) && other.getStage() == ColonyStage.THRIVING_COLONY) {
                if (getRelationTier(target.getId(), other.getId()) == RelationTier.ALLIED) {
                    bonus += Math.min(18.0, other.getEconomy().getDefenseRating() * 0.25);
                }
            }
        }
        return Math.round(bonus * 100.0) / 100.0;
    }

    public Map<String, Integer> getAllPairs() {
        ensureMap();
        return Collections.unmodifiableMap(pairwiseReputation);
    }

    private void ensureMap() {
        if (pairwiseReputation == null) {
            pairwiseReputation = new LinkedHashMap<>();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DiplomacyManager that)) return false;
        ensureMap();
        that.ensureMap();
        return Objects.equals(pairwiseReputation, that.pairwiseReputation);
    }

    @Override
    public int hashCode() {
        ensureMap();
        return Objects.hash(pairwiseReputation);
    }
}
