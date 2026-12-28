package com.hycolonies.hytale;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.ColonyEconomyState;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RelationTier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Immutable overview view-model prepared for Hytale's custom UI PageManager panel.
 */
public record HyColoniesOverviewSnapshot(
        long worldDay,
        int totalSites,
        long thrivingCount,
        long revivingCount,
        long failedCount,
        long dormantCount,
        long activeCaravans,
        long deliveredCaravans,
        int recentThreatCount,
        List<ColonyCardView> colonies,
        List<CaravanRouteView> routes,
        List<RelationView> relations
) {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public record ColonyCardView(
            String id,
            String name,
            String originType,
            String stage,
            String specialization,
            int nativeResidents,
            int colonists,
            double treasuryHyCoins,
            double prosperityIndex,
            double defenseRating,
            int x,
            int y,
            int z
    ) {
    }

    public record CaravanRouteView(
            String id,
            String originId,
            String destinationId,
            String commodity,
            double quantity,
            long arrivalDay,
            String status,
            double profitHyCoins
    ) {
    }

    public record RelationView(
            String colonyA,
            String colonyB,
            int reputation,
            String tier
    ) {
    }

    public static HyColoniesOverviewSnapshot fromRegistry(ColonyWorldRegistry registry) {
        registry.ensureInitialized();

        List<ColonyCardView> colonyCards = new ArrayList<>();
        for (ColonySite site : registry.getSites()) {
            ColonyEconomyState eco = site.getEconomy();
            colonyCards.add(new ColonyCardView(
                    site.getId(),
                    site.getName(),
                    site.getOriginType().name(),
                    site.getStage().name(),
                    site.getSpecialization().name(),
                    eco.getNativeResidents(),
                    eco.getColonists(),
                    eco.getTreasuryHyCoins(),
                    eco.getProsperityIndex(),
                    eco.getDefenseRating(),
                    site.getX(),
                    site.getY(),
                    site.getZ()
            ));
        }

        long activeCaravans = 0;
        long deliveredCaravans = 0;
        List<CaravanRouteView> routes = new ArrayList<>();
        for (CaravanRecord c : registry.getCaravans()) {
            if (c.getStatus() == CaravanRecord.Status.IN_TRANSIT) {
                activeCaravans++;
            } else if (c.getStatus() == CaravanRecord.Status.DELIVERED) {
                deliveredCaravans++;
            }
            routes.add(new CaravanRouteView(
                    c.getId(),
                    c.getOriginColonyId(),
                    c.getDestinationColonyId(),
                    c.getCommodity().name(),
                    c.getQuantity(),
                    c.getArrivalDay(),
                    c.getStatus().name(),
                    c.getProfitHyCoins()
            ));
        }

        List<RelationView> relationViews = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : registry.getDiplomacy().getAllPairs().entrySet()) {
            String[] parts = entry.getKey().split("::", 2);
            if (parts.length == 2) {
                int rep = entry.getValue();
                relationViews.add(new RelationView(
                        parts[0],
                        parts[1],
                        rep,
                        RelationTier.fromReputation(rep).name()
                ));
            }
        }

        return new HyColoniesOverviewSnapshot(
                registry.getCurrentDay(),
                colonyCards.size(),
                registry.countByStage(ColonyStage.THRIVING_COLONY),
                registry.countReviving(),
                registry.countByStage(ColonyStage.FAILED_RUIN),
                registry.countByStage(ColonyStage.DORMANT_RUIN),
                activeCaravans,
                deliveredCaravans,
                registry.getRecentThreats().size(),
                Collections.unmodifiableList(colonyCards),
                Collections.unmodifiableList(routes),
                Collections.unmodifiableList(relationViews)
        );
    }

    public String toJson() {
        return GSON.toJson(this);
    }
}
