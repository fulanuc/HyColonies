package com.hycolonies.hytale.map;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.map.ColonyMapMarkers;
import com.hycolonies.core.map.ColonyMapSnapshot;
import com.hypixel.hytale.math.vector.Transform;
import com.hypixel.hytale.protocol.packets.worldmap.MapMarker;
import com.hypixel.hytale.protocol.packets.worldmap.MapMarkerIconSize;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import com.hypixel.hytale.server.core.universe.world.worldmap.WorldMapManager;
import com.hypixel.hytale.server.core.universe.world.worldmap.markers.MapMarkerBuilder;
import com.hypixel.hytale.server.core.universe.world.worldmap.markers.MarkersCollector;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Adds colony markers to Hytale's native world map through {@link WorldMapManager#addMarkerProvider}.
 * The provider runs on the map-marker thread, so it never touches the world: colonist positions are
 * copied on the world thread by {@link #refreshLivePositions(World)} (proximity poll), and marker
 * specs are cached per colony for a short time.
 */
public final class ColonyWorldMapMarkerProvider implements WorldMapManager.MarkerProvider {

    public static final String PROVIDER_ID = "hycolonies-colonies";
    private static final long CACHE_MILLIS = 2000L;

    private static volatile ColonyWorldMapMarkerProvider instance;

    private final ColonyWorldRegistry registry;
    private final boolean showColonists;
    private final Map<String, double[]> liveColonistPositions = new ConcurrentHashMap<>();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private final Set<String> registeredWorlds = ConcurrentHashMap.newKeySet();

    private record Cached(long at, List<ColonyMapMarkers.MarkerSpec> specs) {
    }

    public ColonyWorldMapMarkerProvider(ColonyWorldRegistry registry, boolean showColonists) {
        this.registry = registry;
        this.showColonists = showColonists;
    }

    public static void install(ColonyWorldMapMarkerProvider provider) {
        instance = provider;
    }

    public static ColonyWorldMapMarkerProvider get() {
        return instance;
    }

    /** Registers this provider on the world's map manager once per world. */
    public void ensureRegistered(World world) {
        if (world == null) {
            return;
        }
        try {
            WorldMapManager mgr = world.getWorldMapManager();
            if (mgr == null) {
                return;
            }
            if (registeredWorlds.add(world.getName()) || !mgr.getMarkerProviders().containsKey(PROVIDER_ID)) {
                mgr.addMarkerProvider(PROVIDER_ID, this);
            }
        } catch (RuntimeException ignored) {
            registeredWorlds.remove(world.getName());
        }
    }

    public boolean isRegistered(World world) {
        try {
            return world != null && world.getWorldMapManager() != null
                    && world.getWorldMapManager().getMarkerProviders().get(PROVIDER_ID) == this;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Copies live colonist NPC positions. Must run on the world thread. */
    public void refreshLivePositions(World world) {
        if (world == null || !showColonists) {
            return;
        }
        try {
            EntityStore es = world.getEntityStore();
            if (es == null) {
                return;
            }
            for (ColonySite site : registry.getSites()) {
                for (ColonistRecord c : site.getColonists()) {
                    String raw = c.getNpcUuid();
                    if (raw == null || raw.isBlank()) {
                        liveColonistPositions.remove(c.getId());
                        continue;
                    }
                    try {
                        var ref = es.getRefFromUUID(UUID.fromString(raw));
                        TransformComponent tc = ref != null && ref.isValid()
                                ? es.getStore().getComponent(ref, TransformComponent.getComponentType()) : null;
                        if (tc != null) {
                            var pos = tc.getPosition();
                            liveColonistPositions.put(c.getId(), new double[]{pos.x(), pos.y(), pos.z()});
                        } else {
                            liveColonistPositions.remove(c.getId());
                        }
                    } catch (RuntimeException e) {
                        liveColonistPositions.remove(c.getId());
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // best effort
        }
    }

    public ColonyMapSnapshot snapshot(ColonySite site) {
        Map<String, double[]> live = liveColonistPositions;
        return ColonyMapSnapshot.of(site, c -> live.get(c.getId()));
    }

    public List<ColonyMapMarkers.MarkerSpec> specsFor(ColonySite site) {
        long now = System.currentTimeMillis();
        Cached c = cache.get(site.getId());
        if (c != null && now - c.at() < CACHE_MILLIS) {
            return c.specs();
        }
        List<ColonyMapMarkers.MarkerSpec> specs = ColonyMapMarkers.generate(site, snapshot(site), showColonists);
        cache.put(site.getId(), new Cached(now, specs));
        return specs;
    }

    /** Markers a given player would receive (used by tests and the debug command). */
    public List<ColonyMapMarkers.MarkerSpec> visibleSpecs(UUID player) {
        List<ColonyMapMarkers.MarkerSpec> out = new ArrayList<>();
        for (ColonySite site : registry.getSites()) {
            if (ColonyMapMarkers.canView(site, player)) {
                out.addAll(specsFor(site));
            }
        }
        return out;
    }

    @Override
    public void update(World world, Player player, MarkersCollector collector) {
        try {
            UUID viewer = null;
            if (player != null && player.getPlayerRef() != null) {
                viewer = player.getPlayerRef().getUuid();
            }
            for (ColonySite site : registry.getSites()) {
                if (!ColonyMapMarkers.canView(site, viewer)) {
                    continue;
                }
                for (ColonyMapMarkers.MarkerSpec spec : specsFor(site)) {
                    collector.addIgnoreViewDistance(toMarker(spec));
                }
            }
        } catch (RuntimeException ignored) {
            // never break the world map
        }
    }

    public static MapMarker toMarker(ColonyMapMarkers.MarkerSpec spec) {
        MapMarkerBuilder b = new MapMarkerBuilder(spec.id(), spec.icon(), new Transform(spec.x(), spec.y(), spec.z()))
                .withCustomName(spec.label());
        if (spec.major()) {
            b.withIconSize(MapMarkerIconSize.Major);
        }
        return b.build();
    }
}
