package com.hycolonies;

import com.hycolonies.core.ColonyPersistenceCodec;
import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonySpecialization;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.hytale.NpcProximityHysteresis;
import com.hycolonies.hytale.NpcRemovalQueue;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcProximitySystemTest {

    @Tag("fast")
    @Test
    void hysteresisSpawnsRetainsAndDespawnsAcrossRadii() {
        double spawnRadius = 120.0;
        double despawnRadius = 150.0;

        assertEquals(NpcProximityHysteresis.Action.SPAWN,
                NpcProximityHysteresis.decide(false, 120.0, true, spawnRadius, despawnRadius));
        assertEquals(NpcProximityHysteresis.Action.IDLE,
                NpcProximityHysteresis.decide(false, 121.0, true, spawnRadius, despawnRadius));

        assertEquals(NpcProximityHysteresis.Action.RETAIN,
                NpcProximityHysteresis.decide(true, 121.0, true, spawnRadius, despawnRadius));
        assertEquals(NpcProximityHysteresis.Action.RETAIN,
                NpcProximityHysteresis.decide(true, 150.0, true, spawnRadius, despawnRadius));
        assertEquals(NpcProximityHysteresis.Action.DESPAWN,
                NpcProximityHysteresis.decide(true, 150.1, true, spawnRadius, despawnRadius));
        assertEquals(NpcProximityHysteresis.Action.DESPAWN,
                NpcProximityHysteresis.decide(true, Double.POSITIVE_INFINITY, false, spawnRadius, despawnRadius));
        assertEquals(NpcProximityHysteresis.Action.IDLE,
                NpcProximityHysteresis.decide(false, Double.POSITIVE_INFINITY, false, spawnRadius, despawnRadius));
    }

    @Tag("fast")
    @Test
    void removalQueueDeduplicatesAndDrainsOnce() {
        NpcRemovalQueue queue = new NpcRemovalQueue();
        assertTrue(queue.enqueue("aaa"));
        assertFalse(queue.enqueue("aaa"));
        assertTrue(queue.enqueue("bbb"));
        assertTrue(queue.enqueue("ccc"));
        assertTrue(queue.cancel("bbb"));
        assertEquals(2, queue.size());

        List<String> drained = queue.drain();
        assertEquals(List.of("aaa", "ccc"), drained);
        assertTrue(queue.isEmpty());
        assertTrue(queue.drain().isEmpty());
    }

    @Tag("fast")
    @Test
    void spawnedNpcUuidsSurviveJsonRoundTrip() {
        ColonyWorldRegistry registry = new ColonyWorldRegistry(7L);
        ColonySite site = registry.registerNativeVillage("oakvale", "Oakvale", 10, 64, 10, ColonySpecialization.FARMING);
        site.addSpawnedNpcUuid("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        site.addSpawnedNpcUuid("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        assertFalse(site.addSpawnedNpcUuid("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));

        ColonyWorldRegistry loaded = ColonyPersistenceCodec.fromJson(ColonyPersistenceCodec.toJson(registry));
        assertEquals(registry, loaded);
        assertEquals(
                List.of("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
                loaded.findSite("oakvale").orElseThrow().getSpawnedNpcUuids()
        );
    }
}
