package com.hycolonies.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Matches surplus and deficit colonies based on specialization and stockpiles,
 * dispatches multi-day trade caravans, evaluates ambush risk, and settles deliveries.
 */
public class CaravanSystem {

    private static final long AMBUSH_SALT = 0x4C91B2D7E5A03F11L;

    private final int maxCaravansPerDay;
    private final int baseTravelDays;
    private DeliveryListener deliveryListener;

    /** Notified when a caravan is delivered (used by the hidden NPC growth governor). */
    public interface DeliveryListener {
        void onDelivered(ColonyWorldRegistry registry, ColonySite origin, ColonySite dest,
                         double grossValue, double originProfit);
    }

    public void setDeliveryListener(DeliveryListener listener) {
        this.deliveryListener = listener;
    }

    public CaravanSystem(int maxCaravansPerDay, int baseTravelDays) {
        this.maxCaravansPerDay = Math.max(1, maxCaravansPerDay);
        this.baseTravelDays = Math.max(1, baseTravelDays);
    }

    public void tickDay(ColonyWorldRegistry registry, long currentDay) {
        resolveArrivals(registry, currentDay);
        dispatchNewCaravans(registry, currentDay);
    }

    private void resolveArrivals(ColonyWorldRegistry registry, long currentDay) {
        for (CaravanRecord caravan : registry.getCaravans()) {
            if (caravan.getStatus() != CaravanRecord.Status.IN_TRANSIT) {
                continue;
            }
            if (currentDay < caravan.getArrivalDay()) {
                continue;
            }

            ColonySite origin = registry.findSite(caravan.getOriginColonyId()).orElse(null);
            ColonySite dest = registry.findSite(caravan.getDestinationColonyId()).orElse(null);
            if (origin == null || dest == null || !dest.getStage().isActiveSettlement()) {
                caravan.setStatus(CaravanRecord.Status.AMBUSHED);
                continue;
            }

            RelationTier tier = registry.getDiplomacy().getRelationTier(origin.getId(), dest.getId());
            double hostilityRisk = switch (tier) {
                case HOSTILE -> 0.28;
                case RIVAL -> 0.16;
                case NEUTRAL -> 0.09;
                case FRIENDLY -> 0.05;
                case ALLIED -> 0.02;
            };
            double escortMitigation = Math.min(0.18, caravan.getEscortRating() * 0.0025);
            double ambushChance = Math.max(0.015, hostilityRisk - escortMitigation);

            long hash = DeterministicRandom.seedForEvent(
                    registry.getWorldSeed(),
                    currentDay,
                    caravan.getId(),
                    AMBUSH_SALT
            );
            if (DeterministicRandom.unitDouble(hash) < ambushChance) {
                caravan.setStatus(CaravanRecord.Status.AMBUSHED);
                caravan.setProfitHyCoins(0.0);
                registry.getDiplomacy().adjustReputation(origin.getId(), dest.getId(), -2);
            } else {
                caravan.setStatus(CaravanRecord.Status.DELIVERED);
                double grossValue = caravan.getQuantity() * caravan.getUnitPrice();
                double originProfit = grossValue * 0.72;
                double destFee = Math.min(dest.getEconomy().getTreasuryHyCoins() * 0.35, grossValue * 0.55);

                dest.getEconomy().addStock(caravan.getCommodity(), caravan.getQuantity(), true);
                dest.getEconomy().addTreasury(-destFee, true);
                dest.incrementCaravansReceived();
                dest.getEconomy().recomputeDerivedMetrics();

                origin.getEconomy().addTreasury(originProfit, true);
                origin.getEconomy().recomputeDerivedMetrics();

                caravan.setProfitHyCoins(originProfit);
                if (deliveryListener != null) {
                    deliveryListener.onDelivered(registry, origin, dest, grossValue, originProfit);
                }
                int repGain = (origin.getSpecialization() == ColonySpecialization.TRADE_HUB
                        || dest.getSpecialization() == ColonySpecialization.TRADE_HUB) ? 7 : 5;
                registry.getDiplomacy().adjustReputation(origin.getId(), dest.getId(), repGain);
            }
        }
    }

