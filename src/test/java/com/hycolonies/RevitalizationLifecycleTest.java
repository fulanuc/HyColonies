package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RevitalizationLifecycleTest {

    @Tag("fast")
    @Test
    void fullRevitalizationLifecycleReachesThrivingColony() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(42L);
        ColonySite ruin = registry.registerAbandonedRuin("ruin-revive", "Ashen Keep", 100, 64, 200, 1.0, ColonySpecialization.MINING);
        ColonySite dormant = registry.registerAbandonedRuin("ruin-dormant", "Silent Tower", -500, 64, -500, 0.0, ColonySpecialization.LOGGING);

        assertEquals(ColonyStage.SELECTED_FOR_REVIVAL, ruin.getStage());
        assertEquals(ColonyStage.DORMANT_RUIN, dormant.getStage());

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.0, 5),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.0)
        );

        coordinator.advanceDays(2);
        assertEquals(ColonyStage.PIONEERS_ARRIVED, ruin.getStage());

        coordinator.advanceDays(2);
        assertEquals(ColonyStage.REBUILDING_HALL, ruin.getStage());

        coordinator.advanceDays(2);
        assertEquals(ColonyStage.BUILDING_WORKSHOPS, ruin.getStage());

        coordinator.advanceDays(2);
        assertEquals(ColonyStage.ESTABLISHING_WAREHOUSE, ruin.getStage());

        coordinator.advanceDays(2);
        assertEquals(ColonyStage.THRIVING_COLONY, ruin.getStage());
        // Only the founding pioneers arrive while the revived ruin has no free beds.
        assertEquals(4, ruin.getEconomy().getTotalPopulation());
        assertEquals(ColonyStage.DORMANT_RUIN, dormant.getStage(), "Dormant ruin must remain dormant");
    }

    @Tag("fast")
    @Test
    void failedRevitalizationEntersCooldownAndRecovers() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(99L);
        ColonySite ruin = registry.registerAbandonedRuin("ruin-fail", "Blighted Outpost", 300, 64, 300, 1.0, ColonySpecialization.FARMING);

        // 100% failure chance on active construction stages, 4-day cooldown
        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(1, 1.0, 4),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.0)
        );

        coordinator.advanceDays(1); // SELECTED_FOR_REVIVAL -> PIONEERS_ARRIVED
        assertEquals(ColonyStage.PIONEERS_ARRIVED, ruin.getStage());

        coordinator.advanceDays(1); // Fails -> FAILED_RUIN with 4d cooldown
        assertEquals(ColonyStage.FAILED_RUIN, ruin.getStage());
        assertEquals(4, ruin.getFailureCooldownDays());

        coordinator.advanceDays(3);
        assertEquals(ColonyStage.FAILED_RUIN, ruin.getStage());
        assertEquals(1, ruin.getFailureCooldownDays());

        coordinator.advanceDays(1); // Cooldown hits 0 -> SELECTED_FOR_REVIVAL
        assertEquals(ColonyStage.SELECTED_FOR_REVIVAL, ruin.getStage());
        assertEquals(0, ruin.getFailureCooldownDays());
    }
}
