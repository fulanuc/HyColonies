package com.hycolonies.hytale.map;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.SiteOriginType;
import com.hycolonies.core.building.BuildingManager;
import com.hycolonies.core.map.AsciiColonyMap;
import com.hycolonies.core.map.ColonyMapMarkers;
import com.hycolonies.core.map.ColonyMapSnapshot;
import com.hycolonies.core.movement.RoadRoutePlanner;
import com.hycolonies.core.permission.PermissionService;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.SettlementBuilder;
import com.hycolonies.hytale.flag.ColonyBannerService;
import com.hycolonies.hytale.permission.GovernanceCommandSupport;
import com.hypixel.hytale.server.core.universe.Universe;
import com.hypixel.hytale.server.core.universe.world.World;

import java.util.List;
import java.util.Optional;

/** Logic for {@code /hycolonies map} and {@code /hycolonies flag}. */
public final class MapFlagCommands {

    private final HyColoniesPlugin plugin;

    public MapFlagCommands(HyColoniesPlugin plugin) {
        this.plugin = plugin;
    }

    public ColonyWorldRegistry registry() {
        return plugin.getCoordinator().getRegistry();
    }

    public Optional<ColonySite> resolveColony(String query) {
        ColonyWorldRegistry reg = registry();
        if (query == null || query.isBlank()) {
            return reg.getSites().stream()
                    .filter(s -> s.getOriginType() == SiteOriginType.PLAYER_COLONY)
                    .findFirst()
                    .or(() -> reg.getSites().stream().findFirst());
        }
        return reg.findSite(query);
    }

    public static World defaultWorld() {
        try {
            Universe u = Universe.get();
            if (u == null || u.getWorlds().isEmpty()) {
                return null;
            }
            World w = u.getWorlds().get("default");
            return w != null ? w : u.getWorlds().values().iterator().next();
        } catch (RuntimeException e) {
            return null;
        }
    }

    public ColonyMapSnapshot snapshot(ColonySite site) {
        ColonyWorldMapMarkerProvider p = ColonyWorldMapMarkerProvider.get();
        return p != null ? p.snapshot(site) : ColonyMapSnapshot.of(site, null);
    }

    /** Road sampler reading the live world on its own thread (falls back to no roads). */
    public AsciiColonyMap.RoadSampler roadSampler(World world) {
        if (world == null) {
            return null;
        }
        try {
            BuildingManager.BlockReader reader = SettlementBuilder.createWorldBlockReader(world);
            java.util.concurrent.CompletableFuture<AsciiColonyMap.RoadSampler> f = new java.util.concurrent.CompletableFuture<>();
            Runnable task = () -> {
                java.util.Map<Long, Boolean> memo = new java.util.HashMap<>();
                f.complete((x, z) -> memo.computeIfAbsent((((long) x) << 32) ^ (z & 0xffffffffL), k -> {
                    try {
                        int y = SettlementBuilder.resolveSurfaceY(world, x, z, 64);
                        for (int dy = 1; dy >= -2; dy--) {
                            String id = reader.getBlockId(x, y + dy, z);
                            if (id != null && !id.equals("Empty")) {
                                return RoadRoutePlanner.classify(id, List.of()) == RoadRoutePlanner.Terrain.ROAD;
                            }
                        }
                    } catch (RuntimeException ignored) {
                        // not loaded
                    }
                    return false;
                }));
            };
            if (world.isInThread()) {
                task.run();
            } else {
                world.execute(task);
            }
            AsciiColonyMap.RoadSampler live = f.get(3, java.util.concurrent.TimeUnit.SECONDS);
            // Pre-compute on the world thread is impossible without bounds; the sampler itself reads blocks,
            // so wrap it to run reads on the world thread in batches is overkill. Use a snapshot instead.
            return live;
        } catch (Exception e) {
            return null;
        }
    }