    private void dispatchNewCaravans(ColonyWorldRegistry registry, long currentDay) {
        List<ColonySite> active = new ArrayList<>();
        for (ColonySite site : registry.getSites()) {
            if (site.getStage().isActiveSettlement()) {
                active.add(site);
            }
        }
        if (active.size() < 2) {
            return;
        }
        active.sort(Comparator.comparing(ColonySite::getId));

        int dispatchedToday = 0;
        for (ColonySite origin : active) {
            if (dispatchedToday >= maxCaravansPerDay) {
                break;
            }
            if (hasActiveOutboundFrom(registry, origin.getId())) {
                continue;
            }

            Commodity exportGood = chooseExportCommodity(origin);
            if (exportGood == null) {
                continue;
            }

            ColonySite bestDest = null;
            double bestScore = 0.0;
            double originPrice = origin.getEconomy().getPrice(exportGood);

            for (ColonySite candidate : active) {
                if (candidate.getId().equals(origin.getId())) {
                    continue;
                }
                RelationTier tier = registry.getDiplomacy().getRelationTier(origin.getId(), candidate.getId());
                if (tier == RelationTier.HOSTILE) {
                    continue;
                }
                double destStock = candidate.getEconomy().getStock(exportGood);
                double destPrice = candidate.getEconomy().getPrice(exportGood);
                double priceSpread = destPrice - originPrice;
                double needBonus = (candidate.getSpecialization().getPrimaryNeed() == exportGood) ? 2.5 : 0.0;
                double deficitFactor = Math.max(0.0, (exportGood.getTargetStock() - destStock) / exportGood.getTargetStock());
                double score = priceSpread + needBonus + (deficitFactor * 4.0);
                if (tier == RelationTier.ALLIED || tier == RelationTier.FRIENDLY) {
                    score += 1.0;
                }
                if (score > bestScore) {
                    bestScore = score;
                    bestDest = candidate;
                }
            }

            if (bestDest == null || bestScore < 1.0) {
                continue;
            }

            double available = origin.getEconomy().getStock(exportGood);
            double quantity = Math.min(35.0, Math.max(10.0, available * 0.25));
            if (available - quantity < 15.0) {
                continue;
            }

            double distance = origin.distanceTo(bestDest);
            int travelDays = Math.max(1, baseTravelDays + (int) Math.round(distance / 450.0));
            travelDays = Math.min(travelDays, 6);

            double unitPrice = bestDest.getEconomy().getPrice(exportGood);
            double escort = origin.getEconomy().getDefenseRating() * 0.7
                    + origin.getEconomy().getWorkerCount(WorkerRole.COURIER) * 6.0;

            origin.getEconomy().addStock(exportGood, -quantity, true);
            origin.incrementCaravansSent();

            CaravanRecord record = new CaravanRecord(
                    registry.allocateCaravanId(),
                    origin.getId(),
                    bestDest.getId(),
                    exportGood,
                    quantity,
                    unitPrice,
                    currentDay,
                    currentDay + travelDays,
                    escort
            );
            registry.getCaravans().add(record);
            dispatchedToday++;
        }
    }

    private boolean hasActiveOutboundFrom(ColonyWorldRegistry registry, String originId) {
        for (CaravanRecord c : registry.getCaravans()) {
            if (c.getStatus() == CaravanRecord.Status.IN_TRANSIT && c.getOriginColonyId().equals(originId)) {
                return true;
            }
        }
        return false;
    }

    private Commodity chooseExportCommodity(ColonySite origin) {
        Commodity primary = origin.getSpecialization().getPrimaryExport();
        if (origin.getEconomy().getStock(primary) >= primary.getTargetStock() * 0.65) {
            return primary;
        }
        Commodity best = null;
        double bestRatio = 0.85;
        for (Commodity c : Commodity.values()) {
            double ratio = origin.getEconomy().getStock(c) / c.getTargetStock();
            if (ratio > bestRatio) {
                bestRatio = ratio;
                best = c;
            }
        }
        return best;
    }
}
