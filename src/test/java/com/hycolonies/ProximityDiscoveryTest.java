package com.hycolonies;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.hytale.WorldProximityCoordinator;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProximityDiscoveryTest {

    @Tag("fast")
    @Test
    void discoveryRespectsMinimumSpacingAndIsDeterministic() {
        ColonyWorldRegistry regA = new ColonyWorldRegistry(20261227L);
        ColonyWorldRegistry regB = new ColonyWorldRegistry(20261227L);

        Optional<ColonySite> firstA = WorldProximityCoordinator.tryDiscoverNear(regA, 120, 64, 120, 240.0, 0.30);
        Optional<ColonySite> firstB = WorldProximityCoordinator.tryDiscoverNear(regB, 120, 64, 120, 240.0, 0.30);

        assertTrue(firstA.isPresent(), "First exploration sector must discover a site");
        assertTrue(firstB.isPresent());
        assertEquals(firstA.get().getX(), firstB.get().getX());
        assertEquals(firstA.get().getZ(), firstB.get().getZ());
        assertEquals(firstA.get().getOriginType(), firstB.get().getOriginType());
        assertEquals(firstA.get().getStage(), firstB.get().getStage());

        // Nearby poll within spacing must not spawn a duplicate site
        Optional<ColonySite> tooClose = WorldProximityCoordinator.tryDiscoverNear(regA, 180, 64, 150, 240.0, 0.30);
        assertTrue(tooClose.isEmpty(), "Must not discover a new site within minSpacing");

        // Moving far into a distant sector discovers a second site at least 240 blocks away
        Optional<ColonySite> farSite = WorldProximityCoordinator.tryDiscoverNear(regA, 900, 64, 900, 240.0, 0.30);
        assertTrue(farSite.isPresent(), "Distant sector must discover a second site");
        assertTrue(firstA.get().distanceTo(farSite.get()) >= 240.0);
    }
}
