package com.hycolonies;

import com.hycolonies.core.CaravanSystem;
import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyStage;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.RevitalizationEngine;
import com.hycolonies.core.ThreatDirector;
import com.hycolonies.core.WorldTimeCoordinator;
import com.hycolonies.hytale.SettlementBuilder;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PersistenceRoundTripTest {

    @Tag("fast")
    @Test
    void jsonAndFileRoundTripPreservesExactStateIncludingLastBuiltStage(@TempDir Path tempDir) throws IOException {
        ColonyWorldRegistry original = new ColonyWorldRegistry(1337L);
        ColonySite v1 = original.registerNativeVillage("v1", "Timberhold", 50, 64, 50, ColonySpecialization.LOGGING);
        original.registerPlayerColony("p1", "Forgecrest", -250, 70, 120, ColonySpecialization.SMITHING);
        original.registerAbandonedRuin("r1", "Old Mill", 400, 64, -200, 1.0, ColonySpecialization.FARMING);
        original.getDiplomacy().setReputation("v1", "p1", 30);

        // Simulate building Timberhold physically so lastBuiltStage is persisted
        new SettlementBuilder().planAndMarkBuilt(v1, false);
        v1.addSpawnedNpcUuid("11111111-1111-1111-1111-111111111111");
        v1.addSpawnedNpcUuid("22222222-2222-2222-2222-222222222222");
        assertEquals(ColonyStage.THRIVING_COLONY, v1.getLastBuiltStage());

        WorldTimeCoordinator coordinator = new WorldTimeCoordinator(
                original,
                new RevitalizationEngine(2, 0.15, 6),
                new CaravanSystem(4, 2),
                new ThreatDirector(0.18)
        );
        coordinator.advanceDays(15);

        // Loading reconciles housing (old-save migration). Compare against the migrated state.
        for (ColonySite site : original.getSites()) {
            com.hycolonies.core.housing.HousingRegistry.reconcile(site);
            com.hycolonies.core.housing.HousingRegistry.autoAssignSilently(site);
        }
        String json = ColonyPersistenceCodec.toJson(original);
        ColonyWorldRegistry fromString = ColonyPersistenceCodec.fromJson(json);
        assertEquals(original, fromString, "JSON string round-trip must preserve exact registry state");
        assertEquals(ColonyStage.THRIVING_COLONY, fromString.findSite("v1").orElseThrow().getLastBuiltStage());
        assertEquals(List.of(
                "11111111-1111-1111-1111-111111111111",
                "22222222-2222-2222-2222-222222222222"
        ), fromString.findSite("v1").orElseThrow().getSpawnedNpcUuids());

        Path saveFile = tempDir.resolve("world-colonies.json");
        ColonyPersistenceCodec.saveToFile(original, saveFile);
        ColonyWorldRegistry fromFile = ColonyPersistenceCodec.loadFromFile(saveFile, 0L);
        assertEquals(original, fromFile, "File persistence round-trip must preserve exact registry state");
        assertEquals(ColonyStage.THRIVING_COLONY, fromFile.findSite("v1").orElseThrow().getLastBuiltStage());
    }
}
