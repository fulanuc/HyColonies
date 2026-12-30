package com.hycolonies;

import com.hycolonies.core.CaravanRecord;
import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RelationTier;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LivingWorldSimulationTest {

    @Tag("fast")
    @Test
    void thirtyDayMultiColonyLivingWorldSimulation() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(20261227L);

        ColonySite oakvale = registry.registerNativeVillage("oakvale", "Oakvale", 0, 64, 0, ColonySpecialization.FARMING);
        ColonySite ironcrag = registry.registerNativeVillage("ironcrag", "Ironcrag", 420, 72, 180, ColonySpecialization.MINING);
        ColonySite emberforge = registry.registerPlayerColony("emberforge", "Emberforge", -380, 68, 290, ColonySpecialization.SMITHING);
        ColonySite goldport = registry.registerNativeVillage("goldport", "Goldport", 160, 64, -460, ColonySpecialization.TRADE_HUB);
        ColonySite revivingRuin = registry.registerAbandonedRuin("sunwatch", "Sunwatch Ruin", -600, 70, -300, 1.0, ColonySpecialization.LOGGING);
        ColonySite dormantRuin = registry.registerAbandonedRuin("dreadhollow", "Dreadhollow", 900, 64, 900, 0.0, ColonySpecialization.MINING);

        // Seed initial diplomacy: Oakvale & Goldport start friendly; Ironcrag & Emberforge start tense
        registry.getDiplomacy().setReputation("oakvale", "goldport", 45);
        registry.getDiplomacy().setReputation("ironcrag", "emberforge", -25);

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.10, 8),
                new CaravanSystem(6, 2),
                new ThreatDirector(0.18)
        );

        coordinator.advanceDays(30);

        long delivered = registry.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.DELIVERED).count();
        long inTransit = registry.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.IN_TRANSIT).count();
        long ambushed = registry.getCaravans().stream()
                .filter(c -> c.getStatus() == CaravanRecord.Status.AMBUSHED).count();
        double totalProfit = registry.getCaravans().stream()
                .mapToDouble(CaravanRecord::getProfitHyCoins).sum();
        long repelledRaids = registry.getRecentThreats().stream().filter(t -> t.isRepelled()).count();

        System.out.printf(
                "30-Day Simulation Summary: Day=%d | Sites=%d (Thriving=%d, Dormant=%d) | Caravans=%d (Delivered=%d, InTransit=%d, Ambushed=%d, Profit=%.1f HyCoins) | Threats=%d (Repelled=%d) | Oakvale-Goldport=%+d (%s) | Sunwatch=%s%n",
                registry.getCurrentDay(),
                registry.getSites().size(),
                registry.countByStage(ColonyStage.THRIVING_COLONY),
                registry.countByStage(ColonyStage.DORMANT_RUIN),
                registry.getCaravans().size(),
                delivered,
                inTransit,
                ambushed,
                totalProfit,
                registry.getRecentThreats().size(),
                repelledRaids,
                registry.getDiplomacy().getReputation("oakvale", "goldport"),
                registry.getDiplomacy().getRelationTier("oakvale", "goldport"),
                revivingRuin.getStage()
        );

        assertEquals(30L, registry.getCurrentDay());
        assertEquals(ColonyStage.DORMANT_RUIN, dormantRuin.getStage());
        assertTrue(registry.getCaravans().size() >= 10, "Expected active inter-colony caravan trade");
        assertTrue(delivered >= 6, "Expected delivered caravans");
        assertTrue(totalProfit > 0.0, "Expected positive trade profit");
        assertFalse(registry.getRecentThreats().isEmpty(), "Expected dynamic regional threats");
        assertTrue(oakvale.getEconomy().getTotalPopulation() > 0 && oakvale.getEconomy().getTotalPopulation() <= 14);
        assertTrue(ironcrag.getEconomy().getTreasuryHyCoins() > 0.0);
        // No housing was built in this world, so no colony receives newcomers.
        for (ColonySite s : new ColonySite[]{emberforge, goldport}) {
            assertTrue(s.getEconomy().getTotalPopulation() <= 14);
            assertEquals(0, com.hycolonies.core.housing.PopulationCap.availableArrivals(s));
        }
        assertTrue(emberforge.getEconomy().getProsperityIndex() > 20.0);
        assertTrue(goldport.getEconomy().getProsperityIndex() > 20.0);
        assertTrue(registry.getDiplomacy().getRelationTier("oakvale", "goldport") == RelationTier.FRIENDLY
                || registry.getDiplomacy().getRelationTier("oakvale", "goldport") == RelationTier.ALLIED);
    }

    @Tag("fast")
    @Test
    void timeJumpCatchUpMatchesDayByDaySimulation() {
        ColonyWorldRegistry stepReg = new ColonyWorldRegistry(777L);
        stepReg.registerNativeVillage("a", "Alpha", 0, 64, 0, ColonySpecialization.FARMING);
        stepReg.registerNativeVillage("b", "Beta", 300, 64, 0, ColonySpecialization.MINING);

        ColonyWorldRegistry jumpReg = new ColonyWorldRegistry(777L);
        jumpReg.registerNativeVillage("a", "Alpha", 0, 64, 0, ColonySpecialization.FARMING);
        jumpReg.registerNativeVillage("b", "Beta", 300, 64, 0, ColonySpecialization.MINING);

        WorldTimeCoordinator stepCoord = new WorldTimeCoordinator(
                stepReg, new RevitalizationEngine(2, 0.15, 8), new CaravanSystem(4, 2), new ThreatDirector(0.15));
        WorldTimeCoordinator jumpCoord = new WorldTimeCoordinator(
                jumpReg, new RevitalizationEngine(2, 0.15, 8), new CaravanSystem(4, 2), new ThreatDirector(0.15));

        for (int i = 0; i < 12; i++) {
            stepCoord.tickOneDay();
        }
        long simulated = jumpCoord.advanceToDay(12L);

        assertEquals(12L, simulated);
        assertEquals(stepReg, jumpReg, "advanceToDay catch-up must match day-by-day simulation identically");
    }
}