    public String map(String colonyQuery, World world) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colonia nao encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        AsciiColonyMap.RoadSampler roads = snapshotRoads(world, site);
        return AsciiColonyMap.render(snapshot(site), roads);
    }

    /** Samples roads for the colony area on the world thread and returns a memoized lookup. */
    private AsciiColonyMap.RoadSampler snapshotRoads(World world, ColonySite site) {
        if (world == null) {
            return null;
        }
        ColonyMapSnapshot snap = snapshot(site);
        int minX = snap.getAreaMinX() - 8;
        int maxX = snap.getAreaMaxX() + 8;
        int minZ = snap.getAreaMinZ() - 8;
        int maxZ = snap.getAreaMaxZ() + 8;
        java.util.Set<Long> roads = new java.util.HashSet<>();
        try {
            java.util.concurrent.CompletableFuture<Void> done = new java.util.concurrent.CompletableFuture<>();
            Runnable task = () -> {
                try {
                    BuildingManager.BlockReader reader = SettlementBuilder.createWorldBlockReader(world);
                    for (int x = minX; x <= maxX; x++) {
                        for (int z = minZ; z <= maxZ; z++) {
                            int y = SettlementBuilder.resolveSurfaceY(world, x, z, site.getY());
                            for (int dy = 1; dy >= -2; dy--) {
                                String id = reader.getBlockId(x, y + dy, z);
                                if (id != null && !id.equals("Empty")) {
                                    if (RoadRoutePlanner.classify(id, List.of()) == RoadRoutePlanner.Terrain.ROAD
                                            && snap.buildingAt(x, z) == null) {
                                        roads.add((((long) x) << 32) ^ (z & 0xffffffffL));
                                    }
                                    break;
                                }
                            }
                        }
                    }
                } catch (RuntimeException ignored) {
                    // partial roads are fine
                } finally {
                    done.complete(null);
                }
            };
            if (world.isInThread()) {
                task.run();
            } else {
                world.execute(task);
            }
            done.get(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
        return (x, z) -> roads.contains((((long) x) << 32) ^ (z & 0xffffffffL));
    }

    public String markers(String colonyQuery, PermissionService.Actor actor) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colonia nao encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        ColonyWorldMapMarkerProvider p = ColonyWorldMapMarkerProvider.get();
        List<ColonyMapMarkers.MarkerSpec> specs = p != null ? p.specsFor(site)
                : ColonyMapMarkers.generate(site, ColonyMapSnapshot.of(site, null), true);
        StringBuilder sb = new StringBuilder("[HyColonies] Marcadores no mapa do mundo para ").append(site.getName())
                .append(": ").append(specs.size());
        java.util.UUID viewer = actor != null ? actor.uuid() : null;
        boolean visible = actor == null || actor.console() || ColonyMapMarkers.canView(site, viewer);
        sb.append(" | visiveis para voce: ").append(visible ? "sim" : "nao");
        World w = defaultWorld();
        if (p != null && w != null) {
            sb.append(" | provedor registrado: ").append(p.isRegistered(w) ? "sim" : "nao");
        }
        for (ColonyMapMarkers.MarkerSpec m : specs) {
            sb.append("\n - ").append(m.kind()).append(" | ").append(m.label()).append(" | ")
                    .append((int) Math.floor(m.x())).append(',').append((int) Math.floor(m.y())).append(',')
                    .append((int) Math.floor(m.z())).append(" | icone ").append(m.icon());
        }
        return sb.toString();
    }

    public String flagShow(String colonyQuery) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colonia nao encontrada: " + colonyQuery;
        }
        ColonySite site = opt.get();
        StringBuilder sb = new StringBuilder(com.hycolonies.core.flag.FlagService.describe(site));
        List<ColonyBannerService.BannerSpot> spots = ColonyBannerService.spotsFor(site);
        sb.append("\n Estandartes: ").append(spots.size()).append(" (bloco ").append(com.hycolonies.hytale.flag.ColonyBannerBlocks.customBannerAvailable()
                ? com.hycolonies.core.flag.FlagAssets.bannerStateBlockId(com.hycolonies.core.flag.FlagService.flagOf(site))
                : ColonyBannerService.BANNER_BLOCK_ID + " (reserva vanilla)").append(')');
        for (ColonyBannerService.BannerSpot s : spots) {
            sb.append("\n  - ").append(s.buildingId()).append(" em ").append(s.x()).append(',').append(s.z());
        }
        return sb.toString();
    }

    public String flagColor(PermissionService.Actor actor, String colonyQuery, String color) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colonia nao encontrada: " + colonyQuery;
        }
        Optional<String> denied = com.hycolonies.core.flag.FlagService.denyManage(opt.get(), actor);
        if (denied.isPresent()) {
            return "[HyColonies] " + denied.get();
        }
        var r = com.hycolonies.core.flag.FlagService.setColor(opt.get(), color,
                actor != null ? actor : PermissionService.Actor.server(), registry().getCurrentDay());
        if (r.success()) {
            plugin.saveRegistryQuietly();
            refreshBanners();
        }
        return "[HyColonies] " + r.message();
    }

    public String flagEmblem(PermissionService.Actor actor, String colonyQuery, String pattern, String primary, String secondary) {
        Optional<ColonySite> opt = resolveColony(colonyQuery);
        if (opt.isEmpty()) {
            return "[HyColonies] Colonia nao encontrada: " + colonyQuery;
        }
        Optional<String> denied = com.hycolonies.core.flag.FlagService.denyManage(opt.get(), actor);
        if (denied.isPresent()) {
            return "[HyColonies] " + denied.get();
        }
        var r = com.hycolonies.core.flag.FlagService.setEmblem(opt.get(), pattern, primary, secondary,
                actor != null ? actor : PermissionService.Actor.server(), registry().getCurrentDay());
        if (r.success()) {
            plugin.saveRegistryQuietly();
            refreshBanners();
        }
        return "[HyColonies] " + r.message();
    }

    private void refreshBanners() {
        ColonyBannerService banners = ColonyIdentityRuntime.banners();
        World w = defaultWorld();
        if (banners == null || w == null) {
            return;
        }
        try {
            if (w.isInThread()) {
                banners.updateAll(w);
            } else {
                w.execute(() -> banners.updateAll(w));
            }
        } catch (RuntimeException ignored) {
            // next poll will refresh
        }
    }
}
