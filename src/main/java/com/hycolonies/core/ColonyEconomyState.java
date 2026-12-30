package com.hycolonies.core;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Tracks dual population, specialist worker slots, stockpiles, treasury (HyCoins),
 * scarcity pricing, defense rating, prosperity index, and pending visit-sync deltas.
 */
public class ColonyEconomyState {

    private int nativeResidents;
    private int colonists;
    private EnumMap<WorkerRole, Integer> workers = new EnumMap<>(WorkerRole.class);
    private EnumMap<Commodity, Double> stocks = new EnumMap<>(Commodity.class);
    private EnumMap<Commodity, Double> pendingSyncDeltas = new EnumMap<>(Commodity.class);
    private double treasuryHyCoins;
    private double pendingTreasuryDelta;
    private double prosperityIndex;
    private double defenseRating;

    public ColonyEconomyState() {
        ensureMapsInitialized();
    }

    public static ColonyEconomyState createDefault(SiteOriginType originType, ColonySpecialization spec) {
        ColonyEconomyState state = new ColonyEconomyState();
        switch (originType) {
            case ABANDONED_RUIN -> {
                state.nativeResidents = 0;
                state.colonists = 0;
                state.treasuryHyCoins = 25.0;
                state.setStock(Commodity.FOOD, 10.0);
                state.setStock(Commodity.TIMBER, 15.0);
                state.setStock(Commodity.STONE, 25.0);
                state.setStock(Commodity.ORE, 5.0);
                state.setStock(Commodity.CRAFTED_GOODS, 2.0);
            }
            case NATIVE_VILLAGE -> {
                state.nativeResidents = 8;
                state.colonists = 6;
                state.treasuryHyCoins = 180.0;
                state.setStock(Commodity.FOOD, 95.0);
                state.setStock(Commodity.TIMBER, 75.0);
                state.setStock(Commodity.STONE, 60.0);
                state.setStock(Commodity.ORE, 35.0);
                state.setStock(Commodity.CRAFTED_GOODS, 22.0);
            }
            case PLAYER_COLONY -> {
                // Founding exception: four pioneers can build the first houses without beds.
                // Every later arrival requires a free bed (PopulationCap).
                state.nativeResidents = 0;
                state.colonists = Math.min(com.hycolonies.core.housing.PopulationCap.FOUNDING_PIONEERS,
                        com.hycolonies.core.housing.PopulationCap.configuredCap());
                state.treasuryHyCoins = 250.0;
                state.setStock(Commodity.FOOD, 110.0);
                state.setStock(Commodity.TIMBER, 90.0);
                state.setStock(Commodity.STONE, 75.0);
                state.setStock(Commodity.ORE, 45.0);
                state.setStock(Commodity.CRAFTED_GOODS, 30.0);
            }
        }
        state.rebalanceWorkers(spec);
        state.recomputeDerivedMetrics();
        return state;
    }

    public void ensureMapsInitialized() {
        if (workers == null) {
            workers = new EnumMap<>(WorkerRole.class);
        }
        if (stocks == null) {
            stocks = new EnumMap<>(Commodity.class);
        }
        if (pendingSyncDeltas == null) {
            pendingSyncDeltas = new EnumMap<>(Commodity.class);
        }
        for (WorkerRole role : WorkerRole.values()) {
            workers.putIfAbsent(role, 0);
        }
        for (Commodity commodity : Commodity.values()) {
            stocks.putIfAbsent(commodity, 0.0);
            pendingSyncDeltas.putIfAbsent(commodity, 0.0);
        }
    }

    public int getNativeResidents() {
        return nativeResidents;
    }

    public void setNativeResidents(int nativeResidents) {
        this.nativeResidents = Math.max(0, nativeResidents);
    }

    public int getColonists() {
        return colonists;
    }

    public void setColonists(int colonists) {
        this.colonists = Math.max(0, colonists);
    }

    public int getTotalPopulation() {
        return nativeResidents + colonists;
    }

    public int getWorkerCount(WorkerRole role) {
        ensureMapsInitialized();
        return workers.getOrDefault(role, 0);
    }

    public void setWorkerCount(WorkerRole role, int count) {
        ensureMapsInitialized();
        workers.put(role, Math.max(0, count));
    }

    public Map<WorkerRole, Integer> getWorkers() {
        ensureMapsInitialized();
        return workers;
    }

    public double getStock(Commodity commodity) {
        ensureMapsInitialized();
        return stocks.getOrDefault(commodity, 0.0);
    }

    public void setStock(Commodity commodity, double value) {
        ensureMapsInitialized();
        stocks.put(commodity, round2(Math.max(0.0, value)));
    }

    public void addStock(Commodity commodity, double delta, boolean trackPendingSync) {
        ensureMapsInitialized();
        double current = getStock(commodity);
        double updated = Math.max(0.0, current + delta);
        double actualDelta = updated - current;
        stocks.put(commodity, round2(updated));
        if (trackPendingSync && Math.abs(actualDelta) > 0.0001) {
            pendingSyncDeltas.put(commodity, round2(pendingSyncDeltas.getOrDefault(commodity, 0.0) + actualDelta));
        }
    }

    public Map<Commodity, Double> getStocks() {
        ensureMapsInitialized();
        return stocks;
    }

    public Map<Commodity, Double> getPendingSyncDeltas() {
        ensureMapsInitialized();
        return pendingSyncDeltas;
    }

    public double getTreasuryHyCoins() {
        return treasuryHyCoins;
    }

    public void setTreasuryHyCoins(double treasuryHyCoins) {
        this.treasuryHyCoins = round2(Math.max(0.0, treasuryHyCoins));
    }

