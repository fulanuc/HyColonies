package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.ReconciliationDelta;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.hytale.HyColoniesCommandHandler;
import com.hycolonies.hytale.HyColoniesOverviewSnapshot;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandAndReconciliationTest {

    @Tag("fast")
    @Test
    void commandHandlerAndOverviewSnapshotWorkEndToEnd() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(555L);
        registry.registerNativeVillage("oakvale", "Oakvale", 10, 64, 10, ColonySpecialization.FARMING);

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.15, 8),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.12)
        );
        HyColoniesCommandHandler handler = new HyColoniesCommandHandler(coordinator);

        String foundOut = handler.execute("found", "Ironhaven", "MINING");
        assertTrue(foundOut.contains("Ironhaven") && foundOut.contains("MINING"));

        String tickOut = handler.execute("tick", "10");
        assertTrue(tickOut.contains("Simulated 10 day(s)"));
        assertEquals(10L, registry.getCurrentDay());

        assertTrue(handler.execute("status").contains("Day 10"));
        assertTrue(handler.execute("list").contains("Oakvale") && handler.execute("list").contains("Ironhaven"));
        assertTrue(handler.execute("inspect", "ironhaven").contains("Treasury:"));
        assertTrue(handler.execute("caravans").contains("[HyColonies]"));
        assertTrue(handler.execute("diplomacy").contains("[HyColonies]"));

        HyColoniesOverviewSnapshot snapshot = HyColoniesOverviewSnapshot.fromRegistry(registry);
        assertEquals(10L, snapshot.worldDay());
        assertEquals(2, snapshot.totalSites());
        assertTrue(snapshot.toJson().contains("Ironhaven"));
    }

    @Tag("fast")
    @Test
    void reconcileOnVisitIsIdempotent() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(888L);
        registry.registerPlayerColony("haven", "Haven", 0, 64, 0, ColonySpecialization.FARMING);

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                registry,
                new RevitalizationEngine(2, 0.0, 5),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.0)
        );
        coordinator.advanceDays(5);

        ReconciliationDelta firstVisit = coordinator.reconcileOnVisit("haven");
        assertTrue(firstVisit.hadPendingChanges(), "First visit after offline days must return accumulated deltas");
        assertTrue(firstVisit.treasuryDeltaHyCoins() > 0.0);

        ReconciliationDelta secondVisit = coordinator.reconcileOnVisit("haven");
        assertFalse(secondVisit.hadPendingChanges(), "Immediate repeat visit must return zero pending deltas");
        assertEquals(0.0, secondVisit.treasuryDeltaHyCoins(), 0.0001);
    }
}
