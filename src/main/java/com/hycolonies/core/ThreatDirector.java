package com.hycolonies.core;

import java.util.List;

/**
 * Generates contextual regional threats scaling with prosperity, diplomatic tension,
 * and defense rating, with allied reinforcement support.
 */
public class ThreatDirector {

    private static final long THREAT_ROLL_SALT = 0x9B31E6D4A1F082C5L;
    private static final long THREAT_TYPE_SALT = 0x2D88A1C7F54E9013L;
    private static final long THREAT_SEVERITY_SALT = 0x6E12C4B809AF37D1L;

    private final double baseThreatChance;

    public ThreatDirector(double baseThreatChance) {
        this.baseThreatChance = Math.max(0.0, Math.min(1.0, baseThreatChance));
    }

    public void tickDay(ColonyWorldRegistry registry, long currentDay) {
        if (baseThreatChance <= 0.0) {
            return;
        }
        for (ColonySite site : registry.getSites()) {
            if (!site.getStage().isActiveSettlement()) {
                continue;
            }
            evaluateSiteThreat(registry, site, currentDay);
        }
    }

    private void evaluateSiteThreat(ColonyWorldRegistry registry, ColonySite site, long currentDay) {
        ColonyEconomyState eco = site.getEconomy();
        List<String> rivals = registry.getDiplomacy().getRivalsAndHostiles(site.getId(), registry.getSites());
        double prosperityFactor = eco.getProsperityIndex() / 100.0;
        double tensionBonus = Math.min(0.18, rivals.size() * 0.06);
        double effectiveChance = Math.min(0.45, baseThreatChance * (0.55 + prosperityFactor) + tensionBonus);

        long rollHash = DeterministicRandom.seedForEvent(
                registry.getWorldSeed(), currentDay, site.getId(), THREAT_ROLL_SALT
        );
        if (DeterministicRandom.unitDouble(rollHash) >= effectiveChance) {
            return;
        }

        ThreatType threatType = pickThreatType(registry, site, rivals, currentDay);
        long sevHash = DeterministicRandom.seedForEvent(
                registry.getWorldSeed(), currentDay, site.getId() + ":" + threatType, THREAT_SEVERITY_SALT
        );
        double variance = 0.75 + (DeterministicRandom.unitDouble(sevHash) * 0.65);
        double baseSeverity = switch (threatType) {
            case BEAST_INCURSION -> 22.0;
            case BANDIT_RAID -> 28.0 + (prosperityFactor * 16.0);
            case RIVAL_SKIRMISH -> 32.0 + (rivals.size() * 7.0);
            case SIEGE_WARBAND -> 44.0 + (prosperityFactor * 24.0);
        };
        double severity = baseSeverity * variance;

        double alliedBonus = registry.getDiplomacy().computeAlliedDefenseBonus(site, registry.getSites());
        double totalDefense = eco.getDefenseRating() + alliedBonus;
        boolean repelled = totalDefense >= severity;

        double treasuryLoss = 0.0;
        double stockLoss = 0.0;
        int popLoss = 0;

        if (repelled) {
            site.incrementRaidsSurvived();
            eco.addTreasury(12.0, true);
        } else {
            site.incrementRaidsLost();
            double damageRatio = Math.min(0.30, (severity - totalDefense) / 100.0 + 0.08);
            treasuryLoss = eco.getTreasuryHyCoins() * damageRatio;
            eco.addTreasury(-treasuryLoss, true);

            double foodLoss = eco.getStock(Commodity.FOOD) * (damageRatio * 0.8);
            double craftedLoss = eco.getStock(Commodity.CRAFTED_GOODS) * (damageRatio * 0.7);
            eco.addStock(Commodity.FOOD, -foodLoss, true);
            eco.addStock(Commodity.CRAFTED_GOODS, -craftedLoss, true);
            stockLoss = foodLoss + craftedLoss;

            if (eco.getColonists() > 3 && damageRatio > 0.16) {
                popLoss = 1;
                eco.setColonists(eco.getColonists() - 1);
                eco.rebalanceWorkers(site.getSpecialization());
            }
        }

        if (threatType == ThreatType.RIVAL_SKIRMISH && !rivals.isEmpty()) {
            String rivalId = rivals.get(0);
            registry.getDiplomacy().adjustReputation(site.getId(), rivalId, -6);
        }

        eco.recomputeDerivedMetrics();

        String summary = String.format(
                "%s on %s (sev=%.1f vs def=%.1f+ally=%.1f) -> %s",
                threatType.name(), site.getName(), severity, eco.getDefenseRating(), alliedBonus,
                repelled ? "REPELLED" : "BREACHED"
        );
        registry.recordThreat(new ThreatEventRecord(
                currentDay,
                site.getId(),
                threatType,
                severity,
                eco.getDefenseRating(),
                alliedBonus,
                repelled,
                treasuryLoss,
                stockLoss,
                popLoss,
                summary
        ));
    }

    private ThreatType pickThreatType(
            ColonyWorldRegistry registry,
            ColonySite site,
            List<String> rivals,
            long currentDay
    ) {
        long hash = DeterministicRandom.seedForEvent(
                registry.getWorldSeed(), currentDay, site.getId(), THREAT_TYPE_SALT
        );
        double r = DeterministicRandom.unitDouble(hash);
        double prosperity = site.getEconomy().getProsperityIndex();

        if (!rivals.isEmpty() && r < 0.38) {
            return ThreatType.RIVAL_SKIRMISH;
        }
        if (prosperity >= 62.0 && r > 0.72) {
            return ThreatType.SIEGE_WARBAND;
        }
        if (r < 0.55) {
            return ThreatType.BANDIT_RAID;
        }
        return ThreatType.BEAST_INCURSION;
    }
}