    public void addTreasury(double delta, boolean trackPendingSync) {
        double current = treasuryHyCoins;
        double updated = Math.max(0.0, current + delta);
        double actualDelta = updated - current;
        treasuryHyCoins = round2(updated);
        if (trackPendingSync && Math.abs(actualDelta) > 0.0001) {
            pendingTreasuryDelta = round2(pendingTreasuryDelta + actualDelta);
        }
    }

    public double getPendingTreasuryDelta() {
        return pendingTreasuryDelta;
    }

    public double getProsperityIndex() {
        return prosperityIndex;
    }

    public double getDefenseRating() {
        return defenseRating;
    }

    public double getPrice(Commodity commodity) {
        return commodity.computePrice(getStock(commodity));
    }

    /**
     * Distributes active population into specialist worker slots aligned with specialization.
     */
    public void rebalanceWorkers(ColonySpecialization spec) {
        ensureMapsInitialized();
        int total = getTotalPopulation();
        for (WorkerRole role : WorkerRole.values()) {
            workers.put(role, 0);
        }
        if (total <= 0) {
            return;
        }
        int remaining = total;
        int guards = Math.max(1, total / 5);
        guards = Math.min(guards, remaining);
        workers.put(WorkerRole.GUARD, guards);
        remaining -= guards;

        int couriers = total >= 8 ? Math.max(1, total / 10) : 0;
        couriers = Math.min(couriers, remaining);
        workers.put(WorkerRole.COURIER, couriers);
        remaining -= couriers;

        int merchants = (spec == ColonySpecialization.TRADE_HUB ? Math.max(1, total / 5) : (total >= 10 ? 1 : 0));
        merchants = Math.min(merchants, remaining);
        workers.put(WorkerRole.MERCHANT, merchants);
        remaining -= merchants;

        WorkerRole primaryRole = switch (spec) {
            case FARMING -> WorkerRole.FARMER;
            case MINING -> WorkerRole.MINER;
            case LOGGING -> WorkerRole.LOGGER;
            case SMITHING -> WorkerRole.SMITH;
            case TRADE_HUB -> WorkerRole.MERCHANT;
            case MIXED -> WorkerRole.FARMER;
        };

        int primaryShare = Math.max(1, (int) Math.round(remaining * 0.55));
        primaryShare = Math.min(primaryShare, remaining);
        workers.put(primaryRole, workers.get(primaryRole) + primaryShare);
        remaining -= primaryShare;

        WorkerRole[] fallbackOrder = {WorkerRole.FARMER, WorkerRole.LOGGER, WorkerRole.MINER, WorkerRole.SMITH};
        int idx = 0;
        while (remaining > 0) {
            WorkerRole r = fallbackOrder[idx % fallbackOrder.length];
            workers.put(r, workers.get(r) + 1);
            remaining--;
            idx++;
        }
    }

    public void recomputeDerivedMetrics() {
        ensureMapsInitialized();
        double stockScore = 0.0;
        for (Commodity c : Commodity.values()) {
            stockScore += Math.min(1.5, getStock(c) / c.getTargetStock()) * 14.0;
        }
        double popScore = Math.min(35.0, getTotalPopulation() * 1.4);
        double treasuryScore = Math.min(30.0, Math.sqrt(Math.max(0.0, treasuryHyCoins)) * 1.1);
        this.prosperityIndex = round2(Math.min(100.0, (stockScore * 0.45) + popScore + treasuryScore));

        int guards = getWorkerCount(WorkerRole.GUARD);
        double craftedBonus = Math.min(20.0, getStock(Commodity.CRAFTED_GOODS) * 0.25);
        double stoneBonus = Math.min(15.0, getStock(Commodity.STONE) * 0.12);
        this.defenseRating = round2(Math.min(100.0, 8.0 + guards * 9.5 + craftedBonus + stoneBonus));
    }

    /**
     * Atomically drains pending stock and treasury deltas when a player visits the settlement.
     */
    public ReconciliationDelta drainPendingDeltas(String colonyId, long day, ColonyStage stage) {
        ensureMapsInitialized();
        EnumMap<Commodity, Double> drained = new EnumMap<>(Commodity.class);
        for (Commodity c : Commodity.values()) {
            double val = pendingSyncDeltas.getOrDefault(c, 0.0);
            if (Math.abs(val) > 0.0001) {
                drained.put(c, round2(val));
            }
            pendingSyncDeltas.put(c, 0.0);
        }
        double drainedTreasury = round2(pendingTreasuryDelta);
        pendingTreasuryDelta = 0.0;
        return new ReconciliationDelta(colonyId, day, drained, drainedTreasury, stage);
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ColonyEconomyState that)) return false;
        ensureMapsInitialized();
        that.ensureMapsInitialized();
        return nativeResidents == that.nativeResidents
                && colonists == that.colonists
                && Double.compare(that.treasuryHyCoins, treasuryHyCoins) == 0
                && Double.compare(that.pendingTreasuryDelta, pendingTreasuryDelta) == 0
                && Double.compare(that.prosperityIndex, prosperityIndex) == 0
                && Double.compare(that.defenseRating, defenseRating) == 0
                && Objects.equals(workers, that.workers)
                && Objects.equals(stocks, that.stocks)
                && Objects.equals(pendingSyncDeltas, that.pendingSyncDeltas);
    }

    @Override
    public int hashCode() {
        ensureMapsInitialized();
        return Objects.hash(nativeResidents, colonists, workers, stocks, pendingSyncDeltas,
                treasuryHyCoins, pendingTreasuryDelta, prosperityIndex, defenseRating);
    }
}
