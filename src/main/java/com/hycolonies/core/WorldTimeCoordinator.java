package com.hycolonies.core;

import com.hycolonies.core.colonist.ColonistDailyTick;
import com.hycolonies.core.colonist.ColonistFactory;

import java.util.Objects;

/**
 * Global time coordinator driving daily living-world simulation, offline/time-jump catch-up,
 * and idempotent reconciliation when a player visits a settlement.
 */
public class WorldTimeCoordinator {

    private final ColonyWorldRegistry registry;
    private final RevitalizationEngine revitalizationEngine;
    private final CaravanSystem caravanSystem;
    private final ThreatDirector threatDirector;

    public WorldTimeCoordinator(
            ColonyWorldRegistry registry,
            RevitalizationEngine revitalizationEngine,
            CaravanSystem caravanSystem,
            ThreatDirector threatDirector
    ) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.revitalizationEngine = Objects.requireNonNull(revitalizationEngine, "revitalizationEngine");
        this.caravanSystem = Objects.requireNonNull(caravanSystem, "caravanSystem");
        this.threatDirector = Objects.requireNonNull(threatDirector, "threatDirector");
    }

    public ColonyWorldRegistry getRegistry() {
        return registry;
    }

    /**
     * Advances the living-world simulation by exactly one in-game day.
     */
    public void tickOneDay() {
        long nextDay = registry.getCurrentDay() + 1L;
        registry.setCurrentDay(nextDay);

        for (ColonySite site : registry.getSites()) {
            revitalizationEngine.tickSite(registry, site, nextDay);
            if (site.getStage().isActiveSettlement()) {
                simulateDailyEconomy(site);
                ColonistDailyTick.tickSite(registry.getWorldSeed(), site, nextDay);
            } else if (site.getEconomy().getTotalPopulation() > 0) {
                ColonistFactory.syncRosterToPopulation(registry.getWorldSeed(), site, nextDay);
            }
        }

        caravanSystem.tickDay(registry, nextDay);
        threatDirector.tickDay(registry, nextDay);
    }

    /**
     * Advances the simulation by {@code days} consecutive days (used by commands and tests).
     */
    public int advanceDays(int days) {
        if (days <= 0) {
            return 0;
        }
        for (int i = 0; i < days; i++) {
            tickOneDay();
        }
        return days;
    }

    /**
     * Offline / time-jump catch-up: advances from {@code registry.getCurrentDay()} up to {@code targetDay}.
     * Returns the number of days simulated.
     */
    public long advanceToDay(long targetDay) {
        long current = registry.getCurrentDay();
        if (targetDay <= current) {
            return 0L;
        }
        long delta = targetDay - current;
        for (long i = 0; i < delta; i++) {
            tickOneDay();
        }
        return delta;
    }

    /**
     * Idempotent visit hook: atomically drains accumulated offline stock and treasury deltas
     * so live world containers/ledgers can sync once without duplicating items or HyCoins.
     */
    public ReconciliationDelta reconcileOnVisit(String colonyId) {
        ColonySite site = registry.findSite(colonyId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown colony id: " + colonyId));
        long day = registry.getCurrentDay();
        site.setLastVisitedDay(day);
        return site.getEconomy().drainPendingDeltas(site.getId(), day, site.getStage());
    }

    private void simulateDailyEconomy(ColonySite site) {
        ColonyEconomyState eco = site.getEconomy();
        ColonySpecialization spec = site.getSpecialization();
        int pop = eco.getTotalPopulation();

        double foodProduced = (2.8 * eco.getWorkerCount(WorkerRole.FARMER) + 3.0) * spec.multiplierFor(Commodity.FOOD);
        double foodConsumed = pop * 0.72;
        eco.addStock(Commodity.FOOD, foodProduced - foodConsumed, true);

        double timberProduced = (2.2 * eco.getWorkerCount(WorkerRole.LOGGER) + 1.8) * spec.multiplierFor(Commodity.TIMBER);
        double stoneProduced = (1.6 * eco.getWorkerCount(WorkerRole.MINER) + 1.2) * spec.multiplierFor(Commodity.STONE);
        double oreProduced = (1.9 * eco.getWorkerCount(WorkerRole.MINER) + 0.9) * spec.multiplierFor(Commodity.ORE);

        eco.addStock(Commodity.TIMBER, timberProduced - (pop * 0.12), true);
        eco.addStock(Commodity.STONE, stoneProduced - (pop * 0.08), true);
        eco.addStock(Commodity.ORE, oreProduced, true);

        // Smiths convert a small amount of ore + timber into crafted goods
        int smiths = eco.getWorkerCount(WorkerRole.SMITH);
        double craftPotential = (1.6 * smiths + 0.6) * spec.multiplierFor(Commodity.CRAFTED_GOODS);
        double oreNeeded = craftPotential * 0.45;
        if (eco.getStock(Commodity.ORE) >= oreNeeded) {
            eco.addStock(Commodity.ORE, -oreNeeded, true);
            eco.addStock(Commodity.CRAFTED_GOODS, craftPotential, true);
        } else {
            eco.addStock(Commodity.CRAFTED_GOODS, craftPotential * 0.35, true);
        }

        // Local tax & merchant income
        double merchantIncome = eco.getWorkerCount(WorkerRole.MERCHANT) * 6.5 + (pop * 0.65);
        eco.addTreasury(merchantIncome, true);

        // Gradual population growth when food is healthy and colony is thriving
        if (site.getStage() == ColonyStage.THRIVING_COLONY
                && eco.getStock(Commodity.FOOD) > 90.0
                && eco.getTotalPopulation() < 36
                && registry.getCurrentDay() % 5 == 0) {
            if (site.getOriginType() == SiteOriginType.NATIVE_VILLAGE && eco.getNativeResidents() < 16) {
                eco.setNativeResidents(eco.getNativeResidents() + 1);
            } else {
                eco.setColonists(eco.getColonists() + 1);
            }
            eco.rebalanceWorkers(spec);
        }

        eco.recomputeDerivedMetrics();
    }
}
