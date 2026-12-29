package com.hycolonies.hytale.map;

import com.hycolonies.core.ColonySite;
import com.hycolonies.core.ColonyWorldRegistry;
import com.hycolonies.core.colonist.ColonistRecord;
import com.hycolonies.core.flag.FlagService;
import com.hycolonies.hytale.ColonistNameplateSync;
import com.hycolonies.hytale.HyColoniesPlugin;
import com.hycolonies.hytale.flag.ColonyBannerService;
import com.hypixel.hytale.server.core.universe.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * Wires colony map markers, colonist nameplate colours and colony banners into the plugin with
 * minimal changes to shared files.
 */
public final class ColonyIdentityBootstrap {

    private static volatile ColonyWorldRegistry registry;
    private static volatile ColonyBannerService banners;
    private static final Map<String, String> colonistToSite = new HashMap<>();
    private static volatile int pollCounter;

    private ColonyIdentityBootstrap() {
    }

    public static void install(HyColoniesPlugin plugin, ColonyWorldRegistry reg) {
        registry = reg;
        for (ColonySite site : reg.getSites()) {
            FlagService.flagOf(site);
        }
        ColonyWorldMapMarkerProvider provider = new ColonyWorldMapMarkerProvider(reg, true);
        ColonyWorldMapMarkerProvider.install(provider);
        banners = new ColonyBannerService(reg);
        com.hycolonies.hytale.flag.ColonyBannerBlocks.setRegistry(reg);
        ColonyIdentityRuntime.set(banners, new MapFlagCommands(plugin));
        ColonistNameplateSync.setColonyLookup(ColonyIdentityBootstrap::colonyOf);
    }

    static synchronized ColonySite colonyOf(ColonistRecord colonist) {
        ColonyWorldRegistry reg = registry;
        if (reg == null || colonist == null || colonist.getId() == null) {
            return null;
        }
        String siteId = colonistToSite.get(colonist.getId());
        if (siteId != null) {
            var s = reg.findSite(siteId);
            if (s.isPresent() && s.get().getColonists().stream().anyMatch(c -> colonist.getId().equals(c.getId()))) {
                return s.get();
            }
        }
        colonistToSite.clear();
        for (ColonySite site : reg.getSites()) {
            for (ColonistRecord c : site.getColonists()) {
                if (c != null && c.getId() != null) {
                    colonistToSite.put(c.getId(), site.getId());
                }
            }
        }
        siteId = colonistToSite.get(colonist.getId());
        return siteId != null ? reg.findSite(siteId).orElse(null) : null;
    }

    /** Called from the proximity poll for each world (world thread). */
    public static void onWorldPoll(World world) {
        try {
            ColonyWorldMapMarkerProvider provider = ColonyWorldMapMarkerProvider.get();
            if (provider != null) {
                provider.ensureRegistered(world);
                provider.refreshLivePositions(world);
            }
            ColonyBannerService b = banners;
            if (b != null && pollCounter++ % 6 == 0) {
                b.updateAll(world);
            }
            if (registry != null && world != null) {
                ColonistNameplateSync.syncAllWorldNameplates(world, registry);
            }
        } catch (RuntimeException ignored) {
            // identity visuals are best effort
        }
    }
}
